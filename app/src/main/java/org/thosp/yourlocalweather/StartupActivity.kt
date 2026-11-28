package org.thosp.yourlocalweather

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.PowerManager
import android.provider.Settings
import android.widget.Toast
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.MyLocation
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.preference.PreferenceManager
import org.thosp.yourlocalweather.model.LocationsDbHelper
import org.thosp.yourlocalweather.ui.components.AccentIconBox
import org.thosp.yourlocalweather.ui.components.WeatherBadge
import org.thosp.yourlocalweather.ui.components.WeatherCard
import org.thosp.yourlocalweather.ui.theme.WeatherTheme
import org.thosp.yourlocalweather.ui.theme.YourLocalWeatherTheme
import org.thosp.yourlocalweather.utils.AppPreference
import org.thosp.yourlocalweather.utils.Constants
import org.thosp.yourlocalweather.utils.LanguageUtil
import org.thosp.yourlocalweather.utils.LocationServiceDispatcher

private data class StartupPermissionsState(
    val hasForegroundLocation: Boolean = false,
    val hasBackgroundLocation: Boolean = false,
    val hasNotifications: Boolean = false,
    val isIgnoringBattery: Boolean = false
)

class StartupActivity : AppCompatActivity() {

    private var permState by mutableStateOf(StartupPermissionsState())

    private val locationPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) {
        refreshPermissionsState()
        triggerInitialLocationFetch()
    }

    private val bgLocationPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) {
        refreshPermissionsState()
        triggerInitialLocationFetch()
    }

    private val notificationPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) {
        refreshPermissionsState()
    }

    override fun attachBaseContext(base: Context) {
        super.attachBaseContext(
            LanguageUtil.setLanguage(base, AppPreference.getInstance().getLanguage(base))
        )
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        refreshPermissionsState()

        setContent {
            YourLocalWeatherTheme {
                StartupScreen(
                    state = permState,
                    onRequestForegroundLocation = { requestForegroundLocationPermission() },
                    onRequestBackgroundLocation = { requestBackgroundLocationPermission() },
                    onRequestNotifications = { requestNotificationPermission() },
                    onRequestBatteryExemption = { requestBatteryOptimizationExemption() },
                    onFinish = { finishStartup() }
                )
            }
        }
    }

    override fun onResume() {
        super.onResume()
        refreshPermissionsState()
        triggerInitialLocationFetch()
    }

    private fun refreshPermissionsState() {
        val hasFg = ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED ||
            ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED
        val hasBg = Build.VERSION.SDK_INT < Build.VERSION_CODES.Q ||
            ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_BACKGROUND_LOCATION) == PackageManager.PERMISSION_GRANTED
        val hasNotif = Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
            ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
        val pm = getSystemService(Context.POWER_SERVICE) as? PowerManager
        val ignoringBattery = Build.VERSION.SDK_INT < Build.VERSION_CODES.M ||
            (pm != null && pm.isIgnoringBatteryOptimizations(packageName))

        permState = StartupPermissionsState(
            hasForegroundLocation = hasFg,
            hasBackgroundLocation = hasBg,
            hasNotifications = hasNotif,
            isIgnoringBattery = ignoringBattery
        )
    }

    private fun triggerInitialLocationFetch() {
        val hasForeground = ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED ||
            ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED
        if (hasForeground) {
            val locationsDbHelper = LocationsDbHelper.getInstance(this)
            val autoLocation = locationsDbHelper.getLocationByOrderId(0)
            if (autoLocation != null) {
                locationsDbHelper.updateEnabled(autoLocation.id, true)
                val startLocationUpdateIntent = Intent("org.thosp.yourlocalweather.action.START_LOCATION_AND_WEATHER_UPDATE").apply {
                    putExtra("updateSource", "MAIN")
                    putExtra("locationId", autoLocation.id)
                }
                LocationServiceDispatcher.startLocationAndWeatherUpdate(this, startLocationUpdateIntent)
            }
        }
    }

    private fun requestForegroundLocationPermission() {
        locationPermissionLauncher.launch(
            arrayOf(
                Manifest.permission.ACCESS_FINE_LOCATION,
                Manifest.permission.ACCESS_COARSE_LOCATION
            )
        )
    }

    private fun requestBackgroundLocationPermission() {
        if (!permState.hasForegroundLocation) {
            Toast.makeText(this, R.string.startup_grant_foreground_first, Toast.LENGTH_LONG).show()
            return
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            bgLocationPermissionLauncher.launch(Manifest.permission.ACCESS_BACKGROUND_LOCATION)
        }
    }

    private fun requestNotificationPermission() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        } else {
            Toast.makeText(this, R.string.startup_notifications_granted, Toast.LENGTH_SHORT).show()
        }
    }

    private fun requestBatteryOptimizationExemption() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            try {
                val intent = Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS).apply {
                    data = Uri.parse("package:$packageName")
                }
                startActivity(intent)
            } catch (_: Exception) {
                startActivity(Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS))
            }
        }
    }

    private fun finishStartup() {
        val preferences = PreferenceManager.getDefaultSharedPreferences(this).edit()
        val locationsDbHelper = LocationsDbHelper.getInstance(this)
        val autoLocation = locationsDbHelper.getLocationByOrderId(0)
        if (autoLocation != null) {
            locationsDbHelper.updateEnabled(autoLocation.id, true)
        }
        preferences.putBoolean(Constants.KEY_PREF_LOCATION_GPS_ENABLED, true)
        preferences.putString(Constants.KEY_WAKE_UP_STRATEGY, "wakeuppartial")
        preferences.putString(Constants.KEY_PREF_LOCATION_GEOCODER_SOURCE, "location_geocoder_local")
        preferences.putBoolean(Constants.APP_SETTINGS_LOCATION_CACHE_ENABLED, true)
        preferences.putInt(Constants.APP_INITIAL_GUIDE_VERSION, 7)
        preferences.apply()

        if (autoLocation != null) {
            val startLocationUpdateIntent = Intent("org.thosp.yourlocalweather.action.START_LOCATION_AND_WEATHER_UPDATE").apply {
                putExtra("updateSource", "MAIN")
                putExtra("locationId", autoLocation.id)
            }
            LocationServiceDispatcher.startLocationAndWeatherUpdate(this, startLocationUpdateIntent)
        }

        startActivity(Intent(this, MainActivity::class.java))
        finish()
    }
}

@Composable
private fun StartupScreen(
    state: StartupPermissionsState,
    onRequestForegroundLocation: () -> Unit,
    onRequestBackgroundLocation: () -> Unit,
    onRequestNotifications: () -> Unit,
    onRequestBatteryExemption: () -> Unit,
    onFinish: () -> Unit
) {
    val colors = WeatherTheme.colors
    val allCompleted = state.hasForegroundLocation &&
        state.hasBackgroundLocation &&
        state.hasNotifications &&
        state.isIgnoringBattery

    Scaffold(
        containerColor = colors.bg,
        bottomBar = {
            Surface(
                color = colors.surface,
                border = BorderStroke(1.dp, colors.border)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .navigationBarsPadding()
                        .padding(horizontal = 16.dp, vertical = 12.dp)
                ) {
                    Button(
                        onClick = onFinish,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(54.dp),
                        shape = RoundedCornerShape(16.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (allCompleted) colors.primary else colors.card,
                            contentColor = if (allCompleted) Color.White else colors.textPrimary
                        ),
                        border = if (allCompleted) null else BorderStroke(1.dp, colors.border)
                    ) {
                        Text(
                            text = stringResource(R.string.startup_btn_finish),
                            style = MaterialTheme.typography.titleMedium,
                            color = if (allCompleted) Color.White else colors.textPrimary,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                            contentDescription = null,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .padding(innerPadding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                WeatherCard(borderColor = colors.primary.copy(alpha = 0.45f)) {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Box(
                            modifier = Modifier
                                .size(76.dp)
                                .clip(CircleShape)
                                .background(
                                    Brush.radialGradient(
                                        listOf(colors.primary.copy(alpha = 0.35f), colors.insetBg)
                                    )
                                )
                                .border(2.dp, colors.accent.copy(alpha = 0.6f), CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            Image(
                                painter = painterResource(id = R.drawable.ic_launcher_foreground),
                                contentDescription = stringResource(R.string.app_name),
                                modifier = Modifier.size(64.dp)
                            )
                        }
                        Spacer(modifier = Modifier.height(14.dp))
                        Text(
                            text = stringResource(R.string.startup_welcome_title),
                            style = MaterialTheme.typography.headlineLarge,
                            color = colors.textPrimary,
                            textAlign = TextAlign.Center
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = stringResource(R.string.startup_welcome_subtitle),
                            style = MaterialTheme.typography.bodyMedium,
                            color = colors.textMuted,
                            textAlign = TextAlign.Center
                        )
                    }
                }
            }

            item {
                StartupPermissionCard(
                    title = stringResource(R.string.alertDialog_location_permission_title),
                    description = stringResource(R.string.alertDialog_location_permission_message_location_phone_settings),
                    actionLabel = stringResource(R.string.startup_btn_location_fg),
                    grantedLabel = stringResource(R.string.startup_location_granted),
                    icon = Icons.Rounded.LocationOn,
                    accent = colors.accent,
                    granted = state.hasForegroundLocation,
                    onClick = onRequestForegroundLocation
                )
            }

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                item {
                    StartupPermissionCard(
                        title = stringResource(R.string.alertDialog_background_location_permission_title),
                        description = stringResource(R.string.alertDialog_background_location_permission_message),
                        actionLabel = stringResource(R.string.startup_btn_location_bg),
                        grantedLabel = stringResource(R.string.startup_bg_location_granted),
                        icon = Icons.Rounded.MyLocation,
                        accent = colors.indigo,
                        granted = state.hasBackgroundLocation,
                        onClick = onRequestBackgroundLocation
                    )
                }
            }

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                item {
                    StartupPermissionCard(
                        title = stringResource(R.string.startup_btn_notifications),
                        description = stringResource(R.string.alertDialog_android_10_permissions_message),
                        actionLabel = stringResource(R.string.startup_btn_notifications),
                        grantedLabel = stringResource(R.string.startup_notifications_granted),
                        icon = Icons.Rounded.NotificationsActive,
                        accent = colors.gold,
                        granted = state.hasNotifications,
                        onClick = onRequestNotifications
                    )
                }
            }

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                item {
                    StartupPermissionCard(
                        title = stringResource(R.string.alertDialog_battery_optimization_title),
                        description = stringResource(R.string.alertDialog_battery_optimization_message),
                        actionLabel = stringResource(R.string.startup_btn_battery),
                        grantedLabel = stringResource(R.string.startup_battery_granted),
                        icon = Icons.Rounded.BatteryChargingFull,
                        accent = colors.mint,
                        granted = state.isIgnoringBattery,
                        onClick = onRequestBatteryExemption
                    )
                }
            }

            item {
                WeatherCard {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        AccentIconBox(
                            icon = Icons.Rounded.Info,
                            accent = colors.gold,
                            boxSize = 36.dp,
                            iconSize = 18.dp
                        )
                        Text(
                            text = stringResource(R.string.alertDialog_voice_disclaimer_title),
                            style = MaterialTheme.typography.titleMedium,
                            color = colors.textPrimary
                        )
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = stringResource(R.string.alertDialog_voice_disclaimer_message),
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.textMuted
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    HorizontalDivider(color = colors.border)
                    Spacer(modifier = Modifier.height(12.dp))
                    Text(
                        text = stringResource(R.string.alertDialog_weather_changed_title),
                        style = MaterialTheme.typography.titleMedium,
                        color = colors.textPrimary
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = stringResource(R.string.alertDialog_weather_changed_message),
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.textMuted
                    )
                }
            }
        }
    }
}

@Composable
private fun StartupPermissionCard(
    title: String,
    description: String,
    actionLabel: String,
    grantedLabel: String,
    icon: ImageVector,
    accent: Color,
    granted: Boolean,
    onClick: () -> Unit
) {
    val colors = WeatherTheme.colors
    WeatherCard(borderColor = if (granted) colors.mint.copy(alpha = 0.5f) else colors.border) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            AccentIconBox(
                icon = icon,
                accent = if (granted) colors.mint else accent,
                boxSize = 42.dp,
                iconSize = 20.dp
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    color = colors.textPrimary
                )
                if (granted) {
                    Spacer(modifier = Modifier.height(4.dp))
                    WeatherBadge(
                        text = grantedLabel,
                        color = colors.mint,
                        icon = Icons.Rounded.CheckCircle
                    )
                }
            }
        }
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = description,
            style = MaterialTheme.typography.bodyMedium,
            color = colors.textMuted
        )
        if (!granted) {
            Spacer(modifier = Modifier.height(12.dp))
            OutlinedButton(
                onClick = onClick,
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(1.dp, accent.copy(alpha = 0.6f))
            ) {
                Text(
                    text = actionLabel,
                    color = accent,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }
    }
}
