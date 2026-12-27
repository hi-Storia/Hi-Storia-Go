package it.historia.player.ui.screens.project

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import it.historia.player.data.project.GuideRepository
import it.historia.player.data.project.PreparedProjectImport
import it.historia.player.data.project.ProjectArchiveException
import it.historia.player.data.project.ProjectDocumentAccess
import it.historia.player.data.project.ProjectImportSummary
import it.historia.player.data.project.ProjectTransferManager
import it.historia.player.domain.player.DeviceCatalog
import it.historia.player.domain.project.AudioGuide
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.FileNotFoundException

/** Chi gestisce il player: deve fermarsi prima della sostituzione e ricaricarsi dopo. */
interface ProjectReplacementHost {
    val currentProjectDeviceId: String
    fun prepareForProjectReplacement()
    suspend fun onProjectReplacementFinished()
}

data class ProjectTransferUiState(
    val work: Work? = null,
    /** Nome della copia appena salvata. */
    val savedAs: String? = null,
    /** Progetto ricevuto e controllato: aspetta che si confermi la sostituzione. */
    val received: ProjectImportSummary? = null,
    val saveProblem: String? = null,
    val openProblem: String? = null
) {
    enum class Work { Saving, Checking, Replacing }
}

/**
 * Copia del progetto, apertura di uno ricevuto, ripartenza da zero. La serializzazione vive in
 * [ProjectTransferManager]; qui si coordinano I/O in background, conferma e messaggi.
 */
class ProjectTransferViewModel(
    private val manager: ProjectTransferManager,
    private val documents: ProjectDocumentAccess,
    private val guides: GuideRepository,
    private val host: ProjectReplacementHost,
    private val nameOf: (Uri) -> String,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO
) : ViewModel() {
    private val _uiState = MutableStateFlow(ProjectTransferUiState())
    val uiState: StateFlow<ProjectTransferUiState> = _uiState.asStateFlow()

    private val _replaced = MutableSharedFlow<AudioGuide>(extraBufferCapacity = 1)

    /** L'audioguida è un'altra: arrivata da fuori, oppure vuota. */
    val replaced: SharedFlow<AudioGuide> = _replaced.asSharedFlow()

    private var preparedImport: PreparedProjectImport? = null

    fun onExportDestinationSelected(uri: Uri?) {
        if (uri == null || uiState.value.work != null) return
        val device = DeviceCatalog.findDevice(host.currentProjectDeviceId) ?: DeviceCatalog.devices.first()
        viewModelScope.launch {
            discardPreparedImport()
            _uiState.value = ProjectTransferUiState(work = ProjectTransferUiState.Work.Saving)
            runIo {
                documents.openOutput(uri).use { output -> manager.export(device, output) }
                nameOf(uri)
            }.onSuccess { name ->
                _uiState.value = ProjectTransferUiState(savedAs = name)
            }.onFailure { error ->
                withContext(ioDispatcher) { documents.deleteQuietly(uri) }
                _uiState.value = ProjectTransferUiState(saveProblem = error.toUserMessage())
            }
        }
    }

    /** Controlla il file scelto; se non c'è niente da sostituire lo apre subito. */
    fun onImportArchiveSelected(uri: Uri?, askFirst: Boolean) {
        if (uri == null || uiState.value.work != null) return
        viewModelScope.launch {
            discardPreparedImport()
            _uiState.value = ProjectTransferUiState(work = ProjectTransferUiState.Work.Checking)
            runIo { documents.openInput(uri).use { input -> manager.prepareImport(input) } }
                .onSuccess { prepared ->
                    preparedImport = prepared
                    _uiState.value = ProjectTransferUiState(received = prepared.summary)
                    if (!askFirst) onImportConfirmed()
                }
                .onFailure { error ->
                    _uiState.value = ProjectTransferUiState(openProblem = error.toUserMessage())
                }
        }
    }

    fun onImportConfirmed() {
        val prepared = preparedImport ?: return
        if (uiState.value.work != null) return
        preparedImport = null
        replaceGuide { guides.edit { manager.applyImport(prepared) } }
    }

    /** Cancella frase, audio e impostazioni. */
    fun startOver() {
        if (uiState.value.work != null) return
        viewModelScope.launch { discardPreparedImport() }
        replaceGuide { guides.edit { clear() } }
    }

    /** Lascia stare: niente è cambiato. */
    fun onImportCancelled() {
        viewModelScope.launch { discardPreparedImport() }
        _uiState.update { it.copy(received = null, openProblem = null) }
    }

    fun onDocumentPickerUnavailable(saving: Boolean) {
        val text = "Su questo telefono non c’è un’app per scegliere o salvare file."
        _uiState.value = if (saving) {
            ProjectTransferUiState(saveProblem = text)
        } else {
            ProjectTransferUiState(openProblem = text)
        }
    }

    /** Chi torna sulla pagina non trova i messaggi di prima; una domanda senza risposta vale come un no. */
    fun forgetMessages() {
        if (uiState.value.work != null) return
        viewModelScope.launch { discardPreparedImport() }
        _uiState.value = ProjectTransferUiState()
    }

    private fun replaceGuide(replace: suspend () -> Unit) {
        viewModelScope.launch {
            _uiState.value = ProjectTransferUiState(work = ProjectTransferUiState.Work.Replacing)
            host.prepareForProjectReplacement()
            val result = runIo { replace() }
            host.onProjectReplacementFinished()
            _uiState.value = ProjectTransferUiState(openProblem = result.exceptionOrNull()?.toUserMessage())
            if (result.isSuccess) guides.guide.value?.let { _replaced.emit(it) }
        }
    }

    override fun onCleared() {
        preparedImport?.let(manager::discardImport)
        preparedImport = null
    }

    private suspend fun discardPreparedImport() {
        val prepared = preparedImport ?: return
        preparedImport = null
        runIo { manager.discardImport(prepared) }
    }

    private suspend fun <T> runIo(block: suspend () -> T): Result<T> {
        return try {
            Result.success(withContext(ioDispatcher) { block() })
        } catch (error: CancellationException) {
            throw error
        } catch (error: Throwable) {
            Result.failure(error)
        }
    }

    private fun Throwable.toUserMessage(): String = when (this) {
        is ProjectArchiveException -> message.orEmpty()
        is FileNotFoundException -> "Il file scelto non si apre."
        is SecurityException -> "Android non permette di usare il file scelto."
        else -> "Qualcosa non ha funzionato: ${message ?: javaClass.simpleName}"
    }
}
