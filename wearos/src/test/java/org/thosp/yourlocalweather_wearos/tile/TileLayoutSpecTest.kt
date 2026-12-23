package org.thosp.yourlocalweather_wearos.tile

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TileLayoutSpecTest {

    @Test
    fun tileContent_neverExceedsAvailableHeightAcrossAllSizesAndFontScales() {
        val sizes = listOf(192, 210, 227, 250)
        val fontScales = listOf(0.94f, 1.0f, 1.06f, 1.12f, 1.18f, 1.24f, 1.5f, 2.0f)

        for (size in sizes) {
            for (scale in fontScales) {
                for (hasForecasts in listOf(false, true)) {
                    for (hasPrecip in listOf(false, true)) {
                        val plan = TileLayoutSpec.computePlan(
                            screenWidthDp = size,
                            screenHeightDp = size,
                            fontScale = scale,
                            hasForecasts = hasForecasts,
                            hasPrecipitation = hasPrecip,
                        )
                        assertTrue(
                            "Tile overflowed on ${size}dp @ fontScale=$scale " +
                                "(used=${plan.estimatedMainHeightDp} > avail=${plan.availableMainHeightDp})",
                            plan.estimatedMainHeightDp <= plan.availableMainHeightDp
                        )
                    }
                }
            }
        }
    }

    @Test
    fun defaultFontScale_showsFullForecastPrecipitationAndIcons() {
        val plan = TileLayoutSpec.computePlan(
            screenWidthDp = 192,
            screenHeightDp = 192,
            fontScale = 1.0f,
            hasForecasts = true,
            hasPrecipitation = true,
        )

        assertTrue(plan.showApparentTemp)
        assertTrue(plan.showForecastRow)
        assertTrue(plan.showPrecipitation)
        assertTrue(plan.forecastIconSizeDp >= 16f)
    }

    @Test
    fun largeRoundAtMaxWearFontScale_keepsAllDetailsWithoutClipping() {
        val plan = TileLayoutSpec.computePlan(
            screenWidthDp = 227,
            screenHeightDp = 227,
            fontScale = 1.24f,
            hasForecasts = true,
            hasPrecipitation = true,
        )

        assertTrue(plan.showApparentTemp)
        assertTrue(plan.showForecastRow)
        assertTrue(plan.showPrecipitation)
        assertTrue(plan.forecastIconSizeDp >= 16f)
        assertTrue(plan.estimatedMainHeightDp <= plan.availableMainHeightDp)
    }

    @Test
    fun smallRoundAtExtremeFontScale_shedsSecondaryDetailsToPreventClipping() {
        val plan = TileLayoutSpec.computePlan(
            screenWidthDp = 192,
            screenHeightDp = 192,
            fontScale = 1.5f,
            hasForecasts = true,
            hasPrecipitation = true,
        )

        assertFalse(plan.showApparentTemp)
        assertTrue(plan.showForecastRow)
        assertFalse(plan.showPrecipitation)
        assertTrue(plan.estimatedMainHeightDp <= plan.availableMainHeightDp)
    }
}
