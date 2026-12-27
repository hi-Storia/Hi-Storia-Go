package it.historia.player

import android.content.Context
import it.historia.player.data.audio.UserAudioStore
import it.historia.player.data.preferences.BackgroundMusicSettingsStore
import it.historia.player.data.preferences.ExplorationSettingsStore
import it.historia.player.data.preferences.IdleSettingsStore
import it.historia.player.data.preferences.PhonePreferencesStore
import it.historia.player.data.preferences.PlaybackSelectionStore
import it.historia.player.data.preferences.PresentationSettingsStore
import it.historia.player.data.preferences.ProjectSettingsStore
import it.historia.player.data.preferences.SignalMappingStore
import it.historia.player.data.project.GuideRepository
import it.historia.player.data.project.ProjectDocumentAccess
import it.historia.player.data.project.ProjectEditor
import it.historia.player.data.project.ProjectStorage
import it.historia.player.data.project.ProjectTransferManager
import it.historia.player.data.usb.UsbSerialManager
import it.historia.player.data.util.SerialLogBuffer
import it.historia.player.domain.player.DeviceCatalog
import java.io.File

/** Gli oggetti che vivono quanto l'app, creati una volta sola. */
class AppGraph(context: Context) {
    private val app = context.applicationContext

    val userAudio = UserAudioStore(app)
    val selection = PlaybackSelectionStore(app)
    val serialLog = SerialLogBuffer()
    val documents = ProjectDocumentAccess(app.contentResolver)
    val phonePreferences = PhonePreferencesStore(app)

    private val settings = ProjectSettingsStore(app)
    private val signals = SignalMappingStore(app)
    private val idle = IdleSettingsStore(app)
    private val exploration = ExplorationSettingsStore(app)
    private val presentation = PresentationSettingsStore(app)
    private val music = BackgroundMusicSettingsStore(app)
    private val storage = ProjectStorage(
        userAudioStore = userAudio,
        projectSettingsStore = settings,
        signalMappingStore = signals,
        idleSettingsStore = idle,
        explorationSettingsStore = exploration,
        presentationSettingsStore = presentation,
        backgroundMusicSettingsStore = music,
        assetExists = userAudio::assetExists
    )

    val transfers = ProjectTransferManager.create(app, storage, userAudio::assetExists)

    val guides = GuideRepository(
        ProjectEditor(
            device = DeviceCatalog.devices.first(),
            audio = userAudio,
            settings = settings,
            signals = signals,
            idle = idle,
            exploration = exploration,
            presentation = presentation,
            music = music,
            storage = storage,
            trashDir = File(app.cacheDir, "removed-audio"),
            assetExists = userAudio::assetExists
        )
    )

    /** Il collegamento con la scheda di questo momento: si chiude con la schermata che lo usa. */
    var board: UsbSerialManager? = null
        private set

    fun openBoard(): UsbSerialManager = UsbSerialManager(app, serialLog).also { board = it }
}
