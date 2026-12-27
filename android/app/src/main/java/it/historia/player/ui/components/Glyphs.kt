package it.historia.player.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/** Le icone, a tratto spesso, su una griglia di 24 × 24. */
enum class Glyph(internal val data: String, internal val stroke: Float) {
    Back("M15.5 4 7.5 12l8 8", 3.8f),
    Go("M8.5 4l8 8-8 8", 3.4f),
    Check("M2.5 13l6.5 6.5L21.5 5", 5f),
    Plus("M12 3v18M3 12h18", 4f),
    Minus("M3 12h18", 4f),
    Pencil("M4 20l1.2-5L16.5 3.7l3.8 3.8L9 18.8 4 20z", 3f)
}

@Composable
fun GlyphIcon(glyph: Glyph, color: Color, modifier: Modifier = Modifier, size: Dp = 24.dp) {
    val path = remember(glyph) { PathParser().parsePathString(glyph.data).toPath() }
    Canvas(modifier.size(size)) {
        scale(this.size.width / 24f, pivot = Offset.Zero) {
            drawPath(path, color, style = Stroke(width = glyph.stroke))
        }
    }
}
