package it.historia.player.ui.screens.management

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import it.historia.player.data.project.ProjectImportSummary
import it.historia.player.domain.project.AudioGuide
import it.historia.player.domain.project.GuideNames
import it.historia.player.ui.components.Pill
import it.historia.player.ui.components.PillStyle
import it.historia.player.ui.components.SectionNote
import it.historia.player.ui.components.SectionTitle
import it.historia.player.ui.components.SettingsPage
import it.historia.player.ui.components.contentEnd
import it.historia.player.ui.components.contentStart
import it.historia.player.ui.screens.project.ProjectTransferUiState
import it.historia.player.ui.screens.project.ProjectTransferUiState.Work

/** Portare l'audioguida su un altro telefono, riceverne una, ricominciare da capo. */
@Composable
fun CopyPage(
    guide: AudioGuide,
    state: ProjectTransferUiState,
    /** Degli audio stanno ancora arrivando: prima vanno al loro posto. */
    importing: Boolean,
    back: String,
    onBack: () -> Unit,
    onSave: () -> Unit,
    onPick: () -> Unit,
    onReplace: () -> Unit,
    onCancel: () -> Unit,
    onStartOver: () -> Unit
) {
    var emptying by rememberSaveable { mutableStateOf(false) }
    val received = state.received
    val opening = state.work == Work.Checking || state.work == Work.Replacing
    // Una domanda alla volta.
    LaunchedEffect(received) { if (received != null) emptying = false }
    val idle = state.work == null && !importing
    SettingsPage(back = back, onBack = onBack, title = "Copia e ripristino") {
        Part(
            title = "Copia su un altro telefono",
            note = when {
                state.saveProblem != null -> state.saveProblem
                state.savedAs != null ->
                    "Salvata: ${state.savedAs}. Sull’altro telefono scegli Apri un progetto ricevuto."
                !guide.sentenceComplete -> "Si può salvare quando la frase è completa."
                else -> "Un solo file con frase, audio e impostazioni."
            },
            top = 6.dp
        ) {
            if (guide.sentenceComplete && state.savedAs == null) {
                Pill(
                    text = if (state.work == Work.Saving || importing) "Un attimo" else "Salva una copia",
                    style = PillStyle.Outline,
                    onClick = onSave,
                    modifier = Modifier.weight(1f),
                    enabled = idle
                )
            }
        }
        Part(
            title = "Apri un progetto ricevuto",
            note = when {
                state.openProblem != null -> state.openProblem
                received != null -> describe(received)
                else -> "Prende il posto di quello che c’è ora."
            }
        ) {
            if (received != null) {
                Pill("Sostituisci", PillStyle.Petrol, onReplace, Modifier.weight(1f), enabled = idle)
                Pill("Annulla", PillStyle.Outline, onCancel, Modifier.weight(1f), enabled = idle)
            } else {
                Pill(
                    text = if (opening || importing) "Un attimo" else "Scegli il file",
                    style = PillStyle.Outline,
                    onClick = {
                        emptying = false
                        onPick()
                    },
                    modifier = Modifier.weight(1f),
                    enabled = idle
                )
            }
        }
        Part(
            title = "Comincia da capo",
            note = if (emptying) {
                "Cancella frase, audio e impostazioni. Senza una copia non si recuperano."
            } else {
                "Per raccontare un altro bene culturale."
            }
        ) {
            if (emptying) {
                Pill("Sì, svuota", PillStyle.Petrol, onStartOver, Modifier.weight(1f), enabled = idle)
                Pill("Annulla", PillStyle.Outline, { emptying = false }, Modifier.weight(1f), enabled = idle)
            } else {
                Pill(
                    text = "Svuota l’audioguida",
                    style = PillStyle.Outline,
                    onClick = {
                        if (received != null) onCancel()
                        emptying = true
                    },
                    modifier = Modifier.weight(1f),
                    enabled = idle
                )
            }
        }
    }
}

@Composable
private fun Part(
    title: String,
    note: String,
    top: Dp = 30.dp,
    actions: @Composable RowScope.() -> Unit
) {
    SectionTitle(title, top = top, bottom = 2.dp)
    SectionNote(note, bottom = 12.dp, modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite })
    Row(
        modifier = Modifier.fillMaxWidth().padding(start = contentStart(), end = contentEnd()),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        content = actions
    )
}

/** Che cosa c'è nel progetto ricevuto, e che cosa succede ad aprirlo. */
internal fun describe(summary: ProjectImportSummary): String {
    fun count(value: Int, one: String, many: String) = "$value ${if (value == 1) one else many}"
    val content = listOf(
        count(summary.narrationCount, "narrazione", "narrazioni"),
        count(summary.languageCount, "lingua", "lingue"),
        count(summary.trackCount, "attivatore", "attivatori")
    ).joinToString(", ")
    val name = GuideNames.capitalize(summary.projectName.trim())
    val warnings = when (summary.warnings.size) {
        0 -> ""
        1 -> " Attenzione, ${summary.warnings.single().replaceFirstChar { it.lowercase() }}"
        else -> " Attenzione, qualche audio non è incluso: ${summary.warnings.joinToString(" ")}"
    }
    return "$name: $content. Sostituisce tutto quello che c’è ora, audio compresi.$warnings"
}
