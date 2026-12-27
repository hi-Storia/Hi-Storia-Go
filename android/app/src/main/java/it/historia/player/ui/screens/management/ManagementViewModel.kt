package it.historia.player.ui.screens.management

import android.net.Uri
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import it.historia.player.data.audio.AudioImport
import it.historia.player.data.audio.UserAudioStore
import it.historia.player.data.preferences.PhonePreferencesStore
import it.historia.player.data.project.GuideRepository
import it.historia.player.data.project.ProjectEditor
import it.historia.player.domain.project.AudioFile
import it.historia.player.domain.project.AudioGuide
import it.historia.player.domain.project.VersionKey
import it.historia.player.ui.FileOwner
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Le modifiche all'audioguida fatte da chi gestisce, i file che arrivano e quanto durano. */
class ManagementViewModel(
    private val guides: GuideRepository,
    private val audio: UserAudioStore,
    private val preferences: PhonePreferencesStore,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO
) : ViewModel() {
    private val _durations = MutableStateFlow<Map<AudioId, Long>>(emptyMap())
    val durations: StateFlow<Map<AudioId, Long>> = _durations.asStateFlow()

    private val _importing = MutableStateFlow(false)
    val importing: StateFlow<Boolean> = _importing.asStateFlow()

    private val _notice = MutableStateFlow<String?>(null)

    /** Qualcosa che non è andato, da dire a chi gestisce. */
    val notice: StateFlow<String?> = _notice.asStateFlow()

    private val _imported = MutableSharedFlow<FileOwner>(extraBufferCapacity = 4)

    /** Un file è arrivato al suo posto. */
    val imported: SharedFlow<FileOwner> = _imported.asSharedFlow()

    private val _arrivals = MutableStateFlow(false)

    /** Vero dopo aver caricato degli audio, finché non si torna all'elenco delle versioni. */
    val arrivals: StateFlow<Boolean> = _arrivals.asStateFlow()

    private val _movingWedges = MutableStateFlow(preferences.movingWedges)
    val movingWedges: StateFlow<Boolean> = _movingWedges.asStateFlow()

    init {
        viewModelScope.launch { guides.reload() }
        viewModelScope.launch { guides.guide.filterNotNull().collectLatest(::measure) }
    }

    fun edit(change: ProjectEditor.() -> Unit) {
        viewModelScope.launch { attempt { guides.edit(change) } }
    }

    fun setMovingWedges(moving: Boolean) {
        preferences.movingWedges = moving
        _movingWedges.value = moving
    }

    /** Un file scelto sul telefono per un posto preciso. */
    fun importFile(owner: FileOwner, source: Uri) = importing(listOf(source)) { arrived ->
        val result = guides.edit {
            when (owner) {
                is FileOwner.Slot -> importFor(owner.key, owner.use, arrived.single())
                else -> importMusic(arrived.single())
            }
        }
        if (result is AudioImport.Done) {
            _arrivals.value = true
            _imported.emit(owner)
        }
        _notice.value = problemsOf(listOf(result))
    }

    /** Più file insieme, per gli attivatori ancora senza audio. */
    fun importMissing(key: VersionKey, sources: List<Uri>) = importing(sources) { arrived ->
        val results = guides.edit { importMissing(key, arrived) }
        val (spare, placed) = results.filterIsInstance<AudioImport.Done>().partition { it.spare }
        if (placed.isNotEmpty()) _arrivals.value = true
        _notice.value = problemsOf(results) ?: when (spare.size) {
            0 -> null
            1 -> "Un file in più: è in File audio, non usato."
            else -> "${spare.size} file in più: sono in File audio, non usati."
        }
    }

    fun forgetArrivals() {
        _arrivals.value = false
    }

    fun showNotice(text: String) {
        _notice.value = text
    }

    fun dismissNotice() {
        _notice.value = null
    }

    /** Copia i file, che può essere lungo: solo alla fine [place] li mette nel progetto, in coda con il resto. */
    private fun importing(sources: List<Uri>, place: suspend (List<AudioImport>) -> Unit) {
        if (_importing.value) return
        _importing.value = true
        _notice.value = null
        viewModelScope.launch {
            try {
                attempt { place(withContext(ioDispatcher) { audio.receive(sources) }) }
            } finally {
                _importing.value = false
            }
        }
    }

    private suspend fun attempt(work: suspend () -> Unit) {
        try {
            work()
        } catch (error: CancellationException) {
            throw error
        } catch (error: Exception) {
            Log.e(TAG, "Modifica non riuscita", error)
            _notice.value = "Modifica non salvata: controlla lo spazio libero e riprova."
        }
    }

    private fun problemsOf(results: List<AudioImport>): String? {
        val noSpace = results.any { it is AudioImport.Failed && it.noSpace }
        val notAudio = results.filterIsInstance<AudioImport.NotAudio>()
        val unreadable = results.filterIsInstance<AudioImport.Failed>()
        return when {
            noSpace -> "Sul telefono non c’è più spazio: libera un po’ di memoria e riprova."
            notAudio.size == 1 -> "“${notAudio.single().displayName}” non è un audio."
            notAudio.size > 1 -> "${notAudio.size} dei file scelti non sono audio."
            unreadable.size == 1 -> "“${unreadable.single().displayName}” non si apre. Prova a copiarlo sul telefono."
            unreadable.size > 1 -> "${unreadable.size} file non si aprono. Prova a copiarli sul telefono."
            else -> null
        }
    }

    /** Quanto durano i file dell'audioguida; quelli già misurati non si rileggono. */
    private suspend fun measure(guide: AudioGuide) {
        val files = (guide.versions.flatMap { it.files } + guide.music.files).distinctBy { it.id }
        _durations.update { known -> known.filterKeys { id -> files.any { it.id == id } } }
        files.filter { it.id !in _durations.value }.forEach { file ->
            val duration = withContext(ioDispatcher) { audio.durationMs(file.path) } ?: return@forEach
            _durations.update { it + (file.id to duration) }
        }
    }

    private companion object {
        const val TAG = "ManagementViewModel"
    }
}

/** Lo stesso nome può tornare con un audio diverso: conta anche la dimensione. */
data class AudioId(val path: String, val sizeBytes: Long)

val AudioFile.id: AudioId get() = AudioId(path, sizeBytes)
