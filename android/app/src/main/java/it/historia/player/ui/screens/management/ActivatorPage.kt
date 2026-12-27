package it.historia.player.ui.screens.management

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import it.historia.player.domain.project.Activator
import it.historia.player.domain.project.AudioUse
import it.historia.player.domain.project.GuideNames
import it.historia.player.domain.project.GuidePhrases
import it.historia.player.domain.project.LevelScale
import it.historia.player.domain.project.Version
import it.historia.player.ui.FileOwner
import it.historia.player.ui.Page
import it.historia.player.ui.components.AppText
import it.historia.player.ui.components.AutoSave
import it.historia.player.ui.components.Glyph
import it.historia.player.ui.components.GlyphIcon
import it.historia.player.ui.components.LevelBar
import it.historia.player.ui.components.LinkRow
import it.historia.player.ui.components.Pill
import it.historia.player.ui.components.PillStyle
import it.historia.player.ui.components.SectionTitle
import it.historia.player.ui.components.SettingsPage
import it.historia.player.ui.components.Sheet
import it.historia.player.ui.components.WritingField
import it.historia.player.ui.components.contentEnd
import it.historia.player.ui.components.contentStart
import it.historia.player.ui.components.rememberLevel
import it.historia.player.ui.components.rememberLineSize
import it.historia.player.ui.player.PlaybackProgress
import it.historia.player.ui.screens.setup.Edit
import it.historia.player.ui.theme.HiStoriaColors
import it.historia.player.ui.theme.HiStoriaType
import it.historia.player.ui.theme.LocalScreen
import kotlinx.coroutines.flow.StateFlow

/** Un attivatore: il nome che chi visita sente e legge, il volume, il file, e una prova. */
@Composable
fun ActivatorPage(
    version: Version,
    activator: Activator,
    durations: Map<AudioId, Long>,
    playing: Boolean,
    progress: StateFlow<PlaybackProgress>,
    importing: Boolean,
    back: String,
    onBack: () -> Unit,
    onOpen: (Page) -> Unit,
    onTry: () -> Unit,
    edit: Edit
) {
    val file = version.files.firstOrNull { activator.audio?.path in it.copies }
    val chooseFile = { onOpen(Page.Files(FileOwner.Slot(version.key, AudioUse.Activator(activator.number)))) }
    val now by progress.collectAsStateWithLifecycle()
    SettingsPage(
        back = back,
        onBack = onBack,
        title = "Attivatore ${activator.number}",
        footer = {
            if (file == null) {
                FooterNote(if (importing) "Un file sta arrivando." else "Manca l’audio.")
                Pill("Scegli il file audio", PillStyle.Yellow, chooseFile, Modifier.fillMaxWidth())
            } else {
                val duration = durations[file.id] ?: now.durationMs
                FooterNote(
                    when {
                        playing -> "${GuidePhrases.clock(now.positionMs)} di ${GuidePhrases.duration(duration)}"
                        duration > 0L -> "Dura ${GuidePhrases.duration(duration)}"
                        else -> ""
                    }
                )
                Pill(if (playing) "Ferma" else "Prova", PillStyle.Petrol, onTry, Modifier.fillMaxWidth())
            }
        }
    ) {
        SectionTitle("Chi lo tocca ascolta")
        NameField(version, activator, if (playing) now.fraction else 0f, edit)
        if (file != null) {
            SectionTitle("Volume", top = 22.dp)
            LevelBar(
                name = "Volume",
                level = rememberLevel(
                    owner = version.key to activator.number,
                    saved = activator.volumePercent.toFloat(),
                    scale = LevelScale.Voice,
                    onSave = { edit { setActivatorVolume(version.key, activator.number, it.toInt()) } }
                ),
                text = GuidePhrases::percent
            )
            Sheet(Modifier.padding(top = 26.dp)) {
                LinkRow("File audio", chooseFile, value = file.name)
            }
        }
    }
}

/** Il nome si scrive sulla striscia stessa; mentre si prova l'audio, il giallo la percorre. */
@Composable
private fun NameField(version: Version, activator: Activator, told: Float, edit: Edit) {
    var name by rememberSaveable(version.key, activator.number) { mutableStateOf(activator.name) }
    AutoSave(name) { text -> edit { nameActivator(version.key, activator.number, text) } }
    val focus = LocalFocusManager.current
    val fallback = "Attivatore ${activator.number}"
    val size = rememberLineSize(
        lines = listOf(name.ifEmpty { fallback }),
        width = if (LocalScreen.current.landscape) 300.dp else 264.dp,
        max = 44f,
        min = 22f
    ) { HiStoriaType.black(it, HEIGHT - 4f) }
    val style = HiStoriaType.black(size, HEIGHT - 4f)
    val shown by animateFloatAsState(
        targetValue = told,
        animationSpec = tween(if (told == 0f) 0 else 250, easing = LinearEasing),
        label = "prova"
    )
    Box(
        Modifier
            .fillMaxWidth()
            .padding(end = contentEnd())
            .height(HEIGHT.dp)
            .background(HiStoriaColors.Petrol)
            .clipToBounds()
    ) {
        WritingField(
            text = name,
            onTextChange = { name = it },
            label = "Nome dell’attivatore ${activator.number}",
            placeholder = fallback,
            style = style,
            color = HiStoriaColors.White,
            maxLength = GuideNames.MAX_NAME_LENGTH,
            singleLine = true,
            capitalization = KeyboardCapitalization.Sentences,
            onImeAction = { focus.clearFocus() },
            modifier = Modifier
                .fillMaxSize()
                .padding(start = contentStart(), end = 54.dp, bottom = 4.dp)
        )
        Pencil(HiStoriaColors.Ice)
        if (shown > 0f) {
            Box(
                Modifier
                    .fillMaxSize()
                    .drawWithContent {
                        val edge = this.size.width * shown
                        clipRect(right = edge) { this@drawWithContent.drawContent() }
                    }
                    .background(HiStoriaColors.Yellow)
                    .clearAndSetSemantics { }
            ) {
                AppText(
                    text = name.ifEmpty { fallback },
                    style = style,
                    color = HiStoriaColors.Night,
                    modifier = Modifier
                        .align(Alignment.CenterStart)
                        .padding(start = contentStart(), end = 54.dp, bottom = 4.dp),
                    maxLines = 1
                )
                Pencil(HiStoriaColors.Night)
            }
        }
    }
}

@Composable
private fun BoxScope.Pencil(color: Color) {
    GlyphIcon(Glyph.Pencil, color, Modifier.align(Alignment.CenterEnd).padding(end = 16.dp))
}

private const val HEIGHT = 78f
