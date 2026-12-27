package it.historia.player.ui.screens.management

import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import it.historia.player.domain.project.AudioGuide
import it.historia.player.domain.project.GuidePhrases
import it.historia.player.domain.project.LevelScale
import it.historia.player.ui.Page
import it.historia.player.ui.components.LevelBar
import it.historia.player.ui.components.LinkRow
import it.historia.player.ui.components.SectionNote
import it.historia.player.ui.components.SectionTitle
import it.historia.player.ui.components.SettingsPage
import it.historia.player.ui.components.Sheet
import it.historia.player.ui.components.SwitchRow
import it.historia.player.ui.components.rememberLevel
import it.historia.player.ui.screens.setup.Edit

/** Quello che fa lo smartphone da solo: l'invito, la durata dell'esplorazione, il movimento. */
@Composable
fun PhonePage(
    guide: AudioGuide,
    movingWedges: Boolean,
    onMovingWedges: (Boolean) -> Unit,
    back: String,
    onBack: () -> Unit,
    onOpen: (Page) -> Unit,
    edit: Edit
) {
    val freeSpace = remember { PhoneStatus.freeSpace() }
    SettingsPage(back = back, onBack = onBack, title = "Smartphone") {
        SectionTitle("Invito", top = 6.dp, bottom = 1.dp)
        SectionNote("Se nessuno tocca il modello, parte dopo")
        LevelBar(
            name = "Minuti prima dell’invito",
            level = rememberLevel("invito", guide.inviteMinutes.toFloat(), LevelScale.InviteMinutes) {
                edit { setInviteMinutes(it.toInt()) }
            },
            text = { GuidePhrases.minutes(it.toInt()) }
        )
        SectionTitle("Esplorazione", top = 26.dp, bottom = 1.dp)
        SectionNote("Gli attivatori fanno solo un bip, per")
        LevelBar(
            name = "Minuti di esplorazione",
            level = rememberLevel("esplorazione", guide.explorationMinutes.toFloat(), LevelScale.ExplorationMinutes) {
                edit { setExplorationMinutes(it.toInt()) }
            },
            text = { GuidePhrases.minutes(it.toInt()) }
        )
        Sheet(Modifier.padding(top = 32.dp)) {
            SwitchRow(
                name = "Spicchi in movimento",
                note = "Mentre lo schermo aspetta un tocco",
                checked = movingWedges,
                onChange = onMovingWedges
            )
            LinkRow(
                name = "Stato del telefono",
                value = "${PhoneStatus.size(freeSpace)} liberi",
                onClick = { onOpen(Page.Diagnostics(ofBoard = false)) }
            )
        }
    }
}
