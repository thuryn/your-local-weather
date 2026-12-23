package org.thosp.yourlocalweather_wearos.tile

import kotlin.math.ceil

/**
 * Adaptive vertical/horizontal content budget for Wear OS Tiles.
 *
 * Tiles do not scroll, so every visible row must fit inside the safe area of
 * [androidx.wear.protolayout.material3.primaryLayout] at any user font scale.
 */
data class TileLayoutPlan(
    val showApparentTemp: Boolean,
    val showForecastRow: Boolean,
    val showPrecipitation: Boolean,
    val forecastIconSizeDp: Float,
    val availableMainHeightDp: Float,
    val estimatedMainHeightDp: Float,
)

object TileLayoutSpec {
    private const val LARGE_SCREEN_BREAKPOINT_DP = 225

    // Mirrors PrimaryLayoutDefaults from androidx.wear.protolayout.material3
    private const val HEADER_OVERHEAD_SMALL_DP = 33f // 3dp top + 24dp icon + 2dp spacer + 4dp bottom
    private const val HEADER_OVERHEAD_LARGE_DP = 37f // 3dp top + 24dp icon + 4dp spacer + 6dp bottom
    private const val BOTTOM_MARGIN_FRACTION = 0.1664f

    // Material 3 ProtoLayout scalable line heights (sp)
    private const val TITLE_SMALL_LINE_HEIGHT_SP = 16f
    private const val BODY_LARGE_LINE_HEIGHT_SP = 18f
    private const val BODY_SMALL_LINE_HEIGHT_SP = 14f
    private const val BODY_EXTRA_SMALL_LINE_HEIGHT_SP = 12f

    private const val FORECAST_TOP_SPACER_DP = 4f
    private const val ROW_SPACER_DP = 1f
    private const val ICON_TOP_SPACER_DP = 2f

    fun computePlan(
        screenWidthDp: Int,
        screenHeightDp: Int,
        fontScale: Float,
        hasForecasts: Boolean,
        hasPrecipitation: Boolean,
    ): TileLayoutPlan {
        val safeFontScale = fontScale.coerceAtLeast(0.85f)
        val headerOverhead = if (screenHeightDp >= LARGE_SCREEN_BREAKPOINT_DP) {
            HEADER_OVERHEAD_LARGE_DP
        } else {
            HEADER_OVERHEAD_SMALL_DP
        }
        val titleHeight = ceil(TITLE_SMALL_LINE_HEIGHT_SP * safeFontScale)
        val bottomMargin = ceil(screenHeightDp * BOTTOM_MARGIN_FRACTION)
        val availableMainHeight = (screenHeightDp - headerOverhead - titleHeight - bottomMargin)
            .coerceAtLeast(0f)

        val tempLineHeight = ceil(BODY_LARGE_LINE_HEIGHT_SP * safeFontScale)
        val descLineHeight = ceil(BODY_SMALL_LINE_HEIGHT_SP * safeFontScale)
        var usedHeight = tempLineHeight + descLineHeight

        // At very large font scales on narrow watches, keep primary temperature crisp without truncation.
        val showApparentTemp = !(safeFontScale >= 1.4f && screenWidthDp < LARGE_SCREEN_BREAKPOINT_DP)

        val forecastTextHeight = FORECAST_TOP_SPACER_DP +
            ceil(BODY_SMALL_LINE_HEIGHT_SP * safeFontScale) +
            ROW_SPACER_DP +
            ceil(BODY_SMALL_LINE_HEIGHT_SP * safeFontScale)

        var showForecastRow = false
        var showPrecipitation = false
        var forecastIconSizeDp = 0f

        if (hasForecasts && usedHeight + forecastTextHeight <= availableMainHeight) {
            showForecastRow = true
            usedHeight += forecastTextHeight

            val largeIconCost = ICON_TOP_SPACER_DP + 22f
            val compactIconCost = ICON_TOP_SPACER_DP + 16f
            val precipCost = ROW_SPACER_DP + ceil(BODY_EXTRA_SMALL_LINE_HEIGHT_SP * safeFontScale)

            when {
                hasPrecipitation && usedHeight + precipCost + largeIconCost <= availableMainHeight -> {
                    showPrecipitation = true
                    forecastIconSizeDp = 22f
                    usedHeight += precipCost + largeIconCost
                }
                hasPrecipitation && usedHeight + precipCost + compactIconCost <= availableMainHeight -> {
                    showPrecipitation = true
                    forecastIconSizeDp = 16f
                    usedHeight += precipCost + compactIconCost
                }
                usedHeight + largeIconCost <= availableMainHeight -> {
                    forecastIconSizeDp = 22f
                    usedHeight += largeIconCost
                }
                usedHeight + compactIconCost <= availableMainHeight -> {
                    forecastIconSizeDp = 16f
                    usedHeight += compactIconCost
                }
            }
        }

        return TileLayoutPlan(
            showApparentTemp = showApparentTemp,
            showForecastRow = showForecastRow,
            showPrecipitation = showPrecipitation,
            forecastIconSizeDp = forecastIconSizeDp,
            availableMainHeightDp = availableMainHeight,
            estimatedMainHeightDp = usedHeight,
        )
    }
}
