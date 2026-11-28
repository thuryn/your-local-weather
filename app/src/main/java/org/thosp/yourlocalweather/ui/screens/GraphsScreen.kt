package org.thosp.yourlocalweather.ui.screens

import android.graphics.Color as AndroidColor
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ShowChart
import androidx.compose.material.icons.rounded.AcUnit
import androidx.compose.material.icons.rounded.Air
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.Numbers
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Straighten
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.rounded.Thermostat
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.WaterDrop
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import org.thosp.charting.charts.BarChart
import org.thosp.charting.charts.CombinedChart
import org.thosp.charting.charts.LineChart
import org.thosp.charting.components.Description
import org.thosp.charting.components.YAxis
import org.thosp.charting.data.BarData
import org.thosp.charting.data.BarDataSet
import org.thosp.charting.data.BarEntry
import org.thosp.charting.data.Entry
import org.thosp.charting.data.LineData
import org.thosp.charting.data.LineDataSet
import org.thosp.yourlocalweather.R
import org.thosp.yourlocalweather.model.DetailedWeatherForecast
import org.thosp.yourlocalweather.ui.components.AccentIconBox
import org.thosp.yourlocalweather.ui.components.WeatherBadge
import org.thosp.yourlocalweather.ui.components.WeatherCard
import org.thosp.yourlocalweather.ui.state.GraphsScreenUiModel
import org.thosp.yourlocalweather.ui.theme.WeatherColors
import org.thosp.yourlocalweather.ui.theme.WeatherTheme
import org.thosp.yourlocalweather.utils.AppPreference
import org.thosp.yourlocalweather.utils.CustomValueFormatter
import org.thosp.yourlocalweather.utils.GraphUtils
import org.thosp.yourlocalweather.utils.RainSnowYAxisValueFormatter
import org.thosp.yourlocalweather.utils.TemperatureUtil
import org.thosp.yourlocalweather.utils.YAxisValueFormatter

@Composable
fun GraphsScreen(
    graphs: GraphsScreenUiModel?,
    canSwitchLocations: Boolean,
    showSettingsExternal: Boolean,
    onDismissSettingsExternal: () -> Unit,
    onSwitchLocation: () -> Unit,
    onRefreshGraphs: () -> Unit,
    onSaveVisibleGraphs: (Set<Int>) -> Unit,
    onSaveCombinedValues: (Set<Int>) -> Unit,
    onSavePastDays: (Int) -> Unit
) {
    val colors = WeatherTheme.colors
    var showValues by remember { mutableStateOf(false) }
    var showYAxis by remember { mutableStateOf(true) }
    var showVisibleGraphsDialog by remember { mutableStateOf(false) }
    var showCombinedDialog by remember { mutableStateOf(false) }
    var showPastDaysDialog by remember { mutableStateOf(false) }

    if (showSettingsExternal) {
        showVisibleGraphsDialog = true
        onDismissSettingsExternal()
    }

    if (showVisibleGraphsDialog && graphs != null) {
        VisibleGraphsDialog(
            currentVisible = graphs.visibleGraphs,
            onDismiss = { showVisibleGraphsDialog = false },
            onConfirm = {
                showVisibleGraphsDialog = false
                onSaveVisibleGraphs(it)
            }
        )
    }

    if (showCombinedDialog && graphs != null) {
        CombinedGraphValuesDialog(
            currentValues = graphs.combinedGraphValues,
            onDismiss = { showCombinedDialog = false },
            onConfirm = {
                showCombinedDialog = false
                onSaveCombinedValues(it)
            }
        )
    }

    if (showPastDaysDialog && graphs != null) {
        PastDaysDialog(
            currentDays = graphs.graphPastDays,
            onDismiss = { showPastDaysDialog = false },
            onSelect = {
                showPastDaysDialog = false
                onSavePastDays(it)
            }
        )
    }

    val filteredList = remember(graphs?.forecastList, graphs?.graphPastDays) {
        if (graphs == null || graphs.forecastList.isEmpty()) emptyList()
        else GraphUtils.filterWeatherForecastListForGraph(graphs.forecastList, graphs.graphPastDays)
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item(key = "graphs_controls") {
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (canSwitchLocations) {
                    item {
                        GraphFilterPill(
                            label = graphs?.cityAndCountry?.ifBlank { stringResource(R.string.label_tap_to_switch_location) }
                                ?: stringResource(R.string.label_tap_to_switch_location),
                            icon = Icons.Rounded.SwapHoriz,
                            selected = false,
                            onClick = onSwitchLocation
                        )
                    }
                }
                item {
                    GraphFilterPill(
                        label = stringResource(R.string.forecast_settings_visible_graphs),
                        icon = Icons.Rounded.Tune,
                        selected = false,
                        onClick = { showVisibleGraphsDialog = true }
                    )
                }
                item {
                    GraphFilterPill(
                        label = stringResource(R.string.forecast_settings_graph_combined),
                        icon = Icons.Rounded.Layers,
                        selected = false,
                        onClick = { showCombinedDialog = true }
                    )
                }
                item {
                    GraphFilterPill(
                        label = "${graphs?.graphPastDays ?: 1}d",
                        icon = Icons.Rounded.History,
                        selected = (graphs?.graphPastDays ?: 1) > 0,
                        onClick = { showPastDaysDialog = true }
                    )
                }
                item {
                    GraphFilterPill(
                        label = stringResource(R.string.menu_action_toggle_values),
                        icon = Icons.Rounded.Numbers,
                        selected = showValues,
                        onClick = { showValues = !showValues }
                    )
                }
                item {
                    GraphFilterPill(
                        label = stringResource(R.string.menu_action_toggle_yaxis),
                        icon = Icons.Rounded.Straighten,
                        selected = showYAxis,
                        onClick = { showYAxis = !showYAxis }
                    )
                }
            }
        }

        if (graphs == null || !graphs.hasRecord || filteredList.isEmpty()) {
            item(key = "graphs_empty") {
                WeatherCard {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ShowChart,
                            contentDescription = null,
                            tint = colors.accent,
                            modifier = Modifier.size(44.dp)
                        )
                        Text(
                            text = stringResource(R.string.label_no_forecast_data),
                            style = MaterialTheme.typography.titleMedium,
                            color = colors.textPrimary
                        )
                        Button(
                            onClick = onRefreshGraphs,
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = colors.primary)
                        ) {
                            Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(stringResource(R.string.toolbar_menu_refresh))
                        }
                    }
                }
            }
        } else {
            // 0: Combined graph
            if (graphs.visibleGraphs.contains(0)) {
                item(key = "chart_combined") {
                    val subtitle = buildCombinedLabel(graphs)
                    GraphCardShell(
                        title = stringResource(R.string.forecast_settings_graph_combined),
                        unitBadge = "${graphs.graphPastDays}d + 5d",
                        subtitle = subtitle,
                        icon = Icons.Rounded.Layers,
                        accent = colors.accent,
                        borderColor = colors.primary.copy(alpha = 0.45f)
                    ) {
                        CombinedChartView(
                            graphs = graphs,
                            colors = colors
                        )
                    }
                }
            }

            // 1: Temperature
            if (graphs.visibleGraphs.contains(1)) {
                item(key = "chart_temperature") {
                    GraphCardShell(
                        title = stringResource(R.string.label_temperature),
                        unitBadge = graphs.temperatureUnitLabel,
                        icon = Icons.Rounded.Thermostat,
                        accent = colors.coral
                    ) {
                        SimpleLineChartView(
                            forecastList = filteredList,
                            graphs = graphs,
                            colors = colors,
                            lineColor = AndroidColor.parseColor("#FF6B6B"),
                            label = stringResource(R.string.graph_temperature_day_label),
                            yUnit = graphs.temperatureUnitLabel,
                            isRainSnowAxis = false,
                            minZero = false,
                            showValues = showValues,
                            showYAxis = showYAxis,
                            valueExtractor = { ctx, item ->
                                TemperatureUtil.getTemperature(ctx, graphs.temperatureUnitPref, item).toFloat()
                            }
                        )
                    }
                }
            }

            // 2: Wind
            if (graphs.visibleGraphs.contains(2)) {
                item(key = "chart_wind") {
                    GraphCardShell(
                        title = stringResource(R.string.label_wind),
                        unitBadge = graphs.windUnitLabel,
                        icon = Icons.Rounded.Air,
                        accent = colors.accent
                    ) {
                        SimpleLineChartView(
                            forecastList = filteredList,
                            graphs = graphs,
                            colors = colors,
                            lineColor = AndroidColor.parseColor("#00B4FF"),
                            label = stringResource(R.string.graph_wind_label),
                            yUnit = graphs.windUnitLabel,
                            isRainSnowAxis = false,
                            minZero = true,
                            showValues = showValues,
                            showYAxis = showYAxis,
                            valueExtractor = { _, item ->
                                AppPreference.getWind(graphs.windUnitPref, item.windSpeed).toFloat()
                            }
                        )
                    }
                }
            }

            // 3: Rain line
            if (graphs.visibleGraphs.contains(3)) {
                item(key = "chart_rain_line") {
                    GraphCardShell(
                        title = stringResource(R.string.label_rain),
                        unitBadge = graphs.rainSnowUnitLabel,
                        icon = Icons.Rounded.WaterDrop,
                        accent = colors.indigo
                    ) {
                        SimpleLineChartView(
                            forecastList = filteredList,
                            graphs = graphs,
                            colors = colors,
                            lineColor = AndroidColor.parseColor("#5B8CFF"),
                            label = stringResource(R.string.graph_rain_label),
                            yUnit = graphs.rainSnowUnitLabel,
                            isRainSnowAxis = true,
                            minZero = true,
                            showValues = showValues,
                            showYAxis = showYAxis,
                            valueExtractor = { _, item ->
                                AppPreference.getRainOrSnow(graphs.rainSnowUnitPref, item.rain).toFloat()
                            }
                        )
                    }
                }
            }

            // 4: Rain bar
            if (graphs.visibleGraphs.contains(4)) {
                item(key = "chart_rain_bar") {
                    GraphCardShell(
                        title = stringResource(R.string.forecast_settings_graph_rain_bar),
                        unitBadge = graphs.rainSnowUnitLabel,
                        icon = Icons.Rounded.BarChart,
                        accent = colors.indigo
                    ) {
                        SimpleBarChartView(
                            forecastList = filteredList,
                            graphs = graphs,
                            colors = colors,
                            barColor = AndroidColor.parseColor("#5B8CFF"),
                            label = stringResource(R.string.graph_rain_label),
                            showYAxis = showYAxis,
                            valueExtractor = { item ->
                                AppPreference.getRainOrSnow(graphs.rainSnowUnitPref, item.rain).toFloat()
                            }
                        )
                    }
                }
            }

            // 5: Snow line
            if (graphs.visibleGraphs.contains(5)) {
                item(key = "chart_snow_line") {
                    GraphCardShell(
                        title = stringResource(R.string.label_snow),
                        unitBadge = graphs.rainSnowUnitLabel,
                        icon = Icons.Rounded.AcUnit,
                        accent = colors.mint
                    ) {
                        SimpleLineChartView(
                            forecastList = filteredList,
                            graphs = graphs,
                            colors = colors,
                            lineColor = AndroidColor.parseColor("#00E5B8"),
                            label = stringResource(R.string.graph_snow_label),
                            yUnit = graphs.rainSnowUnitLabel,
                            isRainSnowAxis = true,
                            minZero = true,
                            showValues = showValues,
                            showYAxis = showYAxis,
                            valueExtractor = { _, item ->
                                AppPreference.getRainOrSnow(graphs.rainSnowUnitPref, item.snow).toFloat()
                            }
                        )
                    }
                }
            }

            // 6: Snow bar
            if (graphs.visibleGraphs.contains(6)) {
                item(key = "chart_snow_bar") {
                    GraphCardShell(
                        title = stringResource(R.string.forecast_settings_graph_snow_bar),
                        unitBadge = graphs.rainSnowUnitLabel,
                        icon = Icons.Rounded.AcUnit,
                        accent = colors.mint
                    ) {
                        SimpleBarChartView(
                            forecastList = filteredList,
                            graphs = graphs,
                            colors = colors,
                            barColor = AndroidColor.parseColor("#00E5B8"),
                            label = stringResource(R.string.graph_snow_label),
                            showYAxis = showYAxis,
                            valueExtractor = { item ->
                                AppPreference.getRainOrSnow(graphs.rainSnowUnitPref, item.snow).toFloat()
                            }
                        )
                    }
                }
            }

            // 7: Pressure
            if (graphs.visibleGraphs.contains(7)) {
                item(key = "chart_pressure") {
                    GraphCardShell(
                        title = stringResource(R.string.label_pressure),
                        unitBadge = graphs.pressureUnitLabel,
                        icon = Icons.Rounded.Speed,
                        accent = colors.mint
                    ) {
                        SimpleLineChartView(
                            forecastList = filteredList,
                            graphs = graphs,
                            colors = colors,
                            lineColor = AndroidColor.parseColor("#22C55E"),
                            label = stringResource(R.string.graph_pressure_label),
                            yUnit = graphs.pressureUnitLabel,
                            isRainSnowAxis = false,
                            minZero = false,
                            showValues = showValues,
                            showYAxis = showYAxis,
                            valueExtractor = { ctx, item ->
                                AppPreference.getPressureWithUnit(
                                    ctx, item.pressure, graphs.pressureUnitPref, graphs.locale
                                ).pressure.toFloat()
                            }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun buildCombinedLabel(graphs: GraphsScreenUiModel): String {
    val parts = mutableListOf<String>()
    if (graphs.combinedGraphValues.contains(0)) {
        parts.add("${stringResource(R.string.label_temperature)} (${graphs.temperatureUnitLabel})")
    }
    if (graphs.combinedGraphValues.contains(1)) {
        parts.add("${stringResource(R.string.graph_rain_label)}/${stringResource(R.string.graph_snow_label)} (${graphs.rainSnowUnitLabel})")
    }
    if (graphs.combinedGraphValues.contains(2)) {
        parts.add("${stringResource(R.string.label_wind)} (${graphs.windUnitLabel})")
    }
    if (graphs.combinedGraphValues.contains(3)) {
        parts.add("${stringResource(R.string.label_pressure)} (${graphs.pressureUnitLabel})")
    }
    return parts.joinToString(" · ")
}

@Composable
private fun GraphFilterPill(
    label: String,
    icon: ImageVector,
    selected: Boolean,
    onClick: () -> Unit
) {
    val colors = WeatherTheme.colors
    FilterChip(
        selected = selected,
        onClick = onClick,
        label = { Text(label, maxLines = 1, overflow = TextOverflow.Ellipsis) },
        leadingIcon = {
            Icon(
                imageVector = icon,
                contentDescription = null,
                modifier = Modifier.size(16.dp)
            )
        },
        colors = FilterChipDefaults.filterChipColors(
            containerColor = colors.card,
            labelColor = colors.textPrimary,
            iconColor = colors.accent,
            selectedContainerColor = colors.primary.copy(alpha = 0.22f),
            selectedLabelColor = colors.textPrimary,
            selectedLeadingIconColor = colors.accent
        ),
        border = FilterChipDefaults.filterChipBorder(
            enabled = true,
            selected = selected,
            borderColor = colors.border,
            selectedBorderColor = colors.accent.copy(alpha = 0.6f)
        )
    )
}

@Composable
private fun GraphCardShell(
    title: String,
    unitBadge: String,
    icon: ImageVector,
    accent: Color,
    subtitle: String? = null,
    borderColor: Color = WeatherTheme.colors.border,
    chartContent: @Composable () -> Unit
) {
    val colors = WeatherTheme.colors
    WeatherCard(borderColor = borderColor) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.weight(1f)
            ) {
                AccentIconBox(icon = icon, accent = accent, boxSize = 36.dp, iconSize = 18.dp)
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleMedium,
                        color = colors.textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (!subtitle.isNullOrBlank()) {
                        Text(
                            text = subtitle,
                            style = MaterialTheme.typography.labelMedium,
                            color = colors.textMuted,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
            Spacer(modifier = Modifier.width(8.dp))
            WeatherBadge(text = unitBadge, color = accent)
        }
        Spacer(modifier = Modifier.height(12.dp))
        chartContent()
    }
}

@Composable
private fun CombinedChartView(
    graphs: GraphsScreenUiModel,
    colors: WeatherColors
) {
    val gridColors = remember(colors.chartGridMain, colors.chartGridSecondary) {
        AppPreference.GraphGridColors(colors.chartGridMain, colors.chartGridSecondary)
    }
    AndroidView(
        modifier = Modifier
            .fillMaxWidth()
            .height(245.dp),
        factory = { ctx ->
            CombinedChart(ctx).apply {
                setAxisCount(3)
                init()
            }
        },
        update = { chart ->
            chart.setBackgroundColor(colors.chartCardBg)
            GraphUtils.generateCombinedGraph(
                chart.context,
                chart,
                graphs.combinedGraphValues,
                graphs.forecastList,
                graphs.locale,
                null,
                8,
                2,
                colors.chartText,
                colors.chartCardBg,
                gridColors,
                true,
                graphs.temperatureUnitPref,
                graphs.pressureUnitPref,
                graphs.rainSnowUnitPref,
                graphs.windUnitPref
            )
            chart.setBackgroundColor(colors.chartCardBg)
            chart.invalidate()
        }
    )
}

@Composable
private fun SimpleLineChartView(
    forecastList: List<DetailedWeatherForecast>,
    graphs: GraphsScreenUiModel,
    colors: WeatherColors,
    lineColor: Int,
    label: String,
    yUnit: String,
    isRainSnowAxis: Boolean,
    minZero: Boolean,
    showValues: Boolean,
    showYAxis: Boolean,
    valueExtractor: (android.content.Context, DetailedWeatherForecast) -> Float
) {
    val gridColors = remember(colors.chartGridMain, colors.chartGridSecondary) {
        AppPreference.GraphGridColors(colors.chartGridMain, colors.chartGridSecondary)
    }
    AndroidView(
        modifier = Modifier
            .fillMaxWidth()
            .height(210.dp),
        factory = { ctx -> LineChart(ctx).apply { init() } },
        update = { chart ->
            val ctx = chart.context
            chart.clear()
            chart.description = Description().apply { text = "" }
            chart.setDrawGridBackground(false)
            chart.setTouchEnabled(true)
            chart.isDragEnabled = true
            chart.maxHighlightDistance = 300f
            chart.setPinchZoom(true)
            chart.legend.isEnabled = false
            chart.setBackgroundColor(colors.chartCardBg)

            GraphUtils.setupXAxis(chart, forecastList, colors.chartText, null, gridColors, graphs.locale)

            val yLeft = chart.axisLeft
            yLeft.isEnabled = showYAxis
            yLeft.setPosition(YAxis.YAxisLabelPosition.OUTSIDE_CHART)
            yLeft.setDrawAxisLine(false)
            yLeft.setDrawGridLines(true)
            yLeft.enableGridDashedLine(6f, 10f, 0f)
            yLeft.textColor = colors.chartText
            yLeft.gridColor = colors.chartGridMain
            yLeft.xOffset = 12f
            if (minZero) {
                yLeft.axisMinimum = 0f
            } else {
                yLeft.resetAxisMinimum()
            }
            yLeft.valueFormatter = if (isRainSnowAxis) {
                RainSnowYAxisValueFormatter(ctx, graphs.locale)
            } else {
                YAxisValueFormatter(graphs.locale, 2, yUnit)
            }
            chart.axisRight.isEnabled = false

            val entries = forecastList.map { item ->
                Entry(item.dateTime.toFloat(), valueExtractor(ctx, item))
            }
            val dataSet = LineDataSet(entries, label).apply {
                mode = if (entries.size >= 3) LineDataSet.Mode.CUBIC_BEZIER else LineDataSet.Mode.LINEAR
                cubicIntensity = 0.16f
                setDrawCircles(false)
                lineWidth = 2.4f
                setDrawValues(showValues)
                valueTextSize = 11f
                color = lineColor
                isHighlightEnabled = false
                valueFormatter = CustomValueFormatter(graphs.locale)
                valueTextColor = colors.chartText
                setDrawFilled(true)
                fillColor = lineColor
                fillAlpha = if (colors.isDark) 36 else 28
            }
            chart.data = LineData(dataSet)
            chart.invalidate()
        }
    )
}

@Composable
private fun SimpleBarChartView(
    forecastList: List<DetailedWeatherForecast>,
    graphs: GraphsScreenUiModel,
    colors: WeatherColors,
    barColor: Int,
    label: String,
    showYAxis: Boolean,
    valueExtractor: (DetailedWeatherForecast) -> Float
) {
    val gridColors = remember(colors.chartGridMain, colors.chartGridSecondary) {
        AppPreference.GraphGridColors(colors.chartGridMain, colors.chartGridSecondary)
    }
    AndroidView(
        modifier = Modifier
            .fillMaxWidth()
            .height(210.dp),
        factory = { ctx -> BarChart(ctx).apply { init() } },
        update = { chart ->
            val ctx = chart.context
            chart.clear()
            chart.description = Description().apply { text = "" }
            chart.setDrawGridBackground(false)
            chart.setTouchEnabled(true)
            chart.isDragEnabled = true
            chart.maxHighlightDistance = 300f
            chart.setPinchZoom(true)
            chart.legend.isEnabled = false
            chart.setBackgroundColor(colors.chartCardBg)

            GraphUtils.setupXAxis(chart, forecastList, colors.chartText, null, gridColors, graphs.locale)

            val yLeft = chart.axisLeft
            yLeft.isEnabled = showYAxis
            yLeft.setPosition(YAxis.YAxisLabelPosition.OUTSIDE_CHART)
            yLeft.setDrawAxisLine(false)
            yLeft.setDrawGridLines(true)
            yLeft.axisMinimum = 0f
            yLeft.enableGridDashedLine(6f, 10f, 0f)
            yLeft.textColor = colors.chartText
            yLeft.gridColor = colors.chartGridMain
            yLeft.xOffset = 12f
            yLeft.valueFormatter = RainSnowYAxisValueFormatter(ctx, graphs.locale)
            chart.axisRight.isEnabled = false

            val entries = forecastList.map { item ->
                BarEntry(item.dateTime.toFloat(), valueExtractor(item))
            }
            val dataSet = BarDataSet(entries, label).apply {
                setDrawValues(false)
                color = barColor
                isHighlightEnabled = false
                valueTextColor = colors.chartText
            }
            val data = BarData(dataSet).apply { barWidth = 8000f }
            chart.data = data
            chart.invalidate()
        }
    )
}

@Composable
private fun VisibleGraphsDialog(
    currentVisible: Set<Int>,
    onDismiss: () -> Unit,
    onConfirm: (Set<Int>) -> Unit
) {
    val colors = WeatherTheme.colors
    val labels = stringArrayResource(R.array.pref_graphs)
    var selected by remember(currentVisible) { mutableStateOf(currentVisible) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = colors.surface,
        title = { Text(stringResource(R.string.forecast_settings_visible_graphs), color = colors.textPrimary) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                labels.forEachIndexed { idx, label ->
                    val checked = selected.contains(idx)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .clickable {
                                selected = if (checked) selected - idx else selected + idx
                            }
                            .padding(vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Checkbox(
                            checked = checked,
                            onCheckedChange = { isChecked ->
                                selected = if (isChecked) selected + idx else selected - idx
                            },
                            colors = CheckboxDefaults.colors(
                                checkedColor = colors.primary,
                                uncheckedColor = colors.textMuted
                            )
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(label, style = MaterialTheme.typography.bodyMedium, color = colors.textPrimary)
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { onConfirm(selected) }) {
                Text(stringResource(R.string.ok), color = colors.accent, fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.cancel), color = colors.textMuted)
            }
        }
    )
}

@Composable
private fun CombinedGraphValuesDialog(
    currentValues: Set<Int>,
    onDismiss: () -> Unit,
    onConfirm: (Set<Int>) -> Unit
) {
    val colors = WeatherTheme.colors
    var tempChecked by remember(currentValues) { mutableStateOf(currentValues.contains(0)) }
    var rainChecked by remember(currentValues) { mutableStateOf(currentValues.contains(1)) }
    var windChecked by remember(currentValues) { mutableStateOf(currentValues.contains(2)) }
    var pressureChecked by remember(currentValues) { mutableStateOf(currentValues.contains(3)) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = colors.surface,
        title = { Text(stringResource(R.string.forecast_settings_combined_values), color = colors.textPrimary) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                CombinedToggleRow(
                    label = stringResource(R.string.forecast_settings_graph_combined_temperature),
                    checked = tempChecked,
                    enabled = true,
                    onCheckedChange = { tempChecked = it }
                )
                CombinedToggleRow(
                    label = stringResource(R.string.forecast_settings_graph_combined_rain_snow),
                    checked = rainChecked,
                    enabled = true,
                    onCheckedChange = { rainChecked = it }
                )
                CombinedToggleRow(
                    label = stringResource(R.string.forecast_settings_graph_combined_wind),
                    checked = windChecked,
                    enabled = !pressureChecked,
                    onCheckedChange = { windChecked = it }
                )
                CombinedToggleRow(
                    label = stringResource(R.string.forecast_settings_graph_combined_pressure),
                    checked = pressureChecked,
                    enabled = !windChecked,
                    onCheckedChange = { pressureChecked = it }
                )
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    val result = HashSet<Int>()
                    if (tempChecked) result.add(0)
                    if (rainChecked) result.add(1)
                    if (windChecked) result.add(2)
                    if (pressureChecked) result.add(3)
                    onConfirm(result)
                }
            ) {
                Text(stringResource(R.string.ok), color = colors.accent, fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.cancel), color = colors.textMuted)
            }
        }
    )
}

@Composable
private fun CombinedToggleRow(
    label: String,
    checked: Boolean,
    enabled: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    val colors = WeatherTheme.colors
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = if (enabled) colors.textPrimary else colors.textMuted.copy(alpha = 0.5f)
        )
        Switch(
            checked = checked,
            enabled = enabled,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = Color.White,
                checkedTrackColor = colors.primary
            )
        )
    }
}

@Composable
private fun PastDaysDialog(
    currentDays: Int,
    onDismiss: () -> Unit,
    onSelect: (Int) -> Unit
) {
    val colors = WeatherTheme.colors
    val entries = stringArrayResource(R.array.graph_past_days_entries)
    val values = stringArrayResource(R.array.graph_past_days_values)

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = colors.surface,
        title = { Text(stringResource(R.string.graph_past_days_title), color = colors.textPrimary) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                entries.forEachIndexed { idx, label ->
                    val intVal = values.getOrNull(idx)?.toIntOrNull() ?: 1
                    val selected = intVal == currentDays
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .clickable { onSelect(intVal) }
                            .padding(vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        RadioButton(
                            selected = selected,
                            onClick = { onSelect(intVal) },
                            colors = RadioButtonDefaults.colors(
                                selectedColor = colors.accent,
                                unselectedColor = colors.textMuted
                            )
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(label, style = MaterialTheme.typography.bodyMedium, color = colors.textPrimary)
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.cancel), color = colors.textMuted)
            }
        }
    )
}
