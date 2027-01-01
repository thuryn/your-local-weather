package org.thosp.yourlocalweather.ui.state

import android.content.Context
import org.thosp.yourlocalweather.R
import org.thosp.yourlocalweather.WearBannerInfo
import org.thosp.yourlocalweather.model.CurrentWeatherDbHelper
import org.thosp.yourlocalweather.model.DetailedWeatherForecast
import org.thosp.yourlocalweather.model.Location
import org.thosp.yourlocalweather.model.LocationsDbHelper
import org.thosp.yourlocalweather.model.WeatherForecastDbHelper
import org.thosp.yourlocalweather.service.UpdateWeatherService
import org.thosp.yourlocalweather.utils.ApiKeys
import org.thosp.yourlocalweather.utils.AppPreference
import org.thosp.yourlocalweather.utils.ForecastUtil
import org.thosp.yourlocalweather.utils.PreferenceUtil
import org.thosp.yourlocalweather.utils.SolarTwilightUtil
import org.thosp.yourlocalweather.utils.TemperatureUtil
import org.thosp.yourlocalweather.utils.Utils
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

enum class AppTab(val routeKey: String) {
    WEATHER("weather"),
    FORECAST("forecast"),
    GRAPHS("graphs"),
    LOCATIONS("locations"),
    MORE("more");

    companion object {
        fun fromRouteKey(key: String?): AppTab =
            entries.firstOrNull { it.routeKey == key } ?: WEATHER
    }
}

data class ForecastPreviewDayUiModel(
    val dayShort: String,
    val weatherId: Int?,
    val minTempText: String,
    val maxTempText: String,
    val maxTempRaw: Double,
    val maxWindRaw: Double
)

data class CurrentWeatherUiModel(
    val hasWeather: Boolean,
    val cityAndCountry: String,
    val temperatureFormatted: String,
    val secondaryTemperatureText: String?,
    val weatherDescription: String,
    val lastUpdateText: String,
    val weatherRecord: CurrentWeatherDbHelper.WeatherRecord?,
    val windSpeedText: String,
    val windDirectionText: String,
    val windDegrees: Float,
    val humidityPercent: Int,
    val humidityText: String,
    val pressureText: String,
    val cloudinessPercent: Int,
    val cloudinessText: String,
    val dewPointText: String,
    val uvIndex: Float,
    val uvIndexText: String,
    val sunriseText: String,
    val sunsetText: String,
    val sunriseSec: Long,
    val sunsetSec: Long,
    val civilDawnText: String = "—",
    val civilDuskText: String = "—",
    val civilDawnSec: Long? = null,
    val civilDuskSec: Long? = null,
    val isContinuousTwilight: Boolean = false,
    val mainScreenForecastMode: String,
    val forecastPreviewDays: List<ForecastPreviewDayUiModel>,
    val fontBasedIconSet: Boolean,
    val isLocationInitialized: Boolean
)

data class ForecastHourRowUiModel(
    val dateTimeSec: Long,
    val timeText: String,
    val weatherId: Int,
    val description: String,
    val temperatureText: String,
    val apparentTemperatureText: String,
    val windText: String,
    val windDirectionText: String,
    val rainSnowText: String,
    val humidityText: String,
    val pressureText: String,
    val isMin: Boolean,
    val isMax: Boolean,
    val tempRaw: Double,
    val windRaw: Double
)

data class ForecastDayGroupUiModel(
    val dayKey: Int,
    val dateHeader: String,
    val isToday: Boolean,
    val mainWeatherId: Int?,
    val minTempText: String,
    val maxTempText: String,
    val maxTempRaw: Double,
    val maxWindRaw: Double,
    val hours: List<ForecastHourRowUiModel>
)

data class ForecastScreenUiModel(
    val cityAndCountry: String,
    val days: List<ForecastDayGroupUiModel>,
    val todayIndex: Int,
    val visibleColumns: Set<Int>,
    val showMinMaxOnly: Boolean,
    val fontBasedIconSet: Boolean,
    val windUnit: String,
    val rainSnowUnit: String,
    val pressureUnit: String,
    val tempUnit: String,
    val hasRecord: Boolean
)

data class GraphsScreenUiModel(
    val cityAndCountry: String,
    val forecastList: List<DetailedWeatherForecast>,
    val locale: Locale,
    val visibleGraphs: Set<Int>,
    val combinedGraphValues: Set<Int>,
    val graphPastDays: Int,
    val temperatureUnitPref: String,
    val pressureUnitPref: String,
    val rainSnowUnitPref: String,
    val windUnitPref: String,
    val temperatureUnitLabel: String,
    val pressureUnitLabel: String,
    val rainSnowUnitLabel: String,
    val windUnitLabel: String,
    val hasRecord: Boolean
)

data class LocationCardUiModel(
    val location: Location,
    val displayTitle: String,
    val addressLine: String,
    val isAuto: Boolean,
    val isEnabled: Boolean,
    val isCurrent: Boolean,
    val cachedTempText: String?,
    val cachedWeatherRecord: CurrentWeatherDbHelper.WeatherRecord?,
    val cachedDescription: String?
)

data class WeatherAppUiState(
    val isLoading: Boolean = true,
    val isRefreshing: Boolean = false,
    val isDetectingLocation: Boolean = false,
    val currentLocation: Location? = null,
    val canSwitchLocations: Boolean = false,
    val isAutoLocationEnabled: Boolean = false,
    val canRefreshCurrentLocation: Boolean = false,
    val maxAllowedLocations: Int = ApiKeys.DEFAULT_AVAILABLE_LOCATIONS,
    val activeLocationsCount: Int = 0,
    val currentWeather: CurrentWeatherUiModel? = null,
    val forecast: ForecastScreenUiModel? = null,
    val graphs: GraphsScreenUiModel? = null,
    val locations: List<LocationCardUiModel> = emptyList(),
    val wearBanner: WearBannerInfo? = null,
    val themeMode: PreferenceUtil.Theme = PreferenceUtil.Theme.system,
    val fontBasedIconSet: Boolean = false,
    val needsForecastFetch: Boolean = false
)

object WeatherDataLoader {

    fun loadAll(
        context: Context,
        currentWearBanner: WearBannerInfo?,
        isRefreshing: Boolean,
        isDetectingLocation: Boolean
    ): WeatherAppUiState {
        val locationsDb = LocationsDbHelper.getInstance(context)
        val currentWeatherDb = CurrentWeatherDbHelper.getInstance(context)
        val forecastDb = WeatherForecastDbHelper.getInstance(context)

        val allLocations = locationsDb.getAllRows()
        val autoLocation = locationsDb.getLocationByOrderId(0)
        val isAutoEnabled = autoLocation?.isEnabled == true

        var currentLocation = locationsDb.getLocationById(AppPreference.getCurrentLocationId(context))
        if (currentLocation == null) {
            currentLocation = autoLocation
        }
        if (currentLocation == null || (currentLocation.orderId == 0 && !currentLocation.isEnabled && allLocations.size > 1)) {
            currentLocation = locationsDb.getLocationByOrderId(1) ?: currentLocation
        }
        if (currentLocation != null) {
            AppPreference.setCurrentLocationId(context, currentLocation)
            currentLocation = locationsDb.getLocationWithFallback(currentLocation.orderId) ?: currentLocation
        }

        val maxOrderId = locationsDb.getMaxOrderId()
        val canSwitchLocations = (maxOrderId > 1) || (maxOrderId == 1 && isAutoEnabled)
        val canRefreshCurrent = currentLocation != null && (currentLocation.orderId != 0 || currentLocation.isEnabled)

        val timeStyle = AppPreference.getTimeStylePreference(context)
        val pressureUnitPref = AppPreference.getPressureUnitFromPreferences(context)
        val windUnitPref = AppPreference.getWindUnitFromPreferences(context)
        val tempUnitPref = AppPreference.getTemperatureUnitFromPreferences(context)
        val tempTypePref = AppPreference.getTemeratureTypeFromPreferences(context)
        val rainSnowUnitPref = AppPreference.getRainSnowUnitFromPreferences(context)
        val fontBasedIconSet = "weather_icon_set_fontbased" == AppPreference.getIconSet(context)
        val mainScreenForecastMode = AppPreference.getMainScreenForecast(context)
        val themeMode = PreferenceUtil.getThemeFromPreferences(context)

        val weatherRecord = currentLocation?.let { currentWeatherDb.getWeather(it.id) }
        val forecastRecord = currentLocation?.let {
            forecastDb.getWeatherForecast(it.id, UpdateWeatherService.WEATHER_FORECAST_TYPE)
        }

        val currentWeatherModel = buildCurrentWeatherModel(
            context = context,
            location = currentLocation,
            weatherRecord = weatherRecord,
            forecastRecord = forecastRecord,
            timeStyle = timeStyle,
            pressureUnitPref = pressureUnitPref,
            windUnitPref = windUnitPref,
            tempUnitPref = tempUnitPref,
            tempTypePref = tempTypePref,
            mainScreenForecastMode = mainScreenForecastMode,
            fontBasedIconSet = fontBasedIconSet
        )

        val forecastModel = buildForecastModel(
            context = context,
            location = currentLocation,
            forecastRecord = forecastRecord,
            timeStyle = timeStyle,
            pressureUnitPref = pressureUnitPref,
            rainSnowUnitPref = rainSnowUnitPref,
            windUnitPref = windUnitPref,
            tempUnitPref = tempUnitPref,
            fontBasedIconSet = fontBasedIconSet
        )

        val graphsModel = buildGraphsModel(
            context = context,
            location = currentLocation,
            forecastRecord = forecastRecord,
            pressureUnitPref = pressureUnitPref,
            rainSnowUnitPref = rainSnowUnitPref,
            windUnitPref = windUnitPref,
            tempUnitPref = tempUnitPref
        )

        val locationCards = allLocations.map { loc ->
            val rec = currentWeatherDb.getWeather(loc.id)
            val w = rec?.weather
            val tempText = if (w != null) {
                TemperatureUtil.getTemperatureWithUnit(
                    context, w, loc.latitude, rec.lastUpdatedTime, tempTypePref, tempUnitPref, loc.locale
                )
            } else null
            val desc = if (w != null) Utils.getWeatherDescription(context, w) else null
            val cityCountry = if (loc.address != null) Utils.getCityAndCountryFromAddress(loc.address) else ""
            val title = buildLocationDisplayTitle(context, loc)
            LocationCardUiModel(
                location = loc,
                displayTitle = title,
                addressLine = cityCountry.ifBlank {
                    if (loc.latitude != 0.0 || loc.longitude != 0.0) {
                        String.format(Locale.US, "%.3f, %.3f", loc.latitude, loc.longitude)
                    } else {
                        context.getString(R.string.location_not_found)
                    }
                },
                isAuto = loc.orderId == 0,
                isEnabled = loc.isEnabled,
                isCurrent = currentLocation != null && loc.id == currentLocation.id,
                cachedTempText = tempText,
                cachedWeatherRecord = rec,
                cachedDescription = desc
            )
        }

        var activeCount = allLocations.size
        if (allLocations.isNotEmpty() && !allLocations[0].isEnabled) {
            activeCount--
        }

        val needsForecast = currentLocation != null &&
            forecastRecord == null &&
            (currentLocation.latitude != 0.0 || currentLocation.longitude != 0.0)

        return WeatherAppUiState(
            isLoading = false,
            isRefreshing = isRefreshing,
            isDetectingLocation = isDetectingLocation,
            currentLocation = currentLocation,
            canSwitchLocations = canSwitchLocations,
            isAutoLocationEnabled = isAutoEnabled,
            canRefreshCurrentLocation = canRefreshCurrent,
            maxAllowedLocations = ApiKeys.getAvailableLocations(context),
            activeLocationsCount = activeCount.coerceAtLeast(0),
            currentWeather = currentWeatherModel,
            forecast = forecastModel,
            graphs = graphsModel,
            locations = locationCards,
            wearBanner = currentWearBanner,
            themeMode = themeMode,
            fontBasedIconSet = fontBasedIconSet,
            needsForecastFetch = needsForecast
        )
    }

    private fun buildLocationDisplayTitle(context: Context, location: Location): String {
        val nick = location.nickname
        if (!nick.isNullOrBlank()) {
            return "${location.orderId} · $nick"
        }
        return if (location.orderId == 0) {
            if (location.isEnabled) {
                context.getString(R.string.locations_automatically_discovered)
            } else {
                context.getString(R.string.locations_disabled)
            }
        } else {
            val city = if (location.address != null) Utils.getCityAndCountryFromAddress(location.address) else null
            if (!city.isNullOrBlank()) city else "#${location.orderId}"
        }
    }

    private fun buildCurrentWeatherModel(
        context: Context,
        location: Location?,
        weatherRecord: CurrentWeatherDbHelper.WeatherRecord?,
        forecastRecord: WeatherForecastDbHelper.WeatherForecastRecord?,
        timeStyle: String,
        pressureUnitPref: String,
        windUnitPref: String,
        tempUnitPref: String,
        tempTypePref: String,
        mainScreenForecastMode: String,
        fontBasedIconSet: Boolean
    ): CurrentWeatherUiModel {
        val isLocInit = location != null && (location.latitude != 0.0 || location.longitude != 0.0)
        val cityAndCountry = if (location != null) Utils.getCityAndCountry(context, location) else ""
        val weather = weatherRecord?.weather

        if (location == null || weatherRecord == null || weather == null) {
            return CurrentWeatherUiModel(
                hasWeather = false,
                cityAndCountry = cityAndCountry.ifBlank { context.getString(R.string.app_name) },
                temperatureFormatted = "—",
                secondaryTemperatureText = null,
                weatherDescription = if (isLocInit) {
                    context.getString(R.string.progressDialog_gps_locate)
                } else {
                    context.getString(R.string.location_not_found)
                },
                lastUpdateText = "",
                weatherRecord = null,
                windSpeedText = "—",
                windDirectionText = "",
                windDegrees = 0f,
                humidityPercent = 0,
                humidityText = "—",
                pressureText = "—",
                cloudinessPercent = 0,
                cloudinessText = "—",
                dewPointText = "—",
                uvIndex = 0f,
                uvIndexText = "—",
                sunriseText = "—",
                sunsetText = "—",
                sunriseSec = 0L,
                sunsetSec = 0L,
                mainScreenForecastMode = mainScreenForecastMode,
                forecastPreviewDays = emptyList(),
                fontBasedIconSet = fontBasedIconSet,
                isLocationInitialized = isLocInit
            )
        }

        val locale = location.locale ?: Locale.getDefault()
        val lastUpdate = Utils.getLastUpdateTime(context, weatherRecord, forecastRecord, timeStyle, location)
        val windWithUnit = AppPreference.getWindWithUnit(context, weather.windSpeed, weather.windDirection, windUnitPref, locale)
        val pressureWithUnit = AppPreference.getPressureWithUnit(context, weather.pressure.toDouble(), pressureUnitPref, locale)
        val sunrise = Utils.unixTimeToFormatTime(context, weather.sunrise, timeStyle, locale)
        val sunset = Utils.unixTimeToFormatTime(context, weather.sunset, timeStyle, locale)
        val effectiveLat = if (location.latitude != 0.0 || location.longitude != 0.0) {
            location.latitude
        } else {
            weather.lat.toDouble()
        }
        val civilTwilight = SolarTwilightUtil.calculateCivilTwilight(
            latitudeDeg = effectiveLat,
            sunriseSec = weather.sunrise,
            sunsetSec = weather.sunset
        )
        val civilDawn = civilTwilight.civilDawnSec?.let {
            Utils.unixTimeToFormatTime(context, it, timeStyle, locale)
        } ?: "—"
        val civilDusk = civilTwilight.civilDuskSec?.let {
            Utils.unixTimeToFormatTime(context, it, timeStyle, locale)
        } ?: "—"
        val tempWithUnit = TemperatureUtil.getTemperatureWithUnit(
            context, weather, location.latitude, weatherRecord.lastUpdatedTime, tempTypePref, tempUnitPref, locale
        ) ?: "—"
        val dewPoint = TemperatureUtil.getDewPointWithUnit(context, weather, tempUnitPref, locale) ?: "—"
        val secondTemp = TemperatureUtil.getSecondTemperatureWithLabel(
            context, weather, location.latitude, weatherRecord.lastUpdatedTime, tempUnitPref, locale
        )
        val weatherDesc = Utils.getWeatherDescription(context, weather) ?: ""
        val pressureValue = pressureWithUnit.getPressure(AppPreference.getPressureDecimalPlaces(pressureUnitPref))
        val percentSign = context.getString(R.string.percent_sign)

        val previewDays = if (mainScreenForecastMode != "none" && forecastRecord != null) {
            val daysSet = ForecastUtil.calculateWeatherForDays(context, forecastRecord)
            val sorted = daysSet.sortedBy { it.year * 1000 + it.dayInYear }.take(5)
            val sdfDay = SimpleDateFormat("EEE", locale)
            val tempSymbol = TemperatureUtil.getTemperatureUnit(context, tempUnitPref)
            val cal = Calendar.getInstance()
            sorted.map { day ->
                cal.set(Calendar.YEAR, day.year)
                cal.set(Calendar.DAY_OF_YEAR, day.dayInYear)
                val maxMin = day.weatherMaxMinForDay
                val minT = Math.round(TemperatureUtil.getTemperatureInPreferredUnit(tempUnitPref, maxMin.minTemp))
                val maxT = Math.round(TemperatureUtil.getTemperatureInPreferredUnit(tempUnitPref, maxMin.maxTemp))
                ForecastPreviewDayUiModel(
                    dayShort = sdfDay.format(cal.time),
                    weatherId = day.weatherIds?.mainWeatherId,
                    minTempText = "$minT$tempSymbol",
                    maxTempText = "$maxT$tempSymbol",
                    maxTempRaw = maxMin.maxTemp,
                    maxWindRaw = maxMin.maxWind
                )
            }
        } else {
            emptyList()
        }

        return CurrentWeatherUiModel(
            hasWeather = true,
            cityAndCountry = cityAndCountry.ifBlank { context.getString(R.string.app_name) },
            temperatureFormatted = context.getString(R.string.temperature_with_degree, tempWithUnit),
            secondaryTemperatureText = secondTemp,
            weatherDescription = weatherDesc.replaceFirstChar { if (it.isLowerCase()) it.titlecase(locale) else it.toString() },
            lastUpdateText = context.getString(R.string.last_update_label, lastUpdate),
            weatherRecord = weatherRecord,
            windSpeedText = "${windWithUnit.getWindSpeed(1)} ${windWithUnit.windUnit}",
            windDirectionText = windWithUnit.windDirection ?: "",
            windDegrees = weather.windDirection,
            humidityPercent = weather.humidity,
            humidityText = "${weather.humidity}$percentSign",
            pressureText = "$pressureValue ${pressureWithUnit.pressureUnit}",
            cloudinessPercent = weather.clouds,
            cloudinessText = "${weather.clouds}$percentSign",
            dewPointText = dewPoint,
            uvIndex = weather.uvIndex,
            uvIndexText = String.format(locale, "%.1f", weather.uvIndex),
            sunriseText = sunrise,
            sunsetText = sunset,
            sunriseSec = weather.sunrise,
            sunsetSec = weather.sunset,
            civilDawnText = civilDawn,
            civilDuskText = civilDusk,
            civilDawnSec = civilTwilight.civilDawnSec,
            civilDuskSec = civilTwilight.civilDuskSec,
            isContinuousTwilight = civilTwilight.isContinuousTwilight,
            mainScreenForecastMode = mainScreenForecastMode,
            forecastPreviewDays = previewDays,
            fontBasedIconSet = fontBasedIconSet,
            isLocationInitialized = isLocInit
        )
    }

    private fun buildForecastModel(
        context: Context,
        location: Location?,
        forecastRecord: WeatherForecastDbHelper.WeatherForecastRecord?,
        timeStyle: String,
        pressureUnitPref: String,
        rainSnowUnitPref: String,
        windUnitPref: String,
        tempUnitPref: String,
        fontBasedIconSet: Boolean
    ): ForecastScreenUiModel {
        val visibleColumns = AppPreference.getInstance().getForecastActivityColumns(context)
        val showMinMaxOnly = AppPreference.getForecastMinMaxOnly(context)
        val windUnit = AppPreference.getWindUnit(context, windUnitPref)
        val rainSnowUnit = context.getString(AppPreference.getRainOrSnowUnit(rainSnowUnitPref))
        val pressureUnit = AppPreference.getPressureUnit(context, pressureUnitPref)
        val tempUnit = TemperatureUtil.getTemperatureUnit(context, tempUnitPref)
        val city = if (location != null) Utils.getCityAndCountry(context, location) else ""

        val list = forecastRecord?.completeWeatherForecast?.weatherForecastList
        if (location == null || list == null || list.isEmpty()) {
            return ForecastScreenUiModel(
                cityAndCountry = city,
                days = emptyList(),
                todayIndex = 0,
                visibleColumns = visibleColumns,
                showMinMaxOnly = showMinMaxOnly,
                fontBasedIconSet = fontBasedIconSet,
                windUnit = windUnit,
                rainSnowUnit = rainSnowUnit,
                pressureUnit = pressureUnit,
                tempUnit = tempUnit,
                hasRecord = false
            )
        }

        val locale = location.locale ?: Locale.getDefault()
        val grouped = LinkedHashMap<Int, MutableList<DetailedWeatherForecast>>()
        val cal = Calendar.getInstance()
        for (item in list) {
            if (item == null) continue
            cal.timeInMillis = item.dateTime * 1000L
            val dayKey = cal.get(Calendar.DAY_OF_YEAR) + cal.get(Calendar.YEAR) * 1000
            grouped.getOrPut(dayKey) { ArrayList() }.add(item)
        }

        val todayCal = Calendar.getInstance()
        val todayKey = todayCal.get(Calendar.DAY_OF_YEAR) + todayCal.get(Calendar.YEAR) * 1000
        val dateFormat = SimpleDateFormat("EEE, dd MMMM", locale)

        val dayGroups = ArrayList<ForecastDayGroupUiModel>(grouped.size)
        var todayIdx = 0
        var idx = 0
        var foundTodayOrAfter = false

        for ((dayKey, items) in grouped) {
            if (!foundTodayOrAfter && dayKey >= todayKey) {
                todayIdx = idx
                foundTodayOrAfter = true
            }
            val maxMin = ForecastUtil.calculateWeatherMaxMinForDay(items)
            val weatherIds = if (maxMin != null) ForecastUtil.getWeatherIdForDay(context, items, maxMin) else null
            val minRaw = items.minOfOrNull { it.temperature } ?: 0.0
            val maxRaw = items.maxOfOrNull { it.temperature } ?: 0.0

            val minSource = maxMin?.minTemp ?: minRaw
            val maxSource = maxMin?.maxTemp ?: maxRaw
            val minRounded = Math.round(TemperatureUtil.getTemperatureInPreferredUnit(tempUnitPref, minSource))
            val maxRounded = Math.round(TemperatureUtil.getTemperatureInPreferredUnit(tempUnitPref, maxSource))

            val hours = items.map { item ->
                val date = Date(item.dateTime * 1000L)
                val timeText = AppPreference.getLocalizedTime(context, date, timeStyle, locale)
                val tempStr = TemperatureUtil.getForecastedTemperatureWithUnit(context, item, tempUnitPref, locale) ?: ""
                val appTempStr = TemperatureUtil.getForecastedApparentTemperatureWithUnit(context, location.latitude, item, tempUnitPref, locale) ?: ""
                val windStr = AppPreference.getWindInString(context, windUnitPref, item.windSpeed, locale)
                val windDirStr = AppPreference.getWindDirection(context, item.windDegree, locale)
                val noRain = item.rain < 0.1
                val noSnow = item.snow < 0.1
                val rainSnowStr = when {
                    noRain && noSnow -> ""
                    !noRain && !noSnow -> "${AppPreference.getFormatedRainOrSnow(rainSnowUnitPref, item.rain, locale)}/${AppPreference.getFormatedRainOrSnow(rainSnowUnitPref, item.snow, locale)}"
                    noSnow -> AppPreference.getFormatedRainOrSnow(rainSnowUnitPref, item.rain, locale)
                    else -> AppPreference.getFormatedRainOrSnow(rainSnowUnitPref, item.snow, locale)
                }
                val humidityStr = String.format(locale, "%d%%", item.humidity)
                val pressureStr = AppPreference.getPressureInString(context, item.pressure, pressureUnitPref, locale)

                ForecastHourRowUiModel(
                    dateTimeSec = item.dateTime,
                    timeText = timeText,
                    weatherId = item.weatherId,
                    description = Utils.getWeatherDescription(item.weatherId, context) ?: "",
                    temperatureText = context.getString(R.string.temperature_with_degree, tempStr),
                    apparentTemperatureText = context.getString(R.string.temperature_with_degree, appTempStr),
                    windText = windStr,
                    windDirectionText = windDirStr,
                    rainSnowText = rainSnowStr,
                    humidityText = humidityStr,
                    pressureText = pressureStr,
                    isMin = item.temperature == minRaw && minRaw != maxRaw,
                    isMax = item.temperature == maxRaw && minRaw != maxRaw,
                    tempRaw = item.temperature,
                    windRaw = item.windSpeed
                )
            }

            val dateStr = dateFormat.format(Date(items[0].dateTime * 1000L))
                .replaceFirstChar { if (it.isLowerCase()) it.titlecase(locale) else it.toString() }

            dayGroups.add(
                ForecastDayGroupUiModel(
                    dayKey = dayKey,
                    dateHeader = dateStr,
                    isToday = dayKey == todayKey,
                    mainWeatherId = weatherIds?.mainWeatherId,
                    minTempText = "$minRounded$tempUnit",
                    maxTempText = "$maxRounded$tempUnit",
                    maxTempRaw = maxMin?.maxTemp ?: maxRaw,
                    maxWindRaw = maxMin?.maxWind ?: 0.0,
                    hours = hours
                )
            )
            idx++
        }

        if (!foundTodayOrAfter && dayGroups.isNotEmpty()) {
            todayIdx = dayGroups.lastIndex
        }

        return ForecastScreenUiModel(
            cityAndCountry = city,
            days = dayGroups,
            todayIndex = todayIdx,
            visibleColumns = visibleColumns,
            showMinMaxOnly = showMinMaxOnly,
            fontBasedIconSet = fontBasedIconSet,
            windUnit = windUnit,
            rainSnowUnit = rainSnowUnit,
            pressureUnit = pressureUnit,
            tempUnit = tempUnit,
            hasRecord = true
        )
    }

    private fun buildGraphsModel(
        context: Context,
        location: Location?,
        forecastRecord: WeatherForecastDbHelper.WeatherForecastRecord?,
        pressureUnitPref: String,
        rainSnowUnitPref: String,
        windUnitPref: String,
        tempUnitPref: String
    ): GraphsScreenUiModel {
        val visibleGraphs = AppPreference.getGraphsActivityVisibleGraphs(context)
        val combinedGraphValues = AppPreference.getCombinedGraphValues(context)
        val pastDays = AppPreference.getGraphPastDays(context)
        val city = if (location != null) Utils.getCityAndCountry(context, location) else ""
        val list = forecastRecord?.completeWeatherForecast?.weatherForecastList ?: emptyList()

        return GraphsScreenUiModel(
            cityAndCountry = city,
            forecastList = list,
            locale = location?.locale ?: Locale.getDefault(),
            visibleGraphs = visibleGraphs,
            combinedGraphValues = combinedGraphValues,
            graphPastDays = pastDays,
            temperatureUnitPref = tempUnitPref,
            pressureUnitPref = pressureUnitPref,
            rainSnowUnitPref = rainSnowUnitPref,
            windUnitPref = windUnitPref,
            temperatureUnitLabel = TemperatureUtil.getTemperatureUnit(context, tempUnitPref),
            pressureUnitLabel = AppPreference.getPressureUnit(context, pressureUnitPref),
            rainSnowUnitLabel = context.getString(AppPreference.getRainOrSnowUnit(rainSnowUnitPref)),
            windUnitLabel = AppPreference.getWindUnit(context, windUnitPref),
            hasRecord = list.isNotEmpty()
        )
    }
}
