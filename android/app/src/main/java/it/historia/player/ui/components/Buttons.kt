package it.historia.player.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import it.historia.player.ui.theme.HiStoriaColors
import it.historia.player.ui.theme.HiStoriaType

enum class PillStyle(val background: Color, val text: Color, val border: Color?) {
    /** Il prossimo gesto. */
    Yellow(HiStoriaColors.Yellow, HiStoriaColors.Night, null),
    Petrol(HiStoriaColors.Petrol, HiStoriaColors.White, null),
    White(HiStoriaColors.White, HiStoriaColors.Petrol, null),
    Outline(Color.Transparent, HiStoriaColors.Petrol, HiStoriaColors.Petrol),
    OutlineLight(Color.Transparent, HiStoriaColors.White, HiStoriaColors.White)
}

/** Le azioni dell'app: una pillola. */
@Composable
fun Pill(
    text: String,
    style: PillStyle,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    size: Float = 21f,
    line: Float = 25f,
    minHeight: Dp = 60.dp,
    sidePadding: Dp = 18.dp,
    enabled: Boolean = true,
    description: String? = null
) {
    val shape = RoundedCornerShape(percent = 50)
    Box(
        modifier = modifier
            .defaultMinSize(minHeight = minHeight)
            .clip(shape)
            .background(style.background)
            .then(if (style.border == null) Modifier else Modifier.border(2.dp, style.border, shape))
            .press(enabled = enabled, onClick = onClick)
            .then(if (description == null) Modifier else Modifier.semantics { contentDescription = description })
            .padding(horizontal = sidePadding, vertical = 6.dp),
        contentAlignment = Alignment.Center
    ) {
        AppText(
            text = text,
            style = HiStoriaType.strong(size, line, tracking = -0.025f),
            color = if (enabled) style.text else style.text.copy(alpha = 0.55f),
            align = TextAlign.Center,
            balanced = true
        )
    }
}

/** Il tasto in alto a sinistra: dice sempre dove porta. */
@Composable
fun BackButton(text: String, color: Color, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Row(
        modifier = modifier
            .press(onClick = onClick)
            .heightIn(min = 58.dp)
            .padding(PaddingValues(start = 16.dp + LocalEdges.current.start, top = 8.dp, end = 20.dp)),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(7.dp)
    ) {
        GlyphIcon(Glyph.Back, color, size = 22.dp)
        AppText(text, HiStoriaType.strong(18f, 24f, weight = 800, tracking = -0.03f), color, maxLines = 2)
    }
}

/** Un'azione secondaria, sottolineata. */
@Composable
fun TextAction(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    color: Color = HiStoriaColors.Petrol,
    padding: PaddingValues = PaddingValues(horizontal = 20.dp),
    description: String? = null
) {
    Box(
        modifier = modifier
            .press(onClick = onClick)
            .then(if (description == null) Modifier else Modifier.semantics { contentDescription = description })
            .heightIn(min = 48.dp)
            .padding(padding),
        contentAlignment = Alignment.Center
    ) {
        AppText(
            text = text,
            style = HiStoriaType.strong(17f, 22f, weight = 700, tracking = -0.02f)
                .copy(textDecoration = TextDecoration.Underline),
            color = color
        )
    }
}

/** Una scelta tra due, affiancate: quella attiva è piena e ha la spunta. */
@Composable
fun TwoChoices(
    first: String,
    second: String,
    firstSelected: Boolean,
    onFirst: () -> Unit,
    onSecond: () -> Unit,
    modifier: Modifier = Modifier
) {
    val edges = LocalEdges.current
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(end = 20.dp + edges.end),
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        ChoiceStrip(first, firstSelected, onFirst, Modifier, startPadding = 20.dp + edges.start)
        ChoiceStrip(second, !firstSelected, onSecond, Modifier.weight(1f), startPadding = 15.dp)
    }
}

@Composable
private fun ChoiceStrip(text: String, selected: Boolean, onClick: () -> Unit, modifier: Modifier, startPadding: Dp) {
    val color = if (selected) HiStoriaColors.White else HiStoriaColors.Night
    Row(
        modifier = modifier
            .background(if (selected) HiStoriaColors.Petrol else HiStoriaColors.Ice)
            .selectablePress(selected, onClick)
            .heightIn(min = 52.dp)
            .padding(start = startPadding, end = 15.dp, bottom = 3.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        AppText(text, HiStoriaType.strong(), color, Modifier.weight(1f, fill = false))
        if (selected) GlyphIcon(Glyph.Check, color, size = 17.dp)
    }
}
