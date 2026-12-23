package org.thosp.yourlocalweather_wearos.presentation

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.util.Log
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.net.toUri
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.wear.compose.foundation.lazy.ScalingLazyColumn
import androidx.wear.compose.foundation.lazy.items
import androidx.wear.compose.foundation.lazy.rememberScalingLazyListState
import androidx.wear.compose.material3.AppScaffold
import androidx.wear.compose.material3.Button
import androidx.wear.compose.material3.MaterialTheme
import androidx.wear.compose.material3.ScreenScaffold
import androidx.wear.compose.material3.Text
import androidx.wear.compose.ui.tooling.preview.WearPreviewDevices
import androidx.wear.compose.ui.tooling.preview.WearPreviewFontScales
import androidx.wear.remote.interactions.RemoteActivityHelper
import com.google.android.gms.wearable.CapabilityClient
import com.google.android.gms.wearable.Wearable
import org.json.JSONObject
import org.thosp.shared_resources.Utils
import org.thosp.yourlocalweather_wearos.R
import org.thosp.yourlocalweather_wearos.presentation.theme.YourlocalweatherTheme
import org.thosp.yourlocalweather_wearos.utils.StringUtils
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.concurrent.Executors
import kotlin.math.roundToInt

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        installSplashScreen()
        super.onCreate(savedInstanceState)
        setContent {
            WearApp()
        }
    }
}

data class DailyForecast(
    val dayOfYear: Int,
    val minTemp: Int,
    val maxTemp: Int,
    val precipitation: Double,
    val weatherId: String
)

data class WeatherDisplayData(
    val locationName: String = "--",
    val currentTemp: Int = 0,
    val apparentTemp: Int = 0,
    val tempUnit: String = "°C",
    val humidity: Int = 0,
    val weatherDescription: String = "--",
    val sunrise: Long = 0L,
    val sunset: Long = 0L,
    val windSpeed: Double = 0.0,
    val pressure: Double = 0.0,
    val cloudiness: Int = 0,
    val dailyForecasts: List<DailyForecast> = emptyList(),
)

val weatherIcons = FontFamily(Font(R.font.weathericons))

@Composable
private fun rememberWearScreenPadding(): WearScreenPadding {
    val configuration = LocalConfiguration.current
    return remember(
        configuration.screenWidthDp,
        configuration.screenHeightDp,
        configuration.isScreenRound,
    ) {
        WearLayoutSpec.calculateScreenPadding(
            screenWidthDp = configuration.screenWidthDp,
            screenHeightDp = configuration.screenHeightDp,
            isScreenRound = configuration.isScreenRound,
        )
    }
}

@Composable
fun WearApp() {
    YourlocalweatherTheme {
        val context = LocalContext.current

        val weatherDataJson = remember {
            val prefs = context.getSharedPreferences("WeatherPrefs", Context.MODE_PRIVATE)
            prefs.getString("weather_data_json", null)
        }

        var appStatus by remember { mutableStateOf(CompanionAppStatus.CHECKING) }

        if (weatherDataJson == null) {
            LaunchedEffect(Unit) {
                val capabilityClient = Wearable.getCapabilityClient(context)

                capabilityClient.getCapability(
                    "your_local_weather_mobile",
                    CapabilityClient.FILTER_ALL
                )
                    .addOnSuccessListener { capabilityInfo ->
                        appStatus = if (capabilityInfo.nodes.isEmpty()) {
                            CompanionAppStatus.MISSING
                        } else {
                            CompanionAppStatus.INSTALLED
                        }
                    }
                    .addOnFailureListener {
                        appStatus = CompanionAppStatus.MISSING
                    }
            }

            DisposableEffect(Unit) {
                val capabilityClient = Wearable.getCapabilityClient(context)

                val listener = CapabilityClient.OnCapabilityChangedListener { capabilityInfo ->
                    appStatus = if (capabilityInfo.nodes.isNotEmpty()) {
                        CompanionAppStatus.INSTALLED
                    } else {
                        CompanionAppStatus.MISSING
                    }
                }
                capabilityClient.addListener(listener, "your_local_weather_mobile")
                onDispose {
                    capabilityClient.removeListener(listener)
                }
            }
        } else {
            appStatus = CompanionAppStatus.INSTALLED
        }

        AppScaffold {
            when (appStatus) {
                CompanionAppStatus.CHECKING -> {
                    CheckingConnectionScreen()
                }

                CompanionAppStatus.MISSING -> {
                    val toastText = stringResource(R.string.wearos_main_activity_not_connected)
                    MissingCompanionScreen(
                        onInstallClick = {
                            val nodeClient = Wearable.getNodeClient(context)
                            nodeClient.connectedNodes.addOnSuccessListener { nodes ->
                                if (nodes.isNotEmpty()) {
                                    openPlayStoreOnPhone(context, nodes.first().id)
                                } else {
                                    Toast.makeText(context, toastText, Toast.LENGTH_SHORT).show()
                                }
                            }
                        }
                    )
                }

                CompanionAppStatus.INSTALLED -> {
                    val weatherData = remember(weatherDataJson) {
                        parseWeatherDisplayData(context, weatherDataJson)
                    }
                    WeatherScreen(weatherData = weatherData)
                }
            }
        }
    }
}

private fun parseWeatherDisplayData(
    context: Context,
    weatherDataJson: String?,
): WeatherDisplayData {
    if (weatherDataJson == null) return WeatherDisplayData()
    return try {
        val json = JSONObject(weatherDataJson)
        val forecasts = mutableListOf<DailyForecast>()
        val dailyForecastJson = json.optJSONArray("dailyForecast")
        if (dailyForecastJson != null) {
            for (i in 0 until dailyForecastJson.length()) {
                val forecastJson = dailyForecastJson.getJSONObject(i)
                val precipitation =
                    forecastJson.optDouble("maxRain", 0.0) + forecastJson.optDouble("maxSnow", 0.0)
                forecasts.add(
                    DailyForecast(
                        dayOfYear = forecastJson.getInt("dayOfYear"),
                        minTemp = forecastJson.getDouble("minTemp").roundToInt(),
                        maxTemp = forecastJson.getDouble("maxTemp").roundToInt(),
                        precipitation = precipitation,
                        weatherId = Utils.getStrIcon(
                            context,
                            forecastJson.optInt("weatherId", 0),
                            0,
                            0
                        )
                    )
                )
            }
        }

        WeatherDisplayData(
            locationName = json.optString("locationName", "--"),
            currentTemp = json.optDouble("currentTemperature", 0.0).roundToInt(),
            apparentTemp = json.optDouble("apparentTemperature", 0.0).roundToInt(),
            tempUnit = json.optString("temperatureUnit", "°C"),
            humidity = json.optInt("humidity", 0),
            weatherDescription = json.optString("weatherDescription", "--"),
            sunrise = json.optLong("sunrise", 0),
            sunset = json.optLong("sunset", 0),
            windSpeed = json.optDouble("windSpeed", 0.0),
            pressure = json.optDouble("pressure", 0.0),
            cloudiness = json.optInt("cloudiness", 0),
            dailyForecasts = forecasts.sortedBy { it.dayOfYear },
        )
    } catch (e: Exception) {
        Log.e("MainActivity", "Error parsing weather data", e)
        WeatherDisplayData()
    }
}

@Composable
fun CheckingConnectionScreen() {
    val padding = rememberWearScreenPadding()
    val scrollState = rememberScrollState()
    val contentPadding = PaddingValues(
        top = padding.topDp.dp,
        bottom = padding.topDp.dp,
        start = (padding.horizontalDp + padding.headerExtraHorizontalDp).dp,
        end = (padding.horizontalDp + padding.headerExtraHorizontalDp).dp,
    )

    ScreenScaffold(
        scrollState = scrollState,
        contentPadding = contentPadding,
    ) { scaffoldPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
                .verticalScroll(scrollState)
                .padding(scaffoldPadding),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Text(
                text = stringResource(R.string.wearos_main_activity_checking_connection),
                color = MaterialTheme.colorScheme.onBackground,
                textAlign = TextAlign.Center,
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

@Composable
fun MissingCompanionScreen(onInstallClick: () -> Unit) {
    val padding = rememberWearScreenPadding()
    val listState = rememberScalingLazyListState(initialCenterItemIndex = 0)
    val contentPadding = PaddingValues(
        top = padding.topDp.dp,
        bottom = padding.bottomDp.dp,
        start = padding.horizontalDp.dp,
        end = padding.horizontalDp.dp,
    )

    ScreenScaffold(
        scrollState = listState,
        contentPadding = contentPadding,
    ) { scaffoldPadding ->
        ScalingLazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background),
            state = listState,
            autoCentering = null,
            contentPadding = scaffoldPadding,
            verticalArrangement = Arrangement.spacedBy(8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            item {
                Text(
                    text = stringResource(R.string.wearos_main_activity_missing_connection_label),
                    color = MaterialTheme.colorScheme.onBackground,
                    textAlign = TextAlign.Center,
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = padding.headerExtraHorizontalDp.dp),
                )
            }

            item {
                Text(
                    text = stringResource(R.string.wearos_main_activity_missing_connection_info),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 2.dp),
                )
            }

            item {
                Button(
                    onClick = onInstallClick,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(
                            top = 4.dp,
                            start = padding.buttonExtraHorizontalDp.dp,
                            end = padding.buttonExtraHorizontalDp.dp,
                        ),
                ) {
                    Text(
                        text = stringResource(R.string.activity_wearos_app_install_from_play),
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun WeatherScreen(weatherData: WeatherDisplayData) {
    val padding = rememberWearScreenPadding()
    val sdf = remember { SimpleDateFormat("HH:mm", Locale.getDefault()) }
    val itemDateFormat = remember { SimpleDateFormat("EEE, d. MMM", Locale.getDefault()) }
    val listState = rememberScalingLazyListState(initialCenterItemIndex = 0)
    val formattedLocation = remember(weatherData.locationName) {
        StringUtils.formatLocationName(weatherData.locationName)
    }

    val filteredForecasts = remember(weatherData.dailyForecasts) {
        val cal = Calendar.getInstance()
        val currentHour = cal.get(Calendar.HOUR_OF_DAY)
        val todayDayOfYear = cal.get(Calendar.DAY_OF_YEAR)
        weatherData.dailyForecasts.filter { forecast ->
            !(currentHour >= 20 && forecast.dayOfYear == todayDayOfYear)
        }
    }

    val calendarHelper = Calendar.getInstance()
    val todayDayOfYear = calendarHelper.get(Calendar.DAY_OF_YEAR)
    calendarHelper.add(Calendar.DAY_OF_YEAR, 1)
    val tomorrowDayOfYear = calendarHelper.get(Calendar.DAY_OF_YEAR)
    calendarHelper.add(Calendar.DAY_OF_YEAR, 1)
    val dayAfterTomorrowDayOfYear = calendarHelper.get(Calendar.DAY_OF_YEAR)

    val contentPadding = PaddingValues(
        top = padding.topDp.dp,
        bottom = padding.bottomDp.dp,
        start = padding.horizontalDp.dp,
        end = padding.horizontalDp.dp,
    )

    ScreenScaffold(
        scrollState = listState,
        contentPadding = contentPadding,
    ) { scaffoldPadding ->
        ScalingLazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background),
            state = listState,
            autoCentering = null,
            contentPadding = scaffoldPadding,
            verticalArrangement = Arrangement.spacedBy(6.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            item {
                Text(
                    text = formattedLocation,
                    style = MaterialTheme.typography.titleMedium,
                    textAlign = TextAlign.Center,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = padding.headerExtraHorizontalDp.dp),
                )
            }
            item {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text(
                        text = "${weatherData.currentTemp}${weatherData.tempUnit}",
                        style = MaterialTheme.typography.displaySmall,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Text(
                        text = "(~${weatherData.apparentTemp}${weatherData.tempUnit})",
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
            item {
                Text(
                    text = weatherData.weatherDescription,
                    style = MaterialTheme.typography.bodyLarge,
                    textAlign = TextAlign.Center,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 6.dp),
                )
            }
            item {
                MetricsPairRow(
                    leftIcon = stringResource(R.string.icon_humidity),
                    leftText = "${weatherData.humidity}%",
                    rightIcon = stringResource(R.string.icon_barometer),
                    rightText = "${weatherData.pressure.roundToInt()} hPa",
                )
            }
            item {
                MetricsPairRow(
                    leftIcon = stringResource(R.string.icon_wind),
                    leftText = "${weatherData.windSpeed.roundToInt()} m/s",
                    rightIcon = stringResource(R.string.icon_cloudiness),
                    rightText = "${weatherData.cloudiness}%",
                )
            }
            item {
                MetricsPairRow(
                    leftIcon = stringResource(R.string.icon_sunrise),
                    leftText = if (weatherData.sunrise > 0) sdf.format(Date(weatherData.sunrise * 1000)) else "--:--",
                    rightIcon = stringResource(R.string.icon_sunset),
                    rightText = if (weatherData.sunset > 0) sdf.format(Date(weatherData.sunset * 1000)) else "--:--",
                    modifier = Modifier.padding(bottom = 6.dp),
                )
            }

            if (filteredForecasts.isNotEmpty()) {
                item {
                    Text(
                        text = stringResource(R.string.label_activity_weather_forecast),
                        style = MaterialTheme.typography.titleMedium,
                        textAlign = TextAlign.Center,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 8.dp, bottom = 2.dp),
                    )
                }
            }

            items(filteredForecasts) { forecast ->
                val dateText = when (forecast.dayOfYear) {
                    todayDayOfYear -> stringResource(R.string.today)
                    tomorrowDayOfYear -> stringResource(R.string.tomorrow)
                    dayAfterTomorrowDayOfYear -> stringResource(R.string.day_after_tomorrow)
                    else -> {
                        val calendar = Calendar.getInstance()
                        val currentYear = calendar.get(Calendar.YEAR)
                        calendar.set(Calendar.YEAR, currentYear)
                        calendar.set(Calendar.DAY_OF_YEAR, forecast.dayOfYear)

                        if (forecast.dayOfYear < todayDayOfYear) {
                            calendar.add(Calendar.YEAR, 1)
                        }
                        itemDateFormat.format(calendar.time)
                    }
                }

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 4.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text(
                        text = dateText,
                        style = MaterialTheme.typography.bodyMedium,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Text(
                        text = "${forecast.minTemp}${weatherData.tempUnit} / ${forecast.maxTemp}${weatherData.tempUnit}",
                        style = MaterialTheme.typography.bodyMedium,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    if (forecast.precipitation > 0) {
                        FlowRow(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(4.dp, Alignment.CenterHorizontally),
                            itemVerticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = stringResource(R.string.wi_rain),
                                fontFamily = weatherIcons,
                                fontSize = 16.sp,
                            )
                            Text(
                                text = String.format(
                                    Locale.getDefault(),
                                    "%.1f mm",
                                    forecast.precipitation,
                                ),
                                style = MaterialTheme.typography.bodyMedium,
                                textAlign = TextAlign.Center,
                            )
                        }
                    }

                    Text(
                        text = forecast.weatherId,
                        fontFamily = weatherIcons,
                        fontSize = 24.sp,
                        color = MaterialTheme.colorScheme.onSurface,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun MetricsPairRow(
    leftIcon: String,
    leftText: String,
    rightIcon: String,
    rightText: String,
    modifier: Modifier = Modifier,
) {
    FlowRow(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterHorizontally),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        IconWithText(leftIcon, leftText)
        IconWithText(rightIcon, rightText)
    }
}

fun openPlayStoreOnPhone(context: Context, phoneNodeId: String) {
    val intent = Intent(Intent.ACTION_VIEW)
        .addCategory(Intent.CATEGORY_BROWSABLE)
        .setData("market://details?id=org.thosp.yourlocalweather".toUri())

    val executor = Executors.newSingleThreadExecutor()
    val remoteActivityHelper = RemoteActivityHelper(context, executor)

    remoteActivityHelper.startRemoteActivity(intent, phoneNodeId)
}

@Composable
fun IconWithText(icon: String, text: String) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
        modifier = Modifier.padding(horizontal = 4.dp),
    ) {
        Text(
            text = icon,
            fontFamily = weatherIcons,
            fontSize = 24.sp,
            textAlign = TextAlign.Center,
        )
        Text(
            text = text,
            style = MaterialTheme.typography.bodySmall,
            textAlign = TextAlign.Center,
        )
    }
}

@WearPreviewDevices
@WearPreviewFontScales
@Composable
fun MissingCompanionPreview() {
    YourlocalweatherTheme {
        AppScaffold {
            MissingCompanionScreen(onInstallClick = {})
        }
    }
}

@WearPreviewDevices
@WearPreviewFontScales
@Composable
fun WeatherScreenPreview() {
    val cal = Calendar.getInstance()
    val today = cal.get(Calendar.DAY_OF_YEAR)
    YourlocalweatherTheme {
        AppScaffold {
            WeatherScreen(
                weatherData = WeatherDisplayData(
                    locationName = "Praha 8, Karlín, Czech Republic",
                    currentTemp = 22,
                    apparentTemp = 25,
                    tempUnit = "°C",
                    humidity = 65,
                    weatherDescription = "Partly cloudy",
                    sunrise = 1710050400L,
                    sunset = 1710093600L,
                    windSpeed = 4.0,
                    pressure = 1013.0,
                    cloudiness = 40,
                    dailyForecasts = listOf(
                        DailyForecast(today, 15, 25, 2.5, "\uF002"),
                        DailyForecast(today + 1, 14, 23, 0.0, "\uF00D"),
                    ),
                )
            )
        }
    }
}
