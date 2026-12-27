package it.historia.player

import android.graphics.Color
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import it.historia.player.data.audio.Media3AudioEngine
import it.historia.player.ui.HiStoriaApp
import it.historia.player.ui.player.PlayerViewModel
import it.historia.player.ui.screens.management.ManagementViewModel
import it.historia.player.ui.screens.project.ProjectTransferViewModel

class MainActivity : ComponentActivity() {
    private val graph: AppGraph get() = (application as App).graph

    private val player: PlayerViewModel by viewModels {
        viewModelFactory {
            initializer {
                PlayerViewModel(
                    board = graph.openBoard(),
                    engine = Media3AudioEngine(applicationContext),
                    guides = graph.guides,
                    selectionStore = graph.selection,
                    preferences = graph.phonePreferences,
                    log = graph.serialLog
                )
            }
        }
    }

    private val management: ManagementViewModel by viewModels {
        viewModelFactory {
            initializer { ManagementViewModel(graph.guides, graph.userAudio, graph.phonePreferences) }
        }
    }

    private val transfer: ProjectTransferViewModel by viewModels {
        viewModelFactory {
            initializer {
                ProjectTransferViewModel(
                    manager = graph.transfers,
                    documents = graph.documents,
                    guides = graph.guides,
                    host = player,
                    nameOf = graph.userAudio::displayNameFor
                )
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Le pagine arrivano fino ai bordi dello schermo; il colore delle icone lo decide ognuna.
        val bars = SystemBarStyle.auto(Color.TRANSPARENT, Color.TRANSPARENT)
        enableEdgeToEdge(statusBarStyle = bars, navigationBarStyle = bars)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        setContent { HiStoriaApp(player, management, transfer) }
    }
}
