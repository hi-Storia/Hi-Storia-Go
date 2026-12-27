package it.historia.player.ui.screens.management

import android.net.Uri
import android.os.Looper
import it.historia.player.data.preferences.PhonePreferencesStore
import it.historia.player.data.project.GuideRepository
import it.historia.player.data.project.PausedDispatcher
import it.historia.player.data.project.ProjectTestFixture
import it.historia.player.domain.project.AudioUse
import it.historia.player.domain.project.VersionKey
import it.historia.player.domain.project.Voice
import it.historia.player.ui.FileOwner
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import java.io.IOException

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class ManagementViewModelTest {
    private lateinit var fixture: ProjectTestFixture
    private lateinit var guides: GuideRepository
    private lateinit var management: ManagementViewModel

    /** Dove si copiano i file: qui arrivano solo quando lo dice la prova. */
    private val disk = PausedDispatcher()
    private val adultIt = VersionKey("adult", "it")
    private val adultEn = VersionKey("adult", "en")
    private val guide get() = checkNotNull(guides.guide.value)

    @Before
    fun setUp() {
        fixture = ProjectTestFixture()
        fixture.wipeProject()
        guides = GuideRepository(fixture.editor, Dispatchers.Unconfined)
        runBlocking {
            guides.edit {
                setName("Il ponte")
                addNarration("adulti")
                addLanguage("italiano")
                addLanguage("inglese")
                setActivatorCount(2)
            }
        }
        management = ManagementViewModel(guides, fixture.userAudioStore, PhonePreferencesStore(fixture.context), disk)
        idle()
    }

    private fun idle() = shadowOf(Looper.getMainLooper()).idle()

    private fun arrive() = repeat(2) {
        disk.proceed()
        idle()
    }

    private fun slot(key: VersionKey, number: Int) = FileOwner.Slot(key, AudioUse.Activator(number))

    @Test
    fun aSlowFileDoesNotHoldUpTheRest() {
        management.importFile(slot(adultIt, 1), fixture.document("lungo.mp3"))
        idle()
        assertTrue(management.importing.value)

        // Il file sta ancora arrivando: il resto si salva subito.
        management.edit { setName("L'arco") }
        idle()
        assertEquals("L'arco", guide.name)
        assertNull(guide.version(adultIt)!!.activator(1)!!.audio)

        arrive()
        assertFalse(management.importing.value)
        assertEquals("lungo.mp3", guide.version(adultIt)!!.activator(1)!!.audio?.fileName)
        assertEquals("L'arco", guide.name)
        assertTrue(management.arrivals.value)
        assertNull(management.notice.value)
    }

    @Test
    fun aFileForAVersionThatIsGoneIsLeftOut() {
        management.importFile(slot(adultEn, 1), fixture.document("slow.mp3"))
        idle()
        management.edit { removeLanguage("en") }
        arrive()
        assertFalse(management.importing.value)
        assertEquals(emptyMap<String, String>(), fixture.audioFiles())
        assertFalse(management.arrivals.value)
        assertNull(management.notice.value)
    }

    @Test
    fun theMusicArrivesInTheSameWay() {
        management.importFile(FileOwner.MusicTrack, fixture.document("coro.mp3"))
        arrive()
        assertEquals("coro.mp3", (guide.music.track as Voice.Own).fileName)
    }

    @Test
    fun whatDoesNotGoAsExpectedIsSaid() {
        management.importMissing(adultIt, listOf("a.mp3", "b.mp3", "c.mp3").map { fixture.document(it) })
        arrive()
        assertEquals("Un file in più: è in File audio, non usato.", management.notice.value)
        assertTrue(guide.version(adultIt)!!.complete)

        management.importMissing(
            adultEn,
            listOf(fixture.document("en.mp3"), fixture.document("biglietto.pdf", "non-audio"))
        )
        arrive()
        assertEquals("“biglietto.pdf” non è un audio.", management.notice.value)
        assertEquals("en.mp3", guide.version(adultEn)!!.activator(1)!!.audio?.fileName)
        assertEquals(1, guide.version(adultEn)!!.missing)
    }

    @Test
    fun aFileThatDoesNotOpenDoesNotStopTheOthers() {
        val broken = Uri.parse("content://prova/rotto.mp3")
        shadowOf(fixture.context.contentResolver).registerInputStreamSupplier(broken) { error("l'altra app si è chiusa") }
        management.importMissing(adultIt, listOf(broken, fixture.document("sano.mp3")))
        arrive()
        assertEquals("“rotto.mp3” non si apre. Prova a copiarlo sul telefono.", management.notice.value)
        assertEquals("sano.mp3", guide.version(adultIt)!!.activator(2)!!.audio?.fileName)
        assertEquals(1, guide.version(adultIt)!!.missing)
    }

    @Test
    fun aChangeThatIsNotSavedIsSaid() {
        management.edit { throw IOException("spazio finito") }
        idle()
        assertEquals("Modifica non salvata: controlla lo spazio libero e riprova.", management.notice.value)
        management.dismissNotice()
        assertNull(management.notice.value)
    }
}
