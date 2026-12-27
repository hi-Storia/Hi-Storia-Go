package it.historia.player.ui.screens.visitor

import it.historia.player.ui.player.NowPlaying
import it.historia.player.ui.player.PlayerUiState
import it.historia.player.domain.project.AudioGuide
import java.io.Serializable

/** Che cosa ha già scelto chi visita. */
enum class VisitorStep { Language, Narration, Waiting }

/** Le pagine di chi visita. */
sealed interface VisitorPage : Serializable {
    data object Language : VisitorPage
    data object Narration : VisitorPage
    data object Waiting : VisitorPage

    /** Ogni racconto ha la sua pagina: toccando un altro attivatore se ne apre una nuova. */
    data class Listening(val number: Int?) : VisitorPage
    data object Exploring : VisitorPage
}

/** La pagina che si vede: quello che si sente viene prima di quello che si sta scegliendo. */
fun visitorPage(state: PlayerUiState, step: VisitorStep): VisitorPage {
    val playing = state.nowPlaying
    return when {
        state.exploring -> VisitorPage.Exploring
        playing is NowPlaying.Story -> VisitorPage.Listening(playing.number)
        playing is NowPlaying.Presentation -> VisitorPage.Listening(number = null)
        step == VisitorStep.Language -> VisitorPage.Language
        step == VisitorStep.Narration -> VisitorPage.Narration
        else -> VisitorPage.Waiting
    }
}

/** Da dove comincia chi arriva: si sceglie solo se c'è davvero qualcosa da scegliere. */
fun firstStep(guide: AudioGuide): VisitorStep {
    val languages = guide.readyLanguages
    return when {
        languages.size > 1 -> VisitorStep.Language
        guide.readyVersions.size > 1 -> VisitorStep.Narration
        else -> VisitorStep.Waiting
    }
}

/** Dove porta il tasto indietro del telefono; `null` se non c'è più niente da cambiare. */
fun previousStep(state: PlayerUiState, step: VisitorStep): VisitorStep? {
    val severalLanguages = state.guide.readyLanguages.size > 1
    val severalNarrations = state.guide.readyVersionsIn(state.selected?.language.orEmpty()).size > 1
    return when (step) {
        VisitorStep.Waiting -> when {
            severalNarrations -> VisitorStep.Narration
            severalLanguages -> VisitorStep.Language
            else -> null
        }
        VisitorStep.Narration -> VisitorStep.Language.takeIf { severalLanguages }
        VisitorStep.Language -> null
    }
}
