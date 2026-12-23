# Návod na vydávání a synchronizaci s Google Play & F-Droid

Rychlý tahák příkazů pro **copy & paste**.

> **Poznámka k odesílání ke kontrole:** V `play-sync.json` je zapnuté `"changes_not_sent_for_review": true`.
> Všechny příkazy `push` a `release` proto posílají `changesNotSentForReview=true` a ukládají změny do Google Play Console (**Přehled publikování → Změny zatím neodeslané ke kontrole**), kde je pak jedním kliknutím ručně odešleš ke kontrole najednou.
> *(Pokud bys chtěl odeslat změnu rovnou ke kontrole — nebo kdyby Google Play u konkrétního tracku vyžadoval automatické odeslání — přidej `--send-for-review`. Pro držení vydání jako čistý koncept lze použít `--status draft`, a pro ruční spuštění až po schválení pak „Spravované publikování“ v Play Console.)*

---

## 1. Synchronizace textů, překladů (Weblate) a grafiky

```bash
# Offline kontrola lokálních souborů (limity znaků, rozměry obrázků, poměr stran <= 2:1)
python3 scripts/play-sync.py validate

# Rychlý test připojení ke Google Play API (jen čtení)
uv run ./scripts/play-sync.py check

# Náhled rozdílů oproti živému Google Play + serverová validace (nic nemění)
uv run ./scripts/play-sync.py diff

# Nahrání všech změn (texty + změněné obrázky) do Google Play
uv run ./scripts/play-sync.py push
```

### Užitečné varianty `push` / `pull`
```bash
# Nahrát jen texty (např. po nových překladech z Weblate)
uv run ./scripts/play-sync.py push --text-only

# Nahrát jen obrázky (ikona, feature grafika, screenshoty)
uv run ./scripts/play-sync.py push --images-only

# Nahrát jen vybrané jazyky
uv run ./scripts/play-sync.py push --locales cs-CZ,hr

# Stáhnout aktuální texty z Google Play na disk (např. pro jeden jazyk)
uv run ./scripts/play-sync.py pull --locales en-GB
```

---

## 2. Vydání nové verze aplikace (telefon + Wear OS)

### Krok A: Zvednout verze a zapsat změny
1. Zvedni `versionCode` a `versionName` v `app/build.gradle` (a případně ve `wearos/build.gradle`).
2. Doplň nový záznam nahoru do `CHANGELOG`.

### Krok B: Sestavit podepsané `.aab` balíčky
*(Podpis se načítá automaticky z `../../your-local-weather-addons/signing.properties` nebo `~/.config/play-sync/signing.properties`.)*

```bash
./gradlew :app:bundlePlayRelease :wearos:bundleRelease
```

### Krok C: Kontrola podpisu nanečisto a přehled živých tracků
```bash
uv run ./scripts/play-sync.py release --target phone --dry-run
uv run ./scripts/play-sync.py release --target wearos --dry-run
uv run ./scripts/play-sync.py tracks
```

### Krok D: Nahrání balíčků do Google Play (včetně R8 `mapping.txt`)
```bash
# Telefon (track: production)
uv run ./scripts/play-sync.py release --target phone --name "7.2.0" \
  --notes "en-GB=Release notes in English|cs-CZ=Poznámky k verzi česky"

# Hodinky Wear OS (track: wear:production)
uv run ./scripts/play-sync.py release --target wearos \
  --notes "en-GB=Release notes in English|cs-CZ=Poznámky k verzi česky"
```
*(Kdybys chtěl vydání držet ještě jen jako rozpracovaný koncept, přidej `--status draft`; pro postupné vydávání např. na 20 % uživatelů `--status inProgress --user-fraction 0.2`.)*

### Krok E: Odeslání v Google Play Console
Otevři Google Play Console → **Přehled publikování (Publishing overview)** → zkontroluj všechny nahrané změny (metadata + telefon + Wear OS) a klikni na **Odeslat změny ke kontrole**.

---

## 3. Commit a vydání na F-Droid (git tag)

F-Droid čte aktualizace (novou verzi, ikonu, screenshoty i popisy přes symlinky ve `fastlane/metadata/android/`) **až z nového git tagu**:

```bash
git status
git add -A
git commit -m "Release v7.2.0"
git tag -a v7.2.0 -m "Release v7.2.0"
git push && git push --tags
```

### Když Weblate přidá úplně nový jazyk (doplnění symlinku pro F-Droid)
Například pro jazyk `hr` (až bude mít i `full_description.txt`):
```bash
mkdir -p fastlane/metadata/android/hr
ln -sf ../../../../app/src/main/play/hr/listing/title.txt fastlane/metadata/android/hr/title.txt
ln -sf ../../../../app/src/main/play/hr/listing/short_description.txt fastlane/metadata/android/hr/short_description.txt
ln -sf ../../../../app/src/main/play/hr/listing/full_description.txt fastlane/metadata/android/hr/full_description.txt
```

---

## 4. Použití v dalších projektech

1. **Jednorázově na počítači** ulož společný `keys.json` a `signing.properties` do `~/.config/play-sync/` a udělej symlink na skript:
   ```bash
   mkdir -p ~/.config/play-sync
   chmod 600 ~/.config/play-sync/keys.json ~/.config/play-sync/signing.properties
   ln -sf "$(pwd)/scripts/play-sync.py" ~/.local/bin/play-sync
   ```
   *(V Google Play Console musí mít Service Account z `keys.json` práva buď na úrovni celého účtu, nebo přidanou novou aplikaci.)*
2. **V novém Android projektu:**
   - Zkopíruj `gradle/release-signing.gradle` a na konec `app/build.gradle` přidej `apply from: rootProject.file('gradle/release-signing.gradle')`.
   - Metadata ukládej rovnou do standardního `fastlane/metadata/android/<jazyk>/` *(nativně funguje pro Weblate, F-Droid i `play-sync` bez symlinků)*.
   - Přidej krátký `play-sync.json` s jeho `package_name`, `"metadata_dir": "fastlane/metadata/android"`, `"changes_not_sent_for_review": true` a sekcí `"targets"`.
   - Pro první stažení metadat existující aplikace z Google Play spusť:
     ```bash
     play-sync pull --with-images
     ```
