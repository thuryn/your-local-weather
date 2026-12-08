package org.thosp.yourlocalweather.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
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
import androidx.compose.ui.platform.LocalDensity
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

internal enum class ForecastColumn(
    val id: Int,
    val baseMinWidthDp: Float,
    val align: TextAlign = TextAlign.Start,
    val scaleWithFont: Boolean = true,
    val flexible: Boolean = false
) {
    TIME(id = 1, baseMinWidthDp = 58f, align = TextAlign.Start),
    ICON(id = 2, baseMinWidthDp = 30f, align = TextAlign.Center, scaleWithFont = false),
    TEMPERATURE(id = 4, baseMinWidthDp = 58f, align = TextAlign.End),
    APPARENT_TEMP(id = 5, baseMinWidthDp = 48f, align = TextAlign.End),
    DESCRIPTION(id = 3, baseMinWidthDp = 104f, align = TextAlign.Start, flexible = true),
    WIND(id = 6, baseMinWidthDp = 46f, align = TextAlign.End),
    WIND_DIR(id = 7, baseMinWidthDp = 44f, align = TextAlign.Center),
    RAIN_SNOW(id = 8, baseMinWidthDp = 50f, align = TextAlign.End),
    HUMIDITY(id = 9, baseMinWidthDp = 42f, align = TextAlign.End),
    PRESSURE(id = 10, baseMinWidthDp = 56f, align = TextAlign.End);

    fun minWidthDp(fontScale: Float): Float {
        val scale = if (scaleWithFont) fontScale.coerceAtLeast(1f) else 1f
        return baseMinWidthDp * scale
    }
}

internal fun partitionForecastColumns(
    visibleColumnIds: Set<Int>,
    availableWidthDp: Float,
    colSpacingDp: Float = 6f,
    overflowIndentDp: Float = 10f,
    fontScale: Float = 1f
): List<List<ForecastColumn>> {
    val active = ForecastColumn.entries.filter { visibleColumnIds.contains(it.id) }
    if (active.isEmpty()) return emptyList()

    val rows = mutableListOf<List<ForecastColumn>>()
    var currentRow = mutableListOf<ForecastColumn>()
    var usedWidth = 0f

    for (col in active) {
        val rowMaxWidth = if (rows.isEmpty()) {
            availableWidthDp
        } else {
            (availableWidthDp - overflowIndentDp).coerceAtLeast(1f)
        }
        val colWidth = col.minWidthDp(fontScale)
        val needed = if (currentRow.isEmpty()) colWidth else usedWidth + colSpacingDp + colWidth

        if (currentRow.isNotEmpty() && needed > rowMaxWidth) {
            rows.add(currentRow)
            currentRow = mutableListOf(col)
            usedWidth = colWidth
        } else {
            currentRow.add(col)
            usedWidth = needed
        }
    }
    if (currentRow.isNotEmpty()) {
        rows.add(currentRow)
    }
    return rows
}

@Composable
private fun ForecastHoursTable(
    hours: List<ForecastHourRowUiModel>,
    forecast: ForecastScreenUiModel
) {
    val colors = WeatherTheme.colors
    val cols = forecast.visibleColumns
    val fontScale = LocalDensity.current.fontScale.coerceAtLeast(1f)
    val colSpacing = 6.dp
    val overflowIndent = 10.dp

    Surface(
        color = colors.insetBg,
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, colors.border)
    ) {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 8.dp)
        ) {
            val tableMaxWidth = maxWidth
            val columnRows = remember(cols, tableMaxWidth, fontScale) {
                partitionForecastColumns(
                    visibleColumnIds = cols,
                    availableWidthDp = tableMaxWidth.value,
                    colSpacingDp = colSpacing.value,
                    overflowIndentDp = overflowIndent.value,
                    fontScale = fontScale
                )
            }
            val isMultiRow = columnRows.size > 1

            Column(modifier = Modifier.fillMaxWidth()) {
                // Header block (1 row if everything fits, 2+ aligned rows when wrapped)
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 6.dp),
                    verticalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    columnRows.forEachIndexed { rowIndex, rowCols ->
                        val rowMaxWidth = if (rowIndex == 0) tableMaxWidth else (tableMaxWidth - overflowIndent).coerceAtLeast(1.dp)
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            if (rowIndex > 0) {
                                Spacer(modifier = Modifier.width(overflowIndent))
                            }
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(colSpacing),
                                modifier = Modifier.weight(1f)
                            ) {
                                rowCols.forEachIndexed { colIndex, col ->
                                    val cellModifier = if (col.flexible) {
                                        Modifier.weight(1f)
                                    } else {
                                        Modifier.width(col.minWidthDp(fontScale).dp.coerceAtMost(rowMaxWidth))
                                    }
                                    val align = effectiveColumnAlign(col, rowIndex, colIndex)
                                    HeaderCell(
                                        text = forecastColumnHeader(col, forecast),
                                        align = align,
                                        isSecondaryRow = rowIndex > 0,
                                        modifier = cellModifier
                                    )
                                }
                            }
                        }
                    }
                }

                HorizontalDivider(color = colors.border)

                hours.forEachIndexed { index, row ->
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = if (isMultiRow) 7.dp else 8.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        columnRows.forEachIndexed { rowIndex, rowCols ->
                            val rowMaxWidth = if (rowIndex == 0) tableMaxWidth else (tableMaxWidth - overflowIndent).coerceAtLeast(1.dp)
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                if (rowIndex > 0) {
                                    Box(
                                        modifier = Modifier
                                            .width(2.dp)
                                            .height(14.dp)
                                            .clip(RoundedCornerShape(1.dp))
                                            .background(colors.primary.copy(alpha = 0.45f))
                                    )
                                    Spacer(modifier = Modifier.width(overflowIndent - 2.dp))
                                }
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(colSpacing),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    rowCols.forEachIndexed { colIndex, col ->
                                        val cellModifier = if (col.flexible) {
                                            Modifier.weight(1f)
                                        } else {
                                            Modifier.width(col.minWidthDp(fontScale).dp.coerceAtMost(rowMaxWidth))
                                        }
                                        val align = effectiveColumnAlign(col, rowIndex, colIndex)
                                        ForecastDataCell(
                                            col = col,
                                            row = row,
                                            forecast = forecast,
                                            align = align,
                                            modifier = cellModifier
                                        )
                                    }
                                }
                            }
                        }
                    }
                    if (index < hours.lastIndex) {
                        HorizontalDivider(
                            color = colors.border.copy(alpha = if (isMultiRow) 0.6f else 0.45f)
                        )
                    }
                }
            }
        }
    }
}

private fun effectiveColumnAlign(col: ForecastColumn, rowIndex: Int, colIndex: Int): TextAlign {
    return if (rowIndex > 0 && colIndex == 0 && col.align == TextAlign.End) {
        TextAlign.Start
    } else {
        col.align
    }
}

@Composable
private fun forecastColumnHeader(col: ForecastColumn, forecast: ForecastScreenUiModel): String {
    return when (col) {
        ForecastColumn.TIME -> stringResource(R.string.pref_title_tts_time)
        ForecastColumn.ICON -> stringResource(R.string.forecast_settings_column_icon)
        ForecastColumn.TEMPERATURE -> forecast.tempUnit
        ForecastColumn.APPARENT_TEMP -> "~${forecast.tempUnit}"
        ForecastColumn.DESCRIPTION -> stringResource(R.string.forecast_settings_column_description)
        ForecastColumn.WIND -> forecast.windUnit
        ForecastColumn.WIND_DIR -> stringResource(R.string.forecast_column_wind_direction_unit)
        ForecastColumn.RAIN_SNOW -> forecast.rainSnowUnit
        ForecastColumn.HUMIDITY -> "%"
        ForecastColumn.PRESSURE -> forecast.pressureUnit
    }
}

@Composable
private fun ForecastDataCell(
    col: ForecastColumn,
    row: ForecastHourRowUiModel,
    forecast: ForecastScreenUiModel,
    align: TextAlign,
    modifier: Modifier
) {
    val colors = WeatherTheme.colors
    when (col) {
        ForecastColumn.TIME -> Text(
            text = row.timeText,
            style = MaterialTheme.typography.labelMedium,
            color = colors.textPrimary,
            fontWeight = FontWeight.SemiBold,
            textAlign = align,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = modifier
        )
        ForecastColumn.ICON -> Box(
            modifier = modifier,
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
        ForecastColumn.TEMPERATURE -> {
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
                textAlign = align,
                maxLines = 1,
                modifier = modifier
            )
        }
        ForecastColumn.APPARENT_TEMP -> Text(
            text = row.apparentTemperatureText,
            style = MaterialTheme.typography.labelMedium,
            color = colors.textMuted,
            textAlign = align,
            maxLines = 1,
            modifier = modifier
        )
        ForecastColumn.DESCRIPTION -> Text(
            text = row.description,
            style = MaterialTheme.typography.labelMedium,
            color = colors.textPrimary,
            textAlign = align,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = modifier
        )
        ForecastColumn.WIND -> Text(
            text = row.windText,
            style = MaterialTheme.typography.labelMedium,
            color = colors.textPrimary,
            textAlign = align,
            maxLines = 1,
            modifier = modifier
        )
        ForecastColumn.WIND_DIR -> Text(
            text = row.windDirectionText,
            style = MaterialTheme.typography.labelMedium,
            color = colors.accent,
            textAlign = align,
            maxLines = 1,
            modifier = modifier
        )
        ForecastColumn.RAIN_SNOW -> Text(
            text = row.rainSnowText.ifBlank { "—" },
            style = MaterialTheme.typography.labelMedium,
            color = if (row.rainSnowText.isNotBlank()) colors.indigo else colors.textMuted,
            fontWeight = if (row.rainSnowText.isNotBlank()) FontWeight.SemiBold else FontWeight.Normal,
            textAlign = align,
            maxLines = 1,
            modifier = modifier
        )
        ForecastColumn.HUMIDITY -> Text(
            text = row.humidityText,
            style = MaterialTheme.typography.labelMedium,
            color = colors.textPrimary,
            textAlign = align,
            maxLines = 1,
            modifier = modifier
        )
        ForecastColumn.PRESSURE -> Text(
            text = row.pressureText,
            style = MaterialTheme.typography.labelMedium,
            color = colors.textMuted,
            textAlign = align,
            maxLines = 1,
            modifier = modifier
        )
    }
}

@Composable
private fun HeaderCell(
    text: String,
    align: TextAlign = TextAlign.Start,
    isSecondaryRow: Boolean = false,
    modifier: Modifier = Modifier
) {
    val colors = WeatherTheme.colors
    Text(
        text = text,
        style = MaterialTheme.typography.labelMedium,
        color = if (isSecondaryRow) colors.textMuted.copy(alpha = 0.85f) else colors.textMuted,
        fontWeight = FontWeight.SemiBold,
        textAlign = align,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = modifier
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
