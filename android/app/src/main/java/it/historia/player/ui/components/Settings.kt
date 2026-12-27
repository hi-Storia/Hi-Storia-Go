package it.historia.player.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import it.historia.player.ui.theme.HiStoriaColors
import it.historia.player.ui.theme.HiStoriaType
import it.historia.player.ui.theme.LocalScreen

/**
 * Una pagina delle impostazioni: il tasto per tornare, il titolo, quello che si regola e, in fondo,
 * l'azione. In orizzontale titolo e azione stanno a sinistra, il resto a destra.
 */
@Composable
fun SettingsPage(
    back: String?,
    onBack: () -> Unit,
    title: String?,
    modifier: Modifier = Modifier,
    titleSize: Float = 40f,
    note: String? = null,
    trailing: (@Composable RowScope.() -> Unit)? = null,
    header: (@Composable ColumnScope.() -> Unit)? = null,
    footer: (@Composable ColumnScope.() -> Unit)? = null,
    /** Con `null` il contenuto riempie la pagina e scorre da sé. */
    scroll: ScrollState? = rememberScrollState(),
    content: @Composable ColumnScope.() -> Unit
) {
    val landscape = LocalScreen.current.landscape
    val top: @Composable ColumnScope.() -> Unit = {
        if (back != null) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Bottom
            ) {
                BackButton(back, HiStoriaColors.Night, onBack, Modifier.weight(1f, fill = false))
                trailing?.invoke(this)
            }
        }
        if (title != null) {
            AppText(
                text = title,
                style = HiStoriaType.black(titleSize, 40f, tracking = -0.05f),
                color = HiStoriaColors.Ink,
                modifier = Modifier
                    .padding(start = 20.dp + LocalEdges.current.start, top = 6.dp, end = 20.dp, bottom = 12.dp)
                    .semantics { heading() }
            )
        }
        header?.invoke(this)
        if (note != null) Note(note, Modifier.padding(bottom = 14.dp), endPadding = 20.dp)
    }
    val bottom: @Composable () -> Unit = {
        if (footer != null) {
            Column(
                modifier = Modifier.padding(
                    start = 20.dp + LocalEdges.current.start,
                    top = 12.dp,
                    end = if (landscape) 8.dp else 20.dp + LocalEdges.current.end,
                    bottom = 20.dp
                ),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                content = footer
            )
        }
    }
    PageFrame(HiStoriaColors.Paper, modifier) {
        if (landscape) {
            Row(Modifier.fillMaxSize().pageInsets()) {
                SideColumn(footer = bottom, top = top)
                Column(Modifier.weight(1f).fillMaxHeight()) {
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .scrolling(scroll, top = 14.dp, bottom = 20.dp),
                        content = content
                    )
                    NoticeStrip()
                }
            }
        } else {
            Column(Modifier.fillMaxSize().pageInsets()) {
                top()
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .scrolling(scroll, top = 0.dp, bottom = if (footer == null) 20.dp else 0.dp),
                    content = content
                )
                NoticeStrip()
                if (!keyboardLeavesLessThan(330.dp)) bottom()
            }
        }
    }
}

private fun Modifier.scrolling(state: ScrollState?, top: Dp, bottom: Dp): Modifier {
    return if (state == null) this else verticalScroll(state).padding(top = top, bottom = bottom)
}

/** Da dove comincia il testo del contenuto: in orizzontale il bordo dello schermo è lontano. */
@Composable
fun contentStart(): Dp = 20.dp + if (LocalScreen.current.landscape) 0.dp else LocalEdges.current.start

@Composable
fun contentEnd(): Dp = 20.dp + LocalEdges.current.end

/** Il nome di una cosa che si regola. */
@Composable
fun SectionTitle(text: String, top: Dp = 0.dp, bottom: Dp = 7.dp) {
    AppText(
        text = text,
        style = HiStoriaType.strong(19f, 24f),
        color = HiStoriaColors.Night,
        modifier = Modifier
            .padding(start = contentStart(), top = top, end = contentEnd(), bottom = bottom)
            .semantics { heading() }
    )
}

@Composable
fun Note(
    text: String,
    modifier: Modifier = Modifier,
    color: Color = HiStoriaColors.Muted,
    startPadding: Dp = 20.dp + LocalEdges.current.start,
    endPadding: Dp = contentEnd()
) {
    AppText(
        text = text,
        style = HiStoriaType.body(16f, 21f),
        color = color,
        modifier = modifier.padding(start = startPadding, end = endPadding)
    )
}

/** La nota sotto un titolo di sezione. */
@Composable
fun SectionNote(text: String, bottom: Dp = 9.dp, modifier: Modifier = Modifier) {
    Note(text, modifier.padding(bottom = bottom), startPadding = contentStart())
}

/** Il foglio bianco che raccoglie le righe. */
@Composable
fun Sheet(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    Column(modifier.fillMaxWidth().background(HiStoriaColors.White)) {
        content()
        SheetLine()
    }
}

@Composable
private fun SheetLine() {
    Box(Modifier.fillMaxWidth().height(2.dp).background(HiStoriaColors.Ice))
}

/** Una riga del foglio: il nome a sinistra, quello che vale adesso a destra. */
@Composable
fun SheetRow(
    name: String,
    modifier: Modifier = Modifier,
    note: String? = null,
    color: Color = HiStoriaColors.Night,
    noteColor: Color = HiStoriaColors.Muted,
    singleLine: Boolean = false,
    minHeight: Dp = 50.dp,
    end: Dp = 15.dp + LocalEdges.current.end,
    trailing: @Composable RowScope.() -> Unit = {}
) {
    SheetLine()
    Layout(
        content = {
            Column {
                AppText(name, HiStoriaType.strong(), color, maxLines = if (singleLine) 1 else Int.MAX_VALUE)
                if (note != null) {
                    AppText(
                        text = note,
                        style = HiStoriaType.body(15f, 19f, tracking = -0.015f),
                        color = noteColor,
                        modifier = Modifier.padding(top = 1.dp)
                    )
                }
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(ROW_GAP),
                content = trailing
            )
        },
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = minHeight)
            .padding(start = contentStart(), top = 4.dp, end = end, bottom = 6.dp)
    ) { (left, right), constraints ->
        // Con i caratteri grandi il nome non si spezza a metà parola: si stringe quello che sta a destra.
        val longestWord = if (singleLine) 0 else left.minIntrinsicWidth(Constraints.Infinity)
        val gap = ROW_GAP.roundToPx()
        val value = right.measure(Constraints(maxWidth = (constraints.maxWidth - gap - longestWord).coerceAtLeast(0)))
        val taken = if (value.width == 0) 0 else value.width + gap
        val label = left.measure(Constraints(maxWidth = (constraints.maxWidth - taken).coerceAtLeast(0)))
        val height = maxOf(constraints.minHeight, label.height, value.height)
        layout(constraints.maxWidth, height) {
            label.placeRelative(0, (height - label.height) / 2)
            value.placeRelative(constraints.maxWidth - value.width, (height - value.height) / 2)
        }
    }
}

/** Una riga che apre un'altra pagina. */
@Composable
fun LinkRow(
    name: String,
    onClick: () -> Unit,
    note: String? = null,
    value: String? = null,
    highlighted: Boolean = false,
    light: Color? = null
) {
    SheetRow(name, Modifier.press(onClick = onClick), note) {
        if (light != null) StatusLight(light)
        if (value != null) RowValue(value, highlighted)
        GlyphIcon(Glyph.Go, HiStoriaColors.Night, size = 17.dp)
    }
}

@Composable
private fun RowScope.RowValue(text: String, highlighted: Boolean) {
    AppText(
        text = text,
        style = HiStoriaType.body(16f, 22f, weight = 500),
        color = if (highlighted) HiStoriaColors.Night else HiStoriaColors.Muted,
        modifier = Modifier
            .weight(1f, fill = false)
            .widthIn(max = 176.dp * LocalDensity.current.fontScale.coerceAtLeast(1f))
            .then(
                if (highlighted) {
                    Modifier.background(HiStoriaColors.Yellow).padding(PaddingValues(9.dp, 2.dp, 9.dp, 3.dp))
                } else {
                    Modifier
                }
            ),
        align = TextAlign.End,
        balanced = true,
        // Il nome di un file si accorcia; una frase, se serve, va a capo.
        maxLines = if (' ' in text) 2 else 1
    )
}

/** La spia della scheda elettronica. */
@Composable
fun StatusLight(color: Color, modifier: Modifier = Modifier) {
    Box(modifier.size(12.dp).background(color, CircleShape))
}

/** Una riga con un interruttore. */
@Composable
fun SwitchRow(name: String, checked: Boolean, onChange: (Boolean) -> Unit, note: String? = null) {
    SheetRow(
        name = name,
        modifier = Modifier
            .wholeKeyPress()
            .toggleable(value = checked, role = Role.Switch, onValueChange = onChange),
        note = note,
        minHeight = if (note == null) 50.dp else 64.dp
    ) {
        SwitchDrawing(checked)
    }
}

/** Un interruttore da solo, con un'area comoda da toccare. */
@Composable
fun LoneSwitch(checked: Boolean, enabled: Boolean, description: String, onChange: (Boolean) -> Unit) {
    Box(
        modifier = Modifier
            .wholeKeyPress()
            .toggleable(value = checked, enabled = enabled, role = Role.Switch, onValueChange = onChange)
            .semantics { contentDescription = description }
            .size(86.dp, 48.dp),
        contentAlignment = Alignment.Center
    ) {
        SwitchDrawing(checked, enabled)
    }
}

@Composable
private fun SwitchDrawing(checked: Boolean, enabled: Boolean = true) {
    val animated = LocalScreen.current.animated
    val ink = if (enabled) HiStoriaColors.Petrol else HiStoriaColors.Sky
    val fill by animateColorAsState(
        targetValue = if (checked) ink else HiStoriaColors.White,
        animationSpec = tween(if (animated) 120 else 0),
        label = "interruttore"
    )
    val knobStart by animateDpAsState(
        targetValue = if (checked) 27.dp else 3.dp,
        animationSpec = tween(if (animated) 160 else 0, easing = SWITCH_EASING),
        label = "leva"
    )
    Box(
        Modifier
            .size(56.dp, 32.dp)
            .background(fill)
            .border(3.dp, ink)
            .padding(3.dp)
    ) {
        Box(
            Modifier
                .offset(x = knobStart, y = 3.dp)
                .size(20.dp)
                .background(if (checked) HiStoriaColors.White else ink)
        )
    }
}

private val ROW_GAP = 9.dp
private val SWITCH_EASING = CubicBezierEasing(0.2f, 0.8f, 0.2f, 1f)
