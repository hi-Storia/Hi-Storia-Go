package it.historia.player.ui

import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.setValue
import it.historia.player.domain.about.Credit
import it.historia.player.domain.project.AudioGuide
import it.historia.player.domain.project.AudioUse
import it.historia.player.domain.project.GuidePhrases
import it.historia.player.domain.project.GuideStep
import it.historia.player.domain.project.VersionKey
import it.historia.player.ui.player.PlayerMode
import it.historia.player.ui.screens.visitor.VisitorStep
import it.historia.player.ui.screens.visitor.firstStep
import java.io.Serializable

/** Dove si è nell'app. */
sealed interface Page : Serializable {
    data class Visit(val step: VisitorStep) : Page

    /** Non c'è ancora niente: si comincia da qui. */
    data object Empty : Page

    // La frase, un pezzo per pagina.
    data object What : Page
    data object Who : Page
    data object Languages : Page
    data object Activators : Page

    // La gestione.
    data object Home : Page
    data object Contents : Page
    data class OneVersion(val key: VersionKey) : Page
    data class OneActivator(val key: VersionKey, val number: Int) : Page
    data class Files(val owner: FileOwner) : Page
    data object Music : Page
    data object Phone : Page
    data object Board : Page
    data object Remedies : Page

    /** [ofBoard]: aperta dalla pagina della scheda, altrimenti da quella dello smartphone. */
    data class Diagnostics(val ofBoard: Boolean) : Page
    data object SerialMonitor : Page
    data object Copy : Page

    // Versione, autori e licenze.
    data object About : Page
    data object Privacy : Page
    data class License(val of: Credit) : Page
}

/** Di chi sono i file che si stanno guardando. */
sealed interface FileOwner : Serializable {
    /** Tutti quelli di una versione. */
    data class Everything(val key: VersionKey) : FileOwner

    /** Quello che serve a una cosa sola: un attivatore, l'invito… */
    data class Slot(val key: VersionKey, val use: AudioUse) : FileOwner
    data object MusicTrack : FileOwner
}

/** La pagina che sta sopra: è lì che porta il tasto in alto, e quello indietro del telefono. */
fun parentOf(page: Page, guide: AudioGuide, setup: Boolean): Page? = when (page) {
    // Con una parola già scritta l'audioguida non è più vuota: si torna alla gestione.
    Page.What -> if (setup && !guide.exists) Page.Empty else Page.Home
    Page.Who -> if (setup) Page.What else Page.Home
    Page.Languages -> if (setup) Page.Who else Page.Home
    Page.Activators -> if (setup) Page.Languages else Page.Home
    is Page.OneVersion -> if (setup || guide.versions.size < 2) Page.Home else Page.Contents
    is Page.OneActivator -> Page.OneVersion(page.key)
    is Page.Files -> when (val owner = page.owner) {
        is FileOwner.Everything -> Page.OneVersion(owner.key)
        is FileOwner.Slot -> when (val use = owner.use) {
            is AudioUse.Activator -> Page.OneActivator(owner.key, use.number)
            else -> Page.OneVersion(owner.key)
        }
        FileOwner.MusicTrack -> Page.Music
    }
    Page.Remedies, Page.SerialMonitor -> Page.Board
    is Page.Diagnostics -> if (page.ofBoard) Page.Board else Page.Phone
    Page.Privacy, is Page.License -> Page.About
    Page.Contents, Page.Music, Page.Phone, Page.Board, Page.Copy, Page.About -> Page.Home
    Page.Home, Page.Empty, is Page.Visit -> null
}

/** Come si chiama una pagina nel tasto che ci riporta. */
fun titleOf(page: Page, guide: AudioGuide): String = when (page) {
    Page.Contents -> "Contenuti"
    is Page.OneVersion -> guide.version(page.key)?.let(GuidePhrases::version) ?: "Contenuti"
    is Page.OneActivator -> "Attivatore ${page.number}"
    Page.Music -> "Musica"
    Page.Phone -> "Smartphone"
    Page.Board -> "Scheda elettronica"
    Page.About -> "Informazioni"
    else -> "Gestione"
}

/** Vero se quello che si stava guardando non c'è più: si torna dove si può scegliere. */
fun isGone(page: Page, guide: AudioGuide): Boolean = when (page) {
    is Page.Visit -> guide.readyVersions.isEmpty()
    // Un progetto può essere arrivato mentre Android teneva chiusa l'app.
    Page.Empty -> guide.exists
    is Page.OneVersion -> guide.version(page.key) == null
    is Page.OneActivator -> guide.version(page.key)?.activator(page.number) == null
    is Page.Files -> when (val owner = page.owner) {
        is FileOwner.Everything -> guide.version(owner.key) == null
        is FileOwner.Slot -> guide.version(owner.key) == null
        FileOwner.MusicTrack -> false
    }
    else -> false
}

/** Il pezzo di frase che manca, o la pagina degli audio: è dove porta il giallo. */
fun pageFor(step: GuideStep, guide: AudioGuide): Page = when (step) {
    GuideStep.What -> Page.What
    GuideStep.Who -> Page.Who
    GuideStep.Languages -> Page.Languages
    GuideStep.Activators -> Page.Activators
    GuideStep.Audio -> firstVersionPage(guide)
}

/**
 * Dove si va dopo aver completato [done], al primo avvio: al prossimo pezzo che manca, a uno
 * saltato prima, oppure agli audio.
 */
fun pageAfter(done: GuideStep, guide: AudioGuide): Page {
    val missing = GuideStep.entries.filter { step ->
        step != done && when (step) {
            GuideStep.What -> guide.name.isBlank()
            GuideStep.Who -> guide.narrations.isEmpty()
            GuideStep.Languages -> guide.languages.isEmpty()
            GuideStep.Activators -> guide.activatorCount == 0
            GuideStep.Audio -> false
        }
    }
    val next = missing.firstOrNull { it > done } ?: missing.firstOrNull() ?: GuideStep.Audio
    return pageFor(next, guide)
}

/** La prima versione a cui manca un audio, o la prima di tutte. */
fun firstVersionPage(guide: AudioGuide): Page {
    val version = guide.incompleteVersions.firstOrNull() ?: guide.versions.firstOrNull()
    return version?.let { Page.OneVersion(it.key) } ?: Page.Home
}

fun modeOf(page: Page): PlayerMode = when (page) {
    is Page.Visit -> PlayerMode.Visitors
    Page.Music, Page.Files(FileOwner.MusicTrack) -> PlayerMode.MusicSettings
    else -> PlayerMode.Management
}

@Stable
class AppNavigator(page: Page, setup: Boolean) {
    var page: Page by mutableStateOf(page)
        private set

    /** Primo avvio: i pezzi della frase si percorrono di seguito, finché non si arriva alla gestione. */
    var setup: Boolean by mutableStateOf(setup)
        private set

    fun open(next: Page) {
        if (next == Page.Home) setup = false
        if (next == Page.Empty) setup = true
        page = next
    }

    /** Falso se sopra non c'è niente. */
    fun up(guide: AudioGuide): Boolean {
        open(parentOf(page, guide, setup) ?: return false)
        return true
    }

    companion object {
        /** Si comincia vuoti, aperti a chi visita, o in gestione se manca ancora qualcosa. */
        fun startingFrom(guide: AudioGuide) = AppNavigator(firstPage(guide), setup = !guide.exists)

        val Saver: Saver<AppNavigator, Any> = listSaver(
            save = { listOf(it.page, it.setup) },
            restore = { (page, setup) -> AppNavigator(page as Page, setup as Boolean) }
        )

        private fun firstPage(guide: AudioGuide): Page = when {
            !guide.exists -> Page.Empty
            guide.readyVersions.isNotEmpty() -> Page.Visit(firstStep(guide))
            else -> Page.Home
        }
    }
}
