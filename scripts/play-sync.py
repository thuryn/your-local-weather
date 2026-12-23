#!/usr/bin/env -S uv run --script
# /// script
# requires-python = ">=3.10"
# dependencies = [
#   "google-api-python-client>=2.150.0",
#   "google-auth>=2.35.0",
# ]
# ///
"""Synchronize Google Play Store listings & graphics from local metadata directories.

Supports three directory layouts out of the box (auto-detected):
  - legacy-weblate: <dir>/<locale>/listing/{title.txt,short_description.txt,full_description.txt,video.txt,<imageType>/*}
  - fastlane:       <dir>/<locale>/{title.txt,short_description.txt,full_description.txt,video.txt,images/...}
  - gpp:            <dir>/listings/<locale>/{title.txt,short-description.txt,full-description.txt,video-url.txt,graphics/...}

Commands:
  validate  Check local files, limits, and locale codes (offline, no API call).
  check     Verify keys.json credentials, API access, and print live Play Store summary.
  diff      Dry-run diff of local metadata vs. live Play Store (+ Google API validation).
  push      Push changed text listings, details, and/or graphics to Google Play Store.
  pull      Download live Play Store metadata (and optionally images) into local files.
  tracks    List live release tracks and versionCodes on Google Play (read-only).
  release   Upload a signed .aab (+ optional mapping.txt & release notes) to a track.
"""

from __future__ import annotations

import argparse
import difflib
import hashlib
import json
import mimetypes
import os
import struct
import subprocess
import sys
import urllib.request
import zipfile
from dataclasses import dataclass, field
from pathlib import Path
from typing import Any

SCOPES = ["https://www.googleapis.com/auth/androidpublisher"]

LIMITS = {
    "title": 30,
    "shortDescription": 80,
    "fullDescription": 4000,
}

# Official Google Play Console store listing BCP-47 locale codes
PLAY_LOCALES = {
    "af", "am", "ar", "az-AZ", "be", "bg", "bn-BD", "ca", "cs-CZ", "da-DK",
    "de-DE", "el-GR", "en-AU", "en-CA", "en-GB", "en-IN", "en-SG", "en-US",
    "en-ZA", "es-419", "es-ES", "es-US", "et", "eu-ES", "fa", "fa-AE",
    "fa-AF", "fa-IR", "fi-FI", "fil", "fr-CA", "fr-FR", "gl-ES", "gu",
    "hi-IN", "hr", "hu-HU", "hy-AM", "id", "is-IS", "it-IT", "iw-IL", "ja-JP",
    "ka-GE", "kk", "km-KH", "kn-IN", "ko-KR", "ky-KG", "lo-LA", "lt", "lv",
    "mk-MK", "ml-IN", "mn-MN", "mr-IN", "ms", "ms-MY", "my-MM", "ne-NP",
    "nl-NL", "no-NO", "pa", "pl-PL", "pt-BR", "pt-PT", "rm", "ro", "ru-RU",
    "si-LK", "sk", "sl", "sq", "sr", "sv-SE", "sw", "ta-IN", "te-IN", "th",
    "tr-TR", "uk", "ur", "vi", "zh-CN", "zh-HK", "zh-TW", "zu",
}

IMAGE_TYPE_LIMITS = {
    "icon": 1,
    "featureGraphic": 1,
    "tvBanner": 1,
    "phoneScreenshots": 8,
    "sevenInchScreenshots": 8,
    "tenInchScreenshots": 8,
    "tvScreenshots": 8,
    "wearScreenshots": 8,
}

GPP_IMAGE_DIR_MAP = {
    "icon": "icon",
    "feature-graphic": "featureGraphic",
    "tv-banner": "tvBanner",
    "phone-screenshots": "phoneScreenshots",
    "tablet-screenshots": "sevenInchScreenshots",
    "large-tablet-screenshots": "tenInchScreenshots",
    "tv-screenshots": "tvScreenshots",
    "wear-screenshots": "wearScreenshots",
}

GPP_IMAGE_DIR_REVERSE = {v: k for k, v in GPP_IMAGE_DIR_MAP.items()}

IMAGE_EXTENSIONS = {".png", ".jpg", ".jpeg"}
NON_LOCALE_DIRS = {"listings", "release-notes", "products", "subscriptions", "graphics", "images"}


@dataclass
class AppDetails:
    defaultLanguage: str | None = None
    contactEmail: str | None = None
    contactPhone: str | None = None
    contactWebsite: str | None = None

    def to_non_empty_dict(self) -> dict[str, str]:
        data: dict[str, str] = {}
        for key in ("defaultLanguage", "contactEmail", "contactPhone", "contactWebsite"):
            val = getattr(self, key)
            if val:
                data[key] = val
        return data


@dataclass
class LocaleMetadata:
    locale: str
    source_dir: Path
    title: str | None = None
    shortDescription: str | None = None
    fullDescription: str | None = None
    video: str | None = None
    images: dict[str, list[Path]] = field(default_factory=dict)

    def text_fields(self) -> dict[str, str | None]:
        return {
            "title": self.title,
            "shortDescription": self.shortDescription,
            "fullDescription": self.fullDescription,
            "video": self.video,
        }


@dataclass
class LocalStoreData:
    layout: str
    root: Path
    details: AppDetails
    locales: dict[str, LocaleMetadata]


def use_color() -> bool:
    return sys.stdout.isatty() and not os.environ.get("NO_COLOR")


def colorize(text: str, code: str) -> str:
    if not use_color():
        return text
    return f"\033[{code}m{text}\033[0m"


def green(text: str) -> str:
    return colorize(text, "32")


def yellow(text: str) -> str:
    return colorize(text, "33")


def red(text: str) -> str:
    return colorize(text, "31")


def cyan(text: str) -> str:
    return colorize(text, "36")


def bold(text: str) -> str:
    return colorize(text, "1")


def read_image_size(path: Path) -> tuple[int, int] | None:
    """Read (width, height) from PNG or JPEG headers using stdlib only."""
    data = path.read_bytes()
    if len(data) >= 24 and data[:8] == b"\x89PNG\r\n\x1a\n" and data[12:16] == b"IHDR":
        return struct.unpack(">II", data[16:24])
    if len(data) >= 4 and data[:2] == b"\xff\xd8":
        i = 2
        while i + 9 < len(data):
            if data[i] != 0xFF:
                break
            marker = data[i + 1]
            if marker in (0xC0, 0xC1, 0xC2, 0xC3, 0xC5, 0xC6, 0xC7, 0xC9, 0xCA, 0xCB, 0xCD, 0xCE, 0xCF):
                h, w = struct.unpack(">HH", data[i + 5 : i + 9])
                return w, h
            if marker in (0xD8, 0xD9, 0x01) or 0xD0 <= marker <= 0xD7:
                i += 2
            else:
                seg_len = struct.unpack(">H", data[i + 2 : i + 4])[0]
                i += 2 + seg_len
    return None


def sha1_file(path: Path) -> str:
    h = hashlib.sha1()
    with path.open("rb") as f:
        for chunk in iter(lambda: f.read(65536), b""):
            h.update(chunk)
    return h.hexdigest()


def read_first_existing(directory: Path, candidates: tuple[str, ...]) -> str | None:
    for name in candidates:
        p = directory / name
        if p.is_file():
            text = p.read_text(encoding="utf-8").strip()
            return text if text else None
    return None


def list_image_files(directory: Path) -> list[Path]:
    if not directory.is_dir():
        return []
    files = [
        p
        for p in sorted(directory.iterdir(), key=lambda x: x.name.lower())
        if p.is_file() and not p.name.startswith(".") and p.suffix.lower() in IMAGE_EXTENSIONS
    ]
    return files


def detect_layout(root: Path, configured: str) -> str:
    if configured != "auto":
        return configured
    if (root / "listings").is_dir():
        return "gpp"
    if root.is_dir():
        for child in root.iterdir():
            if child.is_dir() and not child.name.startswith(".") and (child / "listing").is_dir():
                return "legacy-weblate"
    return "fastlane"


def load_local_metadata(root: Path, layout_cfg: str, locale_map: dict[str, str]) -> LocalStoreData:
    if not root.is_dir():
        raise FileNotFoundError(f"Složka s metadaty neexistuje: {root}")

    layout = detect_layout(root, layout_cfg)

    details = AppDetails(
        defaultLanguage=read_first_existing(root, ("default-language.txt", "defaultLanguage")),
        contactEmail=read_first_existing(root, ("contact-email.txt", "contactEmail")),
        contactPhone=read_first_existing(root, ("contact-phone.txt", "contactPhone")),
        contactWebsite=read_first_existing(root, ("contact-website.txt", "contactWebsite")),
    )

    locales: dict[str, LocaleMetadata] = {}
    search_base = (root / "listings") if layout == "gpp" else root

    if search_base.is_dir():
        for child in sorted(search_base.iterdir(), key=lambda x: x.name):
            if not child.is_dir() or child.name.startswith(".") or child.name in NON_LOCALE_DIRS:
                continue

            raw_locale = child.name
            locale = locale_map.get(raw_locale, raw_locale)

            if layout == "legacy-weblate":
                text_dir = child / "listing"
                if not text_dir.is_dir():
                    continue
                images: dict[str, list[Path]] = {}
                for img_type in IMAGE_TYPE_LIMITS:
                    imgs = list_image_files(text_dir / img_type)
                    if imgs:
                        images[img_type] = imgs
            elif layout == "gpp":
                text_dir = child
                images = {}
                graphics_dir = child / "graphics"
                if graphics_dir.is_dir():
                    for gpp_dir, img_type in GPP_IMAGE_DIR_MAP.items():
                        imgs = list_image_files(graphics_dir / gpp_dir)
                        if imgs:
                            images[img_type] = imgs
            else:  # fastlane
                text_dir = child
                images = {}
                img_root = child / "images"
                if img_root.is_dir():
                    for img_type in IMAGE_TYPE_LIMITS:
                        # Single-file form: images/icon.png, images/featureGraphic.jpg
                        single_matches = [
                            img_root / f"{img_type}{ext}"
                            for ext in (".png", ".jpg", ".jpeg")
                            if (img_root / f"{img_type}{ext}").is_file()
                        ]
                        dir_matches = list_image_files(img_root / img_type)
                        imgs = dir_matches if dir_matches else single_matches
                        if imgs:
                            images[img_type] = imgs

            meta = LocaleMetadata(
                locale=locale,
                source_dir=child,
                title=read_first_existing(text_dir, ("title.txt", "title")),
                shortDescription=read_first_existing(
                    text_dir, ("short_description.txt", "short-description.txt", "shortdescription")
                ),
                fullDescription=read_first_existing(
                    text_dir, ("full_description.txt", "full-description.txt", "fulldescription")
                ),
                video=read_first_existing(text_dir, ("video.txt", "video-url.txt", "video")),
                images=images,
            )

            # Skip completely empty locale folders
            if any(meta.text_fields().values()) or meta.images:
                locales[locale] = meta

    return LocalStoreData(layout=layout, root=root, details=details, locales=locales)


def load_config(config_path: Path | None) -> tuple[dict[str, Any], Path]:
    if config_path is not None:
        cfg_file = config_path.resolve()
        if not cfg_file.is_file():
            raise FileNotFoundError(f"Konfigurační soubor nenalezen: {cfg_file}")
        return json.loads(cfg_file.read_text(encoding="utf-8")), cfg_file.parent

    # Walk upwards from cwd looking for play-sync.json
    cwd = Path.cwd().resolve()
    for directory in (cwd, *cwd.parents):
        candidate = directory / "play-sync.json"
        if candidate.is_file():
            return json.loads(candidate.read_text(encoding="utf-8")), directory

    return {}, cwd


def resolve_key_path(cli_key: str | None, cfg: dict[str, Any], cfg_dir: Path) -> Path:
    candidates: list[Path] = []
    if cli_key:
        candidates.append(Path(cli_key).expanduser())
    for env_name in ("PLAY_SYNC_KEY", "GOOGLE_APPLICATION_CREDENTIALS"):
        env_val = os.environ.get(env_name)
        if env_val:
            candidates.append(Path(env_val).expanduser())
    for raw in cfg.get("key_candidates", []):
        p = Path(raw).expanduser()
        if not p.is_absolute():
            p = (cfg_dir / p).resolve()
        candidates.append(p)
    candidates.append(Path("~/.config/play-sync/keys.json").expanduser())
    # Deduplicate preserving order
    candidates = list(dict.fromkeys(candidates))

    for cand in candidates:
        if cand.is_file():
            return cand

    searched = "\n  - ".join(str(c) for c in candidates)
    raise FileNotFoundError(
        "Nepodařilo se najít soubor keys.json (service account).\n"
        f"Prohledané cesty:\n  - {searched}\n"
        "Zadej cestu pomocí --key /cesta/k/keys.json nebo proměnné PLAY_SYNC_KEY."
    )


def validate_local(
    local: LocalStoreData,
    selected_locales: set[str] | None,
    allow_unknown_locales: bool,
    check_images: bool = True,
) -> tuple[list[str], list[str], dict[str, LocaleMetadata]]:
    errors: list[str] = []
    warnings: list[str] = []
    valid_locales: dict[str, LocaleMetadata] = {}

    for locale, meta in local.locales.items():
        if selected_locales and locale not in selected_locales:
            continue

        if locale not in PLAY_LOCALES:
            msg = (
                f"[{locale}] Neplatný kód jazyka pro Google Play "
                f"(zdroj: {meta.source_dir}). Přidej mapování do locale_map v play-sync.json."
            )
            if allow_unknown_locales:
                warnings.append(msg)
            else:
                warnings.append(msg + " -> PŘESKAKUJI.")
                continue

        locale_ok = True
        for field_name, max_len in LIMITS.items():
            val = getattr(meta, field_name)
            if val is not None and len(val) > max_len:
                errors.append(
                    f"[{locale}] Pole {field_name} má {len(val)} znaků (limit Google Play je {max_len})."
                )
                locale_ok = False

        if check_images:
            for img_type, files in meta.images.items():
                limit = IMAGE_TYPE_LIMITS[img_type]
                if len(files) > limit:
                    errors.append(
                        f"[{locale}] {img_type} má {len(files)} souborů (limit Google Play je {limit})."
                    )
                    locale_ok = False
                for f in files:
                    size_mb = f.stat().st_size / (1024 * 1024)
                    if size_mb > 8.0:
                        errors.append(
                            f"[{locale}] {img_type}/{f.name} má {size_mb:.1f} MB (limit Google Play je 8 MB)."
                        )
                        locale_ok = False
                    dims = read_image_size(f)
                    if dims is None:
                        continue
                    w, h = dims
                    if img_type == "icon" and (w != 512 or h != 512):
                        errors.append(
                            f"[{locale}] icon/{f.name} má {w}×{h} (Google Play vyžaduje přesně 512×512)."
                        )
                        locale_ok = False
                    elif img_type == "featureGraphic" and (w != 1024 or h != 500):
                        errors.append(
                            f"[{locale}] featureGraphic/{f.name} má {w}×{h} (Google Play vyžaduje přesně 1024×500)."
                        )
                        locale_ok = False
                    elif img_type.endswith("Screenshots"):
                        if min(w, h) < 320 or max(w, h) > 3840:
                            errors.append(
                                f"[{locale}] {img_type}/{f.name} má {w}×{h} (rozměr musí být 320–3840 px)."
                            )
                            locale_ok = False
                        ratio = max(w, h) / min(w, h)
                        if ratio > 2.0:
                            errors.append(
                                f"[{locale}] {img_type}/{f.name} má rozměr {w}×{h} (poměr {ratio:.2f}:1 > limit Google Play 2:1)."
                            )
                            locale_ok = False

        if locale_ok:
            valid_locales[locale] = meta

    return errors, warnings, valid_locales


def build_service(key_path: Path, timeout: int = 300) -> tuple[Any, dict[str, Any]]:
    key_info = json.loads(key_path.read_text(encoding="utf-8"))
    try:
        import google_auth_httplib2
        import httplib2
        from google.oauth2 import service_account
        from googleapiclient.discovery import build
    except ImportError as exc:
        raise RuntimeError(
            "Chybí knihovny google-api-python-client / google-auth.\n"
            "Spusť skript přes uv: `uv run scripts/play-sync.py ...` nebo je nainstaluj přes pip."
        ) from exc

    creds = service_account.Credentials.from_service_account_file(str(key_path), scopes=SCOPES)
    raw_http = httplib2.Http(timeout=timeout)
    # Google resumable uploads return HTTP 308 (Resume Incomplete) without a Location header;
    # prevent httplib2 from treating 308 as a permanent redirect.
    raw_http.redirect_codes = raw_http.redirect_codes - {308}
    authed_http = google_auth_httplib2.AuthorizedHttp(creds, http=raw_http)
    service = build("androidpublisher", "v3", http=authed_http, cache_discovery=False)
    return service, key_info


def extract_api_error_message(exc: Exception) -> tuple[int | None, str]:
    status = getattr(getattr(exc, "resp", None), "status", None)
    raw_content = getattr(exc, "content", b"")
    message = str(exc)
    if isinstance(raw_content, bytes) and raw_content:
        try:
            err_json = json.loads(raw_content.decode("utf-8", errors="replace"))
            message = err_json.get("error", {}).get("message", message)
        except json.JSONDecodeError:
            message = raw_content.decode("utf-8", errors="replace")
    return status, message


def is_changes_not_sent_for_review_required_error(exc: Exception) -> bool:
    _, message = extract_api_error_message(exc)
    lower = message.lower()
    return "changesnotsentforreview" in lower and (
        "cannot be sent for review automatically" in lower
        or "set the query parameter changesnotsentforreview to true" in lower
    )


def validate_edit(
    service: Any,
    package_name: str,
    edit_id: str,
    not_sent_for_review: bool,
) -> None:
    try:
        service.edits().validate(packageName=package_name, editId=edit_id).execute()
    except Exception as exc:
        # edits.validate nepodporuje query parametr changesNotSentForReview=true;
        # pokud aplikace po zamítnutí vyžaduje ruční odeslání ke kontrole, validate vždy vrátí tuto chybu,
        # zatímco samotný edits.commit(changesNotSentForReview=True) proběhne v pořádku.
        if not_sent_for_review and is_changes_not_sent_for_review_required_error(exc):
            print(
                yellow(
                    "  Poznámka: edits.validate nepodporuje changesNotSentForReview=true – "
                    "ověřím a uložím přímo při commitu."
                )
            )
            return
        raise


def print_api_error(exc: Exception, key_info: dict[str, Any], package_name: str) -> None:
    email = key_info.get("client_email", "<neznámý>")
    project_id = key_info.get("project_id", "<neznámý>")

    status, message = extract_api_error_message(exc)

    print(red(f"\nChyba Google Play API (HTTP {status}): {message}"))

    lower = message.lower()
    if "has not been used in project" in lower or "is disabled" in lower or "accessnotconfigured" in lower:
        print(yellow("\nDiagnóza: V Google Cloud projektu není zapnuté Google Play Android Developer API."))
        print("Otevři tento odkaz a klikni na Povolit (Enable):")
        print(f"  https://console.cloud.google.com/apis/library/androidpublisher.googleapis.com?project={project_id}")
    elif "no high resolution icon" in lower or "feature graphic" in lower:
        print(yellow("\nDiagnóza: Výchozí jazyk aplikace (defaultLanguage) musí mít v Google Play nahranou ikonu a grafiku."))
        print("  Zkontroluj soubor defaultLanguage / default-language.txt (případně spusť s --no-details).")
    elif "has already been used" in lower or "version code" in lower:
        print(yellow("\nDiagnóza: Tento versionCode už byl v Google Play použit."))
        print("  Zvedni versionCode v app/build.gradle (nebo wearos/build.gradle) a balíček přebuilduj.")
    elif "wrong key" in lower or "certificate" in lower or "signature" in lower:
        print(yellow("\nDiagnóza: Balíček .aab není podepsán správným upload klíčem pro tuto aplikaci."))
        print("  Zkontroluj storeFile a keyAlias v signing.properties.")
    elif any(kw in lower for kw in ("permission", "forbidden", "not authorized", "insufficient", "unauthorized")):
        print(yellow("\nDiagnóza: Service Account nemá dostatečná oprávnění v Google Play Console."))
        print(f"  1. V Play Console → Uživatelé a oprávnění rozklikni: {email}")
        print(f"  2. Ověř přístup k aplikaci '{package_name}' (nebo Oprávnění k účtu).")
        print("  3. Pro metadata potřebuje: Spravovat prezentaci v obchodě (Manage store presence).")
        print("     Pro nahrávání .aab navíc: Vydávat aplikace v produkci / testovacích kanálech.")
        print("  (Po změně práv v Play Console může trvat ~5–15 minut, než se propíší.)")
    elif status == 404 or "package not found" in lower:
        print(yellow(f"\nDiagnóza: Aplikace '{package_name}' nebyla pod tímto účtem nalezena."))
        print("  Zkontroluj 'package_name' v play-sync.json a přístup Service Accountu k této aplikaci.")
    elif "changesnotsentforreview" in lower:
        if "must not be set" in lower or "are sent for review automatically" in lower:
            print(
                yellow(
                    "\nDiagnóza: Pro tuto aplikaci / track Google Play nedovoluje parametr changesNotSentForReview=true."
                )
            )
            print("  Spusť příkaz znovu s --send-for-review (nebo u vydání s --status draft, chceš-li ho nechat jako koncept).")
            print("  Pokud chceš řídit ruční publikování po schválení, zapni v Play Console 'Spravované publikování'.")
        else:
            print(yellow("\nDiagnóza: Google Play vyžaduje ruční odeslání ke kontrole v Play Console."))
            print("  Spusť příkaz znovu s parametrem: --changes-not-sent-for-review")
    elif "invalid_grant" in lower or "jwt" in lower:
        print(yellow("\nDiagnóza: Klíč v keys.json je neplatný, smazaný nebo je rozhozený systémový čas."))
        print(f"  Zkontroluj klíče účtu {email} v:")
        print(f"  https://console.cloud.google.com/iam-admin/serviceaccounts?project={project_id}")


def fetch_remote_state(
    service: Any,
    package_name: str,
    edit_id: str,
    include_images: bool,
    image_targets: dict[str, set[str]] | None = None,
) -> tuple[dict[str, Any], dict[str, dict[str, Any]], dict[str, dict[str, list[dict[str, Any]]]]]:
    details = service.edits().details().get(packageName=package_name, editId=edit_id).execute()
    listings_resp = service.edits().listings().list(packageName=package_name, editId=edit_id).execute()
    listings: dict[str, dict[str, Any]] = {
        item["language"]: item for item in listings_resp.get("listings", [])
    }

    images: dict[str, dict[str, list[dict[str, Any]]]] = {}
    if include_images:
        for lang in listings:
            if image_targets is not None:
                types_to_check = sorted(image_targets.get(lang, ()))
                if not types_to_check:
                    continue
            else:
                types_to_check = list(IMAGE_TYPE_LIMITS)
            images[lang] = {}
            for img_type in types_to_check:
                resp = (
                    service.edits()
                    .images()
                    .list(packageName=package_name, editId=edit_id, language=lang, imageType=img_type)
                    .execute()
                )
                imgs = resp.get("images", [])
                if imgs:
                    images[lang][img_type] = imgs
    return details, listings, images


def compute_text_diff(label: str, old: str, new: str) -> str:
    if "\n" not in old and "\n" not in new:
        return f"    {label}:\n      {red('- ' + old)}\n      {green('+ ' + new)}"
    lines = list(
        difflib.unified_diff(
            old.splitlines(),
            new.splitlines(),
            fromfile=f"play/{label}",
            tofile=f"local/{label}",
            lineterm="",
        )
    )
    formatted = []
    for line in lines:
        if line.startswith("+") and not line.startswith("+++"):
            formatted.append("      " + green(line))
        elif line.startswith("-") and not line.startswith("---"):
            formatted.append("      " + red(line))
        else:
            formatted.append("      " + line)
    return "\n".join(formatted)


def cmd_validate(args: argparse.Namespace, local: LocalStoreData, selected: set[str] | None) -> int:
    print(bold(f"Lokální validace ({local.root}, layout: {local.layout})"))
    details_dict = local.details.to_non_empty_dict()
    if details_dict:
        print(f"  Detaily aplikace: {details_dict}")

    errors, warnings, valid = validate_local(local, selected, args.allow_unknown_locales)
    for locale, meta in valid.items():
        t_len = len(meta.title) if meta.title else 0
        s_len = len(meta.shortDescription) if meta.shortDescription else 0
        f_len = len(meta.fullDescription) if meta.fullDescription else 0
        img_summary = ", ".join(f"{k}={len(v)}" for k, v in meta.images.items()) or "bez obrázků"
        missing = [
            k for k in ("title", "shortDescription", "fullDescription") if getattr(meta, k) is None
        ]
        miss_note = yellow(f" (chybí: {', '.join(missing)})") if missing else ""
        print(
            f"  [{cyan(locale)}] title={t_len}/30, short={s_len}/80, full={f_len}/4000 | {img_summary}{miss_note}"
        )

    for w in warnings:
        print(yellow(f"  VAROVÁNÍ: {w}"))
    for e in errors:
        print(red(f"  CHYBA: {e}"))

    if errors:
        return 1
    print(green("\nLokální validace OK."))
    return 0


def cmd_check(args: argparse.Namespace, package_name: str, key_path: Path) -> int:
    service, key_info = build_service(key_path)
    print(bold("Kontrola připojení ke Google Play API"))
    print(f"  Klíč:          {key_path}")
    print(f"  Service acct:  {key_info.get('client_email')}")
    print(f"  GCP projekt:   {key_info.get('project_id')}")
    print(f"  Package name:  {package_name}")

    edit_id = None
    try:
        edit = service.edits().insert(body={}, packageName=package_name).execute()
        edit_id = edit["id"]
        details, listings, images = fetch_remote_state(
            service, package_name, edit_id, include_images=args.with_images
        )
    except Exception as exc:
        print_api_error(exc, key_info, package_name)
        return 1
    finally:
        if edit_id:
            try:
                service.edits().delete(packageName=package_name, editId=edit_id).execute()
            except Exception:
                pass

    print(green("\nPřipojení a oprávnění fungují!"))
    print(f"  defaultLanguage: {details.get('defaultLanguage')}")
    print(f"  contactEmail:    {details.get('contactEmail')}")
    print(f"  contactWebsite:  {details.get('contactWebsite')}")
    print(f"  contactPhone:    {details.get('contactPhone')}")
    print(f"  Živé jazyky v Google Play ({len(listings)}): {', '.join(sorted(listings))}")
    for lang in sorted(listings):
        item = listings[lang]
        img_str = ""
        if args.with_images:
            counts = {k: len(v) for k, v in images.get(lang, {}).items()}
            img_str = " | " + (", ".join(f"{k}={v}" for k, v in counts.items()) or "bez obrázků")
        print(
            f"    - {cyan(lang)}: title={item.get('title')!r} "
            f"(short={len(item.get('shortDescription', ''))}, full={len(item.get('fullDescription', ''))}){img_str}"
        )
    return 0


def resolve_changes_not_sent_for_review(args: argparse.Namespace, cfg: dict[str, Any]) -> bool:
    if getattr(args, "send_for_review", False):
        return False
    if getattr(args, "changes_not_sent_for_review", False):
        return True
    return bool(cfg.get("changes_not_sent_for_review", False))


def sync_edit(
    args: argparse.Namespace,
    package_name: str,
    key_path: Path,
    local: LocalStoreData,
    selected: set[str] | None,
    apply_changes: bool,
    cfg: dict[str, Any],
) -> int:
    sync_text = not args.images_only
    sync_images = not args.text_only
    sync_details = sync_text and not args.no_details

    errors, warnings, valid_locales = validate_local(
        local, selected, args.allow_unknown_locales, check_images=sync_images
    )
    for w in warnings:
        print(yellow(f"VAROVÁNÍ: {w}"))
    for e in errors:
        print(red(f"CHYBA: {e}"))
    if errors:
        return 1

    service, key_info = build_service(key_path)
    edit_id = None
    try:
        edit = service.edits().insert(body={}, packageName=package_name).execute()
        edit_id = edit["id"]

        image_targets = (
            {locale: set(meta.images.keys()) for locale, meta in valid_locales.items() if meta.images}
            if sync_images
            else None
        )
        remote_details, remote_listings, remote_images = fetch_remote_state(
            service,
            package_name,
            edit_id,
            include_images=sync_images,
            image_targets=image_targets,
        )

        mode_label = "PUSH (zápis do Google Play)" if apply_changes else "DIFF (náhled bez zápisu)"
        print(bold(f"\n{mode_label} – {package_name} ({local.layout})"))
        changes_count = 0

        # 1. Global app details
        if sync_details:
            local_details_dict = local.details.to_non_empty_dict()
            merged_details = dict(remote_details)
            detail_diffs: list[tuple[str, str, str]] = []
            for key, local_val in local_details_dict.items():
                remote_val = (remote_details.get(key) or "").strip()
                if local_val != remote_val:
                    detail_diffs.append((key, remote_val, local_val))
                    merged_details[key] = local_val
            if detail_diffs:
                changes_count += 1
                print(bold("\n[Detaily aplikace]"))
                for key, old, new in detail_diffs:
                    print(compute_text_diff(key, old, new))
                service.edits().details().update(
                    packageName=package_name, editId=edit_id, body=merged_details
                ).execute()

        # 2. Localized listings & images
        for locale, meta in sorted(valid_locales.items()):
            remote_item = remote_listings.get(locale)
            is_new_locale = remote_item is None
            locale_header_printed = False

            def print_locale_header() -> None:
                nonlocal locale_header_printed
                if not locale_header_printed:
                    tag = green(" [NOVÝ JAZYK]") if is_new_locale else ""
                    print(bold(f"\n[{cyan(locale)}]{tag}"))
                    locale_header_printed = True

            if sync_text:
                if is_new_locale:
                    missing_req = [
                        k
                        for k in ("title", "shortDescription", "fullDescription")
                        if not getattr(meta, k)
                    ]
                    if missing_req:
                        print_locale_header()
                        print(
                            red(
                                f"  PŘESKAKUJI nový jazyk – chybí povinná pole pro Google Play: {', '.join(missing_req)}"
                            )
                        )
                        continue
                    new_body = {
                        "language": locale,
                        "title": meta.title,
                        "shortDescription": meta.shortDescription,
                        "fullDescription": meta.fullDescription,
                    }
                    if meta.video:
                        new_body["video"] = meta.video
                else:
                    new_body = {
                        "language": locale,
                        "title": remote_item.get("title", ""),
                        "shortDescription": remote_item.get("shortDescription", ""),
                        "fullDescription": remote_item.get("fullDescription", ""),
                    }
                    if remote_item.get("video"):
                        new_body["video"] = remote_item["video"]

                    for field_name in ("title", "shortDescription", "fullDescription", "video"):
                        local_val = getattr(meta, field_name)
                        if local_val is not None:
                            new_body[field_name] = local_val
                        elif field_name != "video" and new_body.get(field_name):
                            print(
                                yellow(
                                    f"  [{locale}] Chybí lokální {field_name} -> ponechávám hodnotu z Google Play."
                                )
                            )

                text_changed = False
                for field_name in ("title", "shortDescription", "fullDescription", "video"):
                    old_val = (remote_item or {}).get(field_name, "") or ""
                    new_val = new_body.get(field_name, "") or ""
                    if old_val != new_val:
                        text_changed = True
                        print_locale_header()
                        print(compute_text_diff(field_name, old_val, new_val))

                if text_changed:
                    changes_count += 1
                    service.edits().listings().update(
                        packageName=package_name,
                        editId=edit_id,
                        language=locale,
                        body=new_body,
                    ).execute()

            if sync_images and meta.images:
                from googleapiclient.http import MediaFileUpload

                remote_locale_imgs = remote_images.get(locale, {})
                for img_type, local_files in sorted(meta.images.items()):
                    local_hashes = [sha1_file(p) for p in local_files]
                    remote_files = remote_locale_imgs.get(img_type, [])
                    remote_hashes = [img.get("sha1", "") for img in remote_files]

                    if local_hashes == remote_hashes:
                        continue

                    changes_count += 1
                    print_locale_header()
                    names = ", ".join(p.name for p in local_files)
                    print(
                        f"    {img_type}: Google Play má {len(remote_files)} obr., "
                        f"lokálně {len(local_files)} obr. ({names}) -> aktualizace"
                    )
                    if apply_changes:
                        service.edits().images().deleteall(
                            packageName=package_name,
                            editId=edit_id,
                            language=locale,
                            imageType=img_type,
                        ).execute()
                        for img_path in local_files:
                            mime, _ = mimetypes.guess_type(str(img_path))
                            media = MediaFileUpload(
                                str(img_path),
                                mimetype=mime or "image/png",
                                resumable=False,
                            )
                            service.edits().images().upload(
                                packageName=package_name,
                                editId=edit_id,
                                language=locale,
                                imageType=img_type,
                                media_body=media,
                            ).execute()

        if changes_count == 0:
            print(green("\nŽádné rozdíly – lokální soubory jsou synchronizované s Google Play."))
            service.edits().delete(packageName=package_name, editId=edit_id).execute()
            edit_id = None
            return 0

        not_sent_for_review = resolve_changes_not_sent_for_review(args, cfg)

        # Validate edit server-side with Google Play
        print(f"\nOvěřuji změny proti Google Play API (edits.validate)...")
        validate_edit(service, package_name, edit_id, not_sent_for_review)
        print(green("Google Play API validace proběhla úspěšně."))

        if not apply_changes:
            service.edits().delete(packageName=package_name, editId=edit_id).execute()
            edit_id = None
            print(yellow("\nDry-run dokončen – nic nebylo uloženo. Pro nahrání spusť příkaz `push`."))
            return 0

        if not args.yes:
            review_note = (
                "uložit do Přehledu publikování (neodesílat ke kontrole)"
                if not_sent_for_review
                else "nahrát a rovnou odeslat ke kontrole"
            )
            answer = input(f"\nOpravdu {review_note} pro {package_name}? [y/N]: ")
            if answer.strip().lower() not in ("y", "yes", "a", "ano"):
                service.edits().delete(packageName=package_name, editId=edit_id).execute()
                edit_id = None
                print("Zrušeno uživatelem.")
                return 0

        commit_kwargs: dict[str, Any] = {"packageName": package_name, "editId": edit_id}
        if not_sent_for_review:
            commit_kwargs["changesNotSentForReview"] = True
        service.edits().commit(**commit_kwargs).execute()
        edit_id = None
        if not_sent_for_review:
            print(
                green(
                    "\nHotovo! Změny jsou uložené v Google Play Console (Přehled publikování → Odeslat změny ke kontrole)."
                )
            )
        else:
            print(green("\nHotovo! Změny byly úspěšně odeslány do Google Play ke kontrole."))
        return 0

    except Exception as exc:
        print_api_error(exc, key_info, package_name)
        return 1
    finally:
        if edit_id:
            try:
                service.edits().delete(packageName=package_name, editId=edit_id).execute()
            except Exception:
                pass


def cmd_pull(
    args: argparse.Namespace,
    package_name: str,
    key_path: Path,
    metadata_dir: Path,
    layout_cfg: str,
    selected: set[str] | None,
) -> int:
    layout = detect_layout(metadata_dir, layout_cfg) if metadata_dir.exists() else (
        "legacy-weblate" if layout_cfg == "auto" else layout_cfg
    )
    service, key_info = build_service(key_path)
    edit_id = None
    try:
        edit = service.edits().insert(body={}, packageName=package_name).execute()
        edit_id = edit["id"]
        details, listings, images = fetch_remote_state(
            service, package_name, edit_id, include_images=args.with_images
        )
    except Exception as exc:
        print_api_error(exc, key_info, package_name)
        return 1
    finally:
        if edit_id:
            try:
                service.edits().delete(packageName=package_name, editId=edit_id).execute()
            except Exception:
                pass

    target = Path(args.output).resolve() if args.output else metadata_dir
    target.mkdir(parents=True, exist_ok=True)
    print(bold(f"Stahuji metadata z Google Play do {target} (layout: {layout})"))

    # Write details
    if layout in ("legacy-weblate", "gpp"):
        detail_names = {
            "defaultLanguage": "default-language.txt" if layout == "gpp" else "defaultLanguage",
            "contactEmail": "contact-email.txt" if layout == "gpp" else "contactEmail",
            "contactPhone": "contact-phone.txt" if layout == "gpp" else "contactPhone",
            "contactWebsite": "contact-website.txt" if layout == "gpp" else "contactWebsite",
        }
        for key, filename in detail_names.items():
            val = (details.get(key) or "").strip()
            if val:
                (target / filename).write_text(val + "\n", encoding="utf-8")

    # Write locales
    for lang, item in sorted(listings.items()):
        if selected and lang not in selected:
            continue

        if layout == "gpp":
            text_dir = target / "listings" / lang
            names = {
                "title": "title.txt",
                "shortDescription": "short-description.txt",
                "fullDescription": "full-description.txt",
                "video": "video-url.txt",
            }
        elif layout == "legacy-weblate":
            text_dir = target / lang / "listing"
            names = {
                "title": "title.txt",
                "shortDescription": "short_description.txt",
                "fullDescription": "full_description.txt",
                "video": "video.txt",
            }
        else:  # fastlane
            text_dir = target / lang
            names = {
                "title": "title.txt",
                "shortDescription": "short_description.txt",
                "fullDescription": "full_description.txt",
                "video": "video.txt",
            }

        text_dir.mkdir(parents=True, exist_ok=True)
        for key, filename in names.items():
            val = (item.get(key) or "").strip()
            if val:
                (text_dir / filename).write_text(val + "\n", encoding="utf-8")

        img_count = 0
        if args.with_images:
            for img_type, img_list in images.get(lang, {}).items():
                if layout == "gpp":
                    img_dir = text_dir / "graphics" / GPP_IMAGE_DIR_REVERSE[img_type]
                elif layout == "legacy-weblate":
                    img_dir = text_dir / img_type
                else:
                    img_dir = text_dir / "images" / img_type
                img_dir.mkdir(parents=True, exist_ok=True)
                for idx, img in enumerate(img_list, start=1):
                    url = img.get("url")
                    if url:
                        with urllib.request.urlopen(url) as resp:
                            ctype = resp.headers.get_content_type()
                            ext = ".jpg" if ctype == "image/jpeg" else ".png"
                            dest = img_dir / f"{idx:02d}{ext}"
                            dest.write_bytes(resp.read())
                        img_count += 1

        extra = f", {img_count} obr." if args.with_images else ""
        print(f"  [{cyan(lang)}] uloženo ({text_dir}{extra})")

    print(green("\nStažení dokončeno."))
    return 0


def inspect_aab_signature(aab_path: Path) -> tuple[bool, str]:
    """Verify .aab ZIP structure and signing certificate. Returns (is_signed, signer_summary)."""
    if not aab_path.is_file():
        raise FileNotFoundError(f"Soubor .aab neexistuje: {aab_path}")

    with zipfile.ZipFile(aab_path, "r") as zf:
        names = zf.namelist()
        if "base/manifest/AndroidManifest.xml" not in names:
            raise RuntimeError(f"Soubor nevypadá jako platný Android App Bundle (.aab): {aab_path}")
        sig_files = [
            n
            for n in names
            if n.startswith("META-INF/") and n.upper().endswith((".RSA", ".DSA", ".EC"))
        ]
        if not sig_files:
            return False, "NEPODEPSÁNO (chybí META-INF/*.RSA|DSA|EC)"

    # Try inspecting signer subject via keytool if available
    try:
        proc = subprocess.run(
            ["keytool", "-printcert", "-jarfile", str(aab_path)],
            capture_output=True,
            text=True,
            timeout=15,
            check=False,
        )
        if proc.returncode == 0:
            for line in proc.stdout.splitlines():
                stripped = line.strip()
                if stripped.startswith(("Owner:", "Vlastník:")):
                    return True, stripped
    except FileNotFoundError:
        pass
    except Exception:
        pass
    return True, f"Podepsáno ({sig_files[0]})"


def parse_release_notes(
    notes_arg: str | None,
    with_whatsnew: bool,
    metadata_dir: Path,
    default_lang: str,
) -> list[dict[str, str]]:
    """Build Google Play releaseNotes list ([{'language': ..., 'text': ...}]) and validate 500-char limit."""
    notes_map: dict[str, str] = {}

    if with_whatsnew and metadata_dir.is_dir():
        # Legacy whatsnew (<dir>/<lang>/whatsnew) or GPP release-notes (<dir>/release-notes/<lang>/*.txt)
        rn_root = metadata_dir / "release-notes"
        if rn_root.is_dir():
            for lang_dir in sorted(rn_root.iterdir()):
                if lang_dir.is_dir() and lang_dir.name in PLAY_LOCALES:
                    for fname in ("production.txt", "default.txt"):
                        p = lang_dir / fname
                        if p.is_file():
                            txt = p.read_text(encoding="utf-8").strip()
                            if txt:
                                notes_map[lang_dir.name] = txt
                                break
        for lang_dir in sorted(metadata_dir.iterdir()):
            if lang_dir.is_dir() and lang_dir.name in PLAY_LOCALES:
                for fname in ("whatsnew", "whatsnew.txt"):
                    p = lang_dir / fname
                    if p.is_file():
                        txt = p.read_text(encoding="utf-8").strip()
                        if txt and lang_dir.name not in notes_map:
                            notes_map[lang_dir.name] = txt
                            break

    if notes_arg:
        # Format: "en-GB=New UI|cs-CZ=Nové UI" OR plain string applied to default_lang
        parts = [p.strip() for p in notes_arg.split("|") if p.strip()]
        if all("=" in p and p.split("=", 1)[0].strip() in PLAY_LOCALES for p in parts):
            for p in parts:
                lang, text = p.split("=", 1)
                notes_map[lang.strip()] = text.strip()
        else:
            notes_map[default_lang] = notes_arg.strip()

    result: list[dict[str, str]] = []
    for lang, text in sorted(notes_map.items()):
        if len(text) > 500:
            raise RuntimeError(
                f"Poznámky k verzi pro [{lang}] mají {len(text)} znaků (limit Google Play je 500)."
            )
        result.append({"language": lang, "text": text})
    return result


def execute_resumable_upload(request: Any, label: str) -> dict[str, Any]:
    response = None
    last_pct = -1
    while response is None:
        status, response = request.next_chunk()
        if status:
            pct = int(status.progress() * 100)
            if pct != last_pct:
                print(f"  {label}: {pct}%", flush=True)
                last_pct = pct
    print(f"  {label}: 100%", flush=True)
    return response


def cmd_tracks(package_name: str, key_path: Path) -> int:
    service, key_info = build_service(key_path)
    print(bold(f"Živé release tracky na Google Play – {package_name}"))
    edit_id = None
    try:
        edit = service.edits().insert(body={}, packageName=package_name).execute()
        edit_id = edit["id"]
        resp = service.edits().tracks().list(packageName=package_name, editId=edit_id).execute()
    except Exception as exc:
        print_api_error(exc, key_info, package_name)
        return 1
    finally:
        if edit_id:
            try:
                service.edits().delete(packageName=package_name, editId=edit_id).execute()
            except Exception:
                pass

    tracks = resp.get("tracks", [])
    if not tracks:
        print("  Žádné tracky nenalezeny.")
        return 0

    for tr in sorted(tracks, key=lambda x: x.get("track", "")):
        tname = tr.get("track", "?")
        releases = tr.get("releases", [])
        print(f"\n  [{cyan(tname)}]")
        if not releases:
            print("    (prázdný track)")
            continue
        for rel in releases:
            status = rel.get("status", "?")
            name = rel.get("name", "-")
            vcodes = ", ".join(str(v) for v in rel.get("versionCodes", [])) or "—"
            frac = rel.get("userFraction")
            frac_str = f" ({int(frac * 100)}%)" if frac is not None else ""
            print(f"    • status={bold(status)}{frac_str} | name={name!r} | versionCodes=[{vcodes}]")
    return 0


def cmd_release(
    args: argparse.Namespace,
    package_name: str,
    key_path: Path | None,
    cfg: dict[str, Any],
    cfg_dir: Path,
    metadata_dir: Path,
) -> int:
    targets = cfg.get("targets", {})
    target_cfg: dict[str, Any] = {}
    if args.target:
        if args.target not in targets:
            avail = ", ".join(sorted(targets)) or "(žádné)"
            raise RuntimeError(
                f"Neznámý target '{args.target}' v play-sync.json. Dostupné targety: {avail}"
            )
        target_cfg = targets[args.target]

    raw_aab = args.aab or target_cfg.get("aab")
    if not raw_aab:
        raise RuntimeError("Zadej cestu k balíčku pomocí --aab <soubor.aab> nebo --target <nazev>.")
    aab_path = Path(raw_aab).expanduser()
    if not aab_path.is_absolute():
        aab_path = (cfg_dir / aab_path).resolve()

    track = args.track or target_cfg.get("track") or "production"
    status = args.status

    if status == "inProgress" and args.user_fraction is None:
        raise RuntimeError("Pro --status inProgress je nutné zadat --user-fraction (např. 0.1 pro 10 %).")
    if args.user_fraction is not None and not (0.0 < args.user_fraction < 1.0):
        raise RuntimeError("--user-fraction musí být mezi 0 a 1 (např. 0.1 nebo 0.5).")

    # Resolve optional mapping.txt
    mapping_path: Path | None = None
    if not args.no_mapping:
        raw_map = args.mapping or target_cfg.get("mapping")
        if raw_map:
            cand = Path(raw_map).expanduser()
            if not cand.is_absolute():
                cand = (cfg_dir / cand).resolve()
            if cand.is_file():
                mapping_path = cand
            elif args.mapping:
                raise FileNotFoundError(f"Mapping soubor neexistuje: {cand}")

    # Verify .aab signature before touching Google Play API
    is_signed, signer_info = inspect_aab_signature(aab_path)
    aab_mb = aab_path.stat().st_size / (1024 * 1024)

    default_lang = read_first_existing(metadata_dir, ("default-language.txt", "defaultLanguage")) or "en-GB"
    release_notes = parse_release_notes(args.notes, args.with_whatsnew, metadata_dir, default_lang)

    not_sent_for_review = resolve_changes_not_sent_for_review(args, cfg)
    review_mode_label = (
        "ručně v Play Console (changesNotSentForReview=true)"
        if not_sent_for_review
        else "automaticky ihned po commitu"
    )

    print(bold(f"\nRELEASE {'(DRY-RUN)' if args.dry_run else ''} – {package_name}"))
    print(f"  Track:         {cyan(track)}")
    print(f"  Status:        {bold(status)}" + (f" ({int(args.user_fraction * 100)}%)" if args.user_fraction else ""))
    print(f"  Kontrola:      {review_mode_label}")
    print(f"  AAB:           {aab_path} ({aab_mb:.2f} MB)")
    print(f"  Podpis:        {green(signer_info) if is_signed else red(signer_info)}")
    print(f"  Mapping (R8):  {mapping_path if mapping_path else '(nenalezen / přeskočen)'}")
    if args.name:
        print(f"  Název vydání:  {args.name}")
    if release_notes:
        print(f"  Poznámky ({len(release_notes)}): {', '.join(n['language'] for n in release_notes)}")

    if not is_signed:
        print(red("\nCHYBA: Balíček .aab není podepsaný!"))
        print("Nastav signing.properties (mimo git) a přebuilduj release bundle přes Gradle.")
        return 1
    if "android debug" in signer_info.lower() and not args.allow_debug_signed:
        print(red("\nCHYBA: Balíček .aab je podepsán debug klíčem (Android Debug), Google Play ho odmítne!"))
        print("Nastav signing.properties s tvým upload keystorem (.jks) a přebuilduj.")
        return 1

    if args.dry_run:
        print(yellow("\nDry-run dokončen – kontrola balíčku i podpisu OK, nic nebylo nahráno."))
        return 0

    if not args.yes:
        answer = input(
            f"\nOpravdu nahrát {aab_path.name} do tracku '{track}' (status={status}) pro {package_name}? [y/N]: "
        )
        if answer.strip().lower() not in ("y", "yes", "a", "ano"):
            print("Zrušeno uživatelem.")
            return 0

    from googleapiclient.http import MediaFileUpload

    assert key_path is not None
    service, key_info = build_service(key_path, timeout=300)
    edit_id = None
    try:
        edit = service.edits().insert(body={}, packageName=package_name).execute()
        edit_id = edit["id"]

        print("\nNahrávám .aab do Google Play...")
        aab_media = MediaFileUpload(
            str(aab_path),
            mimetype="application/octet-stream",
            chunksize=4 * 1024 * 1024,
            resumable=True,
        )
        bundle_req = service.edits().bundles().upload(
            packageName=package_name,
            editId=edit_id,
            media_body=aab_media,
        )
        bundle_resp = execute_resumable_upload(bundle_req, "Upload AAB")
        version_code = bundle_resp["versionCode"]
        print(green(f"  Nahrán bundle s versionCode={version_code}"))

        if mapping_path is not None:
            print("Nahrávám R8 deobfuskační mapping.txt...")
            map_media = MediaFileUpload(
                str(mapping_path),
                mimetype="application/octet-stream",
                chunksize=4 * 1024 * 1024,
                resumable=True,
            )
            map_req = service.edits().deobfuscationfiles().upload(
                packageName=package_name,
                editId=edit_id,
                apkVersionCode=version_code,
                deobfuscationFileType="proguard",
                media_body=map_media,
            )
            execute_resumable_upload(map_req, "Upload mapping.txt")

        release_obj: dict[str, Any] = {
            "versionCodes": [str(version_code)],
            "status": status,
        }
        if args.name:
            release_obj["name"] = args.name
        if args.user_fraction is not None:
            release_obj["userFraction"] = args.user_fraction
        if release_notes:
            release_obj["releaseNotes"] = release_notes

        print(f"Přiřazuji versionCode={version_code} do tracku '{track}'...")
        service.edits().tracks().update(
            packageName=package_name,
            editId=edit_id,
            track=track,
            body={"track": track, "releases": [release_obj]},
        ).execute()

        print("Ověřuji edit proti Google Play API (edits.validate)...")
        validate_edit(service, package_name, edit_id, not_sent_for_review)

        commit_kwargs: dict[str, Any] = {"packageName": package_name, "editId": edit_id}
        if not_sent_for_review:
            commit_kwargs["changesNotSentForReview"] = True
        service.edits().commit(**commit_kwargs).execute()
        edit_id = None
        if not_sent_for_review:
            print(
                green(
                    f"\nHotovo! versionCode={version_code} byl nahrán do tracku '{track}' (status={status}) "
                    "a čeká v Play Console v Přehledu publikování na odeslání ke kontrole."
                )
            )
        else:
            print(
                green(
                    f"\nHotovo! versionCode={version_code} byl úspěšně nahrán do tracku '{track}' (status={status})."
                )
            )
        return 0
    except Exception as exc:
        print_api_error(exc, key_info, package_name)
        return 1
    finally:
        if edit_id:
            try:
                service.edits().delete(packageName=package_name, editId=edit_id).execute()
            except Exception:
                pass


def build_parser() -> argparse.ArgumentParser:
    common = argparse.ArgumentParser(add_help=False)
    common.add_argument(
        "--config", type=Path, default=argparse.SUPPRESS, help="Cesta k play-sync.json (jinak se hledá automaticky)."
    )
    common.add_argument("--package", default=argparse.SUPPRESS, help="Přepíše package_name z konfigurace.")
    common.add_argument(
        "--dir", dest="metadata_dir", type=Path, default=argparse.SUPPRESS, help="Přepíše metadata_dir z konfigurace."
    )
    common.add_argument(
        "--layout",
        choices=("auto", "legacy-weblate", "fastlane", "gpp"),
        default=argparse.SUPPRESS,
        help="Formát složky metadat (výchozí: auto).",
    )
    common.add_argument("--key", default=argparse.SUPPRESS, help="Cesta k keys.json (service account).")
    common.add_argument(
        "--locales", default=argparse.SUPPRESS, help="Čárkou oddělený seznam jazyků, např. cs-CZ,sq."
    )
    common.add_argument(
        "--allow-unknown-locales",
        action="store_true",
        default=argparse.SUPPRESS,
        help="Nepřeskakovat kódy jazyků mimo známý seznam Google Play.",
    )

    parser = argparse.ArgumentParser(
        prog="play-sync",
        description="Lokální synchronizace metadat a grafiky s Google Play Store.",
        parents=[common],
    )

    sub = parser.add_subparsers(dest="command", required=True)

    sub.add_parser("validate", parents=[common], help="Offline kontrola lokálních souborů, limitů znaků a jazyků.")

    p_check = sub.add_parser("check", parents=[common], help="Ověří keys.json, API a vypíše živý stav v Google Play.")
    p_check.add_argument("--with-images", action="store_true", help="Vypíše i počty obrázků na Google Play.")

    p_diff = sub.add_parser("diff", parents=[common], help="Dry-run porovnání lokálních souborů oproti Google Play.")
    p_diff.add_argument("--text-only", action="store_true", help="Porovnávat jen texty (přeskočit obrázky).")
    p_diff.add_argument("--images-only", action="store_true", help="Porovnávat jen obrázky.")
    p_diff.add_argument("--no-details", action="store_true", help="Nesynchronizovat kontaktní údaje aplikace.")

    p_push = sub.add_parser("push", parents=[common], help="Nahraje změny z lokálních souborů do Google Play.")
    p_push.add_argument("--text-only", action="store_true", help="Nahrát jen texty (přeskočit obrázky).")
    p_push.add_argument("--images-only", action="store_true", help="Nahrát jen obrázky.")
    p_push.add_argument("--no-details", action="store_true", help="Nesynchronizovat kontaktní údaje aplikace.")
    p_push.add_argument("--yes", "-y", action="store_true", help="Nahrát bez potvrzovacího dotazu.")
    p_push.add_argument(
        "--changes-not-sent-for-review",
        action="store_true",
        help="Uloží změny do Přehledu publikování bez odeslání ke kontrole (changesNotSentForReview=true).",
    )
    p_push.add_argument(
        "--send-for-review",
        action="store_true",
        help="Odešle změny rovnou ke kontrole (přepíše changes_not_sent_for_review z play-sync.json).",
    )

    p_pull = sub.add_parser("pull", parents=[common], help="Stáhne živá metadata z Google Play na disk.")
    p_pull.add_argument("--output", type=Path, help="Cílová složka (výchozí: metadata_dir).")
    p_pull.add_argument("--with-images", action="store_true", help="Stáhnout i obrázky a screenshoty.")

    sub.add_parser("tracks", parents=[common], help="Vypíše živé release tracky a versionCodes z Google Play.")

    p_rel = sub.add_parser("release", parents=[common], help="Nahraje podepsaný .aab balíček do Google Play.")
    p_rel.add_argument("--target", help="Pojmenovaný target z play-sync.json (např. phone, wearos).")
    p_rel.add_argument("--aab", help="Cesta k podepsanému .aab souboru.")
    p_rel.add_argument("--track", help="Cílový track (např. production, wear:production, internal, beta).")
    p_rel.add_argument(
        "--status",
        choices=("completed", "draft", "inProgress", "halted"),
        default="completed",
        help="Stav vydání (výchozí: completed).",
    )
    p_rel.add_argument("--user-fraction", type=float, help="Podíl uživatelů (0..1) pro --status inProgress.")
    p_rel.add_argument("--name", help="Volitelný název vydání v Play Console (např. 7.1.0).")
    p_rel.add_argument("--mapping", help="Cesta k R8 mapping.txt (jinak se bere z targetu, pokud existuje).")
    p_rel.add_argument("--no-mapping", action="store_true", help="Nenahrávat R8 mapping.txt.")
    p_rel.add_argument(
        "--notes",
        help="Poznámky k verzi: buď text pro výchozí jazyk, nebo 'en-GB=...|cs-CZ=...'.",
    )
    p_rel.add_argument(
        "--with-whatsnew",
        action="store_true",
        help="Načíst poznámky k verzi ze souborů whatsnew / release-notes v metadata_dir.",
    )
    p_rel.add_argument("--dry-run", action="store_true", help="Zkontroluje .aab a podpis bez nahrání.")
    p_rel.add_argument("--yes", "-y", action="store_true", help="Nahrát bez potvrzovacího dotazu.")
    p_rel.add_argument(
        "--changes-not-sent-for-review",
        action="store_true",
        help="Uloží vydání do Přehledu publikování bez odeslání ke kontrole (changesNotSentForReview=true).",
    )
    p_rel.add_argument(
        "--send-for-review",
        action="store_true",
        help="Odešle vydání rovnou ke kontrole (přepíše changes_not_sent_for_review z play-sync.json).",
    )
    p_rel.add_argument(
        "--allow-debug-signed",
        action="store_true",
        help="Povolit debug podpis (jen pro testování).",
    )

    return parser


def main() -> int:
    parser = build_parser()
    args = parser.parse_args()

    # Normalize suppressed common flags to defaults
    for attr, default in (
        ("config", None),
        ("package", None),
        ("metadata_dir", None),
        ("layout", None),
        ("key", None),
        ("locales", None),
        ("allow_unknown_locales", False),
    ):
        if not hasattr(args, attr):
            setattr(args, attr, default)

    try:
        cfg, cfg_dir = load_config(args.config)
        package_name = args.package or cfg.get("package_name")
        if not package_name and args.command != "validate":
            parser.error("Chybí package_name (nastav v play-sync.json nebo přes --package).")

        raw_dir = args.metadata_dir or Path(cfg.get("metadata_dir", "app/src/main/play"))
        metadata_dir = raw_dir if raw_dir.is_absolute() else (cfg_dir / raw_dir).resolve()
        layout_cfg = args.layout or cfg.get("layout", "auto")
        locale_map = cfg.get("locale_map", {})
        selected = (
            {x.strip() for x in args.locales.split(",") if x.strip()} if args.locales else None
        )

        if args.command == "validate":
            local = load_local_metadata(metadata_dir, layout_cfg, locale_map)
            return cmd_validate(args, local, selected)

        if args.command == "release" and args.dry_run:
            return cmd_release(args, package_name, None, cfg, cfg_dir, metadata_dir)

        key_path = resolve_key_path(args.key, cfg, cfg_dir)

        if args.command == "check":
            return cmd_check(args, package_name, key_path)
        if args.command == "diff":
            local = load_local_metadata(metadata_dir, layout_cfg, locale_map)
            return sync_edit(args, package_name, key_path, local, selected, apply_changes=False, cfg=cfg)
        if args.command == "push":
            local = load_local_metadata(metadata_dir, layout_cfg, locale_map)
            return sync_edit(args, package_name, key_path, local, selected, apply_changes=True, cfg=cfg)
        if args.command == "pull":
            return cmd_pull(args, package_name, key_path, metadata_dir, layout_cfg, selected)
        if args.command == "tracks":
            return cmd_tracks(package_name, key_path)
        if args.command == "release":
            return cmd_release(args, package_name, key_path, cfg, cfg_dir, metadata_dir)

        return 0
    except FileNotFoundError as exc:
        print(red(f"Chyba: {exc}"), file=sys.stderr)
        return 1
    except RuntimeError as exc:
        print(red(f"Chyba: {exc}"), file=sys.stderr)
        return 1


if __name__ == "__main__":
    raise SystemExit(main())
