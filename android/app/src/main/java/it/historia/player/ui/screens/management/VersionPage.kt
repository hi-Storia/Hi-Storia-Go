package it.historia.player.ui.screens.management

import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import it.historia.player.domain.project.Activator
import it.historia.player.domain.project.AudioGuide
import it.historia.player.domain.project.AudioUse
import it.historia.player.domain.project.GuidePhrases
import it.historia.player.domain.project.Version
import it.historia.player.domain.project.Voice
import it.historia.player.ui.FileOwner
import it.historia.player.ui.Page
import it.historia.player.ui.components.AppText
import it.historia.player.ui.components.LinkRow
import it.historia.player.ui.components.LocalEdges
import it.historia.player.ui.components.Pill
import it.historia.player.ui.components.PillStyle
import it.historia.player.ui.components.SettingsPage
import it.historia.player.ui.components.Sheet
import it.historia.player.ui.components.TextAction
import it.historia.player.ui.components.contentStart
import it.historia.player.ui.components.press
import it.historia.player.ui.theme.HiStoriaColors
import it.historia.player.ui.theme.HiStoriaType
import it.historia.player.ui.theme.LocalScreen
import it.historia.player.ui.theme.styledText

/** Una versione: gli audio dei suoi attivatori e le voci che la accompagnano. */
@Composable
fun VersionPage(
    guide: AudioGuide,
    version: Version,
    durations: Map<AudioId, Long>,
    /** Primo avvio: si va da una versione all'altra finché tutti gli audio sono al loro posto. */
    setup: Boolean,
    /** Gli audio sono appena stati caricati: se un'altra versione li aspetta, ci si va da qui. */
    justLoaded: Boolean,
    importing: Boolean,
    back: String,
    onBack: () -> Unit,
    onOpen: (Page) -> Unit,
    onPickMissing: () -> Unit,
    onRemove: () -> Unit
) {
    val next = guide.incompleteVersions.firstOrNull { it.key != version.key }
    val missing = version.missing
    val empty = version.files.isEmpty()
    SettingsPage(
        back = back,
        onBack = onBack,
        title = null,
        trailing = if (setup && empty && guide.activeVersions.size > 1) {
            { TextAction("Non serve", onRemove, description = "Questa versione non serve") }
        } else {
            null
        },
        header = {
            VersionName(version)
            AppText(
                text = if (missing > 0) GuidePhrases.missingAudio(missing) else "Audio al completo",
                style = HiStoriaType.black(30f, 32f),
                color = HiStoriaColors.Ink,
                modifier = Modifier
                    .padding(start = 20.dp + LocalEdges.current.start, top = 18.dp, end = 20.dp, bottom = 10.dp)
                    .semantics { heading() }
            )
        },
        footer = when {
            missing > 0 -> {
                {
                    AppText(
                        text = if (missing == 1) {
                            "Va all’attivatore che ne è senza."
                        } else {
                            "Puoi sceglierli tutti insieme: vanno agli attivatori nell’ordine dei nomi."
                        },
                        style = HiStoriaType.body(16f, 21f),
                        color = HiStoriaColors.Muted
                    )
                    Pill(
                        text = when {
                            importing -> "Un attimo"
                            missing == 1 -> "Scegli il file audio"
                            else -> "Scegli i $missing file audio"
                        },
                        style = PillStyle.Yellow,
                        onClick = onPickMissing,
                        modifier = Modifier.fillMaxWidth(),
                        enabled = !importing
                    )
                }
            }
            next != null && (setup || justLoaded) -> {
                {
                    Pill(
                        text = "Continua ${GuidePhrases.version(next)}",
                        style = PillStyle.Yellow,
                        onClick = { onOpen(Page.OneVersion(next.key)) },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
            setup -> {
                { Pill("Fatto", PillStyle.Yellow, { onOpen(Page.Home) }, Modifier.fillMaxWidth()) }
            }
            else -> null
        }
    ) {
        Column(
            modifier = Modifier.padding(end = 20.dp + LocalEdges.current.end),
            verticalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            version.activators.forEach { activator ->
                val file = version.files.firstOrNull { activator.audio?.path in it.copies }
                TrackRow(
                    activator = activator,
                    durationMs = file?.let { durations[it.id] },
                    onClick = { onOpen(Page.OneActivator(version.key, activator.number)) }
                )
            }
        }
        if (!setup) Voices(version, onOpen)
    }
}

/** "per bambini" "in italiano": affiancate se ci stanno, altrimenti una sotto l'altra. */
@Composable
private fun VersionName(version: Version) {
    val narration = "per ${version.narration.name}"
    val language = "in ${version.language.name}"
    val style = HiStoriaType.black(27f, 31f)
    val measurer = rememberTextMeasurer(cacheSize = 0)
    val edge = LocalEdges.current.start
    val width = with(LocalDensity.current) {
        listOf(narration, language).sumOf { measurer.measure(styledText(it, style), style).size.width }.toDp()
    }
    val available = if (LocalScreen.current.landscape) 302.dp else LocalScreen.current.width - 8.dp
    val strips: @Composable (Boolean) -> Unit = { together ->
        NameStrip(narration, HiStoriaColors.Ice, start = 20.dp + edge)
        NameStrip(language, HiStoriaColors.Sky, start = if (together) 13.dp else 20.dp + edge)
    }
    if (width + 64.dp <= available) {
        Row(Modifier.padding(top = 4.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) { strips(true) }
    } else {
        Column(Modifier.padding(top = 4.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) { strips(false) }
    }
}

@Composable
private fun NameStrip(text: String, background: Color, start: Dp) {
    AppText(
        text = text,
        style = HiStoriaType.black(27f, 31f),
        color = HiStoriaColors.Night,
        modifier = Modifier
            .background(background)
            .padding(start = start, top = 4.dp, end = 13.dp, bottom = 7.dp)
            .semantics { heading() }
    )
}

/** Un attivatore: la striscia è lunga quanto il suo audio, tratteggiata se manca. */
@Composable
private fun TrackRow(activator: Activator, durationMs: Long?, onClick: () -> Unit) {
    val missing = activator.audio == null
    val color = if (missing) HiStoriaColors.Night else HiStoriaColors.White
    val target = when {
        missing -> 1f
        else -> 0.46f + 0.54f * ((durationMs ?: 0L) / LONGEST_MS).coerceIn(0f, 1f)
    }
    val fraction by animateFloatAsState(
        targetValue = target,
        animationSpec = tween(if (LocalScreen.current.animated) 400 else 0, easing = TRACK_EASING),
        label = "durata"
    )
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val start = contentStart()
        Row(
            modifier = Modifier
                .widthIn(min = start + (maxWidth - start) * fraction, max = maxWidth)
                .then(if (missing) Modifier.dashedEdges(HiStoriaColors.Petrol) else Modifier.background(HiStoriaColors.Petrol))
                .press(onClick = onClick)
                .heightIn(min = 50.dp)
                .padding(start = start, end = 16.dp, bottom = 1.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                modifier = Modifier.weight(1f, fill = false).padding(end = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                val style = HiStoriaType.strong(20f, 24f, tracking = -0.04f)
                AppText(activator.number.toString(), style, color, Modifier.widthIn(min = 22.dp))
                AppText(
                    text = activator.name.ifEmpty { "Attivatore ${activator.number}" },
                    style = style,
                    color = color,
                    maxLines = 1
                )
            }
            AppText(
                text = when {
                    missing -> "manca"
                    durationMs == null -> ""
                    else -> GuidePhrases.duration(durationMs)
                },
                style = HiStoriaType.body(17f, 24f, weight = 500),
                color = color
            )
        }
    }
}

private fun Modifier.dashedEdges(color: Color): Modifier = drawBehind {
    val line = 2.5.dp.toPx()
    val half = line / 2f
    val edge = Path().apply {
        moveTo(0f, half)
        lineTo(size.width - half, half)
        lineTo(size.width - half, size.height - half)
        lineTo(0f, size.height - half)
    }
    drawPath(
        path = edge,
        color = color,
        style = Stroke(line, pathEffect = PathEffect.dashPathEffect(floatArrayOf(line * 3f, line * 2f)))
    )
}

@Composable
private fun Voices(version: Version, onOpen: (Page) -> Unit) {
    fun open(use: AudioUse) = onOpen(Page.Files(FileOwner.Slot(version.key, use)))
    Sheet(Modifier.padding(top = 20.dp, bottom = 16.dp)) {
        LinkRow(
            name = "Presentazione",
            note = "Un tasto per chi visita",
            value = if (version.presentation is Voice.Own) "La vostra" else "Nessuna",
            onClick = { open(AudioUse.Presentation) }
        )
        LinkRow(
            name = "Invito",
            note = "Se nessuno tocca il modello",
            value = labelOf(version.invite, own = "Il vostro"),
            onClick = { open(AudioUse.Invite) }
        )
        LinkRow(
            name = "Esplorazione",
            note = "La voce che la spiega",
            value = labelOf(version.explorationIntro, own = "La vostra"),
            onClick = { open(AudioUse.ExplorationIntro) }
        )
        LinkRow(
            name = "File audio",
            note = "Quelli caricati sul telefono",
            value = GuidePhrases.files(version.files.size),
            onClick = { onOpen(Page.Files(FileOwner.Everything(version.key))) }
        )
    }
}

private fun labelOf(voice: Voice, own: String): String = when (voice) {
    is Voice.Own -> own
    is Voice.Ready -> "Di serie"
    Voice.None -> "Manca il file"
}

/** Da qui in su la striscia riempie la riga. */
private const val LONGEST_MS = 217_000f
private val TRACK_EASING = CubicBezierEasing(0.2f, 0.8f, 0.2f, 1f)
