package com.momez.papugym.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.momez.papugym.ui.components.ExerciseIcon
import com.momez.papugym.ui.theme.PapuBg
import com.momez.papugym.ui.theme.PapuCard
import com.momez.papugym.ui.theme.PapuCardElevated
import com.momez.papugym.ui.theme.PapuDivider
import com.momez.papugym.ui.theme.PapuOchre
import com.momez.papugym.ui.theme.PapuOchreDark
import com.momez.papugym.ui.theme.PapuSage
import com.momez.papugym.ui.theme.PapuSageLight
import com.momez.papugym.ui.theme.PapuSageMuted
import com.momez.papugym.ui.theme.PapuTextPrimary
import com.momez.papugym.ui.theme.PapuTextSecondary
import com.momez.papugym.ui.theme.PapuTextTertiary
import com.momez.papugym.ui.viewmodel.ExerciseTrendPoint
import com.momez.papugym.ui.viewmodel.MuscleBreakdownItem
import com.momez.papugym.ui.viewmodel.ProgressPeriod
import com.momez.papugym.ui.viewmodel.ProgressUiState
import com.momez.papugym.ui.viewmodel.WeeklyBarPoint
import com.momez.papugym.util.CsvExporter
import com.momez.papugym.util.WorkoutMath
import java.util.Locale

@Composable
fun ProgressScreen(
    state: ProgressUiState,
    onRefresh: () -> Unit,
    onSelectPeriod: (ProgressPeriod) -> Unit,
    onSelectExercise: (Long) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var exportFeedback by remember { mutableStateOf<String?>(null) }

    Scaffold(
        containerColor = PapuBg,
        modifier = modifier
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .statusBarsPadding(),
            contentPadding = PaddingValues(horizontal = 18.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Encabezado + Botón exportar a Excel (.csv)
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "Progreso",
                        fontSize = 24.sp,
                        fontWeight = FontWeight.Bold,
                        color = PapuTextPrimary
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        IconButton(onClick = onRefresh, enabled = !state.isLoading) {
                            if (state.isLoading) {
                                CircularProgressIndicator(
                                    color = PapuSageLight,
                                    strokeWidth = 2.dp,
                                    modifier = Modifier.size(18.dp)
                                )
                            } else {
                                Icon(
                                    imageVector = Icons.Default.Refresh,
                                    contentDescription = "Actualizar",
                                    tint = PapuTextSecondary
                                )
                            }
                        }
                        Surface(
                            color = PapuSage,
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.clickable(enabled = state.allRowsForExport.isNotEmpty()) {
                                CsvExporter.exportAndShare(context, state.allRowsForExport)
                                    .onSuccess { fileName -> exportFeedback = "Listo: $fileName" }
                                    .onFailure { err -> exportFeedback = "Error al exportar: ${err.localizedMessage}" }
                            }
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Download,
                                    contentDescription = "Exportar Excel",
                                    tint = Color.White,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    text = "Excel (.csv)",
                                    color = Color.White,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }
                    }
                }
            }

            if (exportFeedback != null) {
                item {
                    Surface(
                        color = PapuSageMuted,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = exportFeedback!!,
                            color = PapuSageLight,
                            fontSize = 12.sp,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                        )
                    }
                }
            }

            if (state.errorMessage != null) {
                item {
                    Surface(
                        color = PapuOchreDark,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = state.errorMessage,
                            color = PapuOchre,
                            fontSize = 12.sp,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                        )
                    }
                }
            }

            // Filtro de periodo (1M · 3M · Todo)
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    ProgressPeriod.entries.forEach { period ->
                        val selected = period == state.period
                        Surface(
                            color = if (selected) PapuSageMuted else PapuCard,
                            shape = RoundedCornerShape(9.dp),
                            modifier = Modifier
                                .weight(1f)
                                .clickable { onSelectPeriod(period) }
                        ) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier.padding(vertical = 8.dp)
                            ) {
                                Text(
                                    text = period.label,
                                    fontSize = 13.sp,
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                    color = if (selected) PapuSageLight else PapuTextSecondary
                                )
                            }
                        }
                    }
                }
            }

            // Métricas globales
            item {
                Surface(
                    color = PapuCard,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        KpiColumn(value = state.totalSessions.toString(), label = "entrenos")
                        KpiColumn(value = state.totalWorkingSets.toString(), label = "series")
                        KpiColumn(
                            value = formatVolume(state.totalVolumeKg),
                            label = "volumen",
                            accent = true
                        )
                    }
                }
            }

            // Gráfica 1: Progresión 10RM / carga por ejercicio
            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "Progresión por ejercicio",
                        fontSize = 15.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = PapuTextPrimary
                    )

                    if (state.exerciseOptions.isNotEmpty()) {
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(state.exerciseOptions, key = { it.exerciseId }) { opt ->
                                val selected = opt.exerciseId == state.selectedExerciseId
                                Surface(
                                    color = if (selected) PapuCardElevated else PapuCard,
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier
                                        .border(
                                            width = if (selected) 1.dp else 0.dp,
                                            color = if (selected) PapuSageLight else Color.Transparent,
                                            shape = RoundedCornerShape(10.dp)
                                        )
                                        .clickable { onSelectExercise(opt.exerciseId) }
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        ExerciseIcon(
                                            exerciseName = opt.exerciseName,
                                            isAssisted = opt.isAssisted,
                                            size = 28.dp,
                                            containerColor = Color.Transparent
                                        )
                                        Spacer(Modifier.width(7.dp))
                                        Text(
                                            text = opt.exerciseName,
                                            fontSize = 12.sp,
                                            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                                            color = if (selected) PapuTextPrimary else PapuTextSecondary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.width(120.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }

                    ExerciseTrendCard(
                        exerciseName = state.selectedExerciseName,
                        isAssisted = state.selectedExerciseAssisted,
                        bestValue = state.selectedExerciseBest,
                        deltaValue = state.selectedExerciseDelta,
                        points = state.selectedExercisePoints
                    )
                }
            }

            // Gráfica 2: Series de trabajo por semana (consistencia)
            item {
                WeeklySetsBarChartCard(bars = state.weeklyBars)
            }

            // Análisis 3: Volumen por grupo muscular
            if (state.muscleBreakdown.isNotEmpty()) {
                item {
                    MuscleDistributionCard(items = state.muscleBreakdown)
                }
            }
        }
    }
}

@Composable
private fun KpiColumn(value: String, label: String, accent: Boolean = false) {
    Column(horizontalAlignment = Alignment.Start) {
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

@Composable
private fun ExerciseTrendCard(
    exerciseName: String,
    isAssisted: Boolean,
    bestValue: Double?,
    deltaValue: Double?,
    points: List<ExerciseTrendPoint>
) {
    Surface(
        color = PapuCard,
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = exerciseName.ifBlank { "Sin ejercicios registrados" },
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = PapuTextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = if (isAssisted) "Mejor carga (kg)" else "10RM estimado (kg)",
                        fontSize = 11.sp,
                        color = PapuTextSecondary
                    )
                }
                Column(horizontalAlignment = Alignment.End) {
                    if (bestValue != null) {
                        Text(
                            text = "${WorkoutMath.formatKg(bestValue)} kg",
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold,
                            color = PapuSageLight
                        )
                    }
                    if (deltaValue != null) {
                        val sign = if (deltaValue >= 0) "+" else ""
                        Text(
                            text = "$sign${WorkoutMath.formatKg(deltaValue)} kg",
                            fontSize = 11.sp,
                            color = if (deltaValue >= 0) PapuSageLight else PapuOchre,
                            fontWeight = FontWeight.Medium
                        )
                    }
                }
            }

            Spacer(Modifier.height(14.dp))

            if (points.size < 2) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(120.dp)
                ) {
                    Text(
                        text = if (points.isEmpty()) {
                            "Registra entrenamientos para ver tu curva de fuerza"
                        } else {
                            "1 sesión (${WorkoutMath.formatKg(points.first().value)} kg) · registra una más para ver tendencia"
                        },
                        fontSize = 12.sp,
                        color = PapuTextTertiary,
                        textAlign = TextAlign.Center
                    )
                }
            } else {
                val minV = points.minOf { it.value }
                val maxV = points.maxOf { it.value }
                val range = (maxV - minV).let { if (it < 0.5) 2.0 else it }
                val padMin = minV - range * 0.12
                val padSpan = (maxV + range * 0.12) - padMin

                Canvas(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(135.dp)
                ) {
                    val w = size.width
                    val h = size.height
                    for (i in 0..2) {
                        val y = h * (i / 2f)
                        drawLine(PapuDivider, Offset(0f, y), Offset(w, y), 1.dp.toPx())
                    }
                    val stepX = w / (points.size - 1)
                    val coords = points.mapIndexed { idx, pt ->
                        val normY = ((pt.value - padMin) / padSpan).toFloat().coerceIn(0f, 1f)
                        Offset(idx * stepX, h - normY * h)
                    }
                    val path = Path().apply {
                        coords.forEachIndexed { idx, p ->
                            if (idx == 0) moveTo(p.x, p.y) else lineTo(p.x, p.y)
                        }
                    }
                    drawPath(
                        path = path,
                        color = PapuSageLight,
                        style = Stroke(2.5.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
                    )
                    coords.forEach { drawCircle(PapuSage, 4.dp.toPx(), it) }
                }

                Spacer(Modifier.height(6.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(points.first().dateLabel, fontSize = 11.sp, color = PapuTextTertiary)
                    Text(points.last().dateLabel, fontSize = 11.sp, color = PapuTextTertiary)
                }
            }
        }
    }
}

@Composable
private fun WeeklySetsBarChartCard(bars: List<WeeklyBarPoint>) {
    Surface(
        color = PapuCard,
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Text(
                text = "Series semanales",
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold,
                color = PapuTextPrimary
            )
            Spacer(Modifier.height(12.dp))

            if (bars.isEmpty()) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(100.dp)
                ) {
                    Text(
                        text = "Sin datos semanales en este periodo",
                        fontSize = 12.sp,
                        color = PapuTextTertiary
                    )
                }
            } else {
                val maxSets = bars.maxOf { it.workingSets }.coerceAtLeast(1)
                Canvas(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(110.dp)
                ) {
                    val slotW = size.width / bars.size
                    val barW = (slotW * 0.52f).coerceAtMost(32.dp.toPx())
                    bars.forEachIndexed { idx, bar ->
                        val frac = bar.workingSets.toFloat() / maxSets.toFloat()
                        val barH = (size.height * frac).coerceAtLeast(6.dp.toPx())
                        val left = idx * slotW + (slotW - barW) / 2f
                        drawRoundRect(
                            color = if (idx == bars.lastIndex) PapuSageLight else PapuSage,
                            topLeft = Offset(left, size.height - barH),
                            size = Size(barW, barH),
                            cornerRadius = CornerRadius(6.dp.toPx(), 6.dp.toPx())
                        )
                    }
                }
                Spacer(Modifier.height(6.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    bars.forEach { bar ->
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier.weight(1f)
                        ) {
                            Text(
                                text = bar.workingSets.toString(),
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = PapuTextPrimary
                            )
                            Text(
                                text = bar.label,
                                fontSize = 10.sp,
                                color = PapuTextTertiary,
                                maxLines = 1
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MuscleDistributionCard(items: List<MuscleBreakdownItem>) {
    Surface(
        color = PapuCard,
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = "Series por grupo muscular",
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold,
                color = PapuTextPrimary
            )
            items.forEach { item ->
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(item.muscleGroup, fontSize = 13.sp, color = PapuTextPrimary)
                        Text("${item.workingSets} series", fontSize = 12.sp, color = PapuTextSecondary)
                    }
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(6.dp)
                            .clip(RoundedCornerShape(4.dp))
                            .background(PapuCardElevated)
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(item.fraction.coerceIn(0.05f, 1f))
                                .height(6.dp)
                                .clip(RoundedCornerShape(4.dp))
                                .background(PapuSage)
                        )
                    }
                }
            }
        }
    }
}

private fun formatVolume(kg: Double): String {
    return if (kg >= 1_000.0) {
        String.format(Locale.US, "%.1f t", kg / 1_000.0)
    } else {
        "${kg.toInt()} kg"
    }
}
