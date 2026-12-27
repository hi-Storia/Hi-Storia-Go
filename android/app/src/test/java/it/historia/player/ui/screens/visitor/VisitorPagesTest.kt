package it.historia.player.ui.screens.visitor

import it.historia.player.domain.project.Activator
import it.historia.player.domain.project.AudioGuide
import it.historia.player.domain.project.GuideLanguage
import it.historia.player.domain.project.Narration
import it.historia.player.domain.project.Version
import it.historia.player.domain.project.VersionKey
import it.historia.player.domain.project.Voice
import it.historia.player.ui.player.NowPlaying
import it.historia.player.ui.player.PlayerUiState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class VisitorPagesTest {
    @Test
    fun visitorsChooseOnlyWhenThereIsAChoice() {
        assertEquals(VisitorStep.Waiting, firstStep(guide(listOf("adulti"), listOf("it"))))
        assertEquals(VisitorStep.Narration, firstStep(guide(listOf("adulti", "bambini"), listOf("it"))))
        assertEquals(VisitorStep.Language, firstStep(guide(listOf("adulti"), listOf("it", "en"))))
        assertEquals(VisitorStep.Language, firstStep(guide(listOf("adulti", "bambini"), listOf("it", "en"))))
    }

    @Test
    fun incompleteVersionsAreNotOffered() {
        val guide = guide(listOf("adulti", "bambini"), listOf("it", "en"))
        val onlyItalianAdults = guide.copy(
            versions = guide.versions.map { version ->
                if (version.key == VersionKey("adulti", "it")) version
                else version.copy(activators = version.activators.map { it.copy(audio = null) })
            }
        )
        assertEquals(VisitorStep.Waiting, firstStep(onlyItalianAdults))
    }

    @Test
    fun backRetracesOnlyTheChoicesThatExist() {
        val both = state(guide(listOf("adulti", "bambini"), listOf("it", "en")))
        assertEquals(VisitorStep.Narration, previousStep(both, VisitorStep.Waiting))
        assertEquals(VisitorStep.Language, previousStep(both, VisitorStep.Narration))
        assertNull(previousStep(both, VisitorStep.Language))

        val languages = state(guide(listOf("adulti"), listOf("it", "en")))
        assertEquals(VisitorStep.Language, previousStep(languages, VisitorStep.Waiting))

        val narrations = state(guide(listOf("adulti", "bambini"), listOf("it")))
        assertEquals(VisitorStep.Narration, previousStep(narrations, VisitorStep.Waiting))
        assertNull(previousStep(narrations, VisitorStep.Narration))

        assertNull(previousStep(state(guide(listOf("adulti"), listOf("it"))), VisitorStep.Waiting))
    }

    @Test
    fun whatIsHeardComesBeforeWhatIsBeingChosen() {
        val waiting = state(guide(listOf("adulti", "bambini"), listOf("it", "en")))
        assertEquals(VisitorPage.Language, visitorPage(waiting, VisitorStep.Language))
        assertEquals(VisitorPage.Narration, visitorPage(waiting, VisitorStep.Narration))
        assertEquals(VisitorPage.Waiting, visitorPage(waiting, VisitorStep.Waiting))
        assertEquals(
            VisitorPage.Listening(2),
            visitorPage(waiting.copy(nowPlaying = NowPlaying.Story(2)), VisitorStep.Language)
        )
        assertEquals(
            VisitorPage.Listening(null),
            visitorPage(waiting.copy(nowPlaying = NowPlaying.Presentation), VisitorStep.Waiting)
        )
        // L'invito si sente, ma lascia sullo schermo la pagina che c'era.
        assertEquals(
            VisitorPage.Narration,
            visitorPage(waiting.copy(nowPlaying = NowPlaying.Invite), VisitorStep.Narration)
        )
        assertEquals(VisitorPage.Exploring, visitorPage(waiting.copy(exploring = true), VisitorStep.Waiting))
    }

    @Test
    fun fiveQuickTapsOpenManagement() {
        var now = 1_000L
        val counter = TapCounter { now }
        fun tapAfter(milliseconds: Long): Boolean {
            now += milliseconds
            return counter.tap()
        }
        repeat(4) { assertFalse(tapAfter(400)) }
        assertTrue(tapAfter(400))
        // Il conto riparte da zero.
        assertFalse(tapAfter(10))
    }

    @Test
    fun slowTapsNeverOpenManagement() {
        var now = 1_000L
        val counter = TapCounter { now }
        repeat(20) {
            now += 600L
            assertFalse(counter.tap())
        }
        // Cinque tocchi svelti funzionano anche subito dopo.
        now += 2_500L
        val quick = List(5) {
            now += 100L
            counter.tap()
        }
        assertEquals(listOf(false, false, false, false, true), quick)
    }

    private fun state(guide: AudioGuide) = PlayerUiState(
        loaded = true,
        guide = guide,
        selected = guide.readyVersions.first().key
    )

    private fun guide(narrations: List<String>, languages: List<String>): AudioGuide {
        val people = narrations.map { Narration(it, it) }
        val spoken = languages.map { GuideLanguage(it, it) }
        return AudioGuide(
            exists = true,
            name = "Il ponte",
            narrations = people,
            languages = spoken,
            activatorCount = 2,
            versions = people.flatMap { narration -> spoken.map { version(narration, it) } }
        )
    }

    private fun version(narration: Narration, language: GuideLanguage) = Version(
        narration = narration,
        language = language,
        enabled = true,
        activators = (1..2).map { Activator(it, "", Voice.Own("audio/$it.mp3", "$it.mp3"), 100) },
        presentation = Voice.None,
        invite = Voice.Ready("invito.mp3"),
        explorationIntro = Voice.Ready("esplora.mp3"),
        files = emptyList()
    )
}
