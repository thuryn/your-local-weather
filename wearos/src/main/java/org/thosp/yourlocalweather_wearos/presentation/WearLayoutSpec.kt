package org.thosp.yourlocalweather_wearos.presentation

import kotlin.math.ceil

/**
 * Percentage-based responsive padding for Wear OS Compose screens.
 *
 * Ensures that text and interactive controls respect user font scaling while staying
 * clear of curved circular screen edges and system overlays (e.g. TimeText).
 */
data class WearScreenPadding(
    val topDp: Float,
    val bottomDp: Float,
    val horizontalDp: Float,
    val headerExtraHorizontalDp: Float,
    val buttonExtraHorizontalDp: Float,
)

object WearLayoutSpec {
    private const val ROUND_TOP_FRACTION = 0.20f
    private const val ROUND_BOTTOM_FRACTION = 0.32f
    private const val ROUND_HORIZONTAL_FRACTION = 0.10f
    private const val ROUND_HEADER_EXTRA_HORIZONTAL_FRACTION = 0.06f
    private const val ROUND_BUTTON_EXTRA_HORIZONTAL_FRACTION = 0.02f

    private const val RECT_TOP_FRACTION = 0.14f
    private const val RECT_BOTTOM_FRACTION = 0.18f
    private const val RECT_HORIZONTAL_FRACTION = 0.06f

    fun calculateScreenPadding(
        screenWidthDp: Int,
        screenHeightDp: Int,
        isScreenRound: Boolean,
    ): WearScreenPadding {
        val width = screenWidthDp.coerceAtLeast(1).toFloat()
        val height = screenHeightDp.coerceAtLeast(1).toFloat()

        return if (isScreenRound) {
            WearScreenPadding(
                topDp = ceil(height * ROUND_TOP_FRACTION),
                bottomDp = ceil(height * ROUND_BOTTOM_FRACTION),
                horizontalDp = ceil(width * ROUND_HORIZONTAL_FRACTION),
                headerExtraHorizontalDp = ceil(width * ROUND_HEADER_EXTRA_HORIZONTAL_FRACTION),
                buttonExtraHorizontalDp = ceil(width * ROUND_BUTTON_EXTRA_HORIZONTAL_FRACTION),
            )
        } else {
            WearScreenPadding(
                topDp = ceil(height * RECT_TOP_FRACTION),
                bottomDp = ceil(height * RECT_BOTTOM_FRACTION),
                horizontalDp = ceil(width * RECT_HORIZONTAL_FRACTION),
                headerExtraHorizontalDp = 0f,
                buttonExtraHorizontalDp = 0f,
            )
        }
    }
}
