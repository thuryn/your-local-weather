package org.thosp.yourlocalweather

import android.content.Context
import android.content.Intent
import android.os.Bundle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.annotation.DrawableRes
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Watch
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.net.toUri
import androidx.wear.remote.interactions.RemoteActivityHelper
import com.google.android.gms.common.api.ApiException
import com.google.android.gms.wearable.CapabilityClient
import com.google.android.gms.wearable.Wearable
import com.google.android.gms.wearable.WearableStatusCodes
import org.thosp.yourlocalweather.ui.components.AccentIconBox
import org.thosp.yourlocalweather.ui.components.SectionHeader
import org.thosp.yourlocalweather.ui.components.WeatherBadge
import org.thosp.yourlocalweather.ui.components.WeatherCard
import org.thosp.yourlocalweather.ui.theme.WeatherTheme
import org.thosp.yourlocalweather.ui.theme.YourLocalWeatherTheme
import org.thosp.yourlocalweather.utils.AppPreference
import org.thosp.yourlocalweather.utils.LanguageUtil
import java.util.concurrent.Executors

private data class WearDeviceUiItem(
    val id: String,
    val displayName: String,
    val isInstalled: Boolean
)

class WearosActivity : AppCompatActivity() {

    private val executor = Executors.newSingleThreadExecutor()

    private var isLoading by mutableStateOf(true)
    private var statusMessage by mutableStateOf<String?>(null)
    private var devices by mutableStateOf<List<WearDeviceUiItem>>(emptyList())

    override fun attachBaseContext(base: Context) {
        super.attachBaseContext(
            LanguageUtil.setLanguage(base, AppPreference.getInstance().getLanguage(base))
        )
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)

        loadWearOsDevices()

        setContent {
            YourLocalWeatherTheme {
                WearOsDevicesScreen(
                    isLoading = isLoading,
                    statusMessage = statusMessage,
                    devices = devices,
                    onRefresh = { loadWearOsDevices() },
                    onInstall = { nodeId -> installOnWearable(nodeId) },
                    onBack = { finish() }
                )
            }
        }
    }

    private fun loadWearOsDevices() {
        isLoading = true
        statusMessage = null
        val nodeClient = Wearable.getNodeClient(this)
        val capabilityClient = Wearable.getCapabilityClient(this)

        nodeClient.connectedNodes.addOnSuccessListener { nodes ->
            if (nodes.isEmpty()) {
                isLoading = false
                devices = emptyList()
                statusMessage = getString(R.string.activity_wearos_wearos_device_not_found)
                return@addOnSuccessListener
            }

            capabilityClient.getCapability("your_local_weather_companion", CapabilityClient.FILTER_ALL)
                .addOnSuccessListener { capabilityInfo ->
                    val installedNodes = capabilityInfo.nodes
                    isLoading = false
                    statusMessage = null
                    devices = nodes.map { node ->
                        WearDeviceUiItem(
                            id = node.id,
                            displayName = node.displayName,
                            isInstalled = installedNodes.contains(node)
                        )
                    }
                }
                .addOnFailureListener {
                    isLoading = false
                    statusMessage = getString(R.string.activity_wearos_error_getting_device_status)
                }
        }.addOnFailureListener { exception ->
            isLoading = false
            statusMessage = if (exception is ApiException && exception.statusCode == WearableStatusCodes.API_NOT_CONNECTED) {
                getString(R.string.activity_wearos_wearos_device_not_found)
            } else {
                getString(R.string.activity_wearos_error_on_device_finding)
            }
        }
    }

    private fun installOnWearable(nodeId: String) {
        val intent = Intent(Intent.ACTION_VIEW)
            .addCategory(Intent.CATEGORY_BROWSABLE)
            .setData("market://details?id=org.thosp.yourlocalweather".toUri())

        val remoteActivityHelper = RemoteActivityHelper(this, executor)
        remoteActivityHelper.startRemoteActivity(intent, nodeId)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun WearOsDevicesScreen(
    isLoading: Boolean,
    statusMessage: String?,
    devices: List<WearDeviceUiItem>,
    onRefresh: () -> Unit,
    onInstall: (String) -> Unit,
    onBack: () -> Unit
) {
    val colors = WeatherTheme.colors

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
                            text = stringResource(R.string.activity_wearos_title),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                    },
                    actions = {
                        IconButton(onClick = onRefresh) {
                            Icon(
                                imageVector = Icons.Rounded.Refresh,
                                contentDescription = stringResource(R.string.toolbar_menu_refresh),
                                tint = colors.accent
                            )
                        }
                    }
                )
                HorizontalDivider(color = colors.border.copy(alpha = 0.7f))
            }
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            item {
                WeatherCard(borderColor = colors.primary.copy(alpha = 0.45f)) {
                    SectionHeader(
                        title = stringResource(R.string.activity_wearos_connected_devices),
                        icon = Icons.Rounded.Watch,
                        iconTint = colors.mint
                    )
                    Spacer(modifier = Modifier.height(14.dp))
                    when {
                        isLoading -> {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                                modifier = Modifier.padding(vertical = 8.dp)
                            ) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(22.dp),
                                    color = colors.accent,
                                    strokeWidth = 2.5.dp
                                )
                                Text(
                                    text = stringResource(R.string.activity_wearos_search_for_devices),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = colors.textMuted
                                )
                            }
                        }
                        devices.isNotEmpty() -> {
                            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                devices.forEach { device ->
                                    Surface(
                                        color = colors.insetBg,
                                        shape = RoundedCornerShape(14.dp),
                                        border = BorderStroke(
                                            1.dp,
                                            if (device.isInstalled) colors.mint.copy(alpha = 0.45f) else colors.border
                                        )
                                    ) {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(12.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                                modifier = Modifier.weight(1f)
                                            ) {
                                                AccentIconBox(
                                                    icon = Icons.Rounded.Watch,
                                                    accent = if (device.isInstalled) colors.mint else colors.accent,
                                                    boxSize = 40.dp,
                                                    iconSize = 20.dp
                                                )
                                                Text(
                                                    text = device.displayName,
                                                    style = MaterialTheme.typography.titleMedium,
                                                    color = colors.textPrimary
                                                )
                                            }
                                            Spacer(modifier = Modifier.width(8.dp))
                                            if (device.isInstalled) {
                                                WeatherBadge(
                                                    text = stringResource(R.string.activity_wearos_app_installed),
                                                    color = colors.mint,
                                                    icon = Icons.Rounded.CheckCircle
                                                )
                                            } else {
                                                Button(
                                                    onClick = { onInstall(device.id) },
                                                    shape = RoundedCornerShape(12.dp),
                                                    colors = ButtonDefaults.buttonColors(containerColor = colors.primary),
                                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp)
                                                ) {
                                                    Icon(
                                                        imageVector = Icons.Rounded.Download,
                                                        contentDescription = null,
                                                        modifier = Modifier.size(16.dp)
                                                    )
                                                    Spacer(modifier = Modifier.width(6.dp))
                                                    Text(
                                                        text = stringResource(R.string.activity_wearos_app_install_from_play),
                                                        style = MaterialTheme.typography.labelMedium,
                                                        color = Color.White,
                                                        fontWeight = FontWeight.SemiBold
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                        else -> {
                            Text(
                                text = statusMessage ?: stringResource(R.string.activity_wearos_wearos_device_not_found),
                                style = MaterialTheme.typography.bodyMedium,
                                color = colors.textMuted
                            )
                        }
                    }
                }
            }

            item {
                WeatherCard {
                    Text(
                        text = stringResource(R.string.help_page_6_wearos_general),
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.textMuted
                    )
                }
            }

            item {
                WearShowcaseCard(
                    imageRes = R.drawable.wearos_main,
                    description = stringResource(R.string.help_page_6_wearos_main)
                )
            }

            item {
                WearShowcaseCard(
                    imageRes = R.drawable.wearos_tile,
                    description = stringResource(R.string.help_page_6_wearos_tile)
                )
            }

            item {
                WearShowcaseCard(
                    imageRes = R.drawable.wearos_complication,
                    description = stringResource(R.string.help_page_6_wearos_complication)
                )
            }
        }
    }
}

@Composable
private fun WearShowcaseCard(
    @DrawableRes imageRes: Int,
    description: String
) {
    val colors = WeatherTheme.colors
    WeatherCard {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Image(
                painter = painterResource(id = imageRes),
                contentDescription = null,
                contentScale = ContentScale.Fit,
                modifier = Modifier
                    .size(116.dp)
                    .clip(CircleShape)
                    .background(Color.Black)
                    .border(2.dp, colors.border, CircleShape)
            )
            Text(
                text = description,
                style = MaterialTheme.typography.bodyMedium,
                color = colors.textPrimary,
                modifier = Modifier.weight(1f)
            )
        }
    }
}
