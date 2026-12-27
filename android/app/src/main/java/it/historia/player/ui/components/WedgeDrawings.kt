package it.historia.player.ui.components

import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin

/**
 * Dove stanno gli spicchi: arrivano dai bordi verso ([centerX], [centerY]) e si fermano fuori da
 * un'ellisse, così attorno al testo resta spazio libero. Misure nelle unità del disegno.
 */
data class WedgeField(
    val centerX: Float,
    val centerY: Float,
    val width: Float,
    val height: Float,
    val clearX: Float,
    val clearY: Float,
    val count: Int,
    val seed: Int
)

/** Un disegno: per ogni spicchio punta e due angoli, cioè sei coordinate di fila. */
typealias WedgeDrawing = FloatArray

/**
 * I dodici disegni di un secondo di movimento, come in un anime: ogni spicchio arriva di corsa dal
 * bordo, trema, si assottiglia e riparte.
 */
internal fun wedgeDrawings(field: WedgeField): List<WedgeDrawing> {
    var state = field.seed.toLong()
    fun random(): Double {
        state = state * 16_807L % MODULUS
        return state.toDouble() / MODULUS
    }

    val centerX = field.centerX.toDouble()
    val centerY = field.centerY.toDouble()
    val radius = hypot(max(centerX, field.width - centerX), max(centerY, field.height - centerY)) + 30.0
    // L'ordine in cui si chiedono i numeri fa parte del disegno.
    val wedges = List(field.count) { index ->
        Wedge(
            angle = (index + random() * 0.8) / field.count * 2 * PI,
            breadth = 0.008 + random().pow(2) * 0.06,
            shortness = 1 + random() * 0.34,
            phase = random()
        )
    }
    return List(WEDGE_DRAWINGS) { drawing ->
        val points = ArrayList<Float>(wedges.size * 6)
        wedges.forEach { wedge ->
            val time = (drawing.toDouble() / WEDGE_DRAWINGS + wedge.phase) % 1
            val entering = min(1.0, time / 0.25)
            val leaving = max(0.0, (time - 0.62) / 0.38)
            val reach = (1 - (1 - entering).pow(2)) * (0.84 + 0.16 * random()) - 0.5 * leaving
            val angle = wedge.angle + (random() - 0.5) * 0.02
            val breadth = wedge.breadth * (1 - leaving * 0.9)
            if (reach > 0.02) {
                val tipX = radius + (field.clearX * wedge.shortness - radius) * reach
                val tipY = radius + (field.clearY * wedge.shortness - radius) * reach
                points += (centerX + cos(angle) * tipX).toFloat()
                points += (centerY + sin(angle) * tipY).toFloat()
                points += (centerX + cos(angle - breadth) * radius).toFloat()
                points += (centerY + sin(angle - breadth) * radius).toFloat()
                points += (centerX + cos(angle + breadth) * radius).toFloat()
                points += (centerY + sin(angle + breadth) * radius).toFloat()
            }
        }
        points.toFloatArray()
    }
}

private class Wedge(val angle: Double, val breadth: Double, val shortness: Double, val phase: Double)

/** Quanti disegni al secondo, e quanti in tutto. */
internal const val WEDGE_DRAWINGS = 12
private const val MODULUS = 2_147_483_647L
