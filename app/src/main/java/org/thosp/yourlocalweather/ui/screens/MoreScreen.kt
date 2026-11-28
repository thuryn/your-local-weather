package org.thosp.yourlocalweather.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.HelpOutline
import androidx.compose.material.icons.rounded.BrightnessAuto
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.Feedback
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.RecordVoiceOver
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Watch
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import org.thosp.yourlocalweather.BuildConfig
import org.thosp.yourlocalweather.R
import org.thosp.yourlocalweather.ui.components.NavigationRouteCard
import org.thosp.yourlocalweather.ui.components.SectionHeader
import org.thosp.yourlocalweather.ui.components.WeatherBadge
import org.thosp.yourlocalweather.ui.components.WeatherCard
import org.thosp.yourlocalweather.ui.theme.WeatherTheme
import org.thosp.yourlocalweather.utils.PreferenceUtil

@Composable
fun MoreScreen(
    themeMode: PreferenceUtil.Theme,
    isWearOsEnabled: Boolean,
    onChangeTheme: (PreferenceUtil.Theme) -> Unit,
    onOpenSettings: () -> Unit,
    onOpenWearOs: () -> Unit,
    onOpenVoiceSettings: () -> Unit,
    onOpenHelp: () -> Unit,
    onOpenAbout: () -> Unit,
    onSendFeedback: () -> Unit
) {
    val colors = WeatherTheme.colors

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // App Identity Hero Card
        item(key = "app_identity") {
            WeatherCard(borderColor = colors.primary.copy(alpha = 0.45f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(58.dp)
                            .clip(CircleShape)
                            .background(
                                Brush.radialGradient(
                                    listOf(colors.primary.copy(alpha = 0.35f), colors.insetBg)
                                )
                            )
                            .border(1.5.dp, colors.accent.copy(alpha = 0.55f), CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Image(
                            painter = painterResource(id = R.drawable.ic_launcher_foreground),
                            contentDescription = stringResource(R.string.app_name),
                            modifier = Modifier.size(52.dp)
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(R.string.app_name),
                            style = MaterialTheme.typography.headlineSmall,
                            color = colors.textPrimary
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            WeatherBadge(
                                text = "v${BuildConfig.VERSION_NAME}",
                                color = colors.accent
                            )
                            WeatherBadge(
                                text = "Open-Meteo",
                                color = colors.gold
                            )
                        }
                    }
                }
            }
        }

        // Quick Theme Switcher Card
        item(key = "theme_switcher") {
            WeatherCard {
                SectionHeader(
                    title = stringResource(R.string.label_appearance),
                    icon = Icons.Rounded.Palette
                )
                Spacer(modifier = Modifier.height(12.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    ThemeOptionTile(
                        label = stringResource(R.string.theme_system),
                        icon = Icons.Rounded.BrightnessAuto,
                        selected = themeMode == PreferenceUtil.Theme.system,
                        onClick = { onChangeTheme(PreferenceUtil.Theme.system) },
                        modifier = Modifier.weight(1f)
                    )
                    ThemeOptionTile(
                        label = stringResource(R.string.theme_light),
                        icon = Icons.Rounded.LightMode,
                        selected = themeMode == PreferenceUtil.Theme.light,
                        onClick = { onChangeTheme(PreferenceUtil.Theme.light) },
                        modifier = Modifier.weight(1f)
                    )
                    ThemeOptionTile(
                        label = stringResource(R.string.theme_dark),
                        icon = Icons.Rounded.DarkMode,
                        selected = themeMode == PreferenceUtil.Theme.dark,
                        onClick = { onChangeTheme(PreferenceUtil.Theme.dark) },
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        item(key = "tools_header") {
            SectionHeader(
                title = stringResource(R.string.label_more_tools_title),
                subtitle = stringResource(R.string.label_more_subtitle)
            )
        }

        item(key = "tools_cards") {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                NavigationRouteCard(
                    title = stringResource(R.string.nav_menu_settings),
                    description = stringResource(R.string.label_settings_subtitle),
                    icon = Icons.Rounded.Settings,
                    accent = colors.accent,
                    onClick = onOpenSettings
                )
                if (isWearOsEnabled) {
                    NavigationRouteCard(
                        title = stringResource(R.string.nav_menu_wearos),
                        description = stringResource(R.string.label_wearos_subtitle),
                        icon = Icons.Rounded.Watch,
                        accent = colors.mint,
                        badgeText = "Wear OS",
                        onClick = onOpenWearOs
                    )
                }
                NavigationRouteCard(
                    title = stringResource(R.string.preference_title_tts),
                    description = stringResource(R.string.label_voice_subtitle),
                    icon = Icons.Rounded.RecordVoiceOver,
                    accent = colors.indigo,
                    onClick = onOpenVoiceSettings
                )
                NavigationRouteCard(
                    title = stringResource(R.string.nav_menu_help),
                    description = stringResource(R.string.label_help_subtitle),
                    icon = Icons.AutoMirrored.Rounded.HelpOutline,
                    accent = colors.gold,
                    onClick = onOpenHelp
                )
                NavigationRouteCard(
                    title = stringResource(R.string.preference_title_activity_about),
                    description = stringResource(R.string.label_about_subtitle),
                    icon = Icons.Rounded.Info,
                    accent = colors.coral,
                    onClick = onOpenAbout
                )
                NavigationRouteCard(
                    title = stringResource(R.string.nav_feedback),
                    description = stringResource(R.string.label_feedback_subtitle),
                    icon = Icons.Rounded.Feedback,
                    accent = colors.primary,
                    onClick = onSendFeedback
                )
            }
        }
    }
}

@Composable
private fun ThemeOptionTile(
    label: String,
    icon: ImageVector,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = WeatherTheme.colors
    Surface(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick),
        color = if (selected) colors.primary.copy(alpha = 0.16f) else colors.insetBg,
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(
            width = if (selected) 1.5.dp else 1.dp,
            color = if (selected) colors.accent else colors.border
        )
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier.padding(vertical = 12.dp, horizontal = 6.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = if (selected) colors.accent else colors.textMuted,
                modifier = Modifier.size(20.dp)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = if (selected) colors.textPrimary else colors.textMuted,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
