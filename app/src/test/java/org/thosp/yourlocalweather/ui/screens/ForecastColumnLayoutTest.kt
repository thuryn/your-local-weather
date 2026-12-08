package org.thosp.yourlocalweather.ui.screens

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ForecastColumnLayoutTest {

    private val allColumns = (1..10).toSet()
    private val defaultColumns = setOf(1, 2, 3, 4, 5)

    @Test
    fun tabletWidth_keepsAllTenColumnsOnSingleRow() {
        val rows = partitionForecastColumns(
            visibleColumnIds = allColumns,
            availableWidthDp = 720f
        )
        assertEquals(1, rows.size)
        assertEquals(10, rows[0].size)
        assertEquals(
            listOf(
                ForecastColumn.TIME,
                ForecastColumn.ICON,
                ForecastColumn.TEMPERATURE,
                ForecastColumn.APPARENT_TEMP,
                ForecastColumn.DESCRIPTION,
                ForecastColumn.WIND,
                ForecastColumn.WIND_DIR,
                ForecastColumn.RAIN_SNOW,
                ForecastColumn.HUMIDITY,
                ForecastColumn.PRESSURE
            ),
            rows[0]
        )
    }

    @Test
    fun standardPhone_keepsDefaultFiveColumnsOnSingleRow() {
        // 412dp screen - 80dp outer/card/table horizontal padding = 332dp
        val rows = partitionForecastColumns(
            visibleColumnIds = defaultColumns,
            availableWidthDp = 332f
        )
        assertEquals(1, rows.size)
        assertEquals(
            listOf(
                ForecastColumn.TIME,
                ForecastColumn.ICON,
                ForecastColumn.TEMPERATURE,
                ForecastColumn.APPARENT_TEMP,
                ForecastColumn.DESCRIPTION
            ),
            rows[0]
        )
    }

    @Test
    fun standardPhone_wrapsAllTenColumnsIntoCleanTwoRows() {
        val rows = partitionForecastColumns(
            visibleColumnIds = allColumns,
            availableWidthDp = 332f
        )
        assertEquals(2, rows.size)
        assertEquals(
            listOf(
                ForecastColumn.TIME,
                ForecastColumn.ICON,
                ForecastColumn.TEMPERATURE,
                ForecastColumn.APPARENT_TEMP,
                ForecastColumn.DESCRIPTION
            ),
            rows[0]
        )
        assertEquals(
            listOf(
                ForecastColumn.WIND,
                ForecastColumn.WIND_DIR,
                ForecastColumn.RAIN_SNOW,
                ForecastColumn.HUMIDITY,
                ForecastColumn.PRESSURE
            ),
            rows[1]
        )
    }

    @Test
    fun narrowPhone_wrapsAllTenColumnsWithoutOverflowingRowWidth() {
        val availableWidth = 280f
        val colSpacing = 6f
        val overflowIndent = 10f
        val rows = partitionForecastColumns(
            visibleColumnIds = allColumns,
            availableWidthDp = availableWidth,
            colSpacingDp = colSpacing,
            overflowIndentDp = overflowIndent
        )
        assertTrue(rows.size >= 2)
        assertEquals(10, rows.sumOf { it.size })
        rows.forEachIndexed { idx, row ->
            val maxAllowed = if (idx == 0) availableWidth else availableWidth - overflowIndent
            val totalWidth = row.sumOf { it.minWidthDp(1f).toDouble() }.toFloat() +
                (row.size - 1).coerceAtLeast(0) * colSpacing
            assertTrue("Row $idx width $totalWidth exceeds $maxAllowed", totalWidth <= maxAllowed)
        }
    }

    @Test
    fun largeFontScale_wrapsColumnsEarlierToAvoidTruncation() {
        val normalRows = partitionForecastColumns(
            visibleColumnIds = defaultColumns,
            availableWidthDp = 332f,
            fontScale = 1.0f
        )
        val largeFontRows = partitionForecastColumns(
            visibleColumnIds = defaultColumns,
            availableWidthDp = 332f,
            fontScale = 1.35f
        )
        assertEquals(1, normalRows.size)
        assertEquals(2, largeFontRows.size)
        assertEquals(5, largeFontRows.sumOf { it.size })
    }

    @Test
    fun emptyColumns_returnsEmptyList() {
        val rows = partitionForecastColumns(
            visibleColumnIds = emptySet(),
            availableWidthDp = 332f
        )
        assertTrue(rows.isEmpty())
    }
}
