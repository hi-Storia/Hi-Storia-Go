package it.historia.player.ui.player

import android.os.Looper
import it.historia.player.data.audio.AudioEngine
import it.historia.player.data.preferences.PhonePreferencesStore
import it.historia.player.data.preferences.PlaybackSelectionStore
import it.historia.player.data.project.GuideRepository
import it.historia.player.data.project.ProjectTestFixture
import it.historia.player.data.usb.BoardLink
import it.historia.player.data.usb.UsbConnectionState
import it.historia.player.data.usb.UsbConnectionStatus
import it.historia.player.data.usb.UsbDisconnectReason
import it.historia.player.data.usb.UsbIoStatus
import it.historia.player.data.util.SerialLogBuffer
import it.historia.player.domain.player.DefaultAudioAssets
import it.historia.player.domain.project.AudioUse
import it.historia.player.domain.project.VersionKey
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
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
import java.util.concurrent.TimeUnit

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class PlayerViewModelTest {
    private lateinit var fixture: ProjectTestFixture
    private lateinit var guides: GuideRepository
    private lateinit var player: PlayerViewModel
    private val board = FakeBoard()
    private val engine = FakeEngine()
    private val adultIt = VersionKey("adult", "it")
    private val adultEn = VersionKey("adult", "en")

    @Before
    fun setUp() {
        fixture = ProjectTestFixture()
        fixture.wipeProject()
        guides = GuideRepository(fixture.editor, Dispatchers.Unconfined)
        // Italiano completo, inglese ancora senza audio.
        edit {
            setName("Il Colosseo")
            addNarration("adulti")
            addLanguage("italiano")
            addLanguage("inglese")
            setActivatorCount(3)
            importMissing(adultIt, fixture.received(listOf("1.mp3", "2.mp3", "3.mp3")))
            setActivatorVolume(adultIt, 2, 40)
        }
        player = newPlayer()
        idle()
        player.setMode(PlayerMode.Visitors)
        idle()
        board.sent.clear()
    }

    private fun newPlayer() = PlayerViewModel(
        board = board,
        engine = engine,
        guides = guides,
        selectionStore = PlaybackSelectionStore(fixture.context),
        preferences = PhonePreferencesStore(fixture.context),
        log = SerialLogBuffer()
    )

    private fun edit(change: it.historia.player.data.project.ProjectEditor.() -> Unit) = runBlocking { guides.edit(change) }
    private fun idle() = shadowOf(Looper.getMainLooper()).idle()
    private fun pass(milliseconds: Long) = shadowOf(Looper.getMainLooper()).idleFor(milliseconds, TimeUnit.MILLISECONDS)
    private fun pass(minutes: Int) = pass(minutes * 60_000L)
    private fun touch(number: Int) = line("T$number")
    private fun line(text: String) {
        board.incomingLines.tryEmit(text)
        idle()
    }

    private val state get() = player.uiState.value
    private fun track(number: Int) = "audio/${fixture.deviceId}/adult/it/tracks/$number.mp3"

    // ------------------------------------------------------------------ chi visita

    @Test
    fun aTouchTellsItsStoryAndFreesTheBoardAtTheEnd() {
        touch(2)
        assertEquals(NowPlaying.Story(2), state.nowPlaying)
        assertEquals(listOf(track(2)), engine.played)
        assertEquals(0.4f, engine.volume)
        assertEquals(emptyList<String>(), board.sent)

        // La scheda ripete lo stesso tocco: il racconto non ricomincia.
        touch(2)
        assertEquals(1, engine.played.size)
        touch(3)
        assertEquals(NowPlaying.Story(3), state.nowPlaying)
        assertEquals(1f, engine.volume)

        engine.finish()
        assertEquals(NowPlaying.Nothing, state.nowPlaying)
        assertEquals(listOf("Z"), board.sent)
    }

    /** Con il modello si ascolta quello che si tocca: dallo schermo non deve partire un altro racconto. */
    @Test
    fun numbersCountOnlyWithoutTheModel() {
        player.chooseNumber(2)
        assertEquals(NowPlaying.Nothing, state.nowPlaying)
        assertEquals(emptyList<String>(), engine.played)

        board.connectionStatus.value =
            UsbConnectionStatus(UsbConnectionState.DISCONNECTED, UsbDisconnectReason.DETACHED)
        idle()
        player.chooseNumber(2)
        assertEquals(NowPlaying.Story(2), state.nowPlaying)

        // Ricollegandolo il racconto va avanti, ma da qui in poi sceglie solo il modello.
        board.connectionStatus.value = UsbConnectionStatus(UsbConnectionState.CONNECTED)
        idle()
        player.chooseNumber(3)
        assertEquals(NowPlaying.Story(2), state.nowPlaying)
        touch(3)
        assertEquals(NowPlaying.Story(3), state.nowPlaying)
    }

    @Test
    fun theModelIsMissingOnlyOnceItHasBeenLookedFor() {
        fun missing(state: UsbConnectionState, reason: UsbDisconnectReason?) =
            PlayerUiState(connection = UsbConnectionStatus(state, reason)).modelMissing
        assertFalse(missing(UsbConnectionState.DISCONNECTED, null))
        assertFalse(missing(UsbConnectionState.CONNECTED, null))
        assertTrue(missing(UsbConnectionState.DISCONNECTED, UsbDisconnectReason.NO_DEVICE))
        assertTrue(missing(UsbConnectionState.DISCONNECTED, UsbDisconnectReason.DETACHED))
        // C'è, ma finché Android non dà il permesso toccarlo non serve.
        assertTrue(missing(UsbConnectionState.WAITING_PERMISSION, UsbDisconnectReason.NO_PERMISSION))
    }

    @Test
    fun onlyReadyVersionsAreOffered() {
        assertEquals(adultIt, state.selected)
        edit { importMissing(adultEn, fixture.received(listOf("a.mp3", "b.mp3", "c.mp3"))) }
        idle()
        assertEquals(adultIt, state.selected)
        player.select(adultEn)
        assertEquals(adultEn, state.selected)
        // Senza più audio l'inglese non si può ascoltare: si torna all'italiano.
        edit { assign(adultEn, AudioUse.Activator(1), null) }
        idle()
        assertEquals(adultIt, state.selected)
    }

    @Test
    fun theInviteComesOnlyInSilence() {
        pass(minutes = 4)
        touch(1)
        pass(minutes = 6)
        assertEquals(NowPlaying.Story(1), state.nowPlaying)
        engine.finish()
        pass(minutes = 4)
        // Un tocco fuori dal modello descritto non ferma l'invito, lo fa solo ripartire da capo.
        touch(9)
        assertEquals(NowPlaying.Nothing, state.nowPlaying)
        pass(minutes = 4)
        assertEquals(1, engine.played.size)
        pass(minutes = 1)
        assertEquals(NowPlaying.Invite, state.nowPlaying)
        assertEquals(DefaultAudioAssets.IDLE, engine.played.last())
        // Un tocco durante l'invito fa partire il racconto.
        touch(1)
        assertEquals(NowPlaying.Story(1), state.nowPlaying)
    }

    @Test
    fun anAudioThatDoesNotPlayGivesTheModelBack() {
        engine.broken = true
        touch(1)
        assertEquals(NowPlaying.Nothing, state.nowPlaying)
        engine.broken = false
        touch(1)
        engine.finish()
        assertEquals(NowPlaying.Nothing, state.nowPlaying)
        assertEquals(listOf("Z"), board.sent)
    }

    @Test
    fun exploringOnlyBeeps() {
        touch(1)
        player.startExploration()
        assertTrue(state.exploring)
        assertEquals(NowPlaying.Nothing, state.nowPlaying)
        assertEquals(DefaultAudioAssets.EXPLORATION_INTRO, engine.played.last())
        board.sent.clear()

        touch(1)
        touch(1)
        touch(9)
        assertEquals(listOf(DefaultAudioAssets.EXPLORATION_SIGNAL), engine.effects)
        pass(milliseconds = 2_100L)
        assertEquals(listOf("Z"), board.sent)
        touch(1)
        assertEquals(2, engine.effects.size)

        pass(minutes = 3)
        assertFalse(state.exploring)
        touch(1)
        assertEquals(NowPlaying.Story(1), state.nowPlaying)
    }

    @Test
    fun thePresentationTakesOverAStory() {
        edit { importFor(adultIt, AudioUse.Presentation, fixture.received("benvenuti.mp3")) }
        idle()
        touch(1)
        player.playPresentation()
        assertEquals(NowPlaying.Presentation, state.nowPlaying)
        assertEquals(listOf("Z"), board.sent)
        player.stop()
        assertEquals(NowPlaying.Nothing, state.nowPlaying)
    }

    // ------------------------------------------------------------------ musica

    @Test
    fun musicFollowsTheVoices() {
        edit { updateMusic { it.copy(enabled = true, fullVolumePercent = 60f, duckedVolumePercent = 0.4f) } }
        idle()
        assertEquals(DefaultAudioAssets.BACKGROUND, engine.music)
        assertFalse(engine.ducked)
        assertEquals(0.6f to 0.004f, engine.musicLevels)
        touch(1)
        assertTrue(engine.ducked)
        engine.finish()
        assertFalse(engine.ducked)

        edit { updateMusic { it.copy(onlyDuringTracks = true) } }
        idle()
        assertNull(engine.music)
        touch(1)
        assertEquals(DefaultAudioAssets.BACKGROUND, engine.music)
        player.stop()
        assertNull(engine.music)
    }

    @Test
    fun managingIsSilent() {
        edit { updateMusic { it.copy(enabled = true) } }
        idle()
        player.setMode(PlayerMode.Management)
        assertNull(engine.music)
        board.sent.clear()

        touch(1)
        assertEquals(NowPlaying.Nothing, state.nowPlaying)
        assertEquals(1, player.sensors.value.touched)
        assertEquals(emptyList<String>(), board.sent)
        // Sbloccata, la scheda sente di nuovo lo stesso attivatore.
        pass(milliseconds = 750L)
        assertEquals(listOf("Z"), board.sent)
        pass(milliseconds = 500L)
        assertNull(player.sensors.value.touched)
        pass(minutes = 30)
        assertEquals(emptyList<String>(), engine.played)

        player.setMode(PlayerMode.MusicSettings)
        assertEquals(DefaultAudioAssets.BACKGROUND, engine.music)
        player.togglePreview(adultIt, 2)
        assertEquals(NowPlaying.Preview(adultIt, 2), state.nowPlaying)
        assertTrue(engine.ducked)
        player.togglePreview(adultIt, 2)
        assertEquals(NowPlaying.Nothing, state.nowPlaying)
    }

    // ------------------------------------------------------------------ la scheda

    @Test
    fun theBoardTellsItsThresholdAndLevels() {
        line("Soglia attuale: 7100")
        assertEquals(7_100, state.threshold)
        line("S1:5226\tS2:5317\tS3:21968")
        assertEquals(listOf(5226, 5317, 21968), player.sensors.value.levels)
        board.connectionStatus.value =
            UsbConnectionStatus(UsbConnectionState.DISCONNECTED, UsbDisconnectReason.DETACHED)
        idle()
        assertFalse(state.connected)
        assertEquals(emptyList<Int>(), player.sensors.value.levels)
    }

    @Test
    fun theLastThresholdIsRemembered() {
        // La scheda la dice solo quando si accende: una già accesa non la ripete.
        assertEquals(PlayerUiState.DEFAULT_THRESHOLD, state.threshold)
        line("Soglia attuale: 7100")
        assertEquals(7_100, newPlayer().uiState.value.threshold)
        // Quella chiesta dall'app vale solo quando la scheda la conferma.
        player.setThreshold(8_000)
        pass(milliseconds = 400L)
        assertEquals(7_100, newPlayer().uiState.value.threshold)
        line("MSG:Soglia salvata a 8000")
        assertEquals(8_000, newPlayer().uiState.value.threshold)
    }

    @Test
    fun aBoardThatComesBackIsFreed() {
        touch(2)
        listOf(UsbConnectionState.DISCONNECTED, UsbConnectionState.CONNECTED).forEach { step ->
            board.connectionStatus.value = UsbConnectionStatus(step)
            idle()
        }
        // Il cavo staccato un attimo non ferma il racconto, e nessun attivatore resta bloccato.
        assertEquals(listOf("Z"), board.sent)
        assertEquals(NowPlaying.Story(2), state.nowPlaying)
    }

    @Test
    fun aMissingPermissionIsNotAMissingBoard() {
        fun status(state: UsbConnectionState, reason: UsbDisconnectReason?) {
            board.connectionStatus.value = UsbConnectionStatus(state, reason)
            idle()
        }
        assertFalse(state.needsPermission)
        // Android sta chiedendo, e poi si è risposto di no.
        status(UsbConnectionState.WAITING_PERMISSION, UsbDisconnectReason.NO_PERMISSION)
        assertTrue(state.needsPermission)
        status(UsbConnectionState.DISCONNECTED, UsbDisconnectReason.NO_PERMISSION)
        assertTrue(state.needsPermission)
        val searches = board.searches
        player.askPermission()
        assertEquals(searches + 1, board.searches)

        status(UsbConnectionState.DISCONNECTED, UsbDisconnectReason.NO_DEVICE)
        assertFalse(state.needsPermission)
        status(UsbConnectionState.CONNECTED, null)
        assertFalse(state.needsPermission)
    }

    @Test
    fun theThresholdIsSentOnceAndEvenLater() {
        listOf(6_600, 6_700, 6_800).forEach { player.setThreshold(it) }
        pass(milliseconds = 400L)
        assertEquals(listOf("SET:6800"), board.sent)

        board.connectionStatus.value = UsbConnectionStatus(UsbConnectionState.DISCONNECTED)
        idle()
        player.setThreshold(9_000)
        pass(milliseconds = 1_000L)
        assertEquals(1, board.sent.size)
        board.connectionStatus.value = UsbConnectionStatus(UsbConnectionState.CONNECTED)
        idle()
        // All'accensione la scheda dice la vecchia soglia: vale quella appena scelta.
        line("Soglia attuale: 6800")
        assertEquals(9_000, state.threshold)
        pass(milliseconds = 400L)
        assertEquals("SET:9000", board.sent.last())
    }

    @Test
    fun aRemedyIsDoneOnlyIfTheBoardAnswers() {
        board.answers = { command -> if (command == "Z") "MSG:RESET OK" else null }
        player.tryRemedy(Remedy.FreeActivators)
        idle()
        assertEquals(RemedyState(Remedy.FreeActivators, RemedyState.Phase.Done), player.remedy.value)
        pass(milliseconds = 3_000L)
        assertNull(player.remedy.value)

        player.tryRemedy(Remedy.RestartSensors)
        idle()
        assertEquals(RemedyState.Phase.Working, player.remedy.value?.phase)
        // Le righe dei sensori non sono una risposta.
        line("S1:5226\tS2:5317\tS3:5400")
        pass(milliseconds = 2_600L)
        assertEquals(RemedyState(Remedy.RestartSensors, RemedyState.Phase.NoAnswer), player.remedy.value)
        assertEquals(listOf("Z", "TOUCH:RESTART"), board.sent)
    }

    @Test
    fun restartingTheLinkWaitsForTheCable() {
        player.tryRemedy(Remedy.RestartLink)
        idle()
        assertEquals(1, board.restarts)
        assertEquals(RemedyState.Phase.Working, player.remedy.value?.phase)
        board.connectionStatus.value = UsbConnectionStatus(UsbConnectionState.DISCONNECTED)
        pass(milliseconds = 2_000L)
        assertEquals(RemedyState.Phase.Working, player.remedy.value?.phase)
        board.connectionStatus.value = UsbConnectionStatus(UsbConnectionState.CONNECTED)
        idle()
        assertEquals(RemedyState.Phase.Done, player.remedy.value?.phase)
    }

    @Test
    fun whatHappensOnTheWireIsCounted() {
        line("Sistema Avviato - Hi-Storia")
        line("MSG:HI-STORIA READY")
        line("MSG:TOUCH RESTART FREEZE")
        touch(3)
        val diagnostics = player.diagnostics.value
        assertEquals(4L, diagnostics.lineCount)
        assertEquals(1L, diagnostics.touchCount)
        assertEquals(3, diagnostics.lastTouch)
        assertEquals(1, diagnostics.boots.count)
        assertEquals(1, diagnostics.freezes.count)
        assertEquals(1, diagnostics.sensorRestarts.count)
        assertEquals("Sensori bloccati e riavviati", diagnostics.lastEvent)
    }

    // ------------------------------------------------------------------ il progetto cambia

    @Test
    fun nothingPlaysWhileTheProjectIsReplaced() {
        touch(1)
        player.prepareForProjectReplacement()
        assertEquals(NowPlaying.Nothing, state.nowPlaying)
        touch(2)
        assertEquals(1, engine.played.size)
        runBlocking {
            guides.edit { clear() }
            player.onProjectReplacementFinished()
        }
        idle()
        assertNull(state.selected)
        assertFalse(state.guide.exists)
        touch(2)
        assertEquals(1, engine.played.size)
    }

    private class FakeBoard : BoardLink {
        override val incomingLines = MutableSharedFlow<String>(extraBufferCapacity = 64)
        override val connectionStatus = MutableStateFlow(UsbConnectionStatus(UsbConnectionState.CONNECTED))
        override val ioStatus = MutableStateFlow(UsbIoStatus())
        val sent = mutableListOf<String>()
        var restarts = 0
        var searches = 0
        var answers: (String) -> String? = { null }

        override fun startUsbAutoconnect() {
            searches++
        }

        override fun restartUsbConnection() {
            restarts++
        }

        override fun sendLine(line: String) {
            sent += line
            answers(line)?.let { incomingLines.tryEmit(it) }
        }

        override fun close() = Unit
    }

    private class FakeEngine : AudioEngine {
        val played = mutableListOf<String>()
        val effects = mutableListOf<String>()
        var volume = 1f
        var music: String? = null
        var musicLevels = 0f to 0f
        var ducked = false
        var broken = false
        private var ended: (() -> Unit)? = null

        fun finish() = ended?.invoke()

        override fun playAsset(assetPath: String): Boolean {
            if (broken) return false
            played += assetPath
            return true
        }

        override fun setMainVolume(volume: Float) {
            this.volume = volume
        }

        override fun playEffectAsset(assetPath: String) {
            effects += assetPath
        }

        override fun playBackgroundAsset(assetPath: String) {
            music = assetPath
        }

        override fun setBackgroundVolumeLevels(fullVolume: Float, duckedVolume: Float) {
            musicLevels = fullVolume to duckedVolume
        }

        override fun setBackgroundDucked(ducked: Boolean) {
            this.ducked = ducked
        }

        override fun stopBackground() {
            music = null
        }

        override fun playbackPositionMs() = 0L
        override fun playbackDurationMs() = 0L
        override fun setOnPlaybackEnded(listener: (() -> Unit)?) {
            ended = listener
        }

        override fun stop() = Unit
        override fun release() = Unit
    }
}
