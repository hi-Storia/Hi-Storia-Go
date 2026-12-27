package it.historia.player.ui.theme

import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import it.historia.player.ui.components.isBreakPoint
import it.historia.player.ui.components.largestFitting
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DesignScaleTest {
    @Test
    fun theDrawingFillsEveryScreen() {
        assertEquals(1f, designScale(360f, 720f, landscape = false))
        // Un telefono di oggi, barre escluse: decide il lato più stretto.
        assertEquals(840f / 720f, designScale(411f + 60f, 840f, landscape = false), 0.001f)
        assertEquals(411f / 360f, designScale(411f, 914f, landscape = false), 0.001f)
        assertEquals(0.85f, designScale(280f, 500f, landscape = false))
        assertEquals(1.6f, designScale(800f, 1280f, landscape = false))
        assertEquals(360f / 360f, designScale(780f, 360f, landscape = true), 0.001f)
    }

    @Test
    fun largerTextGrowsWhereItIsSmall() {
        val density = DesignDensity(density = 2f, fontScale = 1.3f)
        with(density) {
            assertEquals(22.1f, 17.sp.toDp().value, 0.01f)
            assertEquals(26f, 20.sp.toDp().value, 0.01f)
            assertEquals(28.8f, 24.sp.toDp().value, 0.01f)
            assertEquals(58f, 58.sp.toDp().value, 0.01f)
            assertEquals(44.2f, 17.sp.toPx(), 0.01f)
            // Avanti e indietro torna lo stesso valore: Compose lo usa per l'interlinea.
            listOf(12f, 20f, 27f, 33f, 40f, 116f).forEach { size ->
                assertEquals(size, size.sp.toDp().toSp().value, 0.01f)
            }
            assertEquals(20f, 26.dp.toSp().value, 0.01f)
        }
    }

    @Test
    fun arabicIsFoundInsideAnyText() {
        val invite = "المس المجسّم"
        assertEquals(listOf(invite.indices), arabicRuns(invite))
        assertEquals(listOf(4..9), arabicRuns("per للكبار ok"))
        assertEquals(emptyList<IntRange>(), arabicRuns("Tocca il modello"))
    }

    @Test
    fun wordsAreNeverCut() {
        assertTrue(isBreakPoint("Tocca il", 5))
        assertTrue(isBreakPoint("Tocca il", 6))
        assertFalse(isBreakPoint("Tocca il", 3))
        // Uno spazio che non va a capo tiene insieme le parole.
        assertFalse(isBreakPoint("il\u00A0modello", 2))
        assertFalse(isBreakPoint("il\u00A0modello", 3))
        assertTrue(isBreakPoint("日本語", 1))
        assertEquals(37, largestFitting(20, 116) { it <= 37 })
        assertEquals(20, largestFitting(20, 116) { false })
        assertEquals(116, largestFitting(20, 116) { true })
    }
}
