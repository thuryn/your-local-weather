package org.thosp.yourlocalweather.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AddLocationAlt
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.LocationCity
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.MyLocation
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import org.thosp.yourlocalweather.R
import org.thosp.yourlocalweather.model.Location
import org.thosp.yourlocalweather.ui.components.AccentIconBox
import org.thosp.yourlocalweather.ui.components.SectionHeader
import org.thosp.yourlocalweather.ui.components.WeatherBadge
import org.thosp.yourlocalweather.ui.components.WeatherCard
import org.thosp.yourlocalweather.ui.components.WeatherConditionGraphic
import org.thosp.yourlocalweather.ui.state.LocationCardUiModel
import org.thosp.yourlocalweather.ui.state.WeatherAppUiState
import org.thosp.yourlocalweather.ui.theme.WeatherTheme

@Composable
fun LocationsScreen(
    uiState: WeatherAppUiState,
    onSelectLocation: (Location) -> Unit,
    onToggleAutoLocation: (Location) -> Unit,
    onDeleteLocation: (Location) -> Unit,
    onAddLocation: () -> Unit
) {
    val colors = WeatherTheme.colors
    var pendingDeleteLocation by remember { mutableStateOf<LocationCardUiModel?>(null) }

    if (pendingDeleteLocation != null) {
        val target = pendingDeleteLocation!!
        AlertDialog(
            onDismissRequest = { pendingDeleteLocation = null },
            containerColor = colors.surface,
            title = {
                Text(
                    text = stringResource(R.string.label_delete_location_confirm),
                    color = colors.textPrimary
                )
            },
            text = {
                Text(
                    text = target.addressLine.ifBlank { target.displayTitle },
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.textMuted
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        onDeleteLocation(target.location)
                        pendingDeleteLocation = null
                    }
                ) {
                    Text(
                        text = stringResource(R.string.locations_delete_location),
                        color = colors.danger,
                        fontWeight = FontWeight.Bold
                    )
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingDeleteLocation = null }) {
                    Text(stringResource(R.string.cancel), color = colors.textMuted)
                }
            }
        )
    }

    val isAtLimit = uiState.activeLocationsCount >= uiState.maxAllowedLocations

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item(key = "locations_header") {
            SectionHeader(
                title = stringResource(R.string.title_activity_locations),
                icon = Icons.Rounded.LocationOn,
                trailing = {
                    WeatherBadge(
                        text = stringResource(
                            R.string.label_locations_limit,
                            uiState.activeLocationsCount,
                            uiState.maxAllowedLocations
                        ),
                        color = if (isAtLimit) colors.gold else colors.accent
                    )
                }
            )
        }

        items(uiState.locations, key = { it.location.id }) { item ->
            LocationItemCard(
                item = item,
                fontBasedIconSet = uiState.fontBasedIconSet,
                onClick = {
                    if (item.isEnabled) {
                        onSelectLocation(item.location)
                    }
                },
                onToggleAuto = { onToggleAutoLocation(item.location) },
                onRequestDelete = { pendingDeleteLocation = item }
            )
        }

        item(key = "add_location_cta") {
            Spacer(modifier = Modifier.height(4.dp))
            Button(
                onClick = onAddLocation,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp),
                shape = RoundedCornerShape(16.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (isAtLimit) colors.border else colors.primary,
                    contentColor = Color.White
                )
            ) {
                Icon(
                    imageVector = Icons.Rounded.AddLocationAlt,
                    contentDescription = null,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = stringResource(R.string.label_add_location),
                    fontWeight = FontWeight.SemiBold
                )
            }
        }
    }
}

@Composable
private fun LocationItemCard(
    item: LocationCardUiModel,
    fontBasedIconSet: Boolean,
    onClick: () -> Unit,
    onToggleAuto: () -> Unit,
    onRequestDelete: () -> Unit
) {
    val colors = WeatherTheme.colors
    val accent = when {
        item.isAuto -> colors.accent
        item.isCurrent -> colors.primary
        else -> colors.gold
    }

    WeatherCard(
        onClick = if (item.isEnabled) onClick else null,
        borderColor = if (item.isCurrent) colors.primary.copy(alpha = 0.65f) else colors.border
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            AccentIconBox(
                icon = if (item.isAuto) Icons.Rounded.MyLocation else Icons.Rounded.LocationCity,
                accent = if (item.isEnabled) accent else colors.textMuted,
                boxSize = 46.dp,
                iconSize = 22.dp
            )

            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    if (item.isAuto) {
                        WeatherBadge(
                            text = stringResource(R.string.label_auto_location_badge),
                            color = if (item.isEnabled) colors.accent else colors.textMuted
                        )
                    }
                    if (item.isCurrent) {
                        WeatherBadge(
                            text = stringResource(R.string.label_active_location),
                            color = colors.mint,
                            icon = Icons.Rounded.CheckCircle
                        )
                    }
                }
                if (item.isAuto || item.isCurrent) {
                    Spacer(modifier = Modifier.height(6.dp))
                }
                Text(
                    text = item.addressLine,
                    style = MaterialTheme.typography.titleMedium,
                    color = if (item.isEnabled) colors.textPrimary else colors.textMuted,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                val secondary = when {
                    item.isAuto && !item.isEnabled -> stringResource(R.string.locations_disabled)
                    !item.cachedDescription.isNullOrBlank() -> item.cachedDescription
                    item.isAuto -> stringResource(R.string.locations_automatically_discovered)
                    else -> "#${item.location.orderId}"
                }
                Text(
                    text = secondary,
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.textMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            if (item.cachedTempText != null && item.isEnabled) {
                Column(horizontalAlignment = Alignment.End) {
                    if (item.cachedWeatherRecord != null) {
                        WeatherConditionGraphic(
                            weatherRecord = item.cachedWeatherRecord,
                            fontBasedIconSet = fontBasedIconSet,
                            size = 28.dp,
                            iconTint = colors.textPrimary
                        )
                    }
                    Text(
                        text = item.cachedTempText,
                        style = MaterialTheme.typography.titleMedium,
                        color = colors.textPrimary,
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            if (item.isAuto) {
                Switch(
                    checked = item.isEnabled,
                    onCheckedChange = { onToggleAuto() },
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = Color.White,
                        checkedTrackColor = colors.primary
                    )
                )
            } else {
                IconButton(onClick = onRequestDelete) {
                    Icon(
                        imageVector = Icons.Rounded.DeleteOutline,
                        contentDescription = stringResource(R.string.locations_delete_location),
                        tint = colors.danger
                    )
                }
            }
        }
    }
}
