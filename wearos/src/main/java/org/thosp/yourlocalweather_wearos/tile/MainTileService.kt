package org.thosp.yourlocalweather_wearos.tile

import android.content.Context
import android.graphics.Bitmap
import androidx.core.content.edit
import androidx.wear.protolayout.DeviceParametersBuilders
import androidx.wear.protolayout.DimensionBuilders
import androidx.wear.protolayout.DimensionBuilders.dp
import androidx.wear.protolayout.LayoutElementBuilders
import androidx.wear.protolayout.ResourceBuilders
import androidx.wear.protolayout.ResourceBuilders.Resources
import androidx.wear.protolayout.TimelineBuilders
import androidx.wear.protolayout.material3.MaterialScope
import androidx.wear.protolayout.material3.PrimaryLayoutMargins.Companion.DEFAULT_PRIMARY_LAYOUT_MARGIN
import androidx.wear.protolayout.material3.PrimaryLayoutMargins.Companion.MAX_PRIMARY_LAYOUT_MARGIN
import androidx.wear.protolayout.material3.Typography
import androidx.wear.protolayout.material3.materialScope
import androidx.wear.protolayout.material3.primaryLayout
import androidx.wear.protolayout.material3.text
import androidx.wear.protolayout.types.layoutString
import androidx.wear.tiles.RequestBuilders
import androidx.wear.tiles.RequestBuilders.ResourcesRequest
import androidx.wear.tiles.TileBuilders
import androidx.wear.tiles.TileService
import androidx.wear.tiles.tooling.preview.Preview
import androidx.wear.tiles.tooling.preview.TilePreviewData
import androidx.wear.tooling.preview.devices.WearDevices
import com.google.common.util.concurrent.Futures
import com.google.common.util.concurrent.ListenableFuture
import org.json.JSONArray
import org.json.JSONObject
import org.thosp.shared_resources.Utils
import org.thosp.yourlocalweather_wearos.R
import org.thosp.yourlocalweather_wearos.utils.StringUtils
import java.util.Calendar
import java.util.Locale
import kotlin.math.roundToInt

data class DailyForecastTile(
    val dayOfYear: Int,
    val minTemp: Int,
    val maxTemp: Int,
    val precipitation: Double,
    val weatherId: Int
)

class MainTileService : TileService() {
    override fun onTileRequest(requestParams: RequestBuilders.TileRequest): ListenableFuture<TileBuilders.Tile> =
        Futures.immediateFuture(tile(requestParams, this))

    override fun onTileResourcesRequest(requestParams: ResourcesRequest): ListenableFuture<Resources> =
        Futures.immediateFuture(resources(requestParams, this))
}

private fun resources(requestParams: ResourcesRequest, context: Context): Resources {
    val requestedVersion = requestParams.version

    val parts = requestedVersion.split("_")
    val iconText0 = parts.getOrNull(1) ?: "--"
    val iconText1 = parts.getOrNull(2) ?: "--"
    val bitmap0 = StringUtils.createWeatherBitmap(context, iconText0)
    val bitmap1 = StringUtils.createWeatherBitmap(context, iconText1)

    return Resources.Builder()
        .setVersion(requestedVersion)
        .addIdToImageMapping(
            "icon_0",
            ResourceBuilders.ImageResource.Builder()
                .setInlineResource(bitmapToInlineImage(bitmap0))
                .build()
        )
        .addIdToImageMapping(
            "icon_1",
            ResourceBuilders.ImageResource.Builder()
                .setInlineResource(bitmapToInlineImage(bitmap1))
                .build()
        )
        .build()
}

private fun bitmapToInlineImage(bitmap: Bitmap): ResourceBuilders.InlineImageResource {
    val buffer = java.nio.ByteBuffer.allocate(bitmap.byteCount)
    bitmap.copyPixelsToBuffer(buffer)

    return ResourceBuilders.InlineImageResource.Builder()
        .setData(buffer.array())
        .setWidthPx(bitmap.width)
        .setHeightPx(bitmap.height)
        .setFormat(ResourceBuilders.IMAGE_FORMAT_ARGB_8888)
        .build()
}

private fun tile(
    requestParams: RequestBuilders.TileRequest,
    context: Context,
): TileBuilders.Tile {
    val prefs = context.getSharedPreferences("WeatherPrefs", Context.MODE_PRIVATE)
    val weatherDataJson = prefs.getString("weather_data_json", null)

    var locationName = "--"
    var currentTemp = 0
    var apparentTemp = 0
    var tempUnit = "°C"
    var weatherDescription = "--"
    var dailyForecasts = emptyList<DailyForecastTile>()

    if (weatherDataJson != null) {
        try {
            val json = JSONObject(weatherDataJson)
            locationName = json.optString("locationName", "--")
            currentTemp = json.optDouble("currentTemperature", 0.0).roundToInt()
            apparentTemp = json.optDouble("apparentTemperature", 0.0).roundToInt()
            tempUnit = json.optString("temperatureUnit", "°C")
            weatherDescription = json.optString("weatherDescription", "--")

            val dailyForecastJson = json.optJSONArray("dailyForecast")
            if (dailyForecastJson != null) {
                val forecasts = mutableListOf<DailyForecastTile>()
                for (i in 0 until dailyForecastJson.length()) {
                    val forecastJson = dailyForecastJson.getJSONObject(i)
                    val precipitation =
                        forecastJson.optDouble("maxRain", 0.0) + forecastJson.optDouble("maxSnow", 0.0)
                    forecasts.add(
                        DailyForecastTile(
                            dayOfYear = forecastJson.getInt("dayOfYear"),
                            minTemp = forecastJson.getDouble("minTemp").roundToInt(),
                            maxTemp = forecastJson.getDouble("maxTemp").roundToInt(),
                            precipitation = precipitation,
                            weatherId = forecastJson.optInt("weatherId", 0)
                        )
                    )
                }
                dailyForecasts = forecasts.sortedBy { it.dayOfYear }
            }
        } catch (_: Exception) {
            // Fall back to default placeholders
        }
    }

    val city = locationName.split(',').firstOrNull()?.trim().orEmpty().ifEmpty { "--" }

    val currentHour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
    val currentDayOfYear = Calendar.getInstance().get(Calendar.DAY_OF_YEAR)
    val startingDay = if (currentHour < 20) currentDayOfYear else (currentDayOfYear + 1) % 365
    val filteredForecasts = dailyForecasts.filter { it.dayOfYear >= startingDay }
    val displayForecasts = filteredForecasts.take(2)

    val iconText0 = displayForecasts.getOrNull(0)?.let {
        Utils.getStrIcon(context, it.weatherId, 0, 0)
    } ?: "--"
    val iconText1 = displayForecasts.getOrNull(1)?.let {
        Utils.getStrIcon(context, it.weatherId, 0, 0)
    } ?: "--"

    val currentTileVersion = "v1_${iconText0}_${iconText1}"

    return TileBuilders.Tile.Builder()
        .setResourcesVersion(currentTileVersion)
        .setTileTimeline(
            TimelineBuilders.Timeline.fromLayoutElement(
                materialScope(context, requestParams.deviceConfiguration) {
                    val isRound =
                        deviceConfiguration.screenShape == DeviceParametersBuilders.SCREEN_SHAPE_ROUND
                    val plan = TileLayoutSpec.computePlan(
                        screenWidthDp = deviceConfiguration.screenWidthDp,
                        screenHeightDp = deviceConfiguration.screenHeightDp,
                        fontScale = deviceConfiguration.fontScale,
                        hasForecasts = displayForecasts.isNotEmpty(),
                        hasPrecipitation = displayForecasts.any { it.precipitation > 0.0 },
                    )
                    val tempSummary = if (plan.showApparentTemp) {
                        "$currentTemp$tempUnit (~$apparentTemp$tempUnit)"
                    } else {
                        "$currentTemp$tempUnit"
                    }

                    primaryLayout(
                        margins = if (isRound) {
                            MAX_PRIMARY_LAYOUT_MARGIN
                        } else {
                            DEFAULT_PRIMARY_LAYOUT_MARGIN
                        },
                        titleSlot = {
                            text(
                                text = city.layoutString,
                                typography = Typography.TITLE_SMALL,
                                maxLines = 1,
                                alignment = LayoutElementBuilders.TEXT_ALIGN_CENTER,
                            )
                        },
                        mainSlot = {
                            val mainColumn = LayoutElementBuilders.Column.Builder()
                                .setWidth(DimensionBuilders.expand())
                                .setHorizontalAlignment(LayoutElementBuilders.HORIZONTAL_ALIGN_CENTER)
                                .addContent(
                                    text(
                                        text = tempSummary.layoutString,
                                        typography = Typography.BODY_LARGE,
                                        maxLines = 1,
                                        alignment = LayoutElementBuilders.TEXT_ALIGN_CENTER,
                                    )
                                )
                                .addContent(
                                    text(
                                        text = weatherDescription.layoutString,
                                        typography = Typography.BODY_SMALL,
                                        maxLines = 1,
                                        alignment = LayoutElementBuilders.TEXT_ALIGN_CENTER,
                                    )
                                )

                            if (plan.showForecastRow) {
                                mainColumn
                                    .addContent(
                                        LayoutElementBuilders.Spacer.Builder()
                                            .setHeight(dp(4f))
                                            .build()
                                    )
                                    .addContent(
                                        createForecastRow(
                                            context = context,
                                            displayForecasts = displayForecasts,
                                            tempUnit = tempUnit,
                                            plan = plan,
                                        )
                                    )
                            }

                            LayoutElementBuilders.Box.Builder()
                                .setWidth(DimensionBuilders.expand())
                                .setHeight(DimensionBuilders.expand())
                                .setVerticalAlignment(LayoutElementBuilders.VERTICAL_ALIGN_CENTER)
                                .setHorizontalAlignment(LayoutElementBuilders.HORIZONTAL_ALIGN_CENTER)
                                .addContent(mainColumn.build())
                                .build()
                        },
                    )
                }
            )
        )
        .build()
}

private fun MaterialScope.createForecastRow(
    context: Context,
    displayForecasts: List<DailyForecastTile>,
    tempUnit: String,
    plan: TileLayoutPlan,
): LayoutElementBuilders.LayoutElement {
    val rowBuilder = LayoutElementBuilders.Row.Builder()
        .setWidth(DimensionBuilders.expand())
        .setVerticalAlignment(LayoutElementBuilders.VERTICAL_ALIGN_CENTER)

    if (displayForecasts.isEmpty()) {
        return LayoutElementBuilders.Box.Builder().build()
    }

    val currentHour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)

    val labels = if (currentHour < 20) {
        listOf(context.getString(R.string.today), context.getString(R.string.tomorrow))
    } else {
        listOf(context.getString(R.string.tomorrow), context.getString(R.string.day_after_tomorrow))
    }

    for (i in displayForecasts.indices) {
        val forecast = displayForecasts[i]
        val labelText = labels.getOrElse(i) { "--" }

        val column = LayoutElementBuilders.Column.Builder()
            .setWidth(DimensionBuilders.weight(1f))
            .setHorizontalAlignment(LayoutElementBuilders.HORIZONTAL_ALIGN_CENTER)

        column.addContent(
            text(
                text = labelText.layoutString,
                maxLines = 1,
                alignment = LayoutElementBuilders.TEXT_ALIGN_CENTER,
                typography = Typography.BODY_SMALL,
            )
        )
        column.addContent(
            LayoutElementBuilders.Spacer.Builder()
                .setHeight(dp(1f))
                .build()
        )
        column.addContent(
            text(
                text = "${forecast.minTemp}$tempUnit / ${forecast.maxTemp}$tempUnit".layoutString,
                maxLines = 1,
                alignment = LayoutElementBuilders.TEXT_ALIGN_CENTER,
                typography = Typography.BODY_SMALL,
            )
        )

        if (plan.showPrecipitation && forecast.precipitation > 0) {
            column.addContent(
                LayoutElementBuilders.Spacer.Builder()
                    .setHeight(dp(1f))
                    .build()
            )
            val precipText = String.format(Locale.getDefault(), "💧 %.1f mm", forecast.precipitation)
            column.addContent(
                text(
                    text = precipText.layoutString,
                    maxLines = 1,
                    alignment = LayoutElementBuilders.TEXT_ALIGN_CENTER,
                    typography = Typography.BODY_EXTRA_SMALL,
                )
            )
        }

        if (plan.forecastIconSizeDp > 0f) {
            column.addContent(
                LayoutElementBuilders.Spacer.Builder()
                    .setHeight(dp(2f))
                    .build()
            )
            column.addContent(
                LayoutElementBuilders.Image.Builder()
                    .setResourceId("icon_$i")
                    .setWidth(dp(plan.forecastIconSizeDp))
                    .setHeight(dp(plan.forecastIconSizeDp))
                    .build()
            )
        }

        rowBuilder.addContent(column.build())
    }

    return rowBuilder.build()
}

@Preview(device = WearDevices.SMALL_ROUND)
@Preview(device = WearDevices.SMALL_ROUND, fontScale = 1.24f)
@Preview(device = WearDevices.LARGE_ROUND)
@Preview(device = WearDevices.LARGE_ROUND, fontScale = 1.24f)
@Preview(device = WearDevices.RECT)
@Preview(device = WearDevices.SQUARE)
fun tilePreview(context: Context): TilePreviewData {
    val mockJson = JSONObject()
    mockJson.put("locationName", "Praha 8, Karlin, Czech Republic")
    mockJson.put("currentTemperature", 22)
    mockJson.put("apparentTemperature", 25)
    mockJson.put("temperatureUnit", "°C")
    mockJson.put("weatherDescription", "Polojasno")

    val dailyForecastArray = JSONArray()
    val calendar = Calendar.getInstance()
    for (i in 0..2) {
        val forecastJson = JSONObject()
        forecastJson.put("dayOfYear", calendar.get(Calendar.DAY_OF_YEAR))
        forecastJson.put("minTemp", 15 + i)
        forecastJson.put("maxTemp", 25 + i)
        forecastJson.put("maxRain", if (i == 0) 2.5 else 0.0)
        forecastJson.put("maxSnow", 0.0)
        dailyForecastArray.put(forecastJson)
        calendar.add(Calendar.DAY_OF_YEAR, 1)
    }
    mockJson.put("dailyForecast", dailyForecastArray)

    val prefs = context.getSharedPreferences("WeatherPrefs", Context.MODE_PRIVATE)
    prefs.edit { putString("weather_data_json", mockJson.toString()) }

    return TilePreviewData(
        onTileResourceRequest = { request -> resources(request, context) },
        onTileRequest = { request -> tile(request, context) }
    )
}
