package it.historia.player.ui.components

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Test

/** I disegni devono essere gli stessi del progetto grafico: i valori attesi vengono da lì. */
class WedgeDrawingsTest {
    @Test
    fun theWaitingPageHasTheApprovedDrawings() {
        val drawings = wedgeDrawings(WedgeField(180f, 400f, 360f, 720f, 150f, 126f, 84, 21))
        assertEquals(List(12) { 84 }, drawings.map { it.size / 6 })
        assertArrayEquals(
            floatArrayOf(384.38f, 400.50f, 648.28f, 381.82f, 648.17f, 420.88f),
            drawings.first().copyOfRange(0, 6),
            0.01f
        )
        assertArrayEquals(
            floatArrayOf(549.52f, 375.16f, 646.90f, 359.67f, 647.99f, 375.43f),
            drawings.last().let { it.copyOfRange(it.size - 6, it.size) },
            0.01f
        )
        assertEquals(145_723.2, drawings.first().sumOf { it.toDouble() }, 0.5)
    }

    @Test
    fun landscapeAndCountingHaveTheirs() {
        val landscape = wedgeDrawings(WedgeField(505f, 150f, 720f, 360f, 208f, 116f, 96, 33))
        assertEquals(listOf(96, 94, 96, 96, 96, 96, 95, 95, 96, 95, 96, 96), landscape.map { it.size / 6 })
        assertEquals(189_627.9, landscape.last().sumOf { it.toDouble() }, 0.5)
        val counting = wedgeDrawings(WedgeField(180f, 392f, 360f, 720f, 158f, 172f, 72, 7))
        assertEquals(listOf(72, 71, 72, 71, 72, 72, 72, 72, 71, 71, 72, 72), counting.map { it.size / 6 })
        assertEquals(120_237.2, counting[3].sumOf { it.toDouble() }, 0.5)
    }
}
