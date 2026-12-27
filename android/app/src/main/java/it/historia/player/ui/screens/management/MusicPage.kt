package it.historia.player.ui.screens.management

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import it.historia.player.domain.project.AudioGuide
import it.historia.player.domain.project.GuidePhrases
import it.historia.player.domain.project.LevelScale
import it.historia.player.domain.project.VersionKey
import it.historia.player.domain.project.Voice
import it.historia.player.ui.FileOwner
import it.historia.player.ui.Page
import it.historia.player.ui.components.LevelBar
import it.historia.player.ui.components.LinkRow
import it.historia.player.ui.components.Pill
import it.historia.player.ui.components.PillStyle
import it.historia.player.ui.components.SectionTitle
import it.historia.player.ui.components.SettingsPage
import it.historia.player.ui.components.Sheet
import it.historia.player.ui.components.SwitchRow
import it.historia.player.ui.components.TwoChoices
import it.historia.player.ui.components.rememberLevel
import it.historia.player.ui.player.NowPlaying
import it.historia.player.ui.player.PlaybackProgress
import it.historia.player.ui.screens.setup.Edit
import kotlinx.coroutines.flow.StateFlow

/** La musica di sottofondo: qui si sente mentre la si regola, anche sotto un racconto vero. */
@Composable
fun MusicPage(
    guide: AudioGuide,
    nowPlaying: NowPlaying,
    progress: StateFlow<PlaybackProgress>,
    back: String,
    onBack: () -> Unit,
    onOpen: (Page) -> Unit,
    onTry: (VersionKey, Int) -> Unit,
    onStopTry: () -> Unit,
    edit: Edit
) {
    val music = guide.music
    val playing = nowPlaying is NowPlaying.Preview
    // La voce della prova: un racconto già caricato, meglio se di una versione pronta.
    val sample = (guide.readyVersions + guide.activeVersions).firstNotNullOfOrNull { version ->
        version.activators.firstOrNull { it.audio != null }?.let { version.key to it.number }
    }
    val waiting = rememberLevel("attesa", music.waitingPercent, LevelScale.Music) { value ->
        edit { updateMusic { it.copy(fullVolumePercent = value) } }
    }
    val under = rememberLevel("voci", music.underVoicesPercent, LevelScale.Music) { value ->
        edit { updateMusic { it.copy(duckedVolumePercent = value) } }
    }
    SettingsPage(
        back = back,
        onBack = onBack,
        title = "Musica",
        footer = if (music.enabled && sample != null) {
            {
                val now by progress.collectAsStateWithLifecycle()
                FooterNote(
                    if (playing) {
                        "${GuidePhrases.clock(now.positionMs)} di ${GuidePhrases.duration(now.durationMs)}, " +
                            "musica ${GuidePhrases.atPercent(under.value)}"
                    } else {
                        "Ascolta la musica sotto una voce vera."
                    }
                )
                Pill(
                    text = if (playing) "Ferma" else "Prova con un racconto",
                    style = PillStyle.Outline,
                    onClick = { if (playing) onStopTry() else onTry(sample.first, sample.second) },
                    modifier = Modifier.fillMaxWidth()
                )
            }
        } else {
            null
        }
    ) {
        Sheet {
            SwitchRow(
                name = "Musica di sottofondo",
                checked = music.enabled,
                onChange = { enabled ->
                    if (!enabled) onStopTry()
                    edit { updateMusic { it.copy(enabled = enabled) } }
                }
            )
            if (music.enabled) {
                LinkRow(
                    name = "Brano",
                    value = when (val track = music.track) {
                        is Voice.Own -> track.fileName
                        is Voice.Ready -> READY_MUSIC
                        Voice.None -> "Manca il file"
                    },
                    onClick = { onOpen(Page.Files(FileOwner.MusicTrack)) }
                )
            }
        }
        if (music.enabled) {
            SectionTitle("Quando suona", top = 22.dp)
            TwoChoices(
                first = "Sempre",
                second = "Solo sotto le voci",
                firstSelected = !music.onlyUnderVoices,
                onFirst = { edit { updateMusic { it.copy(onlyDuringTracks = false) } } },
                onSecond = { edit { updateMusic { it.copy(onlyDuringTracks = true) } } }
            )
            if (!music.onlyUnderVoices) {
                SectionTitle("Volume in attesa", top = 22.dp)
                LevelBar(
                    name = "Volume in attesa",
                    level = waiting,
                    text = GuidePhrases::percent,
                    // Sotto le voci la musica non è mai più forte che in attesa.
                    onMoved = { if (under.value > waiting.value) under.moveTo(waiting.step) }
                )
            }
            SectionTitle("Volume sotto le voci", top = 22.dp)
            LevelBar(
                name = "Volume sotto le voci",
                level = under,
                text = GuidePhrases::percent,
                onMoved = { if (waiting.value < under.value) waiting.moveTo(under.step) }
            )
        }
    }
}
