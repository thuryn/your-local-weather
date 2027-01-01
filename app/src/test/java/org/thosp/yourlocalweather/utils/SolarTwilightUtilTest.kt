package org.thosp.yourlocalweather.utils

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar
import java.util.TimeZone

class SolarTwilightUtilTest {

    private fun utcEpochSec(year: Int, monthZeroBased: Int, day: Int, hour: Int, minute: Int): Long {
        val cal = Calendar.getInstance(TimeZone.getTimeZone("UTC"))
        cal.clear()
        cal.set(year, monthZeroBased, day, hour, minute, 0)
        return cal.timeInMillis / 1000L
    }

    @Test
    fun pragueWinter_civilTwilightDurationMatchesAlmanac() {
        // Prague 50.0755°N, Jan 1 2027: sunrise ~07:01 UTC (08:01 CET), sunset ~15:10 UTC (16:10 CET)
        val sunrise = utcEpochSec(2027, Calendar.JANUARY, 1, 7, 1)
        val sunset = utcEpochSec(2027, Calendar.JANUARY, 1, 15, 10)

        val result = SolarTwilightUtil.calculateCivilTwilight(50.0755, sunrise, sunset)
        assertFalse(result.isContinuousTwilight)
        assertTrue(result.hasValidBounds)
        assertNotNull(result.civilDawnSec)
        assertNotNull(result.civilDuskSec)

        val morningMin = (sunrise - result.civilDawnSec!!) / 60.0
        val eveningMin = (result.civilDuskSec!! - sunset) / 60.0
        assertEquals(38.3, morningMin, 2.0)
        assertEquals(38.3, eveningMin, 2.0)
    }

    @Test
    fun pragueSummerSolstice_civilTwilightDurationMatchesAlmanac() {
        // Prague 50.0755°N, Jun 21 2027: daylight ~16h23m, civil twilight ~45 min each side
        val sunrise = utcEpochSec(2027, Calendar.JUNE, 21, 2, 52)
        val sunset = utcEpochSec(2027, Calendar.JUNE, 21, 19, 15)

        val result = SolarTwilightUtil.calculateCivilTwilight(50.0755, sunrise, sunset)
        assertFalse(result.isContinuousTwilight)
        assertTrue(result.hasValidBounds)

        val morningMin = (sunrise - result.civilDawnSec!!) / 60.0
        val eveningMin = (result.civilDuskSec!! - sunset) / 60.0
        assertEquals(44.8, morningMin, 2.0)
        assertEquals(44.8, eveningMin, 2.0)
    }

    @Test
    fun newYorkWinter_civilTwilightDurationMatchesAlmanac() {
        // New York 40.7128°N, Jan 1 2027: sunrise 07:20 local, sunset 16:39 local (~31 min twilight)
        val sunrise = utcEpochSec(2027, Calendar.JANUARY, 1, 7, 20)
        val sunset = utcEpochSec(2027, Calendar.JANUARY, 1, 16, 39)

        val result = SolarTwilightUtil.calculateCivilTwilight(40.7128, sunrise, sunset)
        assertFalse(result.isContinuousTwilight)
        assertTrue(result.hasValidBounds)

        val morningMin = (sunrise - result.civilDawnSec!!) / 60.0
        val eveningMin = (result.civilDuskSec!! - sunset) / 60.0
        assertEquals(30.8, morningMin, 2.0)
        assertEquals(30.8, eveningMin, 2.0)
    }

    @Test
    fun equatorEquinox_civilTwilightIsAbout21Minutes() {
        val sunrise = utcEpochSec(2027, Calendar.MARCH, 20, 6, 0)
        val sunset = utcEpochSec(2027, Calendar.MARCH, 20, 18, 7)

        val result = SolarTwilightUtil.calculateCivilTwilight(0.0, sunrise, sunset)
        assertFalse(result.isContinuousTwilight)
        assertTrue(result.hasValidBounds)

        val morningMin = (sunrise - result.civilDawnSec!!) / 60.0
        assertEquals(20.7, morningMin, 1.5)
    }

    @Test
    fun highLatitudeSummer_detectsContinuousCivilTwilight() {
        // Reykjavik 64.1466°N on Jun 21: sun dips briefly below horizon but stays above -6°
        val sunrise = utcEpochSec(2027, Calendar.JUNE, 21, 2, 55)
        val sunset = utcEpochSec(2027, Calendar.JUNE, 21, 23, 59)

        val result = SolarTwilightUtil.calculateCivilTwilight(64.1466, sunrise, sunset)
        assertTrue(result.isContinuousTwilight)
        assertNull(result.civilDawnSec)
        assertNull(result.civilDuskSec)
    }

    @Test
    fun invalidOrMissingSunriseSunset_returnsEmptySafely() {
        val result = SolarTwilightUtil.calculateCivilTwilight(50.0, 0L, 0L)
        assertFalse(result.isContinuousTwilight)
        assertFalse(result.hasValidBounds)
        assertNull(result.civilDawnSec)
        assertNull(result.civilDuskSec)
    }

    @Test
    fun computeSolarCurveState_mapsAllFivePhasesAccurately() {
        val dawn = 1000L
        val sunrise = 2000L
        val sunset = 10000L
        val dusk = 11000L

        val before = SolarTwilightUtil.computeSolarCurveState(500L, sunrise, sunset, dawn, dusk)
        assertEquals(SolarPhase.BEFORE_DAWN, before.phase)
        assertEquals(0f, before.progress, 1e-5f)
        assertTrue(before.hasTwilightWings)

        val midMorning = SolarTwilightUtil.computeSolarCurveState(1500L, sunrise, sunset, dawn, dusk)
        assertEquals(SolarPhase.MORNING_TWILIGHT, midMorning.phase)
        assertEquals(midMorning.sunriseFraction / 2f, midMorning.progress, 1e-5f)

        val atSunrise = SolarTwilightUtil.computeSolarCurveState(sunrise, sunrise, sunset, dawn, dusk)
        assertEquals(SolarPhase.DAYTIME, atSunrise.phase)
        assertEquals(atSunrise.sunriseFraction, atSunrise.progress, 1e-5f)

        val atNoon = SolarTwilightUtil.computeSolarCurveState(6000L, sunrise, sunset, dawn, dusk)
        assertEquals(SolarPhase.DAYTIME, atNoon.phase)
        assertEquals(0.5f, atNoon.progress, 1e-5f)

        val atSunset = SolarTwilightUtil.computeSolarCurveState(sunset, sunrise, sunset, dawn, dusk)
        assertEquals(SolarPhase.DAYTIME, atSunset.phase)
        assertEquals(atSunset.sunsetFraction, atSunset.progress, 1e-5f)

        val midEvening = SolarTwilightUtil.computeSolarCurveState(10500L, sunrise, sunset, dawn, dusk)
        assertEquals(SolarPhase.EVENING_TWILIGHT, midEvening.phase)
        assertEquals((midEvening.sunsetFraction + 1f) / 2f, midEvening.progress, 1e-5f)

        val after = SolarTwilightUtil.computeSolarCurveState(12000L, sunrise, sunset, dawn, dusk)
        assertEquals(SolarPhase.AFTER_DUSK, after.phase)
        assertEquals(1f, after.progress, 1e-5f)
    }

    @Test
    fun computeSolarCurveState_withoutTwilightFallsBackToDaylightArc() {
        val state = SolarTwilightUtil.computeSolarCurveState(
            nowSec = 6000L,
            sunriseSec = 2000L,
            sunsetSec = 10000L,
            civilDawnSec = null,
            civilDuskSec = null
        )
        assertFalse(state.hasTwilightWings)
        assertEquals(SolarPhase.DAYTIME, state.phase)
        assertEquals(0.5f, state.progress, 1e-5f)
        assertEquals(0f, state.sunriseFraction, 1e-5f)
        assertEquals(1f, state.sunsetFraction, 1e-5f)
    }
}
