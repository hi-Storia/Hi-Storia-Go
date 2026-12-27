package it.historia.player.ui.screens.management

import android.app.ActivityManager
import android.content.Context
import android.os.Environment
import android.os.Process
import android.os.StatFs
import android.os.SystemClock
import it.historia.player.domain.project.GuidePhrases.NBSP
import java.util.Calendar
import java.util.GregorianCalendar
import kotlin.math.roundToInt

/** Memoria, spazio e processore di questo telefono, letti in un certo momento. */
data class PhoneReading(
    val availableRamBytes: Long,
    val totalRamBytes: Long,
    val usedHeapBytes: Long,
    val maxHeapBytes: Long,
    val freeStorageBytes: Long,
    val totalStorageBytes: Long,
    /** Tempo di processore consumato dall'app, e quando è stato letto: due letture danno il carico. */
    val cpuTimeMs: Long,
    val takenAtMs: Long
)

/** I numeri della diagnostica, e il modo di dirli. */
object PhoneStatus {
    fun read(context: Context): PhoneReading {
        val memory = ActivityManager.MemoryInfo()
        (context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager)?.getMemoryInfo(memory)
        val runtime = Runtime.getRuntime()
        val storage = StatFs(Environment.getDataDirectory().absolutePath)
        return PhoneReading(
            availableRamBytes = memory.availMem,
            totalRamBytes = memory.totalMem,
            usedHeapBytes = runtime.totalMemory() - runtime.freeMemory(),
            maxHeapBytes = runtime.maxMemory(),
            freeStorageBytes = storage.availableBytes,
            totalStorageBytes = storage.totalBytes,
            cpuTimeMs = Process.getElapsedCpuTime(),
            takenAtMs = SystemClock.elapsedRealtime()
        )
    }

    fun freeSpace(): Long = StatFs(Environment.getDataDirectory().absolutePath).availableBytes

    /** Quanto ha lavorato il processore per l'app tra due letture; `null` se sono la stessa. */
    fun cpuPercent(before: PhoneReading, after: PhoneReading): Int? {
        val elapsed = after.takenAtMs - before.takenAtMs
        if (elapsed <= 0L) return null
        val cores = Runtime.getRuntime().availableProcessors().coerceAtLeast(1)
        return (100f * (after.cpuTimeMs - before.cpuTimeMs) / elapsed / cores).roundToInt().coerceIn(0, 100)
    }

    /** "21 GB", "1,2 MB", "840 byte". */
    fun size(bytes: Long): String {
        val units = listOf("GB" to (1L shl 30), "MB" to (1L shl 20), "kB" to (1L shl 10))
        val (name, unit) = units.firstOrNull { bytes >= it.second } ?: return "$bytes byte"
        val tenths = (bytes * 10.0 / unit).roundToInt()
        return if (tenths >= 100 || tenths % 10 == 0) "${(tenths / 10f).roundToInt()} $name" else "${tenths / 10},${tenths % 10} $name"
    }

    /** "adesso", "20 secondi fa", "3 ore fa"; "mai" se non è successo. */
    fun ago(nowMs: Long, thenMs: Long?): String {
        if (thenMs == null || thenMs <= 0L) return "mai"
        val elapsed = (nowMs - thenMs).coerceAtLeast(0L)
        return if (elapsed < 2_000L) "adesso" else "${span(elapsed)} fa".replace(' ', NBSP)
    }

    /** "20 secondi", "5 minuti", "3 ore e 12 minuti". */
    fun span(milliseconds: Long): String {
        val seconds = milliseconds.coerceAtLeast(0L) / 1_000L
        val minutes = seconds / 60
        val hours = minutes / 60
        return when {
            seconds < 60 -> count(seconds, "secondo", "secondi")
            hours == 0L -> count(minutes, "minuto", "minuti")
            minutes % 60 == 0L -> count(hours, "ora", "ore")
            else -> "${count(hours, "ora", "ore")} e ${count(minutes % 60, "minuto", "minuti")}"
        }
    }

    /** L'ora di un momento misurato con `elapsedRealtime`: "oggi alle 9:12", "il 3/12 alle 18:40". */
    fun moment(thenMs: Long, nowMs: Long, wallClockMs: Long = System.currentTimeMillis()): String {
        val then = GregorianCalendar().apply { timeInMillis = wallClockMs - (nowMs - thenMs) }
        val today = GregorianCalendar().apply { timeInMillis = wallClockMs }
        val time = "${then[Calendar.HOUR_OF_DAY]}:${then[Calendar.MINUTE].toString().padStart(2, '0')}"
        val sameDay = then[Calendar.YEAR] == today[Calendar.YEAR] &&
            then[Calendar.DAY_OF_YEAR] == today[Calendar.DAY_OF_YEAR]
        return if (sameDay) "oggi alle $time" else "il ${then[Calendar.DAY_OF_MONTH]}/${then[Calendar.MONTH] + 1} alle $time"
    }

    private fun count(value: Long, one: String, many: String) = "$value ${if (value == 1L) one else many}"
}
