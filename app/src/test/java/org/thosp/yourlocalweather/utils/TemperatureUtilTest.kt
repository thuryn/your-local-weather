package org.thosp.yourlocalweather.utils

import android.content.Context
import org.junit.Assert.assertEquals
import org.junit.Test
import org.mockito.Mockito
import org.thosp.yourlocalweather.R
import org.thosp.yourlocalweather.WeatherJSONParser
import java.util.Locale

class TemperatureUtilTest {

    @Test
    fun getTemperatureInPreferredUnit_convertsAccuratelyAndHandlesLegacyAndNullPrefs() {
        assertEquals(0.0, TemperatureUtil.getTemperatureInPreferredUnit("celsius", 0.0), 1e-6)
        assertEquals(0.0, TemperatureUtil.getTemperatureInPreferredUnit("°C", 0.0), 1e-6)
        assertEquals(0.0, TemperatureUtil.getTemperatureInPreferredUnit(null, 0.0), 1e-6)

        assertEquals(32.0, TemperatureUtil.getTemperatureInPreferredUnit("fahrenheit", 0.0), 1e-6)
        assertEquals(30.2, TemperatureUtil.getTemperatureInPreferredUnit("fahrenheit", -1.0), 1e-6)
        assertEquals(-40.0, TemperatureUtil.getTemperatureInPreferredUnit("fahrenheit", -40.0), 1e-6)
        assertEquals(212.0, TemperatureUtil.getTemperatureInPreferredUnit("fahrenheit", 100.0), 1e-6)

        assertEquals(273.15, TemperatureUtil.getTemperatureInPreferredUnit("kelvin", 0.0), 1e-6)
    }

    @Test
    fun getTemperatureUnit_mapsPreferenceValuesSafely() {
        val context = Mockito.mock(Context::class.java)
        Mockito.`when`(context.getString(R.string.temperature_unit_celsius)).thenReturn("°C")
        Mockito.`when`(context.getString(R.string.temperature_unit_fahrenheit)).thenReturn("°F")
        Mockito.`when`(context.getString(R.string.temperature_unit_kelvin)).thenReturn("K")

        assertEquals("°F", TemperatureUtil.getTemperatureUnit(context, "fahrenheit"))
        assertEquals("K", TemperatureUtil.getTemperatureUnit(context, "kelvin"))
        assertEquals("°C", TemperatureUtil.getTemperatureUnit(context, "celsius"))
        assertEquals("°C", TemperatureUtil.getTemperatureUnit(context, "°C"))
        assertEquals("°C", TemperatureUtil.getTemperatureUnit(context, null))
    }

    @Test
    fun formatForecastTemperature_usesSignBasedOnTargetUnitNotCelsius() {
        // -1 °C is +30.2 °F (positive in Fahrenheit, negative in Celsius)
        assertEquals(
            "-1.0°C",
            TemperatureUtil.formatForecastTemperature(-1.0, "celsius", "°C", Locale.US)
        )
        assertEquals(
            "+30.2°F",
            TemperatureUtil.formatForecastTemperature(-1.0, "fahrenheit", "°F", Locale.US)
        )
        assertEquals(
            "-4.0°F",
            TemperatureUtil.formatForecastTemperature(-20.0, "fahrenheit", "°F", Locale.US)
        )
        assertEquals(
            "+32.0°F",
            TemperatureUtil.formatForecastTemperature(0.0, "fahrenheit", "°F", Locale.US)
        )
        // Avoid -0.0°C and avoid '+' on Kelvin
        assertEquals(
            "0.0°C",
            TemperatureUtil.formatForecastTemperature(-0.02, "celsius", "°C", Locale.US)
        )
        assertEquals(
            "273.2K",
            TemperatureUtil.formatForecastTemperature(0.0, "kelvin", "K", Locale.US)
        )
    }

    @Test
    fun formatForecastApparentTemperature_usesRoundedTargetUnitSign() {
        assertEquals(
            "+30°F",
            TemperatureUtil.formatForecastApparentTemperature(-1.0, "fahrenheit", "°F", Locale.US)
        )
        assertEquals(
            "0°C",
            TemperatureUtil.formatForecastApparentTemperature(-0.2, "celsius", "°C", Locale.US)
        )
        assertEquals(
            "273K",
            TemperatureUtil.formatForecastApparentTemperature(0.0, "kelvin", "K", Locale.US)
        )
    }

    @Test
    fun roundTrip_freezingUsaFahrenheitApiPayload_neverDisplaysAs32C() {
        val storedCelsius = WeatherJSONParser.normalizeTemperatureToCelsius(32.0, "°F")
        assertEquals(0.0, storedCelsius, 1e-6)
        assertEquals(
            "0.0°C",
            TemperatureUtil.formatForecastTemperature(storedCelsius, "celsius", "°C", Locale.US)
        )
        assertEquals(
            "+32.0°F",
            TemperatureUtil.formatForecastTemperature(storedCelsius, "fahrenheit", "°F", Locale.US)
        )
    }
}
