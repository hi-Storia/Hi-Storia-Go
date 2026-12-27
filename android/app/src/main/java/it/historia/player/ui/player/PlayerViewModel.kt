package it.historia.player.ui.player

import android.os.SystemClock
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import it.historia.player.data.audio.AudioEngine
import it.historia.player.data.preferences.PhonePreferencesStore
import it.historia.player.data.preferences.PlaybackSelectionStore
import it.historia.player.data.project.GuideRepository
import it.historia.player.data.usb.BoardLink
import it.historia.player.data.usb.UsbConnectionState
import it.historia.player.data.usb.UsbConnectionStatus
import it.historia.player.data.usb.UsbDisconnectReason
import it.historia.player.data.util.SerialLog
import it.historia.player.data.util.SerialLogBuffer
import it.historia.player.domain.board.BoardLines
import it.historia.player.domain.model.PlaybackContext
import it.historia.player.domain.model.PlayerEvent
import it.historia.player.domain.player.DefaultAudioAssets
import it.historia.player.domain.player.DeviceCatalog
import it.historia.player.domain.project.AudioGuide
import it.historia.player.domain.project.Version
import it.historia.player.domain.project.VersionKey
import it.historia.player.domain.protocol.ProtocolParser
import it.historia.player.ui.screens.project.ProjectReplacementHost
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

/** Quale voce si sente adesso. */
sealed interface NowPlaying {
    data object Nothing : NowPlaying
    data class Story(val number: Int) : NowPlaying
    data object Presentation : NowPlaying

    /** La voce che invita a toccare quando nessuno lo fa. */
    data object Invite : NowPlaying

    /** Una prova fatta dalla gestione. */
    data class Preview(val version: VersionKey, val number: Int) : NowPlaying
}

/** Chi ha in mano il telefono. */
enum class PlayerMode {
    /** Chi visita: i tocchi fanno partire i racconti. */
    Visitors,

    /** Chi gestisce: i tocchi si vedono ma non fanno partire niente, la musica tace. */
    Management,

    /** Come [Management], ma con la musica: è la pagina che la regola. */
    MusicSettings
}

data class PlayerUiState(
    /** Falso finché l'audioguida non è stata letta la prima volta. */
    val loaded: Boolean = false,
    val guide: AudioGuide = AudioGuide(),
    /** Versione scelta da chi visita, tra quelle pronte. */
    val selected: VersionKey? = null,
    val nowPlaying: NowPlaying = NowPlaying.Nothing,
    val exploring: Boolean = false,
    /** Quando finisce l'esplorazione, in `elapsedRealtime`. */
    val explorationEndsAtMs: Long = 0L,
    val connection: UsbConnectionStatus = UsbConnectionStatus(UsbConnectionState.DISCONNECTED),
    val threshold: Int = DEFAULT_THRESHOLD
) {
    val connected: Boolean get() = connection.state == UsbConnectionState.CONNECTED

    /** Il modello si è cercato e non c'è. All'avvio, finché l'app lo cerca, non si chiede di collegarlo. */
    val modelMissing: Boolean get() = !connected && connection.reason != null

    /** La scheda c'è, ma chi tiene il telefono non ha ancora detto ad Android che l'app può usarla. */
    val needsPermission: Boolean get() = !connected && connection.reason == UsbDisconnectReason.NO_PERMISSION
    val version: Version? get() = guide.version(selected)

    companion object {
        const val DEFAULT_THRESHOLD = 6500
    }
}

data class PlaybackProgress(val positionMs: Long = 0L, val durationMs: Long = 0L) {
    val fraction: Float get() = if (durationMs > 0L) (positionMs.toFloat() / durationMs).coerceIn(0f, 1f) else 0f
}

/** Quello che sentono gli attivatori in questo momento. */
data class SensorReading(
    /** Valori grezzi, uno per attivatore; vuoto se la scheda non li scrive. */
    val levels: List<Int> = emptyList(),
    /** L'attivatore appena toccato, per un attimo. */
    val touched: Int? = null
)

/** I quattro modi di rimettere in moto la scheda, dal più leggero. */
enum class Remedy { FreeActivators, RestartSensors, RestartLink, RestartBoard }

data class RemedyState(val remedy: Remedy, val phase: Phase) {
    enum class Phase { Working, Done, NoAnswer }
}

/**
 * Fa ascoltare l'audioguida e parla con la scheda elettronica.
 *
 * La scheda scrive `T<n>` solo quando cambia l'attivatore toccato: dopo ogni voce, e quando un
 * tocco non deve far partire niente, va sbloccata con `Z` o lo stesso attivatore non si risente.
 */
class PlayerViewModel(
    private val board: BoardLink,
    private val engine: AudioEngine,
    private val guides: GuideRepository,
    private val selectionStore: PlaybackSelectionStore,
    private val preferences: PhonePreferencesStore,
    private val log: SerialLogBuffer
) : ViewModel(), ProjectReplacementHost {
    private val deviceId = DeviceCatalog.devices.first().deviceId
    private var mode = PlayerMode.Management
    private var inviteJob: Job? = null
    private var explorationJob: Job? = null
    private var progressJob: Job? = null
    private var releaseJob: Job? = null
    private var thresholdJob: Job? = null
    private var touchGlowJob: Job? = null
    private var remedyJob: Job? = null
    private var activeMusicPath: String? = null
    private var pendingThreshold: Int? = null
    private val lastBeepAt = mutableMapOf<Int, Long>()

    /** Vero mentre il progetto viene sostituito o cancellato: nessuna voce può partire. */
    private var replacing = false

    private val _uiState = MutableStateFlow(
        PlayerUiState(threshold = preferences.threshold ?: PlayerUiState.DEFAULT_THRESHOLD)
    )
    val uiState: StateFlow<PlayerUiState> = _uiState.asStateFlow()

    private val _progress = MutableStateFlow(PlaybackProgress())
    val progress: StateFlow<PlaybackProgress> = _progress.asStateFlow()

    private val _sensors = MutableStateFlow(SensorReading())
    val sensors: StateFlow<SensorReading> = _sensors.asStateFlow()

    private val _touches = MutableSharedFlow<Int>(extraBufferCapacity = 16)

    /** I tocchi arrivati mentre qualcuno gestisce: servono a contare e a provare. */
    val touches: SharedFlow<Int> = _touches.asSharedFlow()

    private val _remedy = MutableStateFlow<RemedyState?>(null)
    val remedy: StateFlow<RemedyState?> = _remedy.asStateFlow()

    private val _diagnostics = MutableStateFlow(BoardDiagnostics(startedAtMs = now()))
    val diagnostics: StateFlow<BoardDiagnostics> = _diagnostics.asStateFlow()

    val serialLog: StateFlow<SerialLog> = log.state

    init {
        engine.setOnPlaybackEnded(::onVoiceEnded)
        viewModelScope.launch { guides.guide.filterNotNull().collect(::onGuideChanged) }
        viewModelScope.launch {
            board.connectionStatus.collect { status ->
                _uiState.update { it.copy(connection = status) }
                _diagnostics.update { it.withConnection(status, now()) }
                if (status.state == UsbConnectionState.CONNECTED) {
                    // Se era già accesa, può essere rimasta ferma sull'ultimo attivatore toccato.
                    releaseBoard("connected")
                    pendingThreshold?.let(::scheduleThreshold)
                } else {
                    _sensors.value = SensorReading()
                }
            }
        }
        viewModelScope.launch { board.ioStatus.collect { status -> _diagnostics.update { it.withIo(status) } } }
        viewModelScope.launch {
            board.incomingLines
                .catch { error -> appendLog("ERR: incomingLines ${error.message ?: "unknown"}") }
                .collect(::onBoardLine)
        }
        runCatching { board.startUsbAutoconnect() }
            .onFailure { error -> appendLog("ERR: startUsbAutoconnect ${error.message ?: "unknown"}") }
    }

    // ------------------------------------------------------------------ chi visita

    /** La versione che si ascolta toccando il modello. */
    fun select(key: VersionKey) {
        if (state.selected == key) return onVisitorActivity()
        stopVoice("version changed")
        _uiState.update { it.copy(selected = key) }
        selectionStore.save(PlaybackContext(deviceId, key.narration, key.language))
        applyMusic()
        scheduleInvite()
    }

    /** Un gesto di chi visita: l'invito tace e ricomincia ad aspettare. */
    fun onVisitorActivity() {
        when (state.nowPlaying) {
            NowPlaying.Invite -> stop()
            NowPlaying.Nothing -> scheduleInvite()
            else -> Unit
        }
    }

    /**
     * Un numero scelto sullo schermo, che vale solo senza modello: quando è collegato si ascolta
     * quello che si tocca, e nient'altro.
     */
    fun chooseNumber(number: Int) {
        if (!state.connected) playStory(number)
    }

    private fun playStory(number: Int) {
        if (replacing || mode != PlayerMode.Visitors || state.exploring) return
        val version = state.version
        val activator = version?.activator(number)
        val path = activator?.audio?.path
        if (path == null) {
            appendLog("PLAY: no story for T$number")
            onVisitorActivity()
            return
        }
        if (state.nowPlaying == NowPlaying.Story(number)) return
        startVoice(NowPlaying.Story(number), path, activator.volumePercent)
    }

    fun playPresentation() {
        val path = state.version?.presentation?.path ?: return
        if (replacing || state.exploring) return
        val interrupted = state.nowPlaying is NowPlaying.Story
        startVoice(NowPlaying.Presentation, path)
        if (interrupted) releaseBoard("presentation started")
    }

    /** Il tasto Ferma, e ogni volta che si lascia una pagina che suona. */
    fun stop() {
        if (state.exploring) return stopExploration()
        stopVoice("manual stop")
        applyMusic()
        scheduleInvite()
    }

    /** Il modello si tocca senza racconti: ogni attivatore fa solo un bip. */
    fun startExploration() {
        if (replacing || state.exploring) return
        stopVoice("enter exploration")
        inviteJob?.cancel()
        lastBeepAt.clear()
        val durationMs = state.guide.explorationMinutes * MINUTE_MS
        _uiState.update { it.copy(exploring = true, explorationEndsAtMs = now() + durationMs) }
        applyMusic()
        state.version?.explorationIntro?.path?.let { path ->
            engine.setMainVolume(1f)
            if (engine.playAsset(path)) appendLog("PLAY: exploration intro -> $path")
        }
        explorationJob?.cancel()
        explorationJob = viewModelScope.launch {
            delay(durationMs)
            stopExploration()
        }
    }

    fun stopExploration() {
        if (!state.exploring) return
        explorationJob?.cancel()
        releaseJob?.cancel()
        lastBeepAt.clear()
        engine.stop()
        _uiState.update { it.copy(exploring = false) }
        releaseBoard("exploration ended")
        applyMusic()
        scheduleInvite()
    }

    // ------------------------------------------------------------------ chi gestisce

    fun setMode(newMode: PlayerMode) {
        if (mode == newMode) return
        val leavingVisitors = mode == PlayerMode.Visitors
        mode = newMode
        if (leavingVisitors && state.exploring) stopExploration()
        stopVoice("mode ${newMode.name}")
        applyMusic()
        scheduleInvite()
    }

    /** Fa sentire un attivatore com'è ora, volume compreso; se sta già suonando lo ferma. */
    fun togglePreview(key: VersionKey, number: Int) {
        val preview = NowPlaying.Preview(key, number)
        if (state.nowPlaying == preview) return stopPreview()
        val activator = state.guide.version(key)?.activator(number) ?: return
        val path = activator.audio?.path ?: return
        if (!replacing) startVoice(preview, path, activator.volumePercent)
    }

    fun stopPreview() {
        if (state.nowPlaying !is NowPlaying.Preview) return
        stopVoice("preview stopped")
        applyMusic()
    }

    // ------------------------------------------------------------------ la scheda

    /** Salva la soglia nella scheda; se non è collegata la manda appena torna. */
    fun setThreshold(value: Int) {
        val clean = value.coerceIn(MIN_THRESHOLD, MAX_THRESHOLD)
        _uiState.update { it.copy(threshold = clean) }
        pendingThreshold = clean
        if (state.connected) scheduleThreshold(clean)
    }

    private fun scheduleThreshold(value: Int) {
        thresholdJob?.cancel()
        thresholdJob = viewModelScope.launch {
            delay(THRESHOLD_DELAY_MS)
            pendingThreshold = null
            send("SET:$value")
        }
    }

    /** Android chiede di nuovo se l'app può usare la scheda. */
    fun askPermission() = board.startUsbAutoconnect()

    /** Prova un rimedio e aspetta che la scheda risponda: senza risposta non dice mai "fatto". */
    fun tryRemedy(remedy: Remedy) {
        if (_remedy.value?.phase == RemedyState.Phase.Working) return
        remedyJob?.cancel()
        remedyJob = viewModelScope.launch {
            _remedy.value = RemedyState(remedy, RemedyState.Phase.Working)
            val answered = when (remedy) {
                Remedy.FreeActivators -> sendAndWait("Z", ANSWER_TIMEOUT_MS) { it.contains("RESET OK", true) }
                Remedy.RestartSensors -> sendAndWait("TOUCH:RESTART", ANSWER_TIMEOUT_MS) {
                    it.contains("TOUCH RESTART", true)
                }
                Remedy.RestartLink -> restartLink()
                Remedy.RestartBoard -> sendAndWait("BOARD:RESET", RESTART_TIMEOUT_MS) {
                    it.contains("BOARD RESET", true) || it.contains("SISTEMA AVVIATO", true) || BoardLines.isReady(it)
                }
            }
            _remedy.value = RemedyState(
                remedy,
                if (answered) RemedyState.Phase.Done else RemedyState.Phase.NoAnswer
            )
            delay(if (answered) DONE_VISIBLE_MS else NO_ANSWER_VISIBLE_MS)
            _remedy.value = null
        }
    }

    private suspend fun sendAndWait(command: String, timeoutMs: Long, isAnswer: (String) -> Boolean): Boolean {
        if (!state.connected) {
            delay(SHORT_WAIT_MS)
            return false
        }
        return coroutineScope {
            // Si comincia ad ascoltare prima di chiedere: la risposta può essere immediata.
            val answer = async(start = CoroutineStart.UNDISPATCHED) {
                withTimeoutOrNull(timeoutMs) { board.incomingLines.first(isAnswer) }
            }
            send(command)
            answer.await() != null
        }
    }

    private suspend fun restartLink(): Boolean {
        appendLog("USB: admin restart")
        board.restartUsbConnection()
        // Prima si chiude, poi si riapre: un "collegata" di prima non conta.
        withTimeoutOrNull(SHORT_WAIT_MS) {
            board.connectionStatus.first { it.state != UsbConnectionState.CONNECTED }
        }
        return withTimeoutOrNull(LINK_TIMEOUT_MS) {
            board.connectionStatus.first { it.state == UsbConnectionState.CONNECTED }
        } != null
    }

    private fun onBoardLine(line: String) {
        _diagnostics.update { it.withLine(line, now()) }
        val levels = BoardLines.sensorLevels(line)
        if (levels != null) {
            _sensors.update { it.copy(levels = levels) }
            return
        }
        BoardLines.threshold(line)?.let { value ->
            preferences.threshold = value
            if (pendingThreshold == null) _uiState.update { it.copy(threshold = value) }
        }
        when (val event = ProtocolParser.parse(line)) {
            is PlayerEvent.Touch -> onTouch(event.index)
            is PlayerEvent.Message, is PlayerEvent.Unknown -> Unit
        }
    }

    private fun onTouch(number: Int) {
        _diagnostics.update { it.withTouch(number, now()) }
        touchGlowJob?.cancel()
        touchGlowJob = viewModelScope.launch {
            _sensors.update { it.copy(touched = number) }
            delay(TOUCH_GLOW_MS)
            _sensors.update { it.copy(touched = null) }
        }
        when {
            replacing -> appendLog("PLAY: ignored T$number during project import")
            mode != PlayerMode.Visitors -> {
                _touches.tryEmit(number)
                releaseBoardAfter(TOUCH_RELEASE_MS, "touch in management")
            }
            state.exploring -> beep(number)
            else -> playStory(number)
        }
    }

    private fun beep(number: Int) {
        if (number !in 1..state.guide.activatorCount) return
        val now = now()
        if (now - (lastBeepAt[number] ?: Long.MIN_VALUE / 2) < BEEP_COOLDOWN_MS) return
        lastBeepAt[number] = now
        engine.playEffectAsset(DefaultAudioAssets.EXPLORATION_SIGNAL)
        appendLog("PLAY: exploration signal T$number")
        releaseBoardAfter(EXPLORATION_RELEASE_MS, "exploration T$number")
    }

    private fun releaseBoardAfter(delayMs: Long, reason: String) {
        releaseJob?.cancel()
        releaseJob = viewModelScope.launch {
            delay(delayMs)
            releaseBoard(reason)
        }
    }

    private fun releaseBoard(reason: String) = send("Z", "Z ($reason)")

    private fun send(command: String, label: String = command) {
        runCatching {
            board.sendLine(command)
            _diagnostics.update { it.withCommand(label, now()) }
            appendLog("USB: TX $label")
        }.onFailure { error -> appendLog("ERR: send $command failed ${error.message ?: "unknown"}") }
    }

    // ------------------------------------------------------------------ voci e musica

    private fun startVoice(what: NowPlaying, path: String, volumePercent: Int = 100) {
        inviteJob?.cancel()
        engine.setMainVolume(volumePercent / 100f)
        if (!engine.playAsset(path)) {
            appendLog("ERR: cannot play $path")
            stopVoice("unplayable")
            scheduleInvite()
            return
        }
        _progress.value = PlaybackProgress()
        _uiState.update { it.copy(nowPlaying = what) }
        applyMusic()
        progressJob?.cancel()
        progressJob = viewModelScope.launch {
            while (true) {
                _progress.value = PlaybackProgress(engine.playbackPositionMs(), engine.playbackDurationMs())
                delay(PROGRESS_INTERVAL_MS)
            }
        }
        appendLog("PLAY: ${labelOf(what)} -> $path")
    }

    private fun labelOf(what: NowPlaying): String = when (what) {
        NowPlaying.Nothing -> "nothing"
        is NowPlaying.Story -> "T${what.number}"
        NowPlaying.Presentation -> "presentation"
        NowPlaying.Invite -> "idle"
        is NowPlaying.Preview -> "preview T${what.number}"
    }

    private fun stopVoice(reason: String) {
        if (state.nowPlaying == NowPlaying.Nothing) return
        progressJob?.cancel()
        engine.stop()
        _uiState.update { it.copy(nowPlaying = NowPlaying.Nothing) }
        _progress.value = PlaybackProgress()
        releaseBoard(reason)
    }

    /** Una voce è finita da sola. */
    private fun onVoiceEnded() {
        if (state.exploring) return releaseBoardAfter(EXPLORATION_RELEASE_MS, "exploration audio ended")
        val ended = state.nowPlaying
        progressJob?.cancel()
        _uiState.update { it.copy(nowPlaying = NowPlaying.Nothing) }
        _progress.value = PlaybackProgress()
        if (ended != NowPlaying.Nothing) releaseBoard("ended ${labelOf(ended)}")
        applyMusic()
        scheduleInvite()
    }

    private fun scheduleInvite() {
        inviteJob?.cancel()
        if (mode != PlayerMode.Visitors || state.exploring || replacing) return
        inviteJob = viewModelScope.launch {
            delay(state.guide.inviteMinutes * MINUTE_MS)
            val path = state.version?.invite?.path
            if (path != null && state.nowPlaying == NowPlaying.Nothing) startVoice(NowPlaying.Invite, path)
        }
    }

    private fun applyMusic() {
        val music = state.guide.music
        val voice = state.nowPlaying != NowPlaying.Nothing
        val allowed = mode != PlayerMode.Management && !state.exploring && !replacing
        engine.setBackgroundVolumeLevels(
            fullVolume = music.waitingPercent / 100f,
            duckedVolume = music.underVoicesPercent / 100f
        )
        val path = music.track.path.takeIf { music.enabled && allowed && (voice || !music.onlyUnderVoices) }
        if (path == null) {
            if (activeMusicPath != null) engine.stopBackground()
            activeMusicPath = null
            return
        }
        engine.setBackgroundDucked(voice)
        if (activeMusicPath != path) {
            engine.playBackgroundAsset(path)
            activeMusicPath = path
        }
    }

    // ------------------------------------------------------------------ il progetto

    private fun onGuideChanged(guide: AudioGuide) {
        val saved = selectionStore.loadOrNull()?.let { VersionKey(it.profile, it.language) }
        val ready = guide.readyVersions.map { it.key }
        val selected = listOf(state.selected, saved).firstOrNull { it in ready } ?: ready.firstOrNull()
        _uiState.update { it.copy(loaded = true, guide = guide, selected = selected) }
        applyMusic()
        when (val voice = state.nowPlaying) {
            NowPlaying.Nothing -> scheduleInvite()
            // Il volume si regola anche mentre si prova.
            is NowPlaying.Preview -> guide.version(voice.version)?.activator(voice.number)?.let {
                engine.setMainVolume(it.volumePercent / 100f)
            }
            else -> Unit
        }
    }

    override val currentProjectDeviceId: String get() = deviceId

    /** Ferma tutto prima che un'importazione, o "comincia da capo", tocchi file e impostazioni. */
    override fun prepareForProjectReplacement() {
        replacing = true
        listOf(inviteJob, explorationJob, releaseJob).forEach { it?.cancel() }
        if (state.exploring) {
            engine.stop()
            _uiState.update { it.copy(exploring = false) }
        }
        stopVoice("project import")
        applyMusic()
        appendLog("PROJECT: playback stopped")
    }

    /** Rilegge il progetto, nuovo o ripristinato, e torna a suonare. */
    override suspend fun onProjectReplacementFinished() {
        guides.reload()
        replacing = false
        applyMusic()
        scheduleInvite()
        appendLog("PROJECT: reloaded")
    }

    override fun onCleared() {
        engine.setOnPlaybackEnded(null)
        engine.release()
        board.close()
    }

    private val state: PlayerUiState get() = _uiState.value

    private fun appendLog(line: String) {
        log.append(line)
        if (line.startsWith("ERR:")) Log.w(TAG, line)
    }

    private fun now(): Long = SystemClock.elapsedRealtime()

    companion object {
        /** La scheda rifiuta 1000 e 20000 esatti. */
        const val MIN_THRESHOLD = 1_001
        const val MAX_THRESHOLD = 19_999
        private const val TAG = "PlayerViewModel"
        private const val MINUTE_MS = 60_000L
        private const val PROGRESS_INTERVAL_MS = 250L
        private const val BEEP_COOLDOWN_MS = 600L
        private const val EXPLORATION_RELEASE_MS = 2_000L
        private const val TOUCH_RELEASE_MS = 700L
        private const val TOUCH_GLOW_MS = 900L
        private const val THRESHOLD_DELAY_MS = 350L
        private const val ANSWER_TIMEOUT_MS = 2_500L
        private const val RESTART_TIMEOUT_MS = 9_000L
        private const val LINK_TIMEOUT_MS = 9_000L
        private const val SHORT_WAIT_MS = 1_200L
        private const val DONE_VISIBLE_MS = 2_500L
        private const val NO_ANSWER_VISIBLE_MS = 8_000L
    }
}
