package org.thosp.yourlocalweather.help

import android.content.Context
import android.os.Bundle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.HelpOutline
import androidx.compose.material.icons.rounded.BugReport
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.RecordVoiceOver
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Smartphone
import androidx.compose.material.icons.rounded.Watch
import androidx.compose.material.icons.rounded.Widgets
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.fromHtml
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import org.thosp.yourlocalweather.R
import org.thosp.yourlocalweather.ui.components.AccentIconBox
import org.thosp.yourlocalweather.ui.components.SectionHeader
import org.thosp.yourlocalweather.ui.components.WeatherCard
import org.thosp.yourlocalweather.ui.theme.WeatherTheme
import org.thosp.yourlocalweather.ui.theme.YourLocalWeatherTheme
import org.thosp.yourlocalweather.utils.AppPreference
import org.thosp.yourlocalweather.utils.LanguageUtil

class HelpActivity : AppCompatActivity() {

    override fun attachBaseContext(base: Context) {
        super.attachBaseContext(
            LanguageUtil.setLanguage(base, AppPreference.getInstance().getLanguage(base))
        )
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)

        setContent {
            YourLocalWeatherTheme {
                HelpScreen(onBack = { finish() })
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun HelpScreen(onBack: () -> Unit) {
    val colors = WeatherTheme.colors

    Scaffold(
        containerColor = colors.bg,
        topBar = {
            Column {
                TopAppBar(
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = colors.surface,
                        titleContentColor = colors.textPrimary
                    ),
                    navigationIcon = {
                        IconButton(onClick = onBack) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                                contentDescription = null,
                                tint = colors.textPrimary
                            )
                        }
                    },
                    title = {
                        Text(
                            text = stringResource(R.string.label_activity_help),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                    }
                )
                HorizontalDivider(color = colors.border.copy(alpha = 0.7f))
            }
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                SectionHeader(
                    title = stringResource(R.string.label_activity_help),
                    subtitle = stringResource(R.string.label_help_subtitle),
                    icon = Icons.AutoMirrored.Rounded.HelpOutline
                )
            }

            // General
            item {
                CollapsibleHelpCard(
                    titleRes = R.string.help_page_general_title,
                    icon = Icons.Rounded.Info,
                    accent = colors.accent,
                    initiallyExpanded = true,
                    paragraphs = listOf(R.string.help_page_general_content)
                )
            }

            // Main app
            item {
                CollapsibleHelpCard(
                    titleRes = R.string.help_page_1_title,
                    icon = Icons.Rounded.Smartphone,
                    accent = colors.primary,
                    paragraphs = listOf(
                        R.string.help_page_1_content_1,
                        R.string.help_page_1_content_1_2,
                        R.string.help_page_1_content_2,
                        R.string.help_page_1_content_3
                    )
                )
            }

            // Widgets
            item {
                CollapsibleHelpCard(
                    titleRes = R.string.help_page_2_title,
                    icon = Icons.Rounded.Widgets,
                    accent = colors.mint,
                    paragraphs = listOf(R.string.help_page_2_content)
                )
            }

            // General settings
            item {
                CollapsibleHelpCard(
                    titleRes = R.string.help_page_3_title,
                    icon = Icons.Rounded.Settings,
                    accent = colors.indigo,
                    paragraphs = listOf(
                        R.string.help_page_3_content,
                        R.string.help_page_3_content_units,
                        R.string.help_page_3_content_hide_description,
                        R.string.help_page_3_content_display,
                        R.string.help_page_3_content_notifications,
                        R.string.help_page_3_content_notifications_forecast_filter,
                        R.string.help_page_3_content_hide_update_location_1,
                        R.string.help_page_3_content_location_address_source,
                        R.string.help_page_3_content_location_address_source_1,
                        R.string.help_page_3_content_location_address_source_2,
                        R.string.help_page_4_content_wake_up_strategy,
                        R.string.help_page_3_content_hide_update_location_3,
                        R.string.help_page_3_content_cache_locations,
                        R.string.help_page_3_content_cache_locations_1,
                        R.string.help_page_3_content_cache_locations_2,
                        R.string.help_page_3_content_cache_locations_3
                    )
                )
            }

            // Widget settings
            item {
                CollapsibleHelpCard(
                    titleRes = R.string.help_page_4_title,
                    icon = Icons.Rounded.Widgets,
                    accent = colors.gold,
                    paragraphs = listOf(
                        R.string.help_page_4_content,
                        R.string.help_page_4_content_show_labels_in_widget,
                        R.string.help_page_4_content_widget_theme,
                        R.string.help_page_4_content_display_update_summary,
                        R.string.preference_display_update_location_source_info,
                        R.string.help_page_4_content_widget_graph
                    )
                )
            }

            // Wear OS
            item {
                WearOsHelpCard()
            }

            // Voice disclaimer
            item {
                CollapsibleHelpCard(
                    titleRes = R.string.alertDialog_voice_disclaimer_title,
                    icon = Icons.Rounded.RecordVoiceOver,
                    accent = colors.coral,
                    paragraphs = listOf(R.string.alertDialog_voice_disclaimer_message)
                )
            }

            // Debug
            item {
                CollapsibleHelpCard(
                    titleRes = R.string.help_page_5_title,
                    icon = Icons.Rounded.BugReport,
                    accent = colors.textMuted,
                    paragraphs = listOf(R.string.help_page_5_content)
                )
            }
        }
    }
}

@Composable
private fun CollapsibleHelpCard(
    @StringRes titleRes: Int,
    icon: ImageVector,
    accent: Color,
    paragraphs: List<Int>,
    initiallyExpanded: Boolean = false
) {
    val colors = WeatherTheme.colors
    var expanded by remember { mutableStateOf(initiallyExpanded) }

    WeatherCard(borderColor = if (expanded) accent.copy(alpha = 0.45f) else colors.border) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(10.dp))
                .clickable { expanded = !expanded },
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.weight(1f)
            ) {
                AccentIconBox(icon = icon, accent = accent, boxSize = 40.dp, iconSize = 20.dp)
                Text(
                    text = stringResource(titleRes),
                    style = MaterialTheme.typography.titleMedium,
                    color = colors.textPrimary
                )
            }
            Icon(
                imageVector = if (expanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                contentDescription = null,
                tint = colors.textMuted
            )
        }

        AnimatedVisibility(visible = expanded) {
            Column(
                modifier = Modifier.padding(top = 12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                HorizontalDivider(color = colors.border)
                paragraphs.forEach { resId ->
                    HtmlStyledParagraph(text = stringResource(resId))
                }
            }
        }
    }
}

@Composable
private fun WearOsHelpCard() {
    val colors = WeatherTheme.colors
    var expanded by remember { mutableStateOf(false) }

    WeatherCard(borderColor = if (expanded) colors.mint.copy(alpha = 0.45f) else colors.border) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(10.dp))
                .clickable { expanded = !expanded },
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.weight(1f)
            ) {
                AccentIconBox(icon = Icons.Rounded.Watch, accent = colors.mint, boxSize = 40.dp, iconSize = 20.dp)
                Text(
                    text = stringResource(R.string.help_page_6_wearos_title),
                    style = MaterialTheme.typography.titleMedium,
                    color = colors.textPrimary
                )
            }
            Icon(
                imageVector = if (expanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                contentDescription = null,
                tint = colors.textMuted
            )
        }

        AnimatedVisibility(visible = expanded) {
            Column(
                modifier = Modifier.padding(top = 12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                HorizontalDivider(color = colors.border)
                HtmlStyledParagraph(text = stringResource(R.string.help_page_6_wearos_general))
                WearFeatureShowcaseRow(
                    imageRes = R.drawable.wearos_main,
                    text = stringResource(R.string.help_page_6_wearos_main)
                )
                WearFeatureShowcaseRow(
                    imageRes = R.drawable.wearos_tile,
                    text = stringResource(R.string.help_page_6_wearos_tile)
                )
                WearFeatureShowcaseRow(
                    imageRes = R.drawable.wearos_complication,
                    text = stringResource(R.string.help_page_6_wearos_complication)
                )
            }
        }
    }
}

@Composable
private fun WearFeatureShowcaseRow(
    @DrawableRes imageRes: Int,
    text: String
) {
    val colors = WeatherTheme.colors
    Surface(
        color = colors.insetBg,
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, colors.border)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Image(
                painter = painterResource(id = imageRes),
                contentDescription = null,
                contentScale = ContentScale.Fit,
                modifier = Modifier
                    .size(96.dp)
                    .clip(CircleShape)
                    .background(Color.Black)
                    .border(1.5.dp, colors.border, CircleShape)
            )
            Text(
                text = text,
                style = MaterialTheme.typography.bodyMedium,
                color = colors.textPrimary,
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Composable
private fun HtmlStyledParagraph(text: String) {
    val colors = WeatherTheme.colors
    val linkStyles = TextLinkStyles(
        style = SpanStyle(
            color = colors.accent,
            textDecoration = TextDecoration.Underline
        )
    )
    val annotated = remember(text, colors.accent) {
        AnnotatedString.fromHtml(
            htmlString = text.replace("\n", "<br/>"),
            linkStyles = linkStyles
        )
    }
    Text(
        text = annotated,
        style = MaterialTheme.typography.bodyMedium,
        color = colors.textMuted
    )
}
