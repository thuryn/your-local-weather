package org.thosp.yourlocalweather.ui.screens

import androidx.activity.compose.BackHandler
import androidx.annotation.StringRes
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ShowChart
import androidx.compose.material.icons.rounded.AddLocationAlt
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.MyLocation
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.ViewColumn
import androidx.compose.material.icons.rounded.Watch
import androidx.compose.material.icons.rounded.WbSunny
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import org.thosp.yourlocalweather.R
import org.thosp.yourlocalweather.model.Location
import org.thosp.yourlocalweather.ui.state.AppTab
import org.thosp.yourlocalweather.ui.state.WeatherAppUiState
import org.thosp.yourlocalweather.ui.theme.WeatherTheme
import org.thosp.yourlocalweather.utils.PreferenceUtil

private data class NavTabSpec(
    val tab: AppTab,
    @param:StringRes val labelRes: Int,
    @param:StringRes val titleRes: Int,
    val icon: ImageVector
)

private val mainNavTabs = listOf(
    NavTabSpec(AppTab.WEATHER, R.string.nav_tab_weather, R.string.label_activity_main, Icons.Rounded.WbSunny),
    NavTabSpec(AppTab.FORECAST, R.string.nav_tab_forecast, R.string.label_activity_weather_forecast, Icons.Rounded.CalendarMonth),
    NavTabSpec(AppTab.GRAPHS, R.string.nav_tab_graphs, R.string.label_activity_graphs, Icons.AutoMirrored.Rounded.ShowChart),
    NavTabSpec(AppTab.LOCATIONS, R.string.nav_tab_locations, R.string.title_activity_locations, Icons.Rounded.LocationOn),
    NavTabSpec(AppTab.MORE, R.string.nav_tab_more, R.string.nav_tab_more, Icons.Rounded.Tune)
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WeatherAppShell(
    uiState: WeatherAppUiState,
    currentTab: AppTab,
    isWearOsEnabled: Boolean,
    snackbarHostState: SnackbarHostState,
    onSelectTab: (AppTab) -> Unit,
    onRefreshWeather: () -> Unit,
    onRefreshForecast: () -> Unit,
    onRefreshGraphs: () -> Unit,
    onDetectLocation: () -> Unit,
    onSwitchLocation: () -> Unit,
    onShareWeather: () -> Unit,
    onDismissWearBanner: () -> Unit,
    onToggleForecastMinMax: (Boolean) -> Unit,
    onSaveForecastColumns: (Set<Int>) -> Unit,
    onSaveVisibleGraphs: (Set<Int>) -> Unit,
    onSaveCombinedGraphValues: (Set<Int>) -> Unit,
    onSaveGraphPastDays: (Int) -> Unit,
    onSelectLocation: (Location) -> Unit,
    onToggleAutoLocation: (Location) -> Unit,
    onDeleteLocation: (Location) -> Unit,
    onAddLocation: () -> Unit,
    onChangeTheme: (PreferenceUtil.Theme) -> Unit,
    onOpenSettings: () -> Unit,
    onOpenWearOs: () -> Unit,
    onOpenVoiceSettings: () -> Unit,
    onOpenHelp: () -> Unit,
    onOpenAbout: () -> Unit,
    onSendFeedback: () -> Unit
) {
    val colors = WeatherTheme.colors
    val currentTabSpec = mainNavTabs.first { it.tab == currentTab }

    var showForecastColumnsDialog by remember { mutableStateOf(false) }
    var showGraphSettingsDialog by remember { mutableStateOf(false) }

    BackHandler(enabled = currentTab != AppTab.WEATHER) {
        onSelectTab(AppTab.WEATHER)
    }

    Scaffold(
        containerColor = colors.bg,
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
        topBar = {
            Column {
                TopAppBar(
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = colors.surface,
                        titleContentColor = colors.textPrimary
                    ),
                    navigationIcon = {
                        Box(
                            modifier = Modifier
                                .padding(start = 14.dp, end = 6.dp)
                                .size(34.dp)
                                .clip(CircleShape)
                                .background(
                                    Brush.radialGradient(
                                        listOf(colors.primary.copy(alpha = 0.35f), colors.insetBg)
                                    )
                                )
                                .border(1.dp, colors.accent.copy(alpha = 0.5f), CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            Image(
                                painter = painterResource(id = R.drawable.ic_launcher_foreground),
                                contentDescription = null,
                                modifier = Modifier.size(30.dp)
                            )
                        }
                    },
                    title = {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = stringResource(currentTabSpec.titleRes),
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = colors.textPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    },
                    actions = {
                        if (uiState.isRefreshing || uiState.isDetectingLocation) {
                            CircularProgressIndicator(
                                modifier = Modifier
                                    .padding(end = 12.dp)
                                    .size(20.dp),
                                color = colors.accent,
                                strokeWidth = 2.2.dp
                            )
                        }
                        when (currentTab) {
                            AppTab.WEATHER -> {
                                if (uiState.isAutoLocationEnabled) {
                                    IconButton(onClick = onDetectLocation) {
                                        Icon(
                                            imageVector = Icons.Rounded.MyLocation,
                                            contentDescription = stringResource(R.string.toolbar_menu_detect_location),
                                            tint = colors.accent
                                        )
                                    }
                                }
                                if (uiState.canRefreshCurrentLocation && !uiState.isRefreshing) {
                                    IconButton(onClick = onRefreshWeather) {
                                        Icon(
                                            imageVector = Icons.Rounded.Refresh,
                                            contentDescription = stringResource(R.string.toolbar_menu_refresh),
                                            tint = colors.textPrimary
                                        )
                                    }
                                }
                            }
                            AppTab.FORECAST -> {
                                IconButton(onClick = { showForecastColumnsDialog = true }) {
                                    Icon(
                                        imageVector = Icons.Rounded.ViewColumn,
                                        contentDescription = stringResource(R.string.menu_forecast_column_settings),
                                        tint = colors.accent
                                    )
                                }
                                if (!uiState.isRefreshing) {
                                    IconButton(onClick = onRefreshForecast) {
                                        Icon(
                                            imageVector = Icons.Rounded.Refresh,
                                            contentDescription = stringResource(R.string.toolbar_menu_refresh),
                                            tint = colors.textPrimary
                                        )
                                    }
                                }
                            }
                            AppTab.GRAPHS -> {
                                IconButton(onClick = { showGraphSettingsDialog = true }) {
                                    Icon(
                                        imageVector = Icons.Rounded.Tune,
                                        contentDescription = stringResource(R.string.forecast_settings_visible_graphs),
                                        tint = colors.accent
                                    )
                                }
                                if (!uiState.isRefreshing) {
                                    IconButton(onClick = onRefreshGraphs) {
                                        Icon(
                                            imageVector = Icons.Rounded.Refresh,
                                            contentDescription = stringResource(R.string.toolbar_menu_refresh),
                                            tint = colors.textPrimary
                                        )
                                    }
                                }
                            }
                            AppTab.LOCATIONS -> {
                                IconButton(onClick = onAddLocation) {
                                    Icon(
                                        imageVector = Icons.Rounded.AddLocationAlt,
                                        contentDescription = stringResource(R.string.label_add_location),
                                        tint = colors.accent
                                    )
                                }
                            }
                            AppTab.MORE -> {
                                if (isWearOsEnabled) {
                                    IconButton(onClick = onOpenWearOs) {
                                        Icon(
                                            imageVector = Icons.Rounded.Watch,
                                            contentDescription = stringResource(R.string.nav_menu_wearos),
                                            tint = colors.accent
                                        )
                                    }
                                }
                            }
                        }
                    }
                )
                HorizontalDivider(color = colors.border.copy(alpha = 0.7f))
            }
        },
        bottomBar = {
            Column {
                HorizontalDivider(color = colors.border.copy(alpha = 0.7f))
                NavigationBar(
                    containerColor = colors.surface,
                    tonalElevation = 0.dp
                ) {
                    mainNavTabs.forEach { tabSpec ->
                        val selected = tabSpec.tab == currentTab
                        val label = stringResource(tabSpec.labelRes)
                        NavigationBarItem(
                            selected = selected,
                            onClick = { onSelectTab(tabSpec.tab) },
                            icon = {
                                Icon(
                                    imageVector = tabSpec.icon,
                                    contentDescription = label
                                )
                            },
                            label = {
                                Text(
                                    text = label,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            },
                            colors = NavigationBarItemDefaults.colors(
                                selectedIconColor = colors.accent,
                                selectedTextColor = colors.textPrimary,
                                indicatorColor = colors.primary.copy(alpha = 0.22f),
                                unselectedIconColor = colors.textMuted,
                                unselectedTextColor = colors.textMuted
                            )
                        )
                    }
                }
            }
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            when (currentTab) {
                AppTab.WEATHER -> CurrentWeatherScreen(
                    uiState = uiState,
                    onRefresh = onRefreshWeather,
                    onDetectLocation = onDetectLocation,
                    onSwitchLocation = onSwitchLocation,
                    onShareWeather = onShareWeather,
                    onOpenForecast = { onSelectTab(AppTab.FORECAST) },
                    onDismissWearBanner = onDismissWearBanner
                )
                AppTab.FORECAST -> ForecastScreen(
                    forecast = uiState.forecast,
                    canSwitchLocations = uiState.canSwitchLocations,
                    showColumnsDialogExternal = showForecastColumnsDialog,
                    onDismissColumnsDialogExternal = { showForecastColumnsDialog = false },
                    onSwitchLocation = onSwitchLocation,
                    onRefreshForecast = onRefreshForecast,
                    onToggleMinMaxOnly = onToggleForecastMinMax,
                    onSaveVisibleColumns = onSaveForecastColumns
                )
                AppTab.GRAPHS -> GraphsScreen(
                    graphs = uiState.graphs,
                    canSwitchLocations = uiState.canSwitchLocations,
                    showSettingsExternal = showGraphSettingsDialog,
                    onDismissSettingsExternal = { showGraphSettingsDialog = false },
                    onSwitchLocation = onSwitchLocation,
                    onRefreshGraphs = onRefreshGraphs,
                    onSaveVisibleGraphs = onSaveVisibleGraphs,
                    onSaveCombinedValues = onSaveCombinedGraphValues,
                    onSavePastDays = onSaveGraphPastDays
                )
                AppTab.LOCATIONS -> LocationsScreen(
                    uiState = uiState,
                    onSelectLocation = { loc ->
                        onSelectLocation(loc)
                        onSelectTab(AppTab.WEATHER)
                    },
                    onToggleAutoLocation = onToggleAutoLocation,
                    onDeleteLocation = onDeleteLocation,
                    onAddLocation = onAddLocation
                )
                AppTab.MORE -> MoreScreen(
                    themeMode = uiState.themeMode,
                    isWearOsEnabled = isWearOsEnabled,
                    onChangeTheme = onChangeTheme,
                    onOpenSettings = onOpenSettings,
                    onOpenWearOs = onOpenWearOs,
                    onOpenVoiceSettings = onOpenVoiceSettings,
                    onOpenHelp = onOpenHelp,
                    onOpenAbout = onOpenAbout,
                    onSendFeedback = onSendFeedback
                )
            }
        }
    }
}
