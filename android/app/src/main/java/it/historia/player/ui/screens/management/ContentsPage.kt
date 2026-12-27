package it.historia.player.ui.screens.management

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import it.historia.player.domain.project.AudioGuide
import it.historia.player.domain.project.GuidePhrases
import it.historia.player.domain.project.Version
import it.historia.player.ui.Page
import it.historia.player.ui.components.AppText
import it.historia.player.ui.components.LocalEdges
import it.historia.player.ui.components.LoneSwitch
import it.historia.player.ui.components.SettingsPage
import it.historia.player.ui.components.contentStart
import it.historia.player.ui.components.press
import it.historia.player.ui.screens.setup.Edit
import it.historia.player.ui.theme.HiStoriaColors
import it.historia.player.ui.theme.HiStoriaType

/** Tutte le versioni: a che punto sono, e quali servono davvero. */
@Composable
fun ContentsPage(guide: AudioGuide, back: String, onBack: () -> Unit, onOpen: (Page) -> Unit, edit: Edit) {
    val status = if (guide.missingAudio > 0) GuidePhrases.missingAudio(guide.missingAudio) else "Audio al completo"
    val next = guide.incompleteVersions.firstOrNull()?.key
    SettingsPage(
        back = back,
        onBack = onBack,
        title = "Contenuti",
        note = "$status. Spegni le versioni che non servono."
    ) {
        guide.narrations.forEach { narration ->
            AppText(
                text = "per ${narration.name}",
                style = HiStoriaType.black(24f, 28f),
                color = HiStoriaColors.Night,
                modifier = Modifier
                    .widthIn(max = 340.dp + LocalEdges.current.start)
                    .background(HiStoriaColors.Ice)
                    .padding(start = contentStart(), top = 3.dp, end = 15.dp, bottom = 6.dp)
                    .semantics { heading() }
            )
            Column(Modifier.padding(top = 3.dp, bottom = 14.dp)) {
                guide.versions.filter { it.narration == narration }.forEach { version ->
                    VersionRow(
                        version = version,
                        next = version.key == next,
                        // L'ultima accesa non si può spegnere: resterebbe un'audioguida senza voce.
                        canSwitch = !version.enabled || guide.activeVersions.size > 1,
                        onOpen = { onOpen(Page.OneVersion(version.key)) },
                        onSwitch = { enabled -> edit { setVersionEnabled(version.key, enabled) } }
                    )
                }
            }
        }
    }
}

@Composable
private fun VersionRow(
    version: Version,
    next: Boolean,
    canSwitch: Boolean,
    onOpen: () -> Unit,
    onSwitch: (Boolean) -> Unit
) {
    val name = "in ${version.language.name}"
    val fullName = "per ${version.narration.name} in ${version.language.name}"
    Row(
        modifier = Modifier.heightIn(min = 48.dp).padding(end = LocalEdges.current.end),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (version.enabled) {
            val status = if (version.complete) "completa" else GuidePhrases.missingAudio(version.missing).lowercase()
            Row(
                modifier = Modifier
                    .weight(1f)
                    .press(onClick = onOpen)
                    .semantics(mergeDescendants = true) { contentDescription = "$fullName, $status" }
                    .heightIn(min = 48.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 43.dp)
                        .background(if (next) HiStoriaColors.Yellow else HiStoriaColors.Sky)
                        .padding(start = contentStart(), end = 8.dp, bottom = 2.dp),
                    contentAlignment = Alignment.CenterStart
                ) {
                    AppText(name, HiStoriaType.strong(20f, 23f), HiStoriaColors.Night)
                }
                Progress(version)
            }
        } else {
            AppText(
                text = name,
                style = HiStoriaType.body(20f, 23f, weight = 500, tracking = -0.03f),
                color = HiStoriaColors.Muted,
                modifier = Modifier.weight(1f).padding(start = contentStart(), end = 8.dp, bottom = 2.dp)
            )
        }
        LoneSwitch(version.enabled, canSwitch, fullName, onSwitch)
    }
}

/** Un quadratino per attivatore, pieno se ha il suo audio; se sono tanti, il conto. */
@Composable
private fun Progress(version: Version) {
    if (version.activators.size >= 7) {
        AppText(
            text = "${version.activators.size - version.missing} su ${version.activators.size}",
            style = HiStoriaType.body(16f, 24f, weight = 600),
            color = HiStoriaColors.Night
        )
        return
    }
    Row(horizontalArrangement = Arrangement.spacedBy(3.dp)) {
        version.activators.forEach { activator ->
            Box(
                Modifier
                    .size(17.dp)
                    .background(if (activator.audio == null) Color.Transparent else HiStoriaColors.Night)
                    .border(2.5.dp, HiStoriaColors.Night)
            )
        }
    }
}
