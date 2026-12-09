package com.rox.sleeptimer.model

enum class TransitionMode {
    GRADUAL,
    STEP
}

data class VolumeStep(
    val id: Long,
    val minute: Int,
    val volumePercent: Int
)

data class TimerPreset(
    val id: String,
    val name: String,
    val transitionMode: TransitionMode,
    val pauseAtEnd: Boolean,
    val steps: List<VolumeStep>
)

data class TimerStatus(
    val isRunning: Boolean = false,
    val startVolumePercent: Int = 60,
    val currentVolumePercent: Int = 60,
    val elapsedSeconds: Int = 0,
    val totalSeconds: Int = 0,
    val nextStepMinute: Int? = null,
    val nextStepVolume: Int? = null,
    val lastFinishedAt: Long? = null
)

object VolumeScheduleMath {
    /**
     * Calcula el volumen multimedia objetivo (0..100) para un tiempo transcurrido en segundos.
     * - Tramo 1 (0 .. T1.minute): mantiene fijo startVolumePercent (el volumen actual de partida).
     * - Tramo k (T(k-1).minute .. Tk.minute):
     *     - En modo STEP: aplica inmediatamente Tk.volumePercent durante todo el tramo k.
     *     - En modo GRADUAL: baja progresivamente desde el volumen del tramo anterior hasta Tk.volumePercent.
     */
    fun computeVolumePercent(
        elapsedSeconds: Double,
        startVolumePercent: Int,
        steps: List<VolumeStep>,
        mode: TransitionMode
    ): Int {
        val safeStart = startVolumePercent.coerceIn(0, 100)
        val sorted = steps.filter { it.minute > 0 }.sortedBy { it.minute }
        if (sorted.isEmpty()) return safeStart

        val elapsedMinutes = (elapsedSeconds / 60.0).coerceAtLeast(0.0)
        val first = sorted.first()

        // Tramo 1: se mantiene estable en el volumen actual de partida
        if (elapsedMinutes < first.minute) {
            return safeStart
        }

        val last = sorted.last()
        if (elapsedMinutes >= last.minute) {
            return if (sorted.size == 1) safeStart else last.volumePercent.coerceIn(0, 100)
        }

        for (i in 1 until sorted.size) {
            val m1 = sorted[i - 1].minute
            val m2 = sorted[i].minute
            val vPrev = if (i == 1) safeStart else sorted[i - 1].volumePercent.coerceIn(0, 100)
            val vTarget = sorted[i].volumePercent.coerceIn(0, 100)

            if (elapsedMinutes >= m1 && elapsedMinutes < m2) {
                if (mode == TransitionMode.STEP) {
                    return vTarget
                }
                val span = (m2 - m1).coerceAtLeast(1).toDouble()
                val ratio = ((elapsedMinutes - m1) / span).coerceIn(0.0, 1.0)
                return (vPrev + (vTarget - vPrev) * ratio).toInt().coerceIn(0, 100)
            }
        }

        return last.volumePercent.coerceIn(0, 100)
    }

    fun formatDuration(totalSeconds: Int): String {
        val safe = totalSeconds.coerceAtLeast(0)
        val hours = safe / 3600
        val minutes = (safe % 3600) / 60
        val seconds = safe % 60
        return if (hours > 0) {
            String.format("%d:%02d:%02d", hours, minutes, seconds)
        } else {
            String.format("%02d:%02d", minutes, seconds)
        }
    }
}
