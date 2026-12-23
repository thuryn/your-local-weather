package org.thosp.yourlocalweather

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.thosp.yourlocalweather.utils.Constants

class WeatherJSONParserUnitsTest {

    @Test
    fun weatherEndpoint_explicitlyRequestsMetricUnits() {
        assertTrue(Constants.WEATHER_ENDPOINT.contains("temperature_unit=celsius"))
        assertTrue(Constants.WEATHER_ENDPOINT.contains("wind_speed_unit=kmh"))
        assertTrue(Constants.WEATHER_ENDPOINT.contains("precipitation_unit=mm"))
    }

    @Test
    fun normalizeTemperatureToCelsius_convertsFahrenheitAndKelvinDefensively() {
        // USA freezing temperature received as Fahrenheit must become 0 °C, not 32 °C
        assertEquals(0.0, WeatherJSONParser.normalizeTemperatureToCelsius(32.0, "°F"), 1e-6)
        assertEquals(20.0, WeatherJSONParser.normalizeTemperatureToCelsius(68.0, "°F"), 1e-6)
        assertEquals(-40.0, WeatherJSONParser.normalizeTemperatureToCelsius(-40.0, "°F"), 1e-6)
        assertEquals(-10.0, WeatherJSONParser.normalizeTemperatureToCelsius(14.0, "fahrenheit"), 1e-6)

        // Kelvin
        assertEquals(0.0, WeatherJSONParser.normalizeTemperatureToCelsius(273.15, "K"), 1e-6)

        // Celsius and missing unit default
        assertEquals(12.5, WeatherJSONParser.normalizeTemperatureToCelsius(12.5, "°C"), 1e-6)
        assertEquals(12.5, WeatherJSONParser.normalizeTemperatureToCelsius(12.5, null), 1e-6)
    }

    @Test
    fun normalizeWindSpeedToMetersPerSecond_handlesAllOpenMeteoUnits() {
        assertEquals(10.0, WeatherJSONParser.normalizeWindSpeedToMetersPerSecond(36.0, "km/h"), 1e-6)
        assertEquals(10.0, WeatherJSONParser.normalizeWindSpeedToMetersPerSecond(36.0, null), 1e-6)
        assertEquals(5.5, WeatherJSONParser.normalizeWindSpeedToMetersPerSecond(5.5, "m/s"), 1e-6)
        assertEquals(4.4704, WeatherJSONParser.normalizeWindSpeedToMetersPerSecond(10.0, "mp/h"), 1e-4)
        assertEquals(5.14444, WeatherJSONParser.normalizeWindSpeedToMetersPerSecond(10.0, "kn"), 1e-4)
    }

    @Test
    fun normalizePrecipitation_handlesMillimetersCentimetersAndInches() {
        assertEquals(3.2, WeatherJSONParser.normalizeRainToMillimeters(3.2, "mm"), 1e-6)
        assertEquals(3.2, WeatherJSONParser.normalizeRainToMillimeters(3.2, null), 1e-6)
        assertEquals(25.4, WeatherJSONParser.normalizeRainToMillimeters(1.0, "inch"), 1e-6)

        // Open-Meteo returns snowfall in cm by default (app stores mm)
        assertEquals(15.0, WeatherJSONParser.normalizeSnowfallToMillimeters(1.5, "cm"), 1e-6)
        assertEquals(15.0, WeatherJSONParser.normalizeSnowfallToMillimeters(1.5, null), 1e-6)
        assertEquals(25.4, WeatherJSONParser.normalizeSnowfallToMillimeters(1.0, "inch"), 1e-6)
        assertEquals(4.0, WeatherJSONParser.normalizeSnowfallToMillimeters(4.0, "mm"), 1e-6)
    }
}
