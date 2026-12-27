package it.historia.player.ui.components

import it.historia.player.domain.project.LevelScale
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LevelStateTest {
    @Test
    fun aSavedValueStaysAsItIsUntilSomeoneMovesIt() {
        val level = LevelState(LevelScale.Voice, saved = 73f)
        assertEquals(73f, level.value)
        assertFalse(level.changed)
        level.moveTo(LevelScale.Voice.indexOf(75f))
        assertEquals(75f, level.value)
        assertTrue(level.changed)
    }

    @Test
    fun aValueSavedMeanwhileDoesNotMoveTheFinger() {
        val level = LevelState(LevelScale.Voice, saved = 50f)
        level.follow(60f)
        assertEquals(60f, level.value)
        level.moveTo(LevelScale.Voice.indexOf(80f))
        level.follow(70f)
        assertEquals(80f, level.value)
        level.changed = false
        level.follow(70f)
        assertEquals(70f, level.value)
    }

    @Test
    fun outsideTheScaleItStopsAtTheEnds() {
        val level = LevelState(LevelScale.Voice, saved = 100f)
        level.moveTo(99)
        assertFalse(level.changed)
        level.moveTo(-3)
        assertEquals(10f, level.value)
    }
}
