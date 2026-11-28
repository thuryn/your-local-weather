package org.thosp.yourlocalweather

import android.Manifest
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.location.LocationManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.widget.Toast
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import androidx.preference.PreferenceManager
import kotlinx.coroutines.launch
import org.thosp.yourlocalweather.events.AppEvent
import org.thosp.yourlocalweather.events.AppEventListener
import org.thosp.yourlocalweather.events.AppEventsBus
import org.thosp.yourlocalweather.help.HelpActivity
import org.thosp.yourlocalweather.model.CurrentWeatherDbHelper
import org.thosp.yourlocalweather.model.Location
import org.thosp.yourlocalweather.model.LocationsDbHelper
import org.thosp.yourlocalweather.model.WeatherForecastDbHelper
import org.thosp.yourlocalweather.service.UpdateWeatherService
import org.thosp.yourlocalweather.service.WeatherRequestDataHolder
import org.thosp.yourlocalweather.settings.fragments.AboutPreferenceFragment
import org.thosp.yourlocalweather.ui.screens.WeatherAppShell
import org.thosp.yourlocalweather.ui.state.AppTab
import org.thosp.yourlocalweather.ui.state.WeatherAppUiState
import org.thosp.yourlocalweather.ui.state.WeatherDataLoader
import org.thosp.yourlocalweather.ui.theme.YourLocalWeatherTheme
import org.thosp.yourlocalweather.utils.ApiKeys
import org.thosp.yourlocalweather.utils.AppPreference
import org.thosp.yourlocalweather.utils.Constants
import org.thosp.yourlocalweather.utils.LanguageUtil
import org.thosp.yourlocalweather.utils.LocationServiceDispatcher
import org.thosp.yourlocalweather.utils.LogToFile.appendLog
import org.thosp.yourlocalweather.utils.PreferenceUtil
import org.thosp.yourlocalweather.utils.TemperatureUtil
import org.thosp.yourlocalweather.utils.Utils

class MainActivity : AppCompatActivity() {

    companion object {
        private const val TAG = "MainActivity"
        const val EXTRA_INITIAL_TAB = "extra_initial_tab"
        private const val STATE_CURRENT_TAB = "state_current_tab"
    }

    private val wearServiceManager: WearActivityManager by lazy { WearActivityManagerImpl(this) }
    private lateinit var connectionDetector: ConnectionDetector
    private lateinit var locationsDbHelper: LocationsDbHelper
    private lateinit var currentWeatherDbHelper: CurrentWeatherDbHelper
    private lateinit var weatherForecastDbHelper: WeatherForecastDbHelper

    private val mainHandler = Handler(Looper.getMainLooper())
    private var appEventListener: AppEventListener? = null
    @Volatile
    private var lastForecastRequestLocationId: Long = -1L
    @Volatile
    private var permissionsAndSettingsRequested = false

    private var uiState by mutableStateOf(WeatherAppUiState())
    private var currentTab by mutableStateOf(AppTab.WEATHER)
    private var snackbarMessageTrigger: ((String) -> Unit)? = null

    private val locationPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { result ->
        val granted = result[Manifest.permission.ACCESS_FINE_LOCATION] == true ||
            result[Manifest.permission.ACCESS_COARSE_LOCATION] == true
        permissionsAndSettingsRequested = false
        if (granted) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R &&
                ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_BACKGROUND_LOCATION) != PackageManager.PERMISSION_GRANTED
            ) {
                askPermissionForBackgroundUsage()
            } else {
                showSnackbar(getString(R.string.permission_available_location))
                detectLocation()
            }
        } else {
            YourLocalWeather.executor.submit {
                val autoLoc = locationsDbHelper.getLocationByOrderId(0)
                if (autoLoc != null) {
                    locationsDbHelper.updateEnabled(autoLoc.id, false)
                }
                scheduleReload()
            }
        }
    }

    private val backgroundLocationPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            showSnackbar(getString(R.string.permission_available_location))
        } else {
            showSnackbar(getString(R.string.permission_not_granted))
        }
    }

    override fun attachBaseContext(base: Context) {
        super.attachBaseContext(
            LanguageUtil.setLanguage(base, AppPreference.getInstance().getLanguage(base))
        )
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)

        val guideVersion = PreferenceManager.getDefaultSharedPreferences(this)
            .getInt(Constants.APP_INITIAL_GUIDE_VERSION, 0)
        if (guideVersion < 7) {
            startActivity(Intent(this, StartupActivity::class.java))
            finish()
            return
        }

        locationsDbHelper = LocationsDbHelper.getInstance(this)
        currentWeatherDbHelper = CurrentWeatherDbHelper.getInstance(this)
        weatherForecastDbHelper = WeatherForecastDbHelper.getInstance(this)
        connectionDetector = ConnectionDetector(applicationContext)

        currentTab = savedInstanceState?.getString(STATE_CURRENT_TAB)?.let { AppTab.fromRouteKey(it) }
            ?: resolveInitialTab(intent, savedInstanceState == null)
        initializeEventListener()

        YourLocalWeather.executor.submit {
            startAlarms()
            try {
                val widgetUpdateIntent = Intent("android.appwidget.action.APPWIDGET_UPDATE")
                widgetUpdateIntent.setPackage(baseContext.packageName)
                startService(widgetUpdateIntent)
            } catch (e: Exception) {
                appendLog(this, TAG, "Widget update start error", e)
            }
        }

        val isWearOsEnabled = resources.getBoolean(R.bool.is_wearos_enabled)

        setContent {
            val snackbarHostState = remember { SnackbarHostState() }
            val scope = rememberCoroutineScope()
            snackbarMessageTrigger = { message ->
                scope.launch {
                    snackbarHostState.currentSnackbarData?.dismiss()
                    snackbarHostState.showSnackbar(message)
                }
            }

            YourLocalWeatherTheme(themeMode = uiState.themeMode) {
                WeatherAppShell(
                    uiState = uiState,
                    currentTab = currentTab,
                    isWearOsEnabled = isWearOsEnabled,
                    snackbarHostState = snackbarHostState,
                    onSelectTab = { newTab ->
                        currentTab = newTab
                        if ((newTab == AppTab.FORECAST || newTab == AppTab.GRAPHS) && uiState.needsForecastFetch) {
                            requestForecastIfNeeded()
                        }
                    },
                    onRefreshWeather = { triggerWeatherRefresh("MAIN") },
                    onRefreshForecast = { triggerWeatherRefresh("FORECAST") },
                    onRefreshGraphs = { triggerWeatherRefresh("GRAPHS") },
                    onDetectLocation = { requestLocationDetection() },
                    onSwitchLocation = { switchToNextLocation() },
                    onShareWeather = { shareCurrentWeather() },
                    onDismissWearBanner = { uiState = uiState.copy(wearBanner = null) },
                    onToggleForecastMinMax = { enabled ->
                        AppPreference.setForecastMinMaxOnly(this@MainActivity, enabled)
                        reloadUiState()
                    },
                    onSaveForecastColumns = { columns ->
                        YourLocalWeather.executor.submit {
                            AppPreference.getInstance().setForecastActivityColumns(applicationContext, columns)
                            reloadUiState()
                        }
                    },
                    onSaveVisibleGraphs = { visible ->
                        AppPreference.setGraphsActivityVisibleGraphs(this@MainActivity, visible)
                        reloadUiState()
                    },
                    onSaveCombinedGraphValues = { combined ->
                        AppPreference.setCombinedGraphValues(this@MainActivity, combined)
                        reloadUiState()
                    },
                    onSaveGraphPastDays = { days ->
                        AppPreference.setGraphPastDays(this@MainActivity, days)
                        reloadUiState()
                    },
                    onSelectLocation = { location ->
                        selectLocation(location)
                    },
                    onToggleAutoLocation = { location ->
                        toggleAutoLocation(location)
                    },
                    onDeleteLocation = { location ->
                        deleteLocation(location)
                    },
                    onAddLocation = { openAddLocation() },
                    onChangeTheme = { newTheme ->
                        applyNewTheme(newTheme)
                    },
                    onOpenSettings = {
                        startActivity(Intent(this@MainActivity, SettingsActivity::class.java))
                    },
                    onOpenWearOs = {
                        if (isWearOsEnabled) {
                            val wearIntent = Intent().setClassName(
                                this@MainActivity,
                                "org.thosp.yourlocalweather.WearosActivity"
                            )
                            startActivity(wearIntent)
                        }
                    },
                    onOpenVoiceSettings = {
                        startActivity(Intent(this@MainActivity, VoiceSettingsActivity::class.java))
                    },
                    onOpenHelp = {
                        startActivity(Intent(this@MainActivity, HelpActivity::class.java))
                    },
                    onOpenAbout = {
                        val aboutIntent = Intent(this@MainActivity, SettingsActivity::class.java).apply {
                            putExtra(SettingsActivity.EXTRA_SHOW_FRAGMENT, AboutPreferenceFragment::class.java.name)
                            putExtra(SettingsActivity.EXTRA_SHOW_FRAGMENT_TITLE, R.string.preference_title_activity_about)
                        }
                        startActivity(aboutIntent)
                    },
                    onSendFeedback = { sendFeedbackEmail() }
                )
            }
        }
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putString(STATE_CURRENT_TAB, currentTab.routeKey)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        val extraTab = intent.getStringExtra(EXTRA_INITIAL_TAB)
        if (!extraTab.isNullOrBlank()) {
            currentTab = AppTab.fromRouteKey(extraTab)
        }
        reloadUiState()
    }

    override fun onResume() {
        super.onResume()
        appEventListener?.let { AppEventsBus.registerListener(it) }
        reloadUiState(triggerAutoUpdateIfConfigured = true)
        wearServiceManager.checkWearables { banner ->
            uiState = uiState.copy(wearBanner = banner)
        }
    }

    override fun onPause() {
        super.onPause()
        appEventListener?.let { AppEventsBus.unregisterListener(it) }
    }

    private fun resolveInitialTab(launchIntent: Intent?, isFreshLaunch: Boolean): AppTab {
        val explicitTab = launchIntent?.getStringExtra(EXTRA_INITIAL_TAB)
        if (!explicitTab.isNullOrBlank()) {
            return AppTab.fromRouteKey(explicitTab)
        }
        if (isFreshLaunch && launchIntent != null &&
            Intent.ACTION_MAIN == launchIntent.action &&
            launchIntent.hasCategory(Intent.CATEGORY_LAUNCHER)
        ) {
            val startScreen = PreferenceManager.getDefaultSharedPreferences(this)
                .getString(Constants.KEY_PREF_START_SCREEN, "main_screen")
            return when (startScreen) {
                "forecast_screen" -> AppTab.FORECAST
                "graphs_screen" -> AppTab.GRAPHS
                else -> AppTab.WEATHER
            }
        }
        return AppTab.WEATHER
    }

    private fun startAlarms() {
        appendLog(this, TAG, "scheduleStart at boot, SDK=", Build.VERSION.SDK_INT)
        try {
            val intentToStartUpdate = Intent("org.thosp.yourlocalweather.action.START_ALARM_SERVICE")
            intentToStartUpdate.setPackage(baseContext.packageName)
            startService(intentToStartUpdate)
        } catch (e: Exception) {
            appendLog(this, TAG, "Error starting alarm service", e)
        }
    }

    private fun initializeEventListener() {
        appEventListener = AppEventListener { event ->
            when (event) {
                is AppEvent.AddressResolution -> {
                    reloadUiState()
                }
                is AppEvent.MainWeatherUpdate -> {
                    mainHandler.post {
                        uiState = uiState.copy(isRefreshing = false, isDetectingLocation = false)
                        if (event.result == UpdateWeatherService.ACTION_WEATHER_UPDATE_FAIL) {
                            Toast.makeText(this, getString(R.string.toast_parse_error), Toast.LENGTH_SHORT).show()
                        }
                    }
                    reloadUiState()
                }
                is AppEvent.ForecastWeatherUpdate -> {
                    mainHandler.post {
                        uiState = uiState.copy(isRefreshing = false)
                        if (event.result == UpdateWeatherService.ACTION_WEATHER_UPDATE_FAIL) {
                            Toast.makeText(this, getString(R.string.toast_parse_error), Toast.LENGTH_SHORT).show()
                        }
                    }
                    reloadUiState()
                }
                is AppEvent.GraphsWeatherUpdate -> {
                    mainHandler.post {
                        uiState = uiState.copy(isRefreshing = false)
                        if (event.result == UpdateWeatherService.ACTION_WEATHER_UPDATE_FAIL) {
                            Toast.makeText(this, getString(R.string.toast_parse_error), Toast.LENGTH_SHORT).show()
                        }
                    }
                    reloadUiState()
                }
            }
        }
    }

    private fun reloadUiState(triggerAutoUpdateIfConfigured: Boolean = false) {
        val appContext = applicationContext
        YourLocalWeather.executor.submit {
            val snapshot = WeatherDataLoader.loadAll(
                context = appContext,
                currentWearBanner = uiState.wearBanner,
                isRefreshing = uiState.isRefreshing,
                isDetectingLocation = uiState.isDetectingLocation
            )
            mainHandler.post {
                if (!isFinishing && !isDestroyed) {
                    uiState = snapshot
                }
            }

            val loc = snapshot.currentLocation
            if (loc != null) {
                if (snapshot.currentWeather?.hasWeather == false &&
                    (loc.latitude != 0.0 || loc.longitude != 0.0)
                ) {
                    sendMessageToCurrentWeatherService(loc, "MAIN")
                } else if (triggerAutoUpdateIfConfigured) {
                    val updateOnResume = PreferenceManager.getDefaultSharedPreferences(appContext)
                        .getBoolean(Constants.KEY_PREF_UPDATE_ON_RESUME, false)
                    if (updateOnResume && connectionDetector.isNetworkAvailableAndConnected) {
                        sendMessageToCurrentWeatherService(loc, "MAIN")
                    }
                }
                if (snapshot.needsForecastFetch &&
                    (snapshot.currentWeather?.mainScreenForecastMode != "none" ||
                        currentTab == AppTab.FORECAST ||
                        currentTab == AppTab.GRAPHS) &&
                    lastForecastRequestLocationId != loc.id
                ) {
                    lastForecastRequestLocationId = loc.id
                    sendMessageToCurrentWeatherService(loc, "FORECAST")
                }
            }
        }
    }

    private fun requestForecastIfNeeded() {
        val loc = uiState.currentLocation ?: return
        if (lastForecastRequestLocationId != loc.id) {
            lastForecastRequestLocationId = loc.id
            YourLocalWeather.executor.submit {
                sendMessageToCurrentWeatherService(loc, "FORECAST")
            }
        }
    }

    private fun scheduleReload(delayMs: Long = 220L) {
        mainHandler.postDelayed({ reloadUiState() }, delayMs)
    }

    private fun triggerWeatherRefresh(updateSource: String) {
        if (!connectionDetector.isNetworkAvailableAndConnected) {
            Toast.makeText(this, R.string.connection_not_found, Toast.LENGTH_SHORT).show()
            uiState = uiState.copy(isRefreshing = false)
            return
        }
        val loc = uiState.currentLocation
        if (loc == null || (loc.latitude == 0.0 && loc.longitude == 0.0)) {
            Toast.makeText(this, R.string.location_not_initialized, Toast.LENGTH_LONG).show()
            uiState = uiState.copy(isRefreshing = false)
            return
        }
        uiState = uiState.copy(isRefreshing = true)
        YourLocalWeather.executor.submit {
            val freshLoc = locationsDbHelper.getLocationById(loc.id) ?: loc
            sendMessageToCurrentWeatherService(freshLoc, updateSource)
        }
        // Safety timeout so refresh spinner never gets stuck if API rate-limits silently
        mainHandler.postDelayed({
            if (uiState.isRefreshing) {
                uiState = uiState.copy(isRefreshing = false)
                reloadUiState()
            }
        }, 12000L)
    }

    private fun sendMessageToCurrentWeatherService(location: Location, updateSource: String) {
        if (location.orderId == 0 &&
            location.longitude == 0.0 &&
            location.latitude == 0.0 &&
            (location.address == null || location.lastLocationUpdate == 0L)
        ) {
            return
        }
        val intent = Intent("org.thosp.yourlocalweather.action.START_WEATHER_UPDATE").apply {
            setPackage(baseContext.packageName)
            putExtra(
                "weatherRequest",
                WeatherRequestDataHolder(
                    location.id,
                    updateSource,
                    UpdateWeatherService.START_CURRENT_WEATHER_UPDATE
                )
            )
        }
        startService(intent)
    }

    private fun switchToNextLocation() {
        YourLocalWeather.executor.submit {
            val current = uiState.currentLocation
            var newOrderId = if (current != null) current.orderId + 1 else 0
            var nextLoc = locationsDbHelper.getLocationByOrderId(newOrderId)
            if (nextLoc == null) {
                newOrderId = 0
                nextLoc = locationsDbHelper.getLocationByOrderId(newOrderId)
                if (nextLoc != null && nextLoc.orderId == 0 && !nextLoc.isEnabled && locationsDbHelper.getAllRows().size > 1) {
                    nextLoc = locationsDbHelper.getLocationByOrderId(1)
                }
            }
            if (nextLoc != null) {
                AppPreference.setCurrentLocationId(applicationContext, nextLoc)
                lastForecastRequestLocationId = -1L
                reloadUiState()
            }
        }
    }

    private fun selectLocation(location: Location) {
        YourLocalWeather.executor.submit {
            AppPreference.setCurrentLocationId(applicationContext, location)
            lastForecastRequestLocationId = -1L
            reloadUiState()
        }
    }

    private fun toggleAutoLocation(location: Location) {
        val turningOn = !location.isEnabled
        if (turningOn && uiState.activeLocationsCount >= uiState.maxAllowedLocations) {
            showSnackbar(getString(R.string.snackbar_add_location_disabled, ApiKeys.getAvailableLocations(this)))
            return
        }
        YourLocalWeather.executor.submit {
            locationsDbHelper.updateEnabled(location.id, turningOn)
            val restartIntent = Intent("org.thosp.yourlocalweather.action.RESTART_ALARM_SERVICE").apply {
                setPackage(baseContext.packageName)
            }
            startService(restartIntent)
            sendMessageToReconciliationDbService()
            scheduleReload(250L)
        }
    }

    private fun deleteLocation(location: Location) {
        YourLocalWeather.executor.submit {
            val orderId = location.orderId
            currentWeatherDbHelper.deleteRecordByLocation(location)
            weatherForecastDbHelper.deleteRecordByLocation(location)
            locationsDbHelper.deleteRecordFromTable(location)

            if (orderId == 1) {
                val restartIntent = Intent("org.thosp.yourlocalweather.action.RESTART_ALARM_SERVICE").apply {
                    setPackage(baseContext.packageName)
                }
                startService(restartIntent)
            }
            sendMessageToReconciliationDbService()
            scheduleReload(280L)
        }
    }

    private fun openAddLocation() {
        if (uiState.activeLocationsCount >= uiState.maxAllowedLocations) {
            showSnackbar(getString(R.string.snackbar_add_location_disabled, ApiKeys.getAvailableLocations(this)))
        } else {
            startActivity(Intent(this, SearchActivity::class.java))
        }
    }

    private fun sendMessageToReconciliationDbService() {
        val intent = Intent("org.thosp.yourlocalweather.action.START_RECONCILIATION").apply {
            setPackage(baseContext.packageName)
            putExtra("force", true)
        }
        startService(intent)
    }

    private fun applyNewTheme(newTheme: PreferenceUtil.Theme) {
        PreferenceManager.getDefaultSharedPreferences(this)
            .edit()
            .putString(Constants.PREF_THEME, newTheme.name)
            .apply()
        YourLocalWeather.applyTheme(this)
        uiState = uiState.copy(themeMode = newTheme)
    }

    private fun shareCurrentWeather() {
        val loc = uiState.currentLocation ?: return
        val appContext = applicationContext
        YourLocalWeather.executor.submit {
            val record = currentWeatherDbHelper.getWeather(loc.id)
            val weather = record?.weather
            if (record == null || weather == null) {
                mainHandler.post {
                    Toast.makeText(
                        this@MainActivity,
                        getString(R.string.current_weather_has_not_been_fetched),
                        Toast.LENGTH_LONG
                    ).show()
                }
                return@submit
            }
            val tempType = AppPreference.getTemeratureTypeFromPreferences(appContext)
            val windUnit = AppPreference.getWindUnitFromPreferences(appContext)
            val timeStyle = AppPreference.getTimeStylePreference(appContext)
            val tempUnit = AppPreference.getTemperatureUnitFromPreferences(appContext)

            val tempWithUnit = TemperatureUtil.getTemperatureWithUnit(
                appContext, weather, loc.latitude, record.lastUpdatedTime, tempType, tempUnit, loc.locale
            )
            val localWind = AppPreference.getWindWithUnit(
                appContext, weather.windSpeed, weather.windDirection, windUnit, loc.locale
            )
            val desc = Utils.getWeatherDescription(appContext, weather)
            val sunrise = Utils.unixTimeToFormatTime(appContext, weather.sunrise, timeStyle, loc.locale)
            val sunset = Utils.unixTimeToFormatTime(appContext, weather.sunset, timeStyle, loc.locale)

            val shareText = appContext.getString(
                R.string.share_weather_descritpion,
                Utils.getLocationForSharingFromAddress(loc.address),
                tempWithUnit,
                desc,
                localWind.getWindSpeed(1),
                localWind.windUnit,
                sunrise,
                sunset
            )

            val shareIntent = Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                putExtra(Intent.EXTRA_TEXT, shareText)
            }
            mainHandler.post {
                if (!isFinishing && !isDestroyed) {
                    try {
                        val chooser = Intent.createChooser(shareIntent, getString(R.string.share_weather_title))
                        startActivity(chooser)
                    } catch (e: ActivityNotFoundException) {
                        Toast.makeText(this@MainActivity, getString(R.string.share_weather_app_not_found), Toast.LENGTH_LONG).show()
                    }
                }
            }
        }
    }

    private fun sendFeedbackEmail() {
        val sendMessage = Intent(Intent.ACTION_SEND).apply {
            type = "message/rfc822"
            putExtra(Intent.EXTRA_EMAIL, arrayOf(getString(R.string.feedback_email)))
        }
        try {
            startActivity(Intent.createChooser(sendMessage, getString(R.string.nav_feedback)))
        } catch (_: ActivityNotFoundException) {
            Toast.makeText(this, getString(R.string.share_weather_app_not_found), Toast.LENGTH_SHORT).show()
        }
    }

    private fun requestLocationDetection() {
        if (checkPermissionsSettingsAndShowAlert()) {
            detectLocation()
        }
    }

    private fun detectLocation() {
        YourLocalWeather.executor.submit {
            val autoLoc = locationsDbHelper.getLocationByOrderId(0)
            if (autoLoc == null || !autoLoc.isEnabled) {
                mainHandler.post {
                    startActivity(Intent(this@MainActivity, SearchActivity::class.java))
                }
                return@submit
            }
            mainHandler.post {
                uiState = uiState.copy(isDetectingLocation = true)
                showSnackbar(getString(R.string.progressDialog_gps_locate))
            }
            val currentLoc = uiState.currentLocation ?: autoLoc
            val startLocationIntent = Intent("org.thosp.yourlocalweather.action.START_LOCATION_AND_WEATHER_UPDATE").apply {
                setPackage(baseContext.packageName)
                putExtra("updateSource", "MAIN")
                putExtra("locationId", currentLoc.id)
            }
            val started = LocationServiceDispatcher.startLocationAndWeatherUpdate(this@MainActivity, startLocationIntent)
            if (!started) {
                permissionsAndSettingsRequested = false
                mainHandler.post {
                    uiState = uiState.copy(isDetectingLocation = false)
                    checkPermissionsSettingsAndShowAlert()
                }
                sendMessageToCurrentWeatherService(currentLoc, "MAIN")
            } else {
                mainHandler.postDelayed({
                    if (uiState.isDetectingLocation) {
                        uiState = uiState.copy(isDetectingLocation = false)
                        reloadUiState()
                    }
                }, 15000L)
            }
        }
    }

    private fun checkPermissionsSettingsAndShowAlert(): Boolean {
        if (permissionsAndSettingsRequested) {
            return true
        }
        val autoLocation = locationsDbHelper.getLocationByOrderId(0) ?: return true
        val hasFine = ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED
        val hasCoarse = ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED
        if (!autoLocation.isEnabled || hasFine || hasCoarse) {
            return true
        }
        permissionsAndSettingsRequested = true

        val locationManager = getSystemService(Context.LOCATION_SERVICE) as LocationManager
        val isGpsEnabled = locationManager.allProviders.contains(LocationManager.GPS_PROVIDER) &&
            locationManager.isProviderEnabled(LocationManager.GPS_PROVIDER)
        val isNetworkEnabled = locationManager.allProviders.contains(LocationManager.NETWORK_PROVIDER) &&
            locationManager.isProviderEnabled(LocationManager.NETWORK_PROVIDER)
        val geocoder = AppPreference.getLocationGeocoderSource(this)
        val gpsNotEnabled = !isGpsEnabled && AppPreference.isGpsEnabledByPreferences(this)
        val networkNotEnabled = !isNetworkEnabled && "location_geocoder_system" == geocoder

        val alert = AlertDialog.Builder(this)
            .setTitle(R.string.alertDialog_location_permission_title)

        if (gpsNotEnabled || networkNotEnabled) {
            alert.setMessage(R.string.alertDialog_location_permission_message_location_phone_settings)
                .setPositiveButton(R.string.alertDialog_location_permission_positiveButton_settings) { _, _ ->
                    permissionsAndSettingsRequested = false
                    startActivity(Intent(Settings.ACTION_LOCATION_SOURCE_SETTINGS))
                }
        } else {
            val permissions = mutableListOf<String>()
            val msg = StringBuilder()
            if (AppPreference.isGpsEnabledByPreferences(this) && isGpsEnabled && !hasFine) {
                msg.append(getString(R.string.alertDialog_location_permission_message_location_phone_settings)).append("\n\n")
                permissions.add(Manifest.permission.ACCESS_FINE_LOCATION)
            }
            if (isNetworkEnabled && !hasCoarse) {
                msg.append(getString(R.string.alertDialog_location_permission_message_location_network_permission))
                permissions.add(Manifest.permission.ACCESS_COARSE_LOCATION)
            }
            if (permissions.isEmpty()) {
                permissions.add(Manifest.permission.ACCESS_FINE_LOCATION)
                permissions.add(Manifest.permission.ACCESS_COARSE_LOCATION)
                msg.append(getString(R.string.alertDialog_location_permission_message_location_network_permission))
            }
            alert.setMessage(msg.toString())
                .setPositiveButton(R.string.alertDialog_location_permission_positiveButton_permissions) { _, _ ->
                    locationPermissionLauncher.launch(permissions.toTypedArray())
                }
        }

        alert.setNegativeButton(R.string.alertDialog_location_permission_negativeButton) { dialog, _ ->
            permissionsAndSettingsRequested = false
            dialog.cancel()
        }
        alert.show()
        return false
    }

    private fun askPermissionForBackgroundUsage() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) return
        if (ActivityCompat.shouldShowRequestPermissionRationale(this, Manifest.permission.ACCESS_BACKGROUND_LOCATION)) {
            var message = getString(R.string.alertDialog_background_location_permission_message)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                message += " " + packageManager.backgroundPermissionOptionLabel
            }
            AlertDialog.Builder(this)
                .setTitle(R.string.alertDialog_background_location_permission_title)
                .setMessage(message)
                .setPositiveButton(R.string.alertDialog_location_permission_positiveButton_settings) { _, _ ->
                    backgroundLocationPermissionLauncher.launch(Manifest.permission.ACCESS_BACKGROUND_LOCATION)
                }
                .setNegativeButton(R.string.alertDialog_location_permission_negativeButton) { _, _ ->
                    showSnackbar(getString(R.string.permission_not_granted))
                }
                .show()
        } else {
            backgroundLocationPermissionLauncher.launch(Manifest.permission.ACCESS_BACKGROUND_LOCATION)
        }
    }

    private fun showSnackbar(message: String) {
        mainHandler.post {
            snackbarMessageTrigger?.invoke(message)
        }
    }
}
