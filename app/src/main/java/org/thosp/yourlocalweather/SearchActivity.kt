package org.thosp.yourlocalweather

import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.location.Address
import android.os.Build
import android.os.Bundle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AddLocationAlt
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import org.osmdroid.config.Configuration
import org.osmdroid.events.MapEventsReceiver
import org.osmdroid.tileprovider.tilesource.TileSourceFactory
import org.osmdroid.util.GeoPoint
import org.osmdroid.views.CustomZoomButtonsController
import org.osmdroid.views.MapView
import org.osmdroid.views.overlay.MapEventsOverlay
import org.osmdroid.views.overlay.Marker
import org.thosp.yourlocalweather.events.AppEvent
import org.thosp.yourlocalweather.events.AppEventListener
import org.thosp.yourlocalweather.events.AppEventsBus
import org.thosp.yourlocalweather.model.LocationsContract
import org.thosp.yourlocalweather.model.LocationsDbHelper
import org.thosp.yourlocalweather.service.NominatimLocationService
import org.thosp.yourlocalweather.service.SearchActivityProcessResultFromAddressResolution
import org.thosp.yourlocalweather.service.SensorLocationUpdater
import org.thosp.yourlocalweather.ui.components.AccentIconBox
import org.thosp.yourlocalweather.ui.components.WeatherCard
import org.thosp.yourlocalweather.ui.theme.WeatherTheme
import org.thosp.yourlocalweather.ui.theme.YourLocalWeatherTheme
import org.thosp.yourlocalweather.utils.AppPreference
import org.thosp.yourlocalweather.utils.GlideTileProvider
import org.thosp.yourlocalweather.utils.LanguageUtil
import org.thosp.yourlocalweather.utils.LogToFile.appendLog
import org.thosp.yourlocalweather.utils.Utils

class SearchActivity : AppCompatActivity() {

    companion object {
        const val TAG = "SearchActivity"
        const val ACTION_ADDRESS_RESOLUTION_RESULT = "org.thosp.yourlocalweather.action.ADDRESS_RESOLUTION_RESULT"
    }

    private var appEventListener: AppEventListener? = null
    private var mapViewRef: MapView? = null

    private var queryText by mutableStateOf("")
    private var resolvedAddressText by mutableStateOf("")
    private var isResolving by mutableStateOf(false)
    private var canAddLocation by mutableStateOf(false)
    private var multipleChoices by mutableStateOf<List<Address>>(emptyList())

    private var latitude: Double = 51.5072
    private var longitude: Double = -0.1267
    private var selectedAddress: Address? = null
    private var locale: String? = null
    private var startPoint: GeoPoint = GeoPoint(51.5072, -0.1267)

    override fun attachBaseContext(base: Context) {
        super.attachBaseContext(
            LanguageUtil.setLanguage(base, AppPreference.getInstance().getLanguage(base))
        )
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)

        Configuration.getInstance().osmdroidBasePath = cacheDir
        Configuration.getInstance().osmdroidTileCache = cacheDir
        Configuration.getInstance().isMapViewHardwareAccelerated = true
        Configuration.getInstance().userAgentValue = String.format(
            "YourLocalWeather/%s (Linux; Android %s)",
            BuildConfig.VERSION_NAME,
            Build.VERSION.RELEASE
        )

        resolvedAddressText = getString(R.string.search_location_info)

        val currentLocations = LocationsDbHelper.getInstance(this).getAllRows()
        if (currentLocations.isNotEmpty()) {
            val lastLocation = currentLocations.last()
            if (lastLocation.longitude != 0.0 || lastLocation.latitude != 0.0) {
                startPoint = GeoPoint(lastLocation.latitude, lastLocation.longitude)
            }
        }

        appEventListener = AppEventListener { event ->
            if (event is AppEvent.AddressResolution) {
                runOnUiThread {
                    isResolving = false
                    val resAddress = event.address
                    if (resAddress != null) {
                        selectedAddress = resAddress
                        resolvedAddressText = Utils.getCityAndCountryFromAddress(resAddress)
                        placeMarkerOnMap(GeoPoint(latitude, longitude), resolvedAddressText)
                    } else {
                        resolvedAddressText = getString(R.string.location_not_found)
                    }
                    canAddLocation = true
                }
            }
        }

        setContent {
            YourLocalWeatherTheme {
                SearchLocationScreen(
                    query = queryText,
                    onQueryChange = { queryText = it },
                    onSearch = { performSearchQuery() },
                    resolvedAddress = resolvedAddressText,
                    isResolving = isResolving,
                    canAddLocation = canAddLocation,
                    multipleChoices = multipleChoices,
                    onDismissChoices = { multipleChoices = emptyList() },
                    onPickChoice = { address ->
                        multipleChoices = emptyList()
                        selectSearchResult(address)
                    },
                    onAddLocation = {
                        storeLocation()
                        finish()
                    },
                    onBack = { finish() },
                    onMapCreated = { map -> setupMap(map) }
                )
            }
        }
    }

    override fun onResume() {
        super.onResume()
        appEventListener?.let { AppEventsBus.registerListener(it) }
        mapViewRef?.onResume()
    }

    override fun onPause() {
        super.onPause()
        mapViewRef?.onPause()
    }

    override fun onDestroy() {
        super.onDestroy()
        appEventListener?.let { AppEventsBus.unregisterListener(it) }
        mapViewRef = null
    }

    private fun setupMap(map: MapView) {
        mapViewRef = map
        map.setTileProvider(GlideTileProvider(this, TileSourceFactory.MAPNIK))
        map.setTileSource(TileSourceFactory.MAPNIK)
        map.zoomController.setVisibility(CustomZoomButtonsController.Visibility.SHOW_AND_FADEOUT)
        map.setMultiTouchControls(true)
        map.controller.setZoom(11.0)
        map.controller.setCenter(startPoint)
        attachMapTapOverlay(map)
    }

    private fun attachMapTapOverlay(map: MapView) {
        val receiver = object : MapEventsReceiver {
            override fun singleTapConfirmedHelper(p: GeoPoint): Boolean {
                resolveCoordinates(p.latitude, p.longitude)
                return false
            }

            override fun longPressHelper(p: GeoPoint): Boolean = false
        }
        map.overlays.add(MapEventsOverlay(receiver))
    }

    private fun resolveCoordinates(lat: Double, lon: Double) {
        latitude = lat
        longitude = lon
        isResolving = true
        val appContext = applicationContext
        locale = AppPreference.getInstance().getLanguage(appContext)
        val resultIntent = Intent(ACTION_ADDRESS_RESOLUTION_RESULT).apply {
            setPackage(appContext.packageName)
        }
        Thread {
            NominatimLocationService.getInstance().getFromLocation(
                appContext,
                lat,
                lon,
                1,
                locale,
                SearchActivityProcessResultFromAddressResolution(appContext, resultIntent, null),
                null
            )
        }.start()
    }

    private fun performSearchQuery() {
        val q = queryText.trim()
        if (q.isEmpty()) return
        isResolving = true
        val currentLocale = AppPreference.getInstance().getLanguage(applicationContext)
        NominatimLocationService.getInstance().searchLocation(
            applicationContext,
            q,
            currentLocale
        ) { addresses ->
            runOnUiThread {
                isResolving = false
                if (addresses.isNullOrEmpty()) {
                    resolvedAddressText = getString(R.string.location_not_found)
                    canAddLocation = false
                } else if (addresses.size == 1) {
                    selectSearchResult(addresses[0])
                } else {
                    multipleChoices = addresses
                }
            }
        }
    }

    private fun selectSearchResult(address: Address) {
        selectedAddress = address
        latitude = address.latitude
        longitude = address.longitude
        locale = AppPreference.getInstance().getLanguage(applicationContext)
        val title = Utils.getCityAndCountryFromAddress(address)
        resolvedAddressText = title
        canAddLocation = true
        placeMarkerOnMap(GeoPoint(latitude, longitude), title)
    }

    private fun placeMarkerOnMap(point: GeoPoint, title: String) {
        val map = mapViewRef ?: return
        map.controller.setCenter(point)
        map.controller.setZoom(12.0)
        map.overlays.clear()
        attachMapTapOverlay(map)
        val marker = Marker(map).apply {
            position = point
            setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_BOTTOM)
            this.title = title
        }
        map.overlays.add(marker)
        map.invalidate()
    }

    private fun storeLocation() {
        val locationsDbHelper = LocationsDbHelper.getInstance(applicationContext)
        val currentMaxOrderId = locationsDbHelper.getMaxOrderId()
        val db = locationsDbHelper.writableDatabase

        val values = ContentValues().apply {
            put(LocationsContract.Locations.COLUMN_NAME_ADDRESS, LocationsDbHelper.getAddressAsBytes(selectedAddress))
            put(LocationsContract.Locations.COLUMN_NAME_LONGITUDE, longitude)
            put(LocationsContract.Locations.COLUMN_NAME_LATITUDE, latitude)
            put(LocationsContract.Locations.COLUMN_NAME_LOCALE, locale)
            put(LocationsContract.Locations.COLUMN_NAME_ORDER_ID, currentMaxOrderId + 1)
            put(LocationsContract.Locations.COLUMN_NAME_LOCATION_UPDATE_SOURCE, "")
            put(LocationsContract.Locations.COLUMN_NAME_ADDRESS_FOUND, 1)
        }
        db.insert(LocationsContract.Locations.TABLE_NAME, null, values)

        SensorLocationUpdater.autolocationForSensorEventAddressFound = true
        appendLog(this, TAG, "autolocationForSensorEventAddressFound=", SensorLocationUpdater.autolocationForSensorEventAddressFound)

        if (currentMaxOrderId == 0) {
            val intentToStartUpdate = Intent("org.thosp.yourlocalweather.action.RESTART_ALARM_SERVICE").apply {
                setPackage(baseContext.packageName)
            }
            startService(intentToStartUpdate)
        }
        val reconciliationIntent = Intent("org.thosp.yourlocalweather.action.START_RECONCILIATION").apply {
            setPackage(baseContext.packageName)
            putExtra("force", true)
        }
        startService(reconciliationIntent)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SearchLocationScreen(
    query: String,
    onQueryChange: (String) -> Unit,
    onSearch: () -> Unit,
    resolvedAddress: String,
    isResolving: Boolean,
    canAddLocation: Boolean,
    multipleChoices: List<Address>,
    onDismissChoices: () -> Unit,
    onPickChoice: (Address) -> Unit,
    onAddLocation: () -> Unit,
    onBack: () -> Unit,
    onMapCreated: (MapView) -> Unit
) {
    val colors = WeatherTheme.colors
    val keyboard = LocalSoftwareKeyboardController.current

    if (multipleChoices.isNotEmpty()) {
        AlertDialog(
            onDismissRequest = onDismissChoices,
            containerColor = colors.surface,
            title = {
                Text(
                    text = stringResource(R.string.search_location_select_title),
                    color = colors.textPrimary
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    multipleChoices.forEach { addr ->
                        val baseName = Utils.getCityAndCountryFromAddress(addr).ifBlank {
                            addr.featureName ?: addr.countryName ?: ""
                        }
                        val label = if (!addr.postalCode.isNullOrBlank() && !baseName.contains(addr.postalCode)) {
                            "$baseName (${addr.postalCode})"
                        } else {
                            baseName
                        }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .clickable { onPickChoice(addr) }
                                .padding(horizontal = 8.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.LocationOn,
                                contentDescription = null,
                                tint = colors.accent,
                                modifier = Modifier.size(18.dp)
                            )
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
                TextButton(onClick = onDismissChoices) {
                    Text(stringResource(android.R.string.cancel), color = colors.textMuted)
                }
            }
        )
    }

    Scaffold(
        containerColor = colors.bg,
        topBar = {
            Column {
                TopAppBar(
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = colors.surface,
                        titleContentColor = colors.textPrimary
                    ),
                    navigationIcon = {
                        IconButton(onClick = onBack) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                                contentDescription = null,
                                tint = colors.textPrimary
                            )
                        }
                    },
                    title = {
                        Text(
                            text = stringResource(R.string.title_activity_search),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                    }
                )
                HorizontalDivider(color = colors.border.copy(alpha = 0.7f))
            }
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            // Fullscreen osmdroid map
            AndroidView(
                modifier = Modifier.fillMaxSize(),
                factory = { ctx ->
                    MapView(ctx).also { onMapCreated(it) }
                }
            )

            // Floating Search Bar at top
            WeatherCard(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(14.dp),
                contentPadding = PaddingValues(10.dp),
                borderColor = colors.primary.copy(alpha = 0.45f)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = query,
                        onValueChange = onQueryChange,
                        placeholder = {
                            Text(
                                text = stringResource(R.string.enter_city_hint),
                                color = colors.textMuted
                            )
                        },
                        singleLine = true,
                        leadingIcon = {
                            Icon(Icons.Rounded.Search, contentDescription = null, tint = colors.accent)
                        },
                        trailingIcon = {
                            if (query.isNotEmpty()) {
                                IconButton(onClick = { onQueryChange("") }) {
                                    Icon(Icons.Rounded.Close, contentDescription = null, tint = colors.textMuted)
                                }
                            }
                        },
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                        keyboardActions = KeyboardActions(
                            onSearch = {
                                keyboard?.hide()
                                onSearch()
                            }
                        ),
                        shape = RoundedCornerShape(14.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = colors.accent,
                            unfocusedBorderColor = colors.border,
                            focusedTextColor = colors.textPrimary,
                            unfocusedTextColor = colors.textPrimary,
                            focusedContainerColor = colors.insetBg,
                            unfocusedContainerColor = colors.insetBg
                        ),
                        modifier = Modifier.weight(1f)
                    )
                    Button(
                        onClick = {
                            keyboard?.hide()
                            onSearch()
                        },
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = colors.primary),
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp)
                    ) {
                        Text(
                            text = stringResource(R.string.search_location_query),
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }

            // Floating Resolved Location Card at bottom
            WeatherCard(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .navigationBarsPadding()
                    .padding(14.dp),
                borderColor = if (canAddLocation) colors.accent.copy(alpha = 0.65f) else colors.border
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    if (isResolving) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(32.dp),
                            color = colors.accent,
                            strokeWidth = 2.5.dp
                        )
                    } else {
                        AccentIconBox(
                            icon = Icons.Rounded.LocationOn,
                            accent = if (canAddLocation) colors.mint else colors.accent,
                            boxSize = 42.dp,
                            iconSize = 20.dp
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (isResolving) stringResource(R.string.progressDialog_gps_locate) else resolvedAddress,
                            style = MaterialTheme.typography.titleMedium,
                            color = colors.textPrimary,
                            maxLines = 3,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                if (canAddLocation && !isResolving) {
                    Spacer(modifier = Modifier.height(12.dp))
                    Button(
                        onClick = onAddLocation,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp),
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = colors.primary)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.AddLocationAlt,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = stringResource(R.string.search_location_add),
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }
        }
    }
}
