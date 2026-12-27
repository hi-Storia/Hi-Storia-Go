package it.historia.player.ui.screens.management

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import it.historia.player.domain.about.Credit
import it.historia.player.domain.project.AudioGuide
import it.historia.player.domain.project.GuideMusic
import it.historia.player.domain.project.GuidePhrases
import it.historia.player.domain.project.GuideStep
import it.historia.player.domain.project.Voice
import it.historia.player.ui.Page
import it.historia.player.ui.components.AppText
import it.historia.player.ui.components.HiStoriaLogo
import it.historia.player.ui.components.LOGO_SPACE
import it.historia.player.ui.components.LinkRow
import it.historia.player.ui.components.LocalEdges
import it.historia.player.ui.components.Pill
import it.historia.player.ui.components.PillStyle
import it.historia.player.ui.components.SentenceStrip
import it.historia.player.ui.components.SettingsPage
import it.historia.player.ui.components.Sheet
import it.historia.player.ui.components.contentStart
import it.historia.player.ui.components.dividerAfterLogo
import it.historia.player.ui.pageFor
import it.historia.player.ui.theme.HiStoriaColors
import it.historia.player.ui.theme.HiStoriaType
import it.historia.player.ui.theme.LocalScreen

/** La gestione: la frase dell'audioguida, da toccare per cambiarla, e le impostazioni. */
@Composable
fun HomePage(
    guide: AudioGuide,
    connected: Boolean,
    needsPermission: Boolean,
    onOpen: (Page) -> Unit,
    onVisitors: () -> Unit
) {
    val next = guide.nextStep
    SettingsPage(
        back = null,
        onBack = {},
        title = null,
        header = { HomeHeader(GuidePhrases.notice(guide)) },
        footer = if (guide.readyVersions.isEmpty()) {
            null
        } else {
            {
                Pill(
                    text = "Apri ai visitatori",
                    // Giallo solo quando non resta altro da fare.
                    style = if (next == null) PillStyle.Yellow else PillStyle.Petrol,
                    onClick = onVisitors,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
    ) {
        AppText(
            text = "Questa audioguida racconta",
            style = HiStoriaType.black(24f, 27f),
            color = HiStoriaColors.Ink,
            modifier = Modifier
                .padding(
                    start = contentStart(),
                    top = if (LocalScreen.current.landscape) 4.dp else 16.dp,
                    end = 20.dp,
                    bottom = 6.dp
                )
                .semantics { heading() }
        )
        listOf(
            Piece(GuideStep.What, HiStoriaColors.Petrol, HiStoriaColors.White),
            Piece(GuideStep.Who, HiStoriaColors.Ice, HiStoriaColors.Night),
            Piece(GuideStep.Languages, HiStoriaColors.Sky, HiStoriaColors.Night),
            Piece(GuideStep.Activators, HiStoriaColors.Night, HiStoriaColors.White)
        ).forEach { piece ->
            val missing = piece.step == next
            SentenceStrip(
                text = GuidePhrases.piece(guide, piece.step),
                textSize = if (guide.name.length > 40) 21f else 24f,
                background = if (missing) HiStoriaColors.Yellow else piece.background,
                color = if (missing) HiStoriaColors.Night else piece.color,
                onClick = { onOpen(pageFor(piece.step, guide)) }
            )
        }
        Sheet(Modifier.padding(top = 8.dp)) {
            LinkRow(
                name = "Contenuti",
                value = when {
                    !guide.sentenceComplete -> "Prima la frase"
                    guide.missingAudio > 0 -> GuidePhrases.missingAudio(guide.missingAudio)
                    else -> "Completi"
                },
                highlighted = next == GuideStep.Audio,
                onClick = {
                    onOpen(
                        when {
                            next != null && next != GuideStep.Audio -> pageFor(next, guide)
                            guide.versions.size < 2 -> pageFor(GuideStep.Audio, guide)
                            else -> Page.Contents
                        }
                    )
                }
            )
            LinkRow("Musica", { onOpen(Page.Music) }, value = musicLabel(guide.music))
            LinkRow(
                name = "Smartphone",
                value = "Invito dopo ${GuidePhrases.minutes(guide.inviteMinutes)}",
                onClick = { onOpen(Page.Phone) }
            )
            LinkRow(
                name = "Scheda elettronica",
                value = when {
                    connected -> "Collegata"
                    needsPermission -> "Manca il permesso"
                    else -> "Non collegata"
                },
                light = if (connected) HiStoriaColors.LightOn else HiStoriaColors.LightOff,
                onClick = { onOpen(Page.Board) }
            )
            LinkRow("Copia e ripristino", { onOpen(Page.Copy) })
            LinkRow("Informazioni", { onOpen(Page.About) }, value = rememberAppVersion())
        }
    }
}

private class Piece(val step: GuideStep, val background: Color, val color: Color)

@Composable
private fun HomeHeader(notice: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 20.dp + LocalEdges.current.start, top = 14.dp, end = 20.dp)
            .dividerAfterLogo(64.dp),
        horizontalArrangement = Arrangement.spacedBy(LOGO_SPACE),
        verticalAlignment = Alignment.CenterVertically
    ) {
        HiStoriaLogo(HiStoriaColors.Petrol, 64.dp, 58.dp)
        Column(Modifier.weight(1f).heightIn(min = 58.dp), verticalArrangement = Arrangement.Center) {
            AppText(
                text = "Gestione",
                style = HiStoriaType.black(28f, 29f),
                color = HiStoriaColors.Ink,
                modifier = Modifier.semantics { heading() }
            )
            AppText(
                text = notice,
                style = HiStoriaType.body(15f, 19f),
                color = HiStoriaColors.Muted,
                modifier = Modifier.padding(top = 3.dp)
            )
        }
    }
}

private fun musicLabel(music: GuideMusic): String = when {
    !music.enabled -> "Spenta"
    music.track is Voice.Own -> "La vostra"
    music.track is Voice.None -> "Manca il brano"
    else -> READY_MUSIC
}

/** Il brano che l'app ha già. */
internal val READY_MUSIC = Credit.Music.title
