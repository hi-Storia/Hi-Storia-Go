package it.historia.player.ui.screens.management

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import it.historia.player.domain.project.AudioFile
import it.historia.player.domain.project.AudioGuide
import it.historia.player.domain.project.AudioUse
import it.historia.player.domain.project.GuideNames
import it.historia.player.domain.project.GuidePhrases
import it.historia.player.domain.project.Voice
import it.historia.player.ui.FileOwner
import it.historia.player.ui.components.AppText
import it.historia.player.ui.components.Glyph
import it.historia.player.ui.components.GlyphIcon
import it.historia.player.ui.components.LocalEdges
import it.historia.player.ui.components.Pill
import it.historia.player.ui.components.PillStyle
import it.historia.player.ui.components.SettingsPage
import it.historia.player.ui.components.Sheet
import it.historia.player.ui.components.SheetRow
import it.historia.player.ui.components.SectionNote
import it.historia.player.ui.components.TextAction
import it.historia.player.ui.components.selectablePress
import it.historia.player.ui.screens.setup.Edit
import it.historia.player.ui.theme.HiStoriaColors
import it.historia.player.ui.theme.HiStoriaType

/** I file caricati: per sceglierne uno, oppure tutti quelli di una versione, da tenere o togliere. */
@Composable
fun FilesPage(
    guide: AudioGuide,
    owner: FileOwner,
    durations: Map<AudioId, Long>,
    importing: Boolean,
    back: String,
    onBack: () -> Unit,
    onPick: () -> Unit,
    edit: Edit
) {
    when (owner) {
        is FileOwner.Everything -> AllFiles(guide, owner, durations, back, onBack, edit)
        is FileOwner.Slot, FileOwner.MusicTrack -> ChooseFile(guide, owner, durations, importing, back, onBack, onPick, edit)
    }
}

/** Che cosa si può scegliere per un posto, e che cosa c'è adesso. */
private class Shelf(
    val title: String,
    val note: String,
    /** La voce senza file: niente, oppure quella pronta dell'app. */
    val without: String,
    val withoutNote: String,
    val withoutChosen: Boolean,
    val files: List<AudioFile>,
    val chosen: Voice?,
    val onChoose: (AudioFile?) -> Unit
)

private fun shelfFor(guide: AudioGuide, owner: FileOwner, edit: Edit): Shelf? {
    if (owner !is FileOwner.Slot) {
        return Shelf(
            title = "Brano",
            note = "Accompagna l’attesa e i racconti.",
            without = READY_MUSIC,
            withoutNote = "La musica già pronta",
            withoutChosen = guide.music.track is Voice.Ready,
            files = guide.music.files,
            chosen = guide.music.track,
            onChoose = { file -> edit { chooseMusic(file) } }
        )
    }
    val version = guide.version(owner.key) ?: return null
    val use = owner.use
    val chosen = when (use) {
        is AudioUse.Activator -> version.activator(use.number)?.audio
        AudioUse.Presentation -> version.presentation
        AudioUse.Invite -> version.invite
        AudioUse.ExplorationIntro -> version.explorationIntro
    }
    return Shelf(
        title = when (use) {
            is AudioUse.Activator -> "File audio"
            AudioUse.Presentation -> "Presentazione"
            AudioUse.Invite -> "Invito"
            AudioUse.ExplorationIntro -> "Esplorazione"
        },
        note = when (use) {
            is AudioUse.Activator -> "Che cosa fa ascoltare l’attivatore ${use.number}."
            AudioUse.Presentation -> "Si ascolta con un tasto, prima di toccare il modello."
            AudioUse.Invite -> "Parte quando nessuno tocca il modello."
            AudioUse.ExplorationIntro -> "La voce che spiega come si esplora."
        },
        without = when (use) {
            is AudioUse.Activator -> "Nessuno"
            AudioUse.Presentation -> "Nessuna"
            else -> "Di serie"
        },
        withoutNote = when (use) {
            is AudioUse.Activator -> "L’attivatore resta muto"
            AudioUse.Presentation -> "Il tasto Presentazione non si vede"
            else -> "Una voce già pronta"
        },
        withoutChosen = when (use) {
            is AudioUse.Activator, AudioUse.Presentation -> chosen !is Voice.Own
            AudioUse.Invite, AudioUse.ExplorationIntro -> chosen is Voice.Ready
        },
        files = version.files,
        chosen = chosen,
        onChoose = { file -> edit { assign(owner.key, use, file) } }
    )
}

@Composable
private fun ChooseFile(
    guide: AudioGuide,
    owner: FileOwner,
    durations: Map<AudioId, Long>,
    importing: Boolean,
    back: String,
    onBack: () -> Unit,
    onPick: () -> Unit,
    edit: Edit
) {
    val shelf = shelfFor(guide, owner, edit) ?: return
    val own = shelf.chosen as? Voice.Own
    fun choose(file: AudioFile?) {
        shelf.onChoose(file)
        onBack()
    }
    SettingsPage(
        back = back,
        onBack = onBack,
        title = shelf.title,
        note = shelf.note,
        footer = {
            Pill(
                text = if (importing) "Un attimo" else "Carica dal telefono",
                style = PillStyle.Outline,
                onClick = onPick,
                modifier = Modifier.fillMaxWidth(),
                enabled = !importing
            )
        }
    ) {
        Sheet {
            ChoiceRow(shelf.without, shelf.withoutNote, null, shelf.withoutChosen) { choose(null) }
            shelf.files.forEach { file ->
                ChoiceRow(
                    name = file.name,
                    note = if (owner is FileOwner.Slot) useOf(file) else "Caricata da voi",
                    duration = durations[file.id],
                    chosen = own?.path in file.copies
                ) { choose(file) }
            }
        }
    }
}

@Composable
private fun ChoiceRow(name: String, note: String, duration: Long?, chosen: Boolean, onClick: () -> Unit) {
    val color = if (chosen) HiStoriaColors.White else HiStoriaColors.Night
    SheetRow(
        name = name,
        modifier = Modifier
            .background(if (chosen) HiStoriaColors.Petrol else HiStoriaColors.White)
            .selectablePress(chosen, onClick),
        note = note,
        color = color,
        noteColor = if (chosen) HiStoriaColors.Ice else HiStoriaColors.Muted,
        singleLine = true
    ) {
        if (duration != null) {
            AppText(GuidePhrases.duration(duration), HiStoriaType.body(16f, 22f, weight = 500), color)
        }
        if (chosen) GlyphIcon(Glyph.Check, color)
    }
}

@Composable
private fun AllFiles(
    guide: AudioGuide,
    owner: FileOwner.Everything,
    durations: Map<AudioId, Long>,
    back: String,
    onBack: () -> Unit,
    edit: Edit
) {
    val version = guide.version(owner.key) ?: return
    val unused = version.files.filter { it.unused }
    // Il file di cui si è chiesto di fare a meno: si toglie solo al secondo tocco.
    var asked by remember { mutableStateOf<String?>(null) }
    var askedAll by remember(unused.size) { mutableStateOf(false) }
    SettingsPage(
        back = back,
        onBack = onBack,
        title = "File audio",
        note = GuideNames.capitalize(GuidePhrases.version(version)) + ".",
        footer = if (unused.isEmpty()) {
            null
        } else {
            {
                val what = if (unused.size == 1) "il file non usato" else "i ${unused.size} file non usati"
                Pill(
                    text = if (askedAll) "Sì, togli $what" else "Togli $what",
                    style = if (askedAll) PillStyle.Petrol else PillStyle.Outline,
                    onClick = {
                        if (askedAll) edit { deleteFiles(version.key, unused) } else askedAll = true
                    },
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
    ) {
        if (version.files.isEmpty()) {
            SectionNote("Ancora nessun file. Si caricano dagli attivatori.")
        } else {
            Sheet {
                version.files.forEach { file ->
                    val sure = asked == file.path
                    SheetRow(
                        name = file.name,
                        note = listOfNotNull(
                            useOf(file),
                            durations[file.id]?.let { GuidePhrases.duration(it) }
                        ).joinToString(", "),
                        singleLine = true,
                        end = LocalEdges.current.end
                    ) {
                        TextAction(
                            text = if (sure) "Sì, togli" else "Togli",
                            onClick = {
                                if (sure) {
                                    asked = null
                                    edit { deleteFiles(version.key, listOf(file)) }
                                } else {
                                    asked = file.path
                                }
                            },
                            modifier = Modifier.padding(vertical = 2.dp),
                            padding = PaddingValues(start = 10.dp, end = 20.dp),
                            description = if (sure) "Sì, togli ${file.name}" else "Togli ${file.name}"
                        )
                    }
                }
            }
        }
    }
}

/** Chi lo fa ascoltare, anche in un'altra versione: chi lo toglie da qui deve saperlo. */
internal fun useOf(file: AudioFile): String = when {
    file.unused -> "Non usato"
    file.uses.isEmpty() -> "Usato in un’altra versione"
    file.usedElsewhere -> GuidePhrases.uses(file.uses) + ", anche in un’altra versione"
    else -> GuidePhrases.uses(file.uses)
}
