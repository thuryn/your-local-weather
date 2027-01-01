package org.thosp.yourlocalweather.ui.screens

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.Air
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Cloud
import androidx.compose.material.icons.rounded.Grain
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.MyLocation
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Sensors
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.rounded.Thermostat
import androidx.compose.material.icons.rounded.Watch
import androidx.compose.material.icons.rounded.WaterDrop
import androidx.compose.material.icons.rounded.WbSunny
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import org.thosp.yourlocalweather.R
import org.thosp.yourlocalweather.WearBannerInfo
import org.thosp.yourlocalweather.ui.components.AccentIconBox
import org.thosp.yourlocalweather.ui.components.DaylightArcCard
import org.thosp.yourlocalweather.ui.components.ForecastWeatherGraphic
import org.thosp.yourlocalweather.ui.components.MetricTileCard
import org.thosp.yourlocalweather.ui.components.SectionHeader
import org.thosp.yourlocalweather.ui.components.UvIndexBadge
import org.thosp.yourlocalweather.ui.components.WeatherBadge
import org.thosp.yourlocalweather.ui.components.WeatherCard
import org.thosp.yourlocalweather.ui.components.WeatherConditionGraphic
import org.thosp.yourlocalweather.ui.components.WindCompassMini
import org.thosp.yourlocalweather.ui.state.CurrentWeatherUiModel
import org.thosp.yourlocalweather.ui.state.ForecastPreviewDayUiModel
import org.thosp.yourlocalweather.ui.state.WeatherAppUiState
import org.thosp.yourlocalweather.ui.theme.WeatherTheme

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CurrentWeatherScreen(
    uiState: WeatherAppUiState,
    onRefresh: () -> Unit,
    onDetectLocation: () -> Unit,
    onSwitchLocation: () -> Unit,
    onShareWeather: () -> Unit,
    onOpenForecast: () -> Unit,
    onDismissWearBanner: () -> Unit
) {
    val colors = WeatherTheme.colors
    val weather = uiState.currentWeather

    PullToRefreshBox(
        isRefreshing = uiState.isRefreshing,
        onRefresh = onRefresh,
        modifier = Modifier.fillMaxSize()
    ) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            if (uiState.wearBanner != null) {
                item(key = "wear_banner") {
                    WearOsPromoCard(
                        banner = uiState.wearBanner,
                        onDismiss = onDismissWearBanner
                    )
                }
            }

            item(key = "hero_card") {
                if (weather != null) {
                    HeroWeatherCard(
                        weather = weather,
                        isAutoLocation = uiState.currentLocation?.orderId == 0,
                        canSwitchLocations = uiState.canSwitchLocations,
                        isAutoEnabled = uiState.isAutoLocationEnabled,
                        onSwitchLocation = onSwitchLocation,
                        onRefresh = onRefresh,
                        onDetectLocation = onDetectLocation,
                        onShareWeather = onShareWeather
                    )
                }
            }

            if (weather != null && weather.mainScreenForecastMode != "none" && weather.forecastPreviewDays.isNotEmpty()) {
                item(key = "forecast_preview") {
                    UpcomingForecastStripCard(
                        days = weather.forecastPreviewDays,
                        fontBasedIconSet = weather.fontBasedIconSet,
                        onOpenForecast = onOpenForecast
                    )
                }
            }

            if (weather != null && weather.mainScreenForecastMode != "replace_details") {
                item(key = "metrics_header") {
                    SectionHeader(
                        title = stringResource(R.string.label_current_conditions),
                        icon = Icons.Rounded.Sensors
                    )
                }

                item(key = "metrics_row_1") {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        MetricTileCard(
                            icon = Icons.Rounded.Air,
                            label = stringResource(R.string.label_wind),
                            value = weather.windSpeedText,
                            subtitle = weather.windDirectionText.ifBlank { null },
                            accent = colors.accent,
                            trailing = {
                                if (weather.hasWeather) {
                                    WindCompassMini(
                                        windDegrees = weather.windDegrees,
                                        accent = colors.accent
                                    )
                                }
                            },
                            modifier = Modifier.weight(1f)
                        )
                        MetricTileCard(
                            icon = Icons.Rounded.WaterDrop,
                            label = stringResource(R.string.label_humidity),
                            value = weather.humidityText,
                            accent = colors.indigo,
                            progress = if (weather.hasWeather) weather.humidityPercent / 100f else null,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                item(key = "metrics_row_2") {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        MetricTileCard(
                            icon = Icons.Rounded.Speed,
                            label = stringResource(R.string.label_pressure),
                            value = weather.pressureText,
                            accent = colors.mint,
                            modifier = Modifier.weight(1f)
                        )
                        MetricTileCard(
                            icon = Icons.Rounded.Cloud,
                            label = stringResource(R.string.label_cloudiness),
                            value = weather.cloudinessText,
                            accent = colors.accent,
                            progress = if (weather.hasWeather) weather.cloudinessPercent / 100f else null,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                item(key = "metrics_row_3") {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        MetricTileCard(
                            icon = Icons.Rounded.Grain,
                            label = stringResource(R.string.label_dew_point),
                            value = weather.dewPointText,
                            accent = colors.indigo,
                            modifier = Modifier.weight(1f)
                        )
                        MetricTileCard(
                            icon = Icons.Rounded.WbSunny,
                            label = stringResource(R.string.label_uv_index),
                            value = weather.uvIndexText,
                            accent = colors.gold,
                            trailing = {
                                if (weather.hasWeather) {
                                    UvIndexBadge(uvIndex = weather.uvIndex)
                                }
                            },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                item(key = "daylight_card") {
                    DaylightArcCard(
                        sunriseSec = weather.sunriseSec,
                        sunsetSec = weather.sunsetSec,
                        sunriseFormatted = weather.sunriseText,
                        sunsetFormatted = weather.sunsetText,
                        civilDawnSec = weather.civilDawnSec,
                        civilDuskSec = weather.civilDuskSec,
                        civilDawnFormatted = weather.civilDawnText,
                        civilDuskFormatted = weather.civilDuskText,
                        isContinuousTwilight = weather.isContinuousTwilight
                    )
                }
            }
        }
    }
}

@Composable
private fun HeroWeatherCard(
    weather: CurrentWeatherUiModel,
    isAutoLocation: Boolean,
    canSwitchLocations: Boolean,
    isAutoEnabled: Boolean,
    onSwitchLocation: () -> Unit,
    onRefresh: () -> Unit,
    onDetectLocation: () -> Unit,
    onShareWeather: () -> Unit
) {
    val colors = WeatherTheme.colors
    WeatherCard(
        borderColor = colors.primary.copy(alpha = 0.45f),
        contentPadding = PaddingValues(0.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Brush.verticalGradient(
                        listOf(colors.heroGradientStart, colors.heroGradientEnd)
                    )
                )
                .padding(18.dp)
        ) {
            // Top location row
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Surface(
                    onClick = { if (canSwitchLocations) onSwitchLocation() },
                    enabled = canSwitchLocations,
                    color = colors.surface.copy(alpha = 0.72f),
                    shape = RoundedCornerShape(50),
                    border = BorderStroke(1.dp, colors.border)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                    ) {
                        Icon(
                            imageVector = if (isAutoLocation) Icons.Rounded.MyLocation else Icons.Rounded.LocationOn,
                            contentDescription = null,
                            tint = colors.accent,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = weather.cityAndCountry,
                            style = MaterialTheme.typography.titleMedium,
                            color = colors.textPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                        if (canSwitchLocations) {
                            Icon(
                                imageVector = Icons.Rounded.SwapHoriz,
                                contentDescription = stringResource(R.string.label_tap_to_switch_location),
                                tint = colors.accent,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }

                if (isAutoLocation) {
                    Spacer(modifier = Modifier.width(8.dp))
                    WeatherBadge(
                        text = stringResource(R.string.label_auto_location_badge),
                        color = colors.accent
                    )
                }
            }

            Spacer(modifier = Modifier.height(18.dp))

            // Hero icon + Giant temperature
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(18.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(112.dp)
                        .clip(CircleShape)
                        .background(
                            Brush.radialGradient(
                                listOf(
                                    colors.primary.copy(alpha = if (colors.isDark) 0.25f else 0.16f),
                                    colors.insetBg
                                )
                            )
                        )
                        .border(1.5.dp, colors.border, CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    WeatherConditionGraphic(
                        weatherRecord = weather.weatherRecord,
                        fontBasedIconSet = weather.fontBasedIconSet,
                        size = 82.dp,
                        iconTint = colors.textPrimary
                    )
                }

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = weather.temperatureFormatted,
                        style = MaterialTheme.typography.displayLarge,
                        color = colors.textPrimary,
                        maxLines = 1
                    )
                    Text(
                        text = weather.weatherDescription,
                        style = MaterialTheme.typography.titleMedium,
                        color = colors.accent,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (!weather.secondaryTemperatureText.isNullOrBlank()) {
                        Spacer(modifier = Modifier.height(2.dp))
                        WeatherBadge(
                            text = weather.secondaryTemperatureText,
                            color = colors.coral,
                            icon = Icons.Rounded.Thermostat
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(18.dp))

            // Footer: last update + quick action pills
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Schedule,
                        contentDescription = null,
                        tint = colors.textMuted,
                        modifier = Modifier.size(14.dp)
                    )
                    Text(
                        text = weather.lastUpdateText.ifBlank { stringResource(R.string.load_progress) },
                        style = MaterialTheme.typography.labelMedium,
                        color = colors.textMuted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    if (isAutoEnabled) {
                        HeroMiniActionButton(
                            icon = Icons.Rounded.MyLocation,
                            contentDescription = stringResource(R.string.toolbar_menu_detect_location),
                            onClick = onDetectLocation
                        )
                    }
                    HeroMiniActionButton(
                        icon = Icons.Rounded.Refresh,
                        contentDescription = stringResource(R.string.toolbar_menu_refresh),
                        onClick = onRefresh
                    )
                    HeroMiniActionButton(
                        icon = Icons.Rounded.Share,
                        contentDescription = stringResource(R.string.share_weather_title),
                        onClick = onShareWeather
                    )
                }
            }
        }
    }
}

@Composable
private fun HeroMiniActionButton(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    contentDescription: String,
    onClick: () -> Unit
) {
    val colors = WeatherTheme.colors
    Surface(
        onClick = onClick,
        color = colors.surface.copy(alpha = 0.8f),
        shape = CircleShape,
        border = BorderStroke(1.dp, colors.border),
        modifier = Modifier.size(36.dp)
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                tint = colors.accent,
                modifier = Modifier.size(18.dp)
            )
        }
    }
}

@Composable
private fun UpcomingForecastStripCard(
    days: List<ForecastPreviewDayUiModel>,
    fontBasedIconSet: Boolean,
    onOpenForecast: () -> Unit
) {
    val colors = WeatherTheme.colors
    WeatherCard(onClick = onOpenForecast) {
        SectionHeader(
            title = stringResource(R.string.label_forecast_preview),
            icon = Icons.Rounded.CalendarMonth,
            trailing = {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = stringResource(R.string.label_see_all),
                        style = MaterialTheme.typography.labelMedium,
                        color = colors.accent,
                        fontWeight = FontWeight.SemiBold
                    )
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                        contentDescription = null,
                        tint = colors.accent,
                        modifier = Modifier.size(14.dp)
                    )
                }
            }
        )
        Spacer(modifier = Modifier.height(14.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            days.forEach { day ->
                Surface(
                    color = colors.insetBg,
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, colors.border),
                    modifier = Modifier.weight(1f)
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier.padding(vertical = 10.dp, horizontal = 4.dp)
                    ) {
                        Text(
                            text = day.dayShort,
                            style = MaterialTheme.typography.labelMedium,
                            color = colors.textPrimary,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        ForecastWeatherGraphic(
                            weatherId = day.weatherId,
                            maxTemp = day.maxTempRaw,
                            maxWind = day.maxWindRaw,
                            fontBasedIconSet = fontBasedIconSet,
                            size = 32.dp,
                            iconTint = colors.textPrimary
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = day.maxTempText,
                            style = MaterialTheme.typography.labelMedium,
                            color = colors.coral,
                            fontWeight = FontWeight.Bold,
                            textAlign = TextAlign.Center,
                            maxLines = 1
                        )
                        Text(
                            text = day.minTempText,
                            style = MaterialTheme.typography.labelMedium,
                            color = colors.accent,
                            textAlign = TextAlign.Center,
                            maxLines = 1
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun WearOsPromoCard(
    banner: WearBannerInfo,
    onDismiss: () -> Unit
) {
    val colors = WeatherTheme.colors
    WeatherCard(borderColor = colors.accent.copy(alpha = 0.55f)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.Top,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            AccentIconBox(
                icon = Icons.Rounded.Watch,
                accent = colors.accent,
                boxSize = 44.dp,
                iconSize = 24.dp
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = banner.title,
                    style = MaterialTheme.typography.titleMedium,
                    color = colors.textPrimary
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = banner.message,
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.textMuted
                )
                Spacer(modifier = Modifier.height(10.dp))
                Button(
                    onClick = {
                        banner.onMoreInfo()
                        onDismiss()
                    },
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = colors.primary),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp)
                ) {
                    Text(
                        text = stringResource(R.string.activity_main_wearos_more_info),
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
            IconButton(
                onClick = {
                    banner.onDismiss()
                    onDismiss()
                },
                modifier = Modifier.size(32.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = stringResource(R.string.initial_guide_close),
                    tint = colors.textMuted,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}
