package com.momez.papugym.util

import java.time.OffsetDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.roundToInt

object WorkoutMath {

    private val shortDateFormatter = DateTimeFormatter.ofPattern("EEE, d MMM", Locale("es", "MX"))

    /**
     * Calcula el 10RM estimado de una serie (fórmula de Epley).
     * Devuelve null si el peso es <= 0 (ejercicios asistidos sin peso corporal).
     */
    fun estimate10Rm(weightKg: Double, reps: Int): Double? {
        if (weightKg <= 0.0 || reps < 1) return null
        val oneRm = if (reps == 1) weightKg else weightKg * (1.0 + reps / 30.0)
        val tenRm = oneRm / (4.0 / 3.0)
        return (tenRm * 10.0).roundToInt() / 10.0
    }

    fun formatKg(weight: Double): String {
        return if (weight % 1.0 == 0.0) {
            weight.toInt().toString()
        } else {
            String.format(Locale.US, "%.1f", weight)
        }
    }

    fun formatShortDate(iso: String?): String {
        if (iso.isNullOrBlank()) return ""
        return try {
            val local = OffsetDateTime.parse(iso).atZoneSameInstant(ZoneId.systemDefault())
            local.format(shortDateFormatter).replaceFirstChar { it.uppercase() }
        } catch (_: Exception) {
            ""
        }
    }

    fun formatTimer(totalSeconds: Int): String {
        val safe = totalSeconds.coerceAtLeast(0)
        val min = safe / 60
        val sec = safe % 60
        return String.format(Locale.US, "%d:%02d", min, sec)
    }
}
