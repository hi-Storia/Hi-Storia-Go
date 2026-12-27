package it.historia.player.ui

import it.historia.player.domain.about.Credit
import it.historia.player.domain.project.Activator
import it.historia.player.domain.project.AudioGuide
import it.historia.player.domain.project.AudioUse
import it.historia.player.domain.project.GuideLanguage
import it.historia.player.domain.project.GuideStep
import it.historia.player.domain.project.Narration
import it.historia.player.domain.project.Version
import it.historia.player.domain.project.VersionKey
import it.historia.player.domain.project.Voice
import it.historia.player.ui.player.PlayerMode
import it.historia.player.ui.screens.visitor.VisitorStep
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.ObjectInputStream
import java.io.ObjectOutputStream

class AppNavigationTest {
    private val adults = VersionKey("adulti", "it")
    private val children = VersionKey("bambini", "it")

    @Test
    fun theAppOpensWhereTheGuideIs() {
        assertEquals(Page.Empty, AppNavigator.startingFrom(AudioGuide()).page)
        assertTrue(AppNavigator.startingFrom(AudioGuide()).setup)

        val halfway = AppNavigator.startingFrom(AudioGuide(exists = true, name = "Il ponte"))
        assertEquals(Page.Home, halfway.page)
        assertFalse(halfway.setup)

        val ready = AppNavigator.startingFrom(guide(listOf(version("adulti", ready = true))))
        assertEquals(Page.Visit(VisitorStep.Waiting), ready.page)
    }

    @Test
    fun theFirstTimeEveryPieceLeadsToTheNextMissingOne() {
        val empty = AudioGuide()
        assertEquals(Page.Who, pageAfter(GuideStep.What, empty))
        assertEquals(Page.Languages, pageAfter(GuideStep.Who, empty.copy(exists = true, name = "Il ponte")))

        // Chi ha cominciato dalle lingue finisce con il nome.
        val fromLanguages = AudioGuide(
            exists = true,
            languages = listOf(GuideLanguage("it", "italiano")),
            narrations = listOf(Narration("adulti", "adulti")),
            activatorCount = 3
        )
        assertEquals(Page.What, pageAfter(GuideStep.Activators, fromLanguages))

        // Tornando indietro e poi avanti non si ripassa da quello che c'è già.
        val almost = fromLanguages.copy(name = "Il ponte", activatorCount = 0)
        assertEquals(Page.Activators, pageAfter(GuideStep.Who, almost))
    }

    @Test
    fun whenTheSentenceIsCompleteTheAudioComesNext() {
        val guide = guide(listOf(version("adulti", ready = true), version("bambini", ready = false)))
        assertEquals(Page.OneVersion(children), pageAfter(GuideStep.Activators, guide))
        assertEquals(Page.OneVersion(children), pageFor(GuideStep.Audio, guide))
        val complete = guide(listOf(version("adulti", ready = true)))
        assertEquals(Page.OneVersion(adults), pageFor(GuideStep.Audio, complete))
    }

    @Test
    fun everyPageKnowsWhereItsBackKeyLeads() {
        val two = guide(listOf(version("adulti", ready = true), version("bambini", ready = false)))
        val one = guide(listOf(version("adulti", ready = true)))
        fun up(page: Page, guide: AudioGuide = two, setup: Boolean = false) = parentOf(page, guide, setup)

        assertEquals(Page.Contents, up(Page.OneVersion(adults)))
        assertEquals(Page.Home, up(Page.OneVersion(adults), one))
        assertEquals(Page.Home, up(Page.OneVersion(adults), setup = true))
        assertEquals(Page.OneVersion(adults), up(Page.OneActivator(adults, 2)))
        assertEquals(
            Page.OneActivator(adults, 2),
            up(Page.Files(FileOwner.Slot(adults, AudioUse.Activator(2))))
        )
        assertEquals(Page.OneVersion(adults), up(Page.Files(FileOwner.Slot(adults, AudioUse.Invite))))
        assertEquals(Page.OneVersion(adults), up(Page.Files(FileOwner.Everything(adults))))
        assertEquals(Page.Music, up(Page.Files(FileOwner.MusicTrack)))
        assertEquals(Page.Board, up(Page.Remedies))
        assertEquals(Page.Board, up(Page.SerialMonitor))
        assertEquals(Page.Board, up(Page.Diagnostics(ofBoard = true)))
        assertEquals(Page.Phone, up(Page.Diagnostics(ofBoard = false)))
        assertEquals(Page.Home, up(Page.About))
        assertEquals(Page.About, up(Page.Privacy))
        assertEquals(Page.About, up(Page.License(Credit.Font)))
        assertNull(up(Page.Home))
        assertNull(up(Page.Empty))

        // Al primo avvio si ripercorrono i pezzi della frase; dopo si torna sempre alla gestione.
        assertEquals(Page.Languages, up(Page.Activators, setup = true))
        assertEquals(Page.Who, up(Page.Languages, setup = true))
        assertEquals(Page.What, up(Page.Who, setup = true))
        assertEquals(Page.Empty, up(Page.What, AudioGuide(), setup = true))
        assertEquals(Page.Home, up(Page.What, two, setup = true))
        assertEquals(Page.Home, up(Page.Activators))
    }

    @Test
    fun aPageWithNothingLeftToShowIsLeft() {
        val one = guide(listOf(version("adulti", ready = true)))
        val waiting = guide(listOf(version("adulti", ready = false)))
        listOf(
            Page.Visit(VisitorStep.Waiting),
            Page.OneVersion(adults),
            Page.OneActivator(adults, 1),
            Page.Files(FileOwner.Everything(adults)),
            Page.Files(FileOwner.MusicTrack),
            Page.Home
        ).forEach { page -> assertFalse("$page", isGone(page, one)) }

        assertTrue(isGone(Page.Visit(VisitorStep.Waiting), waiting))
        assertTrue(isGone(Page.OneVersion(children), one))
        assertTrue(isGone(Page.OneActivator(adults, 2), one))
        assertTrue(isGone(Page.Files(FileOwner.Slot(children, AudioUse.Invite)), one))
        // Vuota lo è solo finché non arriva qualcosa.
        assertFalse(isGone(Page.Empty, AudioGuide()))
        assertTrue(isGone(Page.Empty, one))
    }

    @Test
    fun theFirstTimeEndsInManagementAndRestartsWhenEverythingIsErased() {
        val navigator = AppNavigator(Page.OneVersion(adults), setup = true)
        navigator.open(Page.Home)
        assertFalse(navigator.setup)
        navigator.open(Page.Who)
        assertFalse(navigator.setup)
        navigator.open(Page.Empty)
        assertTrue(navigator.setup)
    }

    @Test
    fun touchesStartStoriesOnlyWithVisitors() {
        assertEquals(PlayerMode.Visitors, modeOf(Page.Visit(VisitorStep.Waiting)))
        assertEquals(PlayerMode.MusicSettings, modeOf(Page.Music))
        assertEquals(PlayerMode.MusicSettings, modeOf(Page.Files(FileOwner.MusicTrack)))
        assertEquals(PlayerMode.Management, modeOf(Page.Files(FileOwner.Everything(adults))))
        assertEquals(PlayerMode.Management, modeOf(Page.Activators))
        assertEquals(PlayerMode.Management, modeOf(Page.Home))
    }

    /** Android può chiudere l'app mentre si sceglie un file: la pagina va ritrovata uguale. */
    @Test
    fun pagesSurviveWhenAndroidClosesTheApp() {
        listOf(
            Page.Empty,
            Page.Home,
            Page.Visit(VisitorStep.Narration),
            Page.Files(FileOwner.Slot(adults, AudioUse.Activator(3))),
            Page.Files(FileOwner.Slot(adults, AudioUse.ExplorationIntro)),
            Page.Files(FileOwner.MusicTrack),
            Page.Diagnostics(ofBoard = true),
            Page.SerialMonitor,
            Page.License(Credit.UsbSerial)
        ).forEach { page -> assertEquals(page, restored(page)) }
    }

    private fun restored(page: Page): Any {
        val bytes = ByteArrayOutputStream().also { ObjectOutputStream(it).writeObject(page) }.toByteArray()
        return ObjectInputStream(ByteArrayInputStream(bytes)).readObject()
    }

    private fun guide(versions: List<Version>) = AudioGuide(
        exists = true,
        name = "Il ponte",
        narrations = versions.map { it.narration }.distinct(),
        languages = versions.map { it.language }.distinct(),
        activatorCount = 1,
        versions = versions
    )

    private fun version(narration: String, ready: Boolean) = Version(
        narration = Narration(narration, narration),
        language = GuideLanguage("it", "italiano"),
        enabled = true,
        activators = listOf(Activator(1, "", if (ready) Voice.Own("audio/1.mp3", "1.mp3") else null, 100)),
        presentation = Voice.None,
        invite = Voice.Ready("invito.mp3"),
        explorationIntro = Voice.Ready("esplora.mp3"),
        files = emptyList()
    )
}
