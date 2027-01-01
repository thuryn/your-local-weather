package org.thosp.yourlocalweather.utils

import kotlin.math.PI
import kotlin.math.acos
import kotlin.math.asin
import kotlin.math.cos
import kotlin.math.roundToLong
import kotlin.math.sin

/**
 * Astronomical calculation of civil twilight (solar center 6° below the horizon)
 * anchored to the day's sunrise and sunset timestamps so results remain accurate
 * regardless of the difference between device timezone and location timezone.
 */
data class CivilTwilightTimes(
    val civilDawnSec: Long?,
    val civilDuskSec: Long?,
    val isContinuousTwilight: Boolean = false,
) {
    val hasValidBounds: Boolean
        get() = civilDawnSec != null && civilDuskSec != null && civilDuskSec > civilDawnSec
}

enum class SolarPhase {
    BEFORE_DAWN,
    MORNING_TWILIGHT,
    DAYTIME,
    EVENING_TWILIGHT,
    AFTER_DUSK,
}

data class SolarCurveState(
    /** Normalized horizontal progress along the daylight+twilight curve in [0f, 1f]. */
    val progress: Float,
    val phase: SolarPhase,
    val sunriseFraction: Float,
    val sunsetFraction: Float,
    val hasTwilightWings: Boolean,
)

object SolarTwilightUtil {
    private const val SUNRISE_ZENITH_DEG = 90.833
    private const val CIVIL_TWILIGHT_ZENITH_DEG = 96.0
    private const val SECONDS_PER_DEGREE = 240.0

    /** Angular wing margin below the horizon for the sine-wave infographic (radians). */
    const val TWILIGHT_WING_RAD = 0.14 * PI

    /**
     * Computes civil dawn and civil dusk timestamps (in the same epoch-second reference frame
     * as [sunriseSec] and [sunsetSec]) using NOAA/Meeus solar declination formulas.
     */
    fun calculateCivilTwilight(
        latitudeDeg: Double,
        sunriseSec: Long,
        sunsetSec: Long,
    ): CivilTwilightTimes {
        if (sunriseSec <= 0L || sunsetSec <= sunriseSec || latitudeDeg.isNaN()) {
            return CivilTwilightTimes(null, null, isContinuousTwilight = false)
        }

        val clampedLatDeg = latitudeDeg.coerceIn(-89.9, 89.9)
        val latRad = Math.toRadians(clampedLatDeg)

        val morningDeclRad = solarDeclinationRad(sunriseSec)
        val eveningDeclRad = solarDeclinationRad(sunsetSec)

        val cosHaSunriseMorning = hourAngleCosine(latRad, morningDeclRad, SUNRISE_ZENITH_DEG)
        val cosHaCivilMorning = hourAngleCosine(latRad, morningDeclRad, CIVIL_TWILIGHT_ZENITH_DEG)

        val cosHaSunriseEvening = hourAngleCosine(latRad, eveningDeclRad, SUNRISE_ZENITH_DEG)
        val cosHaCivilEvening = hourAngleCosine(latRad, eveningDeclRad, CIVIL_TWILIGHT_ZENITH_DEG)

        // White nights / high-latitude summer: sun sets below 0° but never drops below -6°
        if (cosHaCivilMorning <= -1.0 || cosHaCivilEvening <= -1.0) {
            return CivilTwilightTimes(null, null, isContinuousTwilight = true)
        }

        // Deep polar night or invalid solar geometry for sunrise/sunset
        if (cosHaSunriseMorning !in -1.0..1.0 || cosHaSunriseEvening !in -1.0..1.0 ||
            cosHaCivilMorning >= 1.0 || cosHaCivilEvening >= 1.0
        ) {
            return CivilTwilightTimes(null, null, isContinuousTwilight = false)
        }

        val haSunriseMorningDeg = Math.toDegrees(acos(cosHaSunriseMorning))
        val haCivilMorningDeg = Math.toDegrees(acos(cosHaCivilMorning))
        val morningTwilightSec = ((haCivilMorningDeg - haSunriseMorningDeg) * SECONDS_PER_DEGREE)
            .roundToLong()
            .coerceAtLeast(0L)

        val haSunriseEveningDeg = Math.toDegrees(acos(cosHaSunriseEvening))
        val haCivilEveningDeg = Math.toDegrees(acos(cosHaCivilEvening))
        val eveningTwilightSec = ((haCivilEveningDeg - haSunriseEveningDeg) * SECONDS_PER_DEGREE)
            .roundToLong()
            .coerceAtLeast(0L)

        return CivilTwilightTimes(
            civilDawnSec = sunriseSec - morningTwilightSec,
            civilDuskSec = sunsetSec + eveningTwilightSec,
            isContinuousTwilight = false,
        )
    }

    /**
     * Maps current timestamp [nowSec] onto the visual solar curve in [0f, 1f], keeping
     * sunrise and sunset anchored right at the horizon crossings.
     */
    fun computeSolarCurveState(
        nowSec: Long,
        sunriseSec: Long,
        sunsetSec: Long,
        civilDawnSec: Long?,
        civilDuskSec: Long?,
    ): SolarCurveState {
        val hasValidSun = sunriseSec > 0L && sunsetSec > sunriseSec
        val hasTwilight = hasValidSun &&
            civilDawnSec != null &&
            civilDuskSec != null &&
            civilDawnSec < sunriseSec &&
            civilDuskSec > sunsetSec

        if (!hasValidSun) {
            return SolarCurveState(
                progress = 0.5f,
                phase = SolarPhase.DAYTIME,
                sunriseFraction = 0f,
                sunsetFraction = 1f,
                hasTwilightWings = false,
            )
        }

        if (!hasTwilight) {
            val p = ((nowSec - sunriseSec).toFloat() / (sunsetSec - sunriseSec).toFloat())
                .coerceIn(0f, 1f)
            val phase = when {
                nowSec < sunriseSec -> SolarPhase.BEFORE_DAWN
                nowSec > sunsetSec -> SolarPhase.AFTER_DUSK
                else -> SolarPhase.DAYTIME
            }
            return SolarCurveState(
                progress = p,
                phase = phase,
                sunriseFraction = 0f,
                sunsetFraction = 1f,
                hasTwilightWings = false,
            )
        }

        val totalAngle = PI + 2.0 * TWILIGHT_WING_RAD
        val sunriseFrac = (TWILIGHT_WING_RAD / totalAngle).toFloat()
        val sunsetFrac = ((PI + TWILIGHT_WING_RAD) / totalAngle).toFloat()

        val dawn = civilDawnSec
        val dusk = civilDuskSec

        val (progress, phase) = when {
            nowSec < dawn -> 0f to SolarPhase.BEFORE_DAWN
            nowSec < sunriseSec -> {
                val frac = (nowSec - dawn).toFloat() / (sunriseSec - dawn).toFloat()
                (frac * sunriseFrac) to SolarPhase.MORNING_TWILIGHT
            }
            nowSec <= sunsetSec -> {
                val frac = (nowSec - sunriseSec).toFloat() / (sunsetSec - sunriseSec).toFloat()
                (sunriseFrac + frac * (sunsetFrac - sunriseFrac)) to SolarPhase.DAYTIME
            }
            nowSec <= dusk -> {
                val frac = (nowSec - sunsetSec).toFloat() / (dusk - sunsetSec).toFloat()
                (sunsetFrac + frac * (1f - sunsetFrac)) to SolarPhase.EVENING_TWILIGHT
            }
            else -> 1f to SolarPhase.AFTER_DUSK
        }

        return SolarCurveState(
            progress = progress.coerceIn(0f, 1f),
            phase = phase,
            sunriseFraction = sunriseFrac,
            sunsetFraction = sunsetFrac,
            hasTwilightWings = true,
        )
    }

    internal fun solarDeclinationRad(epochSec: Long): Double {
        val jd = epochSec / 86400.0 + 2440587.5
        val t = (jd - 2451545.0) / 36525.0

        val meanLongDeg = ((280.46646 + t * (36000.76983 + 0.0003032 * t)) % 360.0 + 360.0) % 360.0
        val meanAnomDeg = 357.52911 + t * (35999.05029 - 0.0001537 * t)
        val meanAnomRad = Math.toRadians(meanAnomDeg)

        val eqCenterDeg = sin(meanAnomRad) * (1.914602 - t * (0.004817 + 0.000014 * t)) +
            sin(2.0 * meanAnomRad) * (0.019993 - 0.000101 * t) +
            sin(3.0 * meanAnomRad) * 0.000289

        val trueLongDeg = meanLongDeg + eqCenterDeg
        val omegaRad = Math.toRadians(125.04 - 1934.136 * t)
        val appLongRad = Math.toRadians(trueLongDeg - 0.00569 - 0.00478 * sin(omegaRad))

        val meanObliqDeg = 23.0 + (26.0 + (21.448 - t * (46.815 + t * (0.00059 - 0.001813 * t))) / 60.0) / 60.0
        val obliqCorrRad = Math.toRadians(meanObliqDeg + 0.00256 * cos(omegaRad))

        return asin((sin(obliqCorrRad) * sin(appLongRad)).coerceIn(-1.0, 1.0))
    }

    private fun hourAngleCosine(latRad: Double, declRad: Double, zenithDeg: Double): Double {
        val numerator = cos(Math.toRadians(zenithDeg)) - sin(latRad) * sin(declRad)
        val denominator = cos(latRad) * cos(declRad)
        if (denominator == 0.0) return 2.0
        return numerator / denominator
    }
}
