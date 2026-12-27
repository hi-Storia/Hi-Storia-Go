package it.historia.player

import android.app.Application
import android.util.Log

class App : Application() {
    val graph: AppGraph by lazy { AppGraph(this) }

    override fun onCreate() {
        super.onCreate()
        // Prima che qualsiasi schermata legga gli store: completa il rollback di
        // un'importazione di progetto interrotta e rimuove le aree temporanee rimaste.
        runCatching { graph.transfers.recoverInterruptedImport() }
            .onSuccess { recovered ->
                if (recovered) Log.w(TAG, "Importazione interrotta: progetto precedente ripristinato")
            }
            .onFailure { error -> Log.e(TAG, "Ripristino importazione non riuscito", error) }
        graph.userAudio.clearReceived()
    }

    private companion object {
        const val TAG = "HiStoriaGo"
    }
}
