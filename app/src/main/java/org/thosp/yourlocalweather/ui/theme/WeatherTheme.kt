package org.thosp.yourlocalweather.ui.theme

import android.app.Activity
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat
import org.thosp.yourlocalweather.utils.PreferenceUtil

// Dark Obsidian & Sapphire palette (matching TomhurBohemiaFaces companion aesthetic)
val ObsidianBg = Color(0xFF080C14)
val MidnightSurface = Color(0xFF101724)
val MidnightCard = Color(0xFF161F30)
val MidnightBorder = Color(0xFF26334D)
val SapphirePrimary = Color(0xFF1E78FF)
val SapphireGlow = Color(0xFF00B4FF)
val PlatinumText = Color(0xFFEAF0F8)
val SilverMuted = Color(0xFF94A3B8)
val GoldAccent = Color(0xFFFFD000)
val MintAccent = Color(0xFF00E5B8)
val CoralAccent = Color(0xFFFF9478)
val IndigoAccent = Color(0xFF818CF8)
val DarkInsetBg = Color(0xFF0B111E)

// Cohesive Light Porcelain & Sapphire palette
val PorcelainBg = Color(0xFFF2F6FC)
val LightSurface = Color(0xFFFFFFFF)
val LightCard = Color(0xFFFFFFFF)
val LightBorder = Color(0xFFD8E3F2)
val LightSapphirePrimary = Color(0xFF1565D8)
val LightSapphireGlow = Color(0xFF0284C7)
val LightInkText = Color(0xFF0F172A)
val LightSlateMuted = Color(0xFF52647F)
val LightGoldAccent = Color(0xFFD97706)
val LightMintAccent = Color(0xFF059669)
val LightCoralAccent = Color(0xFFE15538)
val LightIndigoAccent = Color(0xFF4F46E5)
val LightInsetBg = Color(0xFFEEF3FA)

@Immutable
data class WeatherColors(
    val isDark: Boolean,
    val bg: Color,
    val surface: Color,
    val card: Color,
    val insetBg: Color,
    val border: Color,
    val primary: Color,
    val accent: Color,
    val textPrimary: Color,
    val textMuted: Color,
    val gold: Color,
    val mint: Color,
    val coral: Color,
    val indigo: Color,
    val danger: Color,
    val heroGradientStart: Color,
    val heroGradientEnd: Color,
    val chartGridMain: Int,
    val chartGridSecondary: Int,
    val chartText: Int,
    val chartCardBg: Int
)

private val DarkWeatherColors = WeatherColors(
    isDark = true,
    bg = ObsidianBg,
    surface = MidnightSurface,
    card = MidnightCard,
    insetBg = DarkInsetBg,
    border = MidnightBorder,
    primary = SapphirePrimary,
    accent = SapphireGlow,
    textPrimary = PlatinumText,
    textMuted = SilverMuted,
    gold = GoldAccent,
    mint = MintAccent,
    coral = CoralAccent,
    indigo = IndigoAccent,
    danger = Color(0xFFFB7185),
    heroGradientStart = Color(0xFF12264A),
    heroGradientEnd = Color(0xFF0B1324),
    chartGridMain = android.graphics.Color.parseColor("#2B3B58"),
    chartGridSecondary = android.graphics.Color.parseColor("#1D2940"),
    chartText = android.graphics.Color.parseColor("#EAF0F8"),
    chartCardBg = android.graphics.Color.parseColor("#161F30")
)

private val LightWeatherColors = WeatherColors(
    isDark = false,
    bg = PorcelainBg,
    surface = LightSurface,
    card = LightCard,
    insetBg = LightInsetBg,
    border = LightBorder,
    primary = LightSapphirePrimary,
    accent = LightSapphireGlow,
    textPrimary = LightInkText,
    textMuted = LightSlateMuted,
    gold = LightGoldAccent,
    mint = LightMintAccent,
    coral = LightCoralAccent,
    indigo = LightIndigoAccent,
    danger = Color(0xFFE11D48),
    heroGradientStart = Color(0xFFE4EFFF),
    heroGradientEnd = Color(0xFFF6FAFF),
    chartGridMain = android.graphics.Color.parseColor("#CBD5E1"),
    chartGridSecondary = android.graphics.Color.parseColor("#E2E8F0"),
    chartText = android.graphics.Color.parseColor("#0F172A"),
    chartCardBg = android.graphics.Color.parseColor("#FFFFFF")
)

val LocalWeatherColors = staticCompositionLocalOf { DarkWeatherColors }

object WeatherTheme {
    val colors: WeatherColors
        @Composable get() = LocalWeatherColors.current
}

private fun weatherDarkColorScheme() = darkColorScheme(
    primary = SapphirePrimary,
    onPrimary = Color.White,
    primaryContainer = Color(0xFF0D2B5C),
    onPrimaryContainer = Color(0xFFD6E6FF),
    secondary = SapphireGlow,
    onSecondary = Color(0xFF001E30),
    tertiary = GoldAccent,
    background = ObsidianBg,
    onBackground = PlatinumText,
    surface = MidnightSurface,
    onSurface = PlatinumText,
    surfaceVariant = MidnightCard,
    onSurfaceVariant = SilverMuted,
    outline = MidnightBorder
)

private fun weatherLightColorScheme() = lightColorScheme(
    primary = LightSapphirePrimary,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFDBEAFE),
    onPrimaryContainer = Color(0xFF0F2B5B),
    secondary = LightSapphireGlow,
    onSecondary = Color.White,
    tertiary = LightGoldAccent,
    background = PorcelainBg,
    onBackground = LightInkText,
    surface = LightSurface,
    onSurface = LightInkText,
    surfaceVariant = LightCard,
    onSurfaceVariant = LightSlateMuted,
    outline = LightBorder
)

private fun buildWeatherTypography(colors: WeatherColors) = Typography(
    displayLarge = TextStyle(
        fontSize = 64.sp,
        lineHeight = 68.sp,
        fontWeight = FontWeight.Light,
        letterSpacing = (-2.0).sp,
        color = colors.textPrimary
    ),
    headlineLarge = TextStyle(
        fontSize = 26.sp,
        lineHeight = 32.sp,
        fontWeight = FontWeight.Bold,
        letterSpacing = (-0.3).sp,
        color = colors.textPrimary
    ),
    headlineSmall = TextStyle(
        fontSize = 20.sp,
        lineHeight = 26.sp,
        fontWeight = FontWeight.SemiBold,
        color = colors.textPrimary
    ),
    titleMedium = TextStyle(
        fontSize = 16.sp,
        lineHeight = 22.sp,
        fontWeight = FontWeight.SemiBold,
        color = colors.textPrimary
    ),
    bodyMedium = TextStyle(
        fontSize = 14.sp,
        lineHeight = 21.sp,
        color = colors.textMuted
    ),
    labelMedium = TextStyle(
        fontSize = 12.sp,
        lineHeight = 16.sp,
        fontWeight = FontWeight.Medium,
        color = colors.textMuted
    ),
    bodySmall = TextStyle(
        fontFamily = FontFamily.Monospace,
        fontSize = 12.sp,
        lineHeight = 18.sp,
        color = colors.accent
    )
)

@Composable
fun YourLocalWeatherTheme(
    themeMode: PreferenceUtil.Theme? = null,
    content: @Composable () -> Unit
) {
    val context = LocalContext.current
    val resolvedTheme = themeMode ?: PreferenceUtil.getThemeFromPreferences(context)
    val systemDark = isSystemInDarkTheme()
    val useDark = when (resolvedTheme) {
        PreferenceUtil.Theme.dark -> true
        PreferenceUtil.Theme.light -> false
        PreferenceUtil.Theme.system -> systemDark
    }

    val weatherColors = if (useDark) DarkWeatherColors else LightWeatherColors
    val colorScheme = if (useDark) weatherDarkColorScheme() else weatherLightColorScheme()
    val typography = buildWeatherTypography(weatherColors)

    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window
            if (window != null) {
                val controller = WindowCompat.getInsetsController(window, view)
                controller.isAppearanceLightStatusBars = !useDark
                controller.isAppearanceLightNavigationBars = !useDark
            }
        }
    }

    CompositionLocalProvider(LocalWeatherColors provides weatherColors) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = typography,
            content = content
        )
    }
}
