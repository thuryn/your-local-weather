package org.thosp.yourlocalweather_wearos.presentation

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.pow

class WearLayoutSpecTest {

    private fun isInsideCircle(x: Float, y: Float, diameter: Int): Boolean {
        val radius = diameter / 2f
        val dx = x - radius
        val dy = y - radius
        return dx.pow(2) + dy.pow(2) <= radius.pow(2)
    }

    @Test
    fun roundScreens_keepTopHeaderAndScrolledBottomStrictlyInsideCircle() {
        val roundSizes = listOf(192, 210, 227, 250)
        for (size in roundSizes) {
            val padding = WearLayoutSpec.calculateScreenPadding(
                screenWidthDp = size,
                screenHeightDp = size,
                isScreenRound = true,
            )

            // Top-left and top-right corners of the header item at initial scroll position
            val headerLeft = padding.horizontalDp + padding.headerExtraHorizontalDp
            val headerRight = size - headerLeft
            assertTrue(
                "Header left corner must stay inside circle for ${size}dp",
                isInsideCircle(headerLeft, padding.topDp, size)
            )
            assertTrue(
                "Header right corner must stay inside circle for ${size}dp",
                isInsideCircle(headerRight, padding.topDp, size)
            )

            // Bottom-left and bottom-right corners of the last item when scrolled to the bottom
            val bottomY = size - padding.bottomDp
            assertTrue(
                "Bottom content left corner must stay inside circle for ${size}dp",
                isInsideCircle(padding.horizontalDp, bottomY, size)
            )
            assertTrue(
                "Bottom content right corner must stay inside circle for ${size}dp",
                isInsideCircle(size - padding.horizontalDp, bottomY, size)
            )

            // Bottom-left and bottom-right corners of the action button when scrolled to the bottom
            val buttonLeft = padding.horizontalDp + padding.buttonExtraHorizontalDp
            assertTrue(
                "Bottom button left corner must stay inside circle for ${size}dp",
                isInsideCircle(buttonLeft, bottomY, size)
            )
            assertTrue(
                "Bottom button right corner must stay inside circle for ${size}dp",
                isInsideCircle(size - buttonLeft, bottomY, size)
            )
        }
    }

    @Test
    fun rectangularScreen_usesCompactPaddingWithoutExtraRoundInsets() {
        val padding = WearLayoutSpec.calculateScreenPadding(
            screenWidthDp = 210,
            screenHeightDp = 240,
            isScreenRound = false,
        )

        assertEquals(0f, padding.headerExtraHorizontalDp, 0.001f)
        assertEquals(0f, padding.buttonExtraHorizontalDp, 0.001f)
        assertTrue(padding.horizontalDp > 0f)
        assertTrue(padding.topDp > 0f)
        assertTrue(padding.bottomDp >= padding.topDp)
    }
}
