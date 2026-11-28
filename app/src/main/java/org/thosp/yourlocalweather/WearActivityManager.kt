package org.thosp.yourlocalweather

data class WearBannerInfo(
    val title: String,
    val message: String,
    val onMoreInfo: () -> Unit,
    val onDismiss: () -> Unit
)

interface WearActivityManager {

    fun checkWearables()

    fun checkWearables(onShowBanner: ((WearBannerInfo) -> Unit)?) {
        checkWearables()
    }
}
