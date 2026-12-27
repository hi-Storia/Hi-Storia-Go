package it.historia.player.ui.screens.project

import android.net.Uri
import android.os.Looper
import it.historia.player.data.project.GuideRepository
import it.historia.player.data.project.PausedDispatcher
import it.historia.player.data.project.ProjectDocumentAccess
import it.historia.player.data.project.ProjectTestFixture
import it.historia.player.domain.project.AudioGuide
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class ProjectTransferViewModelTest {
    private lateinit var fixture: ProjectTestFixture
    private lateinit var guides: GuideRepository
    private lateinit var transfer: ProjectTransferViewModel
    private lateinit var archive: ByteArray
    private val host = FakeHost()
    private val replaced = mutableListOf<AudioGuide>()
    private val listening = CoroutineScope(Dispatchers.Unconfined + Job())
    private val state get() = transfer.uiState.value

    @Before
    fun setUp() {
        fixture = ProjectTestFixture()
        fixture.buildRichProject()
        archive = fixture.exportBytes()
        fixture.buildOtherProject()
        host.deviceId = fixture.deviceId
        open(GuideRepository(fixture.editor, Dispatchers.Unconfined))
        runBlocking { guides.reload() }
    }

    private fun open(repository: GuideRepository) {
        guides = repository
        host.reload = { guides.reload() }
        transfer = ProjectTransferViewModel(
            manager = fixture.manager,
            documents = ProjectDocumentAccess(fixture.context.contentResolver),
            guides = guides,
            host = host,
            nameOf = { it.lastPathSegment.orEmpty() },
            ioDispatcher = Dispatchers.Unconfined
        )
        listening.launch { transfer.replaced.collect { replaced += it } }
    }

    @After
    fun tearDown() = listening.coroutineContext[Job]!!.cancel()

    private fun idle() = shadowOf(Looper.getMainLooper()).idle()

    private fun received(name: String, content: ByteArray): Uri {
        val uri = Uri.parse("content://prova/$name")
        shadowOf(fixture.context.contentResolver).registerInputStreamSupplier(uri) { ByteArrayInputStream(content) }
        return uri
    }

    @Test
    fun aCopySavedHereOpensElsewhere() {
        val uri = Uri.parse("content://prova/museo.historia.zip")
        val saved = ByteArrayOutputStream()
        shadowOf(fixture.context.contentResolver).registerOutputStream(uri, saved)
        transfer.onExportDestinationSelected(uri)
        idle()
        assertEquals(ProjectTransferUiState(savedAs = "museo.historia.zip"), state)
        assertEquals("Museo civico", fixture.prepare(saved.toByteArray()).summary.projectName)
    }

    @Test
    fun nothingChangesBeforeTheYes() {
        val before = fixture.projectState()
        transfer.onImportArchiveSelected(received("castello.zip", archive), askFirst = true)
        idle()
        assertEquals("Castello di Santa Severa", state.received?.projectName)
        assertEquals(before, fixture.projectState())
        assertEquals(emptyList<String>(), host.calls)

        transfer.onImportCancelled()
        idle()
        assertEquals(ProjectTransferUiState(), state)
        assertEquals(before, fixture.projectState())
        assertEquals(emptyList<String>(), fixture.leftoverTransferFiles())
        // Dopo "Annulla" non resta niente da confermare.
        transfer.onImportConfirmed()
        idle()
        assertEquals(emptyList<String>(), host.calls)
    }

    @Test
    fun theYesReplacesEverythingWhileThePlayerIsStill() {
        transfer.onImportArchiveSelected(received("castello.zip", archive), askFirst = true)
        idle()
        transfer.onImportConfirmed()
        idle()
        assertEquals(listOf("fermo", "ricaricato"), host.calls)
        assertEquals("Castello di Santa Severa", guides.guide.value?.name)
        assertEquals(listOf("Castello di Santa Severa"), replaced.map { it.name })
        assertEquals(ProjectTransferUiState(), state)
    }

    @Test
    fun theReplacementWaitsForTheChangesUnderWay() {
        val queue = PausedDispatcher()
        open(GuideRepository(fixture.editor, queue))
        listening.launch { guides.edit { setName("Museo archeologico") } }
        transfer.onImportArchiveSelected(received("castello.zip", archive), askFirst = true)
        idle()
        transfer.onImportConfirmed()
        repeat(3) {
            queue.proceed()
            idle()
        }
        // Una modifica di prima non finisce dentro il progetto appena arrivato.
        assertEquals("Castello di Santa Severa", guides.guide.value?.name)
        assertEquals("Castello di Santa Severa", fixture.editor.load().name)
        assertEquals(1, replaced.size)
    }

    @Test
    fun leavingThePageIsANo() {
        val before = fixture.projectState()
        transfer.onImportArchiveSelected(received("castello.zip", archive), askFirst = true)
        idle()
        assertNotNull(state.received)
        transfer.forgetMessages()
        idle()
        assertEquals(ProjectTransferUiState(), state)
        assertEquals(emptyList<String>(), fixture.leftoverTransferFiles())
        transfer.onImportConfirmed()
        idle()
        assertEquals(before, fixture.projectState())
    }

    @Test
    fun onAnEmptyPhoneItOpensAtOnce() {
        runBlocking { guides.edit { clear() } }
        transfer.onImportArchiveSelected(received("castello.zip", archive), askFirst = false)
        idle()
        assertEquals("Castello di Santa Severa", guides.guide.value?.name)
        assertEquals(1, replaced.size)
    }

    @Test
    fun aWrongFileSaysSoAndTouchesNothing() {
        val before = fixture.projectState()
        transfer.onImportArchiveSelected(received("foto.zip", "non è una copia".toByteArray()), askFirst = true)
        idle()
        assertNotNull(state.openProblem)
        assertNull(state.received)
        assertEquals(before, fixture.projectState())
        assertEquals(emptyList<AudioGuide>(), replaced)
        // Chi torna sulla pagina non ritrova il messaggio.
        transfer.forgetMessages()
        assertEquals(ProjectTransferUiState(), state)
    }

    @Test
    fun startingOverLeavesAnEmptyGuide() {
        transfer.startOver()
        idle()
        assertEquals(listOf("fermo", "ricaricato"), host.calls)
        assertEquals("", guides.guide.value?.name)
        assertTrue(fixture.audioFiles().isEmpty())
        assertEquals(1, replaced.size)
    }

    @Test
    fun choosingNoFileChangesNothing() {
        transfer.onImportArchiveSelected(null, askFirst = true)
        transfer.onExportDestinationSelected(null)
        idle()
        assertEquals(ProjectTransferUiState(), state)
        transfer.onDocumentPickerUnavailable(saving = true)
        assertNotNull(state.saveProblem)
        transfer.onDocumentPickerUnavailable(saving = false)
        assertNotNull(state.openProblem)
    }

    private class FakeHost : ProjectReplacementHost {
        val calls = mutableListOf<String>()
        var deviceId = ""
        var reload: suspend () -> Unit = { }
        override val currentProjectDeviceId: String get() = deviceId
        override fun prepareForProjectReplacement() {
            calls += "fermo"
        }

        override suspend fun onProjectReplacementFinished() {
            calls += "ricaricato"
            reload()
        }
    }
}
