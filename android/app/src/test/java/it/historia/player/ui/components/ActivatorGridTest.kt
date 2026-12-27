package it.historia.player.ui.components

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ActivatorGridTest {
    @Test
    fun oneRowWhileTheyFitThenEvenRows() {
        assertEquals(1, evenColumns(1, fitting = 6))
        assertEquals(6, evenColumns(6, fitting = 6))
        assertEquals(4, evenColumns(7, fitting = 6))
        assertEquals(6, evenColumns(12, fitting = 6))
        assertEquals(5, evenColumns(13, fitting = 6))
        // Anche dove non ne sta una intera ne resta una per riga.
        assertEquals(1, evenColumns(3, fitting = 0))
    }

    @Test
    fun noActivatorIsEverHidden() {
        fun rows(count: Int, columns: Int) = (1..count).chunked(columns).size
        for (count in 1..99) {
            for (fitting in 1..20) {
                val columns = evenColumns(count, fitting)
                assertTrue("$count in $fitting", columns in 1..fitting)
                assertEquals("$count in $fitting", rows(count, fitting), rows(count, columns))
            }
        }
    }
}
