package org.thosp.yourlocalweather

import android.content.Intent
import android.os.Bundle
import androidx.appcompat.app.AppCompatActivity
import org.thosp.yourlocalweather.ui.state.AppTab

/**
 * Compatibility entry-point Activity used by widgets and external intents.
 * Routes directly to the Forecast tab inside the modern Compose MainActivity shell.
 */
class WeatherForecastActivity : AppCompatActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val forward = Intent(this, MainActivity::class.java).apply {
            putExtra(MainActivity.EXTRA_INITIAL_TAB, AppTab.FORECAST.routeKey)
            addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
        }
        startActivity(forward)
        @Suppress("DEPRECATION")
        overridePendingTransition(0, 0)
        finish()
    }
}
