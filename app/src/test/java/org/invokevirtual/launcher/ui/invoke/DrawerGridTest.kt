package org.invokevirtual.launcher.ui.invoke

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class DrawerGridTest {
    @Test
    fun columnsGrowWithWidth() {
        assertEquals(4, drawerGridColumns(360f))
        assertEquals(4, drawerGridColumns(420f))
        assertEquals(5, drawerGridColumns(480f))
        assertEquals(6, drawerGridColumns(840f))
    }

    @Test
    fun rowCountRoundsUp() {
        assertEquals(0, gridRowCount(0, 4))
        assertEquals(1, gridRowCount(1, 4))
        assertEquals(1, gridRowCount(4, 4))
        assertEquals(2, gridRowCount(5, 4))
    }

    @Test
    fun lettersPointAtTheRowHoldingTheirFirstApp() {
        // A: 5 apps (indices 0-4), B: 1 app (5), C: 3 apps (6-8), with 4 columns.
        val rows = gridLetterRows(listOf('A' to 5, 'B' to 1, 'C' to 3), columns = 4)

        assertEquals(mapOf('A' to 0, 'B' to 1, 'C' to 1), rows)
    }

    @Test
    fun noSectionsGiveNoRows() {
        assertTrue(gridLetterRows(emptyList(), columns = 4).isEmpty())
    }
}
