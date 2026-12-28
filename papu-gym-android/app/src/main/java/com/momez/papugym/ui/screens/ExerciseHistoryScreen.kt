package com.momez.papugym.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.momez.papugym.data.remote.ExerciseSessionHistoryDto
import com.momez.papugym.ui.components.ExerciseIcon
import com.momez.papugym.ui.theme.PapuBg
import com.momez.papugym.ui.theme.PapuCard
import com.momez.papugym.ui.theme.PapuDivider
import com.momez.papugym.ui.theme.PapuOchre
import com.momez.papugym.ui.theme.PapuSage
import com.momez.papugym.ui.theme.PapuSageLight
import com.momez.papugym.ui.theme.PapuTextPrimary
import com.momez.papugym.ui.theme.PapuTextSecondary
import com.momez.papugym.ui.theme.PapuTextTertiary
import com.momez.papugym.ui.viewmodel.ExerciseHistoryUiState
import com.momez.papugym.util.WorkoutMath

@Composable
fun ExerciseHistoryScreen(
    state: ExerciseHistoryUiState,
    onClose: () -> Unit,
    onRetry: () -> Unit
) {
    Scaffold(
        containerColor = PapuBg
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .statusBarsPadding()
        ) {
            // Barra superior minimalista ("Cerrar")
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Cerrar",
                    color = PapuSageLight,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Medium,
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .clickable(onClick = onClose)
                        .padding(horizontal = 6.dp, vertical = 4.dp)
                )
                Text(
                    text = "Historial",
                    color = PapuTextSecondary,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Medium
                )
                Spacer(Modifier.width(52.dp))
            }

            when {
                state.isLoading && state.history == null -> {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier.fillMaxSize()
                    ) {
                        CircularProgressIndicator(
                            color = PapuSageLight,
                            strokeWidth = 2.5.dp,
                            modifier = Modifier.size(28.dp)
                        )
                    }
                }

                state.history == null -> {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(24.dp),
                        verticalArrangement = Arrangement.Center,
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            text = state.errorMessage ?: "Sin datos de historial",
                            color = PapuTextSecondary,
                            fontSize = 14.sp,
                            textAlign = TextAlign.Center
                        )
                        Spacer(Modifier.height(12.dp))
                        Text(
                            text = "Reintentar",
                            color = PapuSageLight,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .clickable(onClick = onRetry)
                                .padding(horizontal = 12.dp, vertical = 8.dp)
                        )
                    }
                }

                else -> {
                    val history = state.history
                    val chartPoints = buildChartPoints(history.sessions, history.isAssisted)

                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(horizontal = 18.dp, vertical = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        // Icono + Nombre y equipo
                        item {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                ExerciseIcon(
                                    exerciseName = history.exerciseName,
                                    isAssisted = history.isAssisted,
                                    size = 46.dp
                                )
                                Spacer(Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = history.exerciseName,
                                        fontSize = 20.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = PapuTextPrimary
                                    )
                                    val subtitle = buildString {
                                        if (!history.equipment.isNullOrBlank()) append(history.equipment)
                                        if (history.isAssisted) {
                                            if (isNotEmpty()) append(" · ")
                                            append("Asistido")
                                        }
                                    }
                                    if (subtitle.isNotBlank()) {
                                        Spacer(Modifier.height(2.dp))
                                        Text(
                                            text = subtitle,
                                            fontSize = 13.sp,
                                            color = PapuTextSecondary
                                        )
                                    }
                                }
                            }
                        }

                        // 3 métricas limpias arriba (Sesiones | Último peso | Mejor 10RM)
                        item {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                MetricStatBlock(
                                    value = history.totalWorkouts.toString(),
                                    label = "sesiones",
                                    modifier = Modifier.weight(1f)
                                )
                                MetricStatBlock(
                                    value = history.latestWeightKg?.let { "${WorkoutMath.formatKg(it)} kg" } ?: "—",
                                    label = "último peso",
                                    modifier = Modifier.weight(1f)
                                )
                                MetricStatBlock(
                                    value = history.best10RmKg?.let { "${WorkoutMath.formatKg(it)} kg" } ?: "—",
                                    label = "mejor 10RM",
                                    accent = true,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }

                        // Gráfica nativa de progresión en Canvas
                        item {
                            ProgressionChartCard(
                                title = if (history.isAssisted) "Carga (kg)" else "Progresión 10RM (kg)",
                                points = chartPoints
                            )
                        }

                        // Lista cronológica de sesiones anteriores
                        if (history.sessions.isEmpty()) {
                            item {
                                Text(
                                    text = "Aún no hay sesiones registradas para este ejercicio.",
                                    color = PapuTextTertiary,
                                    fontSize = 13.sp,
                                    modifier = Modifier.padding(vertical = 8.dp)
                                )
                            }
                        } else {
                            items(history.sessions, key = { it.sessionId }) { session ->
                                HistorySessionCard(session = session)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MetricStatBlock(
    value: String,
    label: String,
    accent: Boolean = false,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.Start
    ) {
        Text(
            text = value,
            fontSize = 20.sp,
            fontWeight = FontWeight.Bold,
            color = if (accent) PapuSageLight else PapuTextPrimary
        )
        Text(
            text = label,
            fontSize = 12.sp,
            color = PapuTextSecondary
        )
    }
}

private data class ChartPoint(
    val dateLabel: String,
    val value: Double
)

private fun buildChartPoints(
    sessionsNewestFirst: List<ExerciseSessionHistoryDto>,
    isAssisted: Boolean
): List<ChartPoint> {
    return sessionsNewestFirst.reversed().mapNotNull { session ->
        val value = if (!isAssisted) {
            session.estimated10RmKg
        } else {
            session.sets.filter { !it.isWarmup }.maxOfOrNull { it.weightKg }
        }
        value?.let {
            ChartPoint(
                dateLabel = WorkoutMath.formatShortDate(session.sessionDate),
                value = it
            )
        }
    }
}

@Composable
private fun ProgressionChartCard(
    title: String,
    points: List<ChartPoint>
) {
    Surface(
        color = PapuCard,
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = title,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = PapuTextSecondary
                )
                if (points.isNotEmpty()) {
                    val minV = points.minOf { it.value }
                    val maxV = points.maxOf { it.value }
                    Text(
                        text = "${WorkoutMath.formatKg(minV)} → ${WorkoutMath.formatKg(maxV)} kg",
                        fontSize = 12.sp,
                        color = PapuSageLight,
                        fontWeight = FontWeight.Medium
                    )
                }
            }

            Spacer(Modifier.height(14.dp))

            if (points.size < 2) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(130.dp)
                ) {
                    Text(
                        text = if (points.isEmpty()) {
                            "Registra series para ver tu curva de progreso"
                        } else {
                            "1 sesión registrada (${WorkoutMath.formatKg(points.first().value)} kg) · falta 1 más para graficar tendencia"
                        },
                        fontSize = 12.sp,
                        color = PapuTextTertiary,
                        textAlign = TextAlign.Center
                    )
                }
            } else {
                val minVal = points.minOf { it.value }
                val maxVal = points.maxOf { it.value }
                val range = (maxVal - minVal).let { if (it < 0.5) 2.0 else it }
                val paddedMin = minVal - range * 0.12
                val paddedMax = maxVal + range * 0.12
                val paddedSpan = paddedMax - paddedMin

                Canvas(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(150.dp)
                ) {
                    val w = size.width
                    val h = size.height

                    // Líneas guía horizontales sutiles
                    for (i in 0..2) {
                        val y = h * (i / 2f)
                        drawLine(
                            color = PapuDivider,
                            start = Offset(0f, y),
                            end = Offset(w, y),
                            strokeWidth = 1.dp.toPx()
                        )
                    }

                    val stepX = if (points.size > 1) w / (points.size - 1) else w
                    val path = Path()
                    val coords = points.mapIndexed { idx, pt ->
                        val x = idx * stepX
                        val normY = ((pt.value - paddedMin) / paddedSpan).toFloat().coerceIn(0f, 1f)
                        val y = h - (normY * h)
                        Offset(x, y)
                    }

                    coords.forEachIndexed { idx, offset ->
                        if (idx == 0) path.moveTo(offset.x, offset.y)
                        else path.lineTo(offset.x, offset.y)
                    }

                    drawPath(
                        path = path,
                        color = PapuSageLight,
                        style = Stroke(
                            width = 2.5.dp.toPx(),
                            cap = StrokeCap.Round,
                            join = StrokeJoin.Round
                        )
                    )

                    coords.forEach { pt ->
                        drawCircle(
                            color = PapuSage,
                            radius = 4.dp.toPx(),
                            center = pt
                        )
                    }
                }

                Spacer(Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = points.first().dateLabel,
                        fontSize = 11.sp,
                        color = PapuTextTertiary
                    )
                    Text(
                        text = points.last().dateLabel,
                        fontSize = 11.sp,
                        color = PapuTextTertiary
                    )
                }
            }
        }
    }
}

@Composable
private fun HistorySessionCard(session: ExerciseSessionHistoryDto) {
    Surface(
        color = PapuCard,
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            val dateText = WorkoutMath.formatShortDate(session.sessionDate)
            val header = buildString {
                if (dateText.isNotBlank()) append(dateText)
                if (!session.routineDayName.isNullOrBlank()) {
                    if (isNotEmpty()) append(" · ")
                    append(session.routineDayName)
                }
            }
            Text(
                text = header.ifBlank { "Sesión #${session.sessionId}" },
                fontSize = 13.sp,
                fontWeight = FontWeight.Medium,
                color = PapuTextSecondary
            )
            Spacer(Modifier.height(10.dp))
            Row(modifier = Modifier.fillMaxWidth()) {
                Text("#", fontSize = 11.sp, color = PapuTextTertiary, modifier = Modifier.width(34.dp))
                Text("KG", fontSize = 11.sp, color = PapuTextTertiary, textAlign = TextAlign.Center, modifier = Modifier.weight(1f))
                Text("REPS", fontSize = 11.sp, color = PapuTextTertiary, textAlign = TextAlign.Center, modifier = Modifier.weight(1f))
                Text("10RM", fontSize = 11.sp, color = PapuTextTertiary, textAlign = TextAlign.End, modifier = Modifier.width(64.dp))
            }
            Spacer(Modifier.height(6.dp))
            session.sets.forEach { s ->
                val est = WorkoutMath.estimate10Rm(s.weightKg, s.reps)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 3.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (s.isWarmup) "W" else s.setNumber.toString(),
                        fontSize = 13.sp,
                        color = if (s.isWarmup) PapuOchre else PapuTextTertiary,
                        modifier = Modifier.width(34.dp)
                    )
                    Text(
                        text = WorkoutMath.formatKg(s.weightKg),
                        fontSize = 13.sp,
                        color = PapuTextPrimary,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.weight(1f)
                    )
                    Text(
                        text = s.reps.toString(),
                        fontSize = 13.sp,
                        color = PapuTextPrimary,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.weight(1f)
                    )
                    Text(
                        text = est?.let { WorkoutMath.formatKg(it) } ?: "—",
                        fontSize = 13.sp,
                        color = PapuTextSecondary,
                        textAlign = TextAlign.End,
                        modifier = Modifier.width(64.dp)
                    )
                }
            }
        }
    }
}
