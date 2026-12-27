package it.historia.player.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.withFrameMillis
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.withTransform
import kotlinx.coroutines.delay

/**
 * Gli spicchi della pagina che aspetta un tocco. Si muovono a dodici disegni al secondo, come in un
 * anime; con [moving] falso resta il primo disegno. [mirrored] è per le lingue scritte da destra.
 */
@Composable
fun Wedges(
    field: WedgeField,
    color: Color,
    moving: Boolean,
    modifier: Modifier = Modifier,
    mirrored: Boolean = false
) {
    val drawings = remember(field) { wedgeDrawings(field).map { it.toPath() } }
    val current = remember { mutableIntStateOf(0) }
    LaunchedEffect(moving) {
        current.intValue = 0
        while (moving) {
            // Tra un disegno e l'altro non si chiede nulla: dodici ridisegni al secondo, non sessanta.
            delay(PAUSE_MS)
            withFrameMillis { time -> current.intValue = ((time * WEDGE_DRAWINGS / 1_000L) % WEDGE_DRAWINGS).toInt() }
        }
    }
    Canvas(modifier.fillMaxSize()) {
        val unit = density
        withTransform({
            if (mirrored) scale(-1f, 1f)
            scale(unit, unit, pivot = Offset.Zero)
        }) {
            drawPath(drawings[current.intValue], color)
        }
    }
}

private fun WedgeDrawing.toPath(): Path = Path().also { path ->
    for (i in indices step 6) {
        path.moveTo(this[i], this[i + 1])
        path.lineTo(this[i + 2], this[i + 3])
        path.lineTo(this[i + 4], this[i + 5])
        path.close()
    }
}

private const val PAUSE_MS = 70L
