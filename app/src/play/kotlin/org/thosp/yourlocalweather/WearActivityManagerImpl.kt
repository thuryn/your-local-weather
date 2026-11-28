package org.thosp.yourlocalweather

import android.app.Activity
import android.content.Intent
import androidx.preference.PreferenceManager
import com.google.android.gms.common.api.ApiException
import com.google.android.gms.tasks.OnFailureListener
import com.google.android.gms.tasks.OnSuccessListener
import com.google.android.gms.wearable.CapabilityClient
import com.google.android.gms.wearable.CapabilityInfo
import com.google.android.gms.wearable.Node
import com.google.android.gms.wearable.Wearable
import com.google.android.gms.wearable.WearableStatusCodes
import org.thosp.yourlocalweather.utils.LogToFile.appendLog

class WearActivityManagerImpl(private val activity: Activity) : WearActivityManager {

    private var TAG = "WearActivityManagerImpl"

    override fun checkWearables() {
        checkWearables(null)
    }

    override fun checkWearables(onShowBanner: ((WearBannerInfo) -> Unit)?) {
        Wearable.getNodeClient(activity).connectedNodes
            .addOnSuccessListener(OnSuccessListener { nodes: MutableList<Node>? ->
                val prefs = PreferenceManager.getDefaultSharedPreferences(activity)
                val promoShown = prefs.getBoolean("wearos_promo_shown", false)
                val knownNodes: MutableSet<String?> =
                    HashSet(prefs.getStringSet("wearos_known_nodes", emptySet()) ?: emptySet())

                if (nodes.isNullOrEmpty()) {
                    storeWearosPromo(activity, false, true, null)
                } else {
                    Wearable.getCapabilityClient(activity)
                        .getCapability("your_local_weather_companion", CapabilityClient.FILTER_ALL)
                        .addOnSuccessListener(OnSuccessListener { capabilityInfo: CapabilityInfo? ->
                            val installedNodes = capabilityInfo?.nodes ?: emptySet()
                            var shouldShowInstallBanner = false
                            var prefsChanged = false

                            for (node in nodes) {
                                if (installedNodes.contains(node)) {
                                    if (!knownNodes.contains(node.id)) {
                                        knownNodes.add(node.id)
                                        prefsChanged = true
                                    }
                                } else {
                                    if (!knownNodes.contains(node.id)) {
                                        shouldShowInstallBanner = true
                                        knownNodes.add(node.id)
                                        prefsChanged = true
                                    }
                                }
                            }

                            if (shouldShowInstallBanner && onShowBanner != null) {
                                val info = WearBannerInfo(
                                    title = activity.getString(R.string.activity_main_wearos_without_app_title),
                                    message = activity.getString(R.string.activity_main_wearos_without_app_message),
                                    onMoreInfo = {
                                        storeWearosPromo(activity, promoShown, prefsChanged, knownNodes)
                                        val wearIntent = Intent()
                                        wearIntent.setClassName(
                                            activity,
                                            "org.thosp.yourlocalweather.WearosActivity"
                                        )
                                        activity.startActivity(wearIntent)
                                    },
                                    onDismiss = {
                                        storeWearosPromo(activity, promoShown, prefsChanged, knownNodes)
                                    }
                                )
                                activity.runOnUiThread { onShowBanner(info) }
                            }
                        })
                }
            }).addOnFailureListener(OnFailureListener { exception: Exception? ->
                if (exception is ApiException) {
                    if (exception.statusCode == WearableStatusCodes.API_NOT_CONNECTED) {
                        appendLog(activity, TAG, "Wearable API is not available on this device.")
                    } else {
                        appendLog(activity, TAG, "Error looking for wearables", exception)
                    }
                } else {
                    appendLog(activity, TAG, "Error looking for wearables", exception)
                }
            })
    }

    private fun storeWearosPromo(
        activity: Activity,
        promoShown: Boolean,
        prefsChanged: Boolean,
        knownNodes: MutableSet<String?>?
    ) {
        val prefs = PreferenceManager.getDefaultSharedPreferences(activity)
        val editor = prefs.edit()
        if (prefsChanged) {
            editor.putStringSet("wearos_known_nodes", knownNodes)
        }
        if (!promoShown) {
            editor.putBoolean("wearos_promo_shown", true)
        }
        editor.apply()
    }
}
