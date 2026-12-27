package it.historia.player.data.audio

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import it.historia.player.data.preferences.ProjectPreferenceSection
import it.historia.player.data.project.ProjectArchiveFormat
import it.historia.player.data.project.ProjectAudioKind
import it.historia.player.domain.model.PlaybackContext
import java.io.File
import java.io.IOException
import java.text.Normalizer
import java.util.Locale
import java.util.UUID

/** Un file audio nella memoria privata dell'app. */
data class StoredAudio(
    val name: String,
    val relativePath: String,
    val sizeBytes: Long
)

/** A che punto è un file scelto sul telefono. */
sealed interface AudioImport {
    val displayName: String

    /** Copiato nella memoria dell'app: aspetta di andare al suo posto nel progetto. */
    data class Received(override val displayName: String, val file: File) : AudioImport

    /** Nel progetto. [spare]: è in più, nessun attivatore era rimasto senza audio. */
    data class Done(val fileName: String, val spare: Boolean = false) : AudioImport {
        override val displayName: String get() = fileName
    }

    /** Il file scelto non è un audio. */
    data class NotAudio(override val displayName: String) : AudioImport

    /** Il file non si apre, o il telefono non ha più spazio. */
    data class Failed(override val displayName: String, val noSpace: Boolean) : AudioImport
}

/**
 * Gli audio caricati da chi gestisce, copiati nella memoria privata dell'app:
 *
 * ```
 * audio/<progetto>/<tipologia>/<lingua>/{tracks,idle,exploration,presentation}/<file>
 * audio/<progetto>/background/<file>
 * ```
 */
class UserAudioStore(
    context: Context,
    private val probe: (File) -> AudioInfo? = AudioProbe::read
) {
    private val appContext = context.applicationContext
    private val prefs = appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    /** Nella cache no: Android conterebbe come cache anche gli audio che poi vanno nel progetto. */
    private val incomingDir = File(appContext.noBackupFilesDir, "incoming-audio")

    /** Cartella di una serie, relativa alla memoria dell'app. */
    fun directoryFor(context: PlaybackContext, kind: ProjectAudioKind): String {
        return if (kind == ProjectAudioKind.BACKGROUND) {
            backgroundDirectoryFor(context.deviceId)
        } else {
            "audio/${context.deviceId}/${context.profile}/${context.language}/${kind.dirName}"
        }
    }

    fun backgroundDirectoryFor(deviceId: String): String {
        return "audio/$deviceId/${ProjectAudioKind.BACKGROUND.dirName}"
    }

    fun audioIn(directory: String): List<StoredAudio> {
        return fileFor(directory)
            .listFiles { file -> file.isFile && ProjectArchiveFormat.isValidAudioFileName(file.name) }
            .orEmpty()
            .map { file -> StoredAudio(file.name, "$directory/${file.name}", file.length()) }
    }

    /**
     * Copia nella memoria dell'app i file scelti, che possono arrivare anche da internet: ci vuole
     * del tempo, e un'interruzione non lascia audio a metà nel progetto. Per metterli al loro posto
     * c'è [place].
     */
    fun receive(sources: List<Uri>): List<AudioImport> {
        clearReceived()
        incomingDir.mkdirs()
        return sources.map(::receive)
    }

    private fun receive(source: Uri): AudioImport {
        val displayName = displayNameFor(source)
        val copy = File(incomingDir, "${UUID.randomUUID()}$PARTIAL_SUFFIX")
        val result = try {
            val input = appContext.contentResolver.openInputStream(source)
                ?: return AudioImport.Failed(displayName, noSpace = false)
            input.use { from -> copy.outputStream().use { to -> from.copyTo(to) } }
            val knownExtension = extensionOf(displayName) in ProjectArchiveFormat.SUPPORTED_AUDIO_EXTENSIONS
            if (knownExtension || probe(copy) != null) {
                AudioImport.Received(displayName, copy)
            } else {
                AudioImport.NotAudio(displayName)
            }
        } catch (_: IOException) {
            AudioImport.Failed(displayName, noSpace = incomingDir.usableSpace < LOW_SPACE_BYTES)
        } catch (_: RuntimeException) {
            // Manca il permesso, o l'app da cui arriva il file ha sbagliato qualcosa.
            AudioImport.Failed(displayName, noSpace = false)
        }
        if (result !is AudioImport.Received) copy.delete()
        return result
    }

    /** Butta le copie rimaste senza un posto, per esempio da un'importazione interrotta. */
    fun clearReceived() {
        incomingDir.deleteRecursively()
    }

    /** Sposta in [directory] un file appena arrivato: è un attimo, anche se è grande. */
    fun place(directory: String, arrived: AudioImport): AudioImport {
        if (arrived !is AudioImport.Received) return arrived
        val folder = fileFor(directory).apply { mkdirs() }
        val fileName = uniqueName(directory, sanitizeFileName(arrived.displayName))
        val placed = arrived.file.renameTo(File(folder, fileName))
        return if (placed) AudioImport.Done(fileName) else AudioImport.Failed(arrived.displayName, noSpace = false)
    }

    /** Copia in [directory] un audio già caricato altrove; se c'è già lo stesso file usa quello. */
    fun copyInto(directory: String, relativePath: String): String? {
        val source = fileFor(relativePath)
        if (!source.isFile) return null
        val folder = fileFor(directory).apply { mkdirs() }
        val same = File(folder, source.name)
        if (same.isFile && same.length() == source.length()) return same.name
        val partial = File(folder, "copy$PARTIAL_SUFFIX")
        return try {
            source.copyTo(partial, overwrite = true)
            uniqueName(directory, source.name).takeIf { partial.renameTo(File(folder, it)) }
        } catch (_: IOException) {
            null
        } finally {
            partial.delete()
        }
    }

    fun delete(relativePath: String): Boolean {
        val file = fileFor(relativePath)
        return file.isFile && file.delete()
    }

    fun durationMs(relativePath: String): Long? = probe(fileFor(relativePath))?.durationMs

    fun hideAssetTrack(context: PlaybackContext, trackKey: String) {
        val key = hiddenAssetsKeyFor(context)
        val updated = prefs.getStringSet(key, null).orEmpty() + trackKey
        prefs.edit()
            .putStringSet(key, updated)
            .apply()
    }

    /** Tracce standard dell'APK nascoste dall'utente nella serie [context]. */
    fun loadHiddenAssetTracks(context: PlaybackContext): Set<String> {
        return prefs.getStringSet(hiddenAssetsKeyFor(context), null).orEmpty().toSet()
    }

    /** Chiavi di questo store che appartengono al progetto [deviceId]. */
    fun projectSection(deviceId: String): ProjectPreferenceSection {
        val prefix = "hidden_assets:$deviceId:"
        return ProjectPreferenceSection(PREFS_NAME, prefs) { key -> key.startsWith(prefix) }
    }

    /** Sostituisce le tracce standard nascoste di tutte le serie del progetto con un unico commit. */
    fun replaceHiddenAssetTracks(deviceId: String, hiddenTracks: Map<PlaybackContext, Set<String>>): Boolean {
        val entries = linkedMapOf<String, Any?>()
        hiddenTracks.forEach { (context, tracks) ->
            require(context.deviceId == deviceId) { "Serie di un altro progetto: $context" }
            if (tracks.isNotEmpty()) entries[hiddenAssetsKeyFor(context)] = tracks.toSet()
        }
        return projectSection(deviceId).replaceAll(entries)
    }

    /** Cartella privata che contiene tutti gli audio caricati dall'utente per il progetto [deviceId]. */
    fun projectAudioDir(deviceId: String): File {
        return File(appContext.filesDir, "audio/$deviceId")
    }

    fun fileFor(relativePath: String): File {
        return File(appContext.filesDir, relativePath)
    }

    fun exists(relativePath: String): Boolean {
        return fileFor(relativePath).isFile
    }

    fun assetExists(relativePath: String): Boolean {
        return runCatching {
            appContext.assets.open(relativePath).use { }
            true
        }.getOrDefault(false)
    }

    /** Il nome che il file ha sul telefono, com'è scritto nella raccolta da cui è stato scelto. */
    fun displayNameFor(uri: Uri): String {
        val fromCursor = runCatching {
            appContext.contentResolver.query(uri, null, null, null, null)?.use { cursor ->
                val nameIndex = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                if (nameIndex >= 0 && cursor.moveToFirst()) cursor.getString(nameIndex) else null
            }
        }.getOrNull()
        return fromCursor?.takeIf { it.isNotBlank() }
            ?: uri.lastPathSegment?.substringAfterLast('/')?.takeIf { it.isNotBlank() }
            ?: "audio.mp3"
    }

    private fun sanitizeFileName(fileName: String): String {
        val extension = extensionOf(fileName).let {
            if (it in ProjectArchiveFormat.SUPPORTED_AUDIO_EXTENSIONS) it else "mp3"
        }
        val base = Normalizer.normalize(fileName.substringBeforeLast("."), Normalizer.Form.NFD)
            .replace(MARKS, "")
            .replace(NOT_ALLOWED, "_")
            .trim(' ', '.', '_')
            .take(MAX_BASE_LENGTH)
            .trim(' ', '.', '_')
            .ifBlank { "audio" }
        return "$base.$extension"
    }

    /** Un nome libero nella cartella, e diverso da quelli degli audio pronti dell'app. */
    private fun uniqueName(directory: String, requested: String): String {
        val base = requested.substringBeforeLast(".")
        val extension = requested.substringAfterLast(".")
        return generateSequence(1) { it + 1 }
            .map { index -> if (index == 1) requested else "$base-$index.$extension" }
            .first { name -> !exists("$directory/$name") && !assetExists("$READY_TRACKS_DIRECTORY/$name") }
    }

    private fun extensionOf(fileName: String): String {
        return fileName.substringAfterLast(".", "").lowercase(Locale.ROOT)
    }

    companion object {
        private const val PREFS_NAME = "historia_user_audio_prefs"
        private const val READY_TRACKS_DIRECTORY = "audio/default/tracks"
        private const val PARTIAL_SUFFIX = ".part"
        private const val MAX_BASE_LENGTH = 48
        private const val LOW_SPACE_BYTES = 5L * 1024 * 1024
        private val MARKS = Regex("\\p{Mn}+")
        private val NOT_ALLOWED = Regex("[^A-Za-z0-9._ -]+")

        private fun hiddenAssetsKeyFor(context: PlaybackContext): String {
            return "hidden_assets:${context.deviceId}:${context.profile}:${context.language}"
        }
    }
}
