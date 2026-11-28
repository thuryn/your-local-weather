package org.thosp.yourlocalweather

import android.app.Activity

class WearActivityManagerImpl(private val activity: Activity) : WearActivityManager {

    override fun checkWearables() {
    }

    override fun checkWearables(onShowBanner: ((WearBannerInfo) -> Unit)?) {
    }
}
