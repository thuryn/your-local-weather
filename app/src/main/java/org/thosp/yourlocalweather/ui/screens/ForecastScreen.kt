package org.thosp.yourlocalweather.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.rounded.UnfoldLess
import androidx.compose.material.icons.rounded.ViewColumn
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import org.thosp.yourlocalweather.R
import org.thosp.yourlocalweather.ui.components.ForecastWeatherGraphic
import org.thosp.yourlocalweather.ui.components.WeatherBadge
import org.thosp.yourlocalweather.ui.components.WeatherCard
import org.thosp.yourlocalweather.ui.state.ForecastDayGroupUiModel
import org.thosp.yourlocalweather.ui.state.ForecastHourRowUiModel
import org.thosp.yourlocalweather.ui.state.ForecastScreenUiModel
import org.thosp.yourlocalweather.ui.theme.WeatherTheme

@Composable
fun ForecastScreen(
    forecast: ForecastScreenUiModel?,
    canSwitchLocations: Boolean,
    showColumnsDialogExternal: Boolean,
    onDismissColumnsDialogExternal: () -> Unit,
    onSwitchLocation: () -> Unit,
    onRefreshForecast: () -> Unit,
    onToggleMinMaxOnly: (Boolean) -> Unit,
    onSaveVisibleColumns: (Set<Int>) -> Unit
) {
    val colors = WeatherTheme.colors
    var expandedDays by remember { mutableStateOf(setOf<Int>()) }
    var showColumnsDialogLocal by remember { mutableStateOf(false) }
    val showColumnsDialog = showColumnsDialogLocal || showColumnsDialogExternal

    if (showColumnsDialog && forecast != null) {
        ForecastColumnsDialog(
            currentVisibleColumns = forecast.visibleColumns,
            onDismiss = {
                showColumnsDialogLocal = false
                onDismissColumnsDialogExternal()
            },
            onConfirm = { newCols ->
                showColumnsDialogLocal = false
                onDismissColumnsDialogExternal()
                onSaveVisibleColumns(newCols)
            }
        )
    }

    val listState = rememberLazyListState()
    LaunchedEffect(forecast?.cityAndCountry, forecast?.todayIndex, forecast?.days?.size) {
        if (forecast != null && forecast.days.isNotEmpty() && forecast.todayIndex in forecast.days.indices) {
            // Offset +1 accounts for the top filter strip item
            listState.scrollToItem((forecast.todayIndex + 1).coerceAtMost(forecast.days.size))
        }
    }

    LazyColumn(
        state = listState,
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item(key = "forecast_controls") {
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (canSwitchLocations) {
                    item {
                        FilterChip(
                            selected = false,
                            onClick = onSwitchLocation,
                            label = {
                                Text(
                                    text = forecast?.cityAndCountry?.ifBlank { stringResource(R.string.label_tap_to_switch_location) }
                                        ?: stringResource(R.string.label_tap_to_switch_location),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            },
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Rounded.SwapHoriz,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                            },
                            colors = FilterChipDefaults.filterChipColors(
                                containerColor = colors.card,
                                labelColor = colors.textPrimary,
                                iconColor = colors.accent
                            ),
                            border = FilterChipDefaults.filterChipBorder(
                                enabled = true,
                                selected = false,
                                borderColor = colors.border
                            )
                        )
                    }
                }
                item {
                    val isMinMax = forecast?.showMinMaxOnly == true
                    FilterChip(
                        selected = isMinMax,
                        onClick = { onToggleMinMaxOnly(!isMinMax) },
                        label = { Text(stringResource(R.string.menu_forecast_min_max_settings)) },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Rounded.UnfoldLess,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                        },
                        colors = FilterChipDefaults.filterChipColors(
                            containerColor = colors.card,
                            labelColor = colors.textMuted,
                            iconColor = colors.textMuted,
                            selectedContainerColor = colors.primary.copy(alpha = 0.22f),
                            selectedLabelColor = colors.textPrimary,
                            selectedLeadingIconColor = colors.accent
                        ),
                        border = FilterChipDefaults.filterChipBorder(
                            enabled = true,
                            selected = isMinMax,
                            borderColor = colors.border,
                            selectedBorderColor = colors.accent.copy(alpha = 0.6f)
                        )
                    )
                }
                item {
                    FilterChip(
                        selected = false,
                        onClick = { showColumnsDialogLocal = true },
                        label = { Text(stringResource(R.string.menu_forecast_column_settings)) },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Rounded.ViewColumn,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                        },
                        colors = FilterChipDefaults.filterChipColors(
                            containerColor = colors.card,
                            labelColor = colors.textPrimary,
                            iconColor = colors.accent
                        ),
                        border = FilterChipDefaults.filterChipBorder(
                            enabled = true,
                            selected = false,
                            borderColor = colors.border
                        )
                    )
                }
            }
        }

        if (forecast == null || !forecast.hasRecord || forecast.days.isEmpty()) {
            item(key = "forecast_empty") {
                WeatherCard {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.CalendarMonth,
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
                            onClick = onRefreshForecast,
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
            items(forecast.days, key = { it.dayKey }) { day ->
                val isExpanded = !forecast.showMinMaxOnly || expandedDays.contains(day.dayKey)
                ForecastDayCard(
                    day = day,
                    forecast = forecast,
                    isCompactMode = forecast.showMinMaxOnly,
                    isExpanded = isExpanded,
                    onToggleExpand = {
                        expandedDays = if (expandedDays.contains(day.dayKey)) {
                            expandedDays - day.dayKey
                        } else {
                            expandedDays + day.dayKey
                        }
                    }
                )
            }
        }
    }
}

@Composable
private fun ForecastDayCard(
    day: ForecastDayGroupUiModel,
    forecast: ForecastScreenUiModel,
    isCompactMode: Boolean,
    isExpanded: Boolean,
    onToggleExpand: () -> Unit
) {
    val colors = WeatherTheme.colors
    WeatherCard(
        borderColor = if (day.isToday) colors.primary.copy(alpha = 0.55f) else colors.border,
        contentPadding = PaddingValues(14.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .then(if (isCompactMode) Modifier.clickable(onClick = onToggleExpand) else Modifier)
                .padding(vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.weight(1f)
            ) {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(CircleShape)
                        .background(colors.insetBg)
                        .border(1.dp, colors.border, CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    ForecastWeatherGraphic(
                        weatherId = day.mainWeatherId,
                        maxTemp = day.maxTempRaw,
                        maxWind = day.maxWindRaw,
                        fontBasedIconSet = forecast.fontBasedIconSet,
                        size = 30.dp,
                        iconTint = colors.textPrimary
                    )
                }

                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = day.dateHeader,
                            style = MaterialTheme.typography.titleMedium,
                            color = colors.textPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                        if (day.isToday) {
                            WeatherBadge(
                                text = stringResource(R.string.today),
                                color = colors.accent
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.width(8.dp))

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Surface(
                    color = colors.insetBg,
                    shape = RoundedCornerShape(50),
                    border = BorderStroke(1.dp, colors.border)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = day.minTempText,
                            style = MaterialTheme.typography.labelMedium,
                            color = colors.accent,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "/",
                            style = MaterialTheme.typography.labelMedium,
                            color = colors.textMuted
                        )
                        Text(
                            text = day.maxTempText,
                            style = MaterialTheme.typography.labelMedium,
                            color = colors.coral,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }

                if (isCompactMode) {
                    Icon(
                        imageVector = if (isExpanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                        contentDescription = null,
                        tint = colors.textMuted,
                        modifier = Modifier.size(22.dp)
                    )
                }
            }
        }

        AnimatedVisibility(visible = isExpanded) {
            Column {
                Spacer(modifier = Modifier.height(12.dp))
                ForecastHoursTable(
                    hours = day.hours,
                    forecast = forecast
                )
            }
        }
    }
}

@Composable
private fun ForecastHoursTable(
    hours: List<ForecastHourRowUiModel>,
    forecast: ForecastScreenUiModel
) {
    val colors = WeatherTheme.colors
    val cols = forecast.visibleColumns
    val hScroll = rememberScrollState()

    Surface(
        color = colors.insetBg,
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, colors.border)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(hScroll)
                .padding(horizontal = 10.dp, vertical = 8.dp)
        ) {
            // Header row
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.padding(bottom = 6.dp)
            ) {
                if (cols.contains(1)) {
                    HeaderCell(text = stringResource(R.string.pref_title_tts_time), width = 56.dp)
                }
                if (cols.contains(2)) {
                    HeaderCell(text = stringResource(R.string.forecast_settings_column_icon), width = 34.dp, align = TextAlign.Center)
                }
                if (cols.contains(4)) {
                    HeaderCell(text = forecast.tempUnit, width = 58.dp, align = TextAlign.End)
                }
                if (cols.contains(5)) {
                    HeaderCell(text = "~${forecast.tempUnit}", width = 54.dp, align = TextAlign.End)
                }
                if (cols.contains(3)) {
                    HeaderCell(text = stringResource(R.string.forecast_settings_column_description), width = 132.dp)
                }
                if (cols.contains(6)) {
                    HeaderCell(text = forecast.windUnit, width = 54.dp, align = TextAlign.End)
                }
                if (cols.contains(7)) {
                    HeaderCell(text = stringResource(R.string.forecast_column_wind_direction_unit), width = 46.dp, align = TextAlign.Center)
                }
                if (cols.contains(8)) {
                    HeaderCell(text = forecast.rainSnowUnit, width = 56.dp, align = TextAlign.End)
                }
                if (cols.contains(9)) {
                    HeaderCell(text = "%", width = 44.dp, align = TextAlign.End)
                }
                if (cols.contains(10)) {
                    HeaderCell(text = forecast.pressureUnit, width = 62.dp, align = TextAlign.End)
                }
            }

            HorizontalDivider(color = colors.border)

            hours.forEachIndexed { index, row ->
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.padding(vertical = 8.dp)
                ) {
                    if (cols.contains(1)) {
                        Text(
                            text = row.timeText,
                            style = MaterialTheme.typography.labelMedium,
                            color = colors.textPrimary,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            modifier = Modifier.width(56.dp)
                        )
                    }
                    if (cols.contains(2)) {
                        Box(
                            modifier = Modifier.width(34.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            ForecastWeatherGraphic(
                                weatherId = row.weatherId,
                                maxTemp = row.tempRaw,
                                maxWind = row.windRaw,
                                fontBasedIconSet = forecast.fontBasedIconSet,
                                size = 24.dp,
                                iconTint = colors.textPrimary
                            )
                        }
                    }
                    if (cols.contains(4)) {
                        val tempColor = when {
                            row.isMax -> colors.coral
                            row.isMin -> colors.accent
                            else -> colors.textPrimary
                        }
                        Text(
                            text = row.temperatureText,
                            style = MaterialTheme.typography.bodyMedium,
                            color = tempColor,
                            fontWeight = FontWeight.Bold,
                            textAlign = TextAlign.End,
                            maxLines = 1,
                            modifier = Modifier.width(58.dp)
                        )
                    }
                    if (cols.contains(5)) {
                        Text(
                            text = row.apparentTemperatureText,
                            style = MaterialTheme.typography.labelMedium,
                            color = colors.textMuted,
                            textAlign = TextAlign.End,
                            maxLines = 1,
                            modifier = Modifier.width(54.dp)
                        )
                    }
                    if (cols.contains(3)) {
                        Text(
                            text = row.description,
                            style = MaterialTheme.typography.labelMedium,
                            color = colors.textPrimary,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.width(132.dp)
                        )
                    }
                    if (cols.contains(6)) {
                        Text(
                            text = row.windText,
                            style = MaterialTheme.typography.labelMedium,
                            color = colors.textPrimary,
                            textAlign = TextAlign.End,
                            maxLines = 1,
                            modifier = Modifier.width(54.dp)
                        )
                    }
                    if (cols.contains(7)) {
                        Text(
                            text = row.windDirectionText,
                            style = MaterialTheme.typography.labelMedium,
                            color = colors.accent,
                            textAlign = TextAlign.Center,
                            maxLines = 1,
                            modifier = Modifier.width(46.dp)
                        )
                    }
                    if (cols.contains(8)) {
                        Text(
                            text = row.rainSnowText.ifBlank { "—" },
                            style = MaterialTheme.typography.labelMedium,
                            color = if (row.rainSnowText.isNotBlank()) colors.indigo else colors.textMuted,
                            fontWeight = if (row.rainSnowText.isNotBlank()) FontWeight.SemiBold else FontWeight.Normal,
                            textAlign = TextAlign.End,
                            maxLines = 1,
                            modifier = Modifier.width(56.dp)
                        )
                    }
                    if (cols.contains(9)) {
                        Text(
                            text = row.humidityText,
                            style = MaterialTheme.typography.labelMedium,
                            color = colors.textPrimary,
                            textAlign = TextAlign.End,
                            maxLines = 1,
                            modifier = Modifier.width(44.dp)
                        )
                    }
                    if (cols.contains(10)) {
                        Text(
                            text = row.pressureText,
                            style = MaterialTheme.typography.labelMedium,
                            color = colors.textMuted,
                            textAlign = TextAlign.End,
                            maxLines = 1,
                            modifier = Modifier.width(62.dp)
                        )
                    }
                }
                if (index < hours.lastIndex) {
                    HorizontalDivider(color = colors.border.copy(alpha = 0.45f))
                }
            }
        }
    }
}

@Composable
private fun HeaderCell(
    text: String,
    width: androidx.compose.ui.unit.Dp,
    align: TextAlign = TextAlign.Start
) {
    val colors = WeatherTheme.colors
    Text(
        text = text,
        style = MaterialTheme.typography.labelMedium,
        color = colors.textMuted,
        fontWeight = FontWeight.SemiBold,
        textAlign = align,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = Modifier.width(width)
    )
}

@Composable
private fun ForecastColumnsDialog(
    currentVisibleColumns: Set<Int>,
    onDismiss: () -> Unit,
    onConfirm: (Set<Int>) -> Unit
) {
    val colors = WeatherTheme.colors
    val labels = stringArrayResource(R.array.pref_forecast_columns)
    var selected by remember(currentVisibleColumns) {
        mutableStateOf(currentVisibleColumns.filter { it >= 2 }.map { it - 2 }.toSet())
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = colors.surface,
        title = {
            Text(
                text = stringResource(R.string.forecast_settings_columns),
                color = colors.textPrimary
            )
        },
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
                        Text(
                            text = label,
                            style = MaterialTheme.typography.bodyMedium,
                            color = colors.textPrimary
                        )
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    val result = HashSet<Int>()
                    result.add(1) // Time column always included
                    selected.forEach { result.add(it + 2) }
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
