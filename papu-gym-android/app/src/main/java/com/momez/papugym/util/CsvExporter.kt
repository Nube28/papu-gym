package com.momez.papugym.util

import android.content.Context
import android.content.Intent
import androidx.core.content.FileProvider
import com.momez.papugym.data.remote.AnalyticsSetRowDto
import java.io.File
import java.time.LocalDate
import java.time.OffsetDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

object CsvExporter {

    private val dateFmt = DateTimeFormatter.ofPattern("yyyy-MM-dd")
    private val timeFmt = DateTimeFormatter.ofPattern("HH:mm")

    fun exportAndShare(context: Context, rows: List<AnalyticsSetRowDto>): Result<String> {
        return try {
            val dir = File(context.cacheDir, "exports").apply { mkdirs() }
            val fileName = "papu-gym-${LocalDate.now()}.csv"
            val file = File(dir, fileName)

            val sb = StringBuilder()
            // BOM UTF-8 para que Microsoft Excel reconozca acentos y ñ automáticamente
            sb.append('\uFEFF')
            sb.appendLine("Fecha,Hora,Dia,Ejercicio,GrupoMuscular,Asistido,Serie,Calentamiento,Peso_kg,Reps,Volumen_kg,10RM_estimado,Notas")

            for (row in rows) {
                val (dateStr, timeStr) = formatLocalDateTime(row.sessionDate)
                val volume = if (!row.isWarmup && row.weightKg > 0.0) row.weightKg * row.reps else 0.0
                val est10Rm = row.estimated10RmKg?.let { String.format(Locale.US, "%.2f", it) }.orEmpty()

                sb.append(csvCell(dateStr)).append(',')
                sb.append(csvCell(timeStr)).append(',')
                sb.append(csvCell(row.routineDayName.orEmpty())).append(',')
                sb.append(csvCell(row.exerciseName)).append(',')
                sb.append(csvCell(row.muscleGroup)).append(',')
                sb.append(if (row.isAssisted) "Si" else "No").append(',')
                sb.append(row.setNumber).append(',')
                sb.append(if (row.isWarmup) "Si" else "No").append(',')
                sb.append(String.format(Locale.US, "%.2f", row.weightKg)).append(',')
                sb.append(row.reps).append(',')
                sb.append(String.format(Locale.US, "%.2f", volume)).append(',')
                sb.append(est10Rm).append(',')
                sb.appendLine(csvCell(row.sessionNotes.orEmpty()))
            }

            file.writeText(sb.toString(), Charsets.UTF_8)

            val uri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                file
            )
            val sendIntent = Intent(Intent.ACTION_SEND).apply {
                type = "text/csv"
                putExtra(Intent.EXTRA_STREAM, uri)
                putExtra(Intent.EXTRA_SUBJECT, "Papu Gym - Historial de entrenamientos")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            val chooser = Intent.createChooser(sendIntent, "Exportar a Excel / Sheets").apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(chooser)
            Result.success(fileName)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private fun formatLocalDateTime(iso: String?): Pair<String, String> {
        if (iso.isNullOrBlank()) return "" to ""
        return try {
            val local = OffsetDateTime.parse(iso).atZoneSameInstant(ZoneId.systemDefault())
            local.format(dateFmt) to local.format(timeFmt)
        } catch (_: Exception) {
            "" to ""
        }
    }

    private fun csvCell(raw: String): String {
        val cleaned = raw.replace("\r\n", " ").replace("\n", " ")
        return if (cleaned.contains(',') || cleaned.contains('"')) {
            "\"${cleaned.replace("\"", "\"\"")}\""
        } else {
            cleaned
        }
    }
}
