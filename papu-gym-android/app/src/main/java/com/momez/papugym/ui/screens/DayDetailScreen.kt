package com.momez.papugym.ui.screens

import androidx.compose.foundation.background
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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.momez.papugym.data.local.RoutineDayExerciseEntity
import com.momez.papugym.ui.theme.PapuBg
import com.momez.papugym.ui.theme.PapuCard
import com.momez.papugym.ui.theme.PapuDivider
import com.momez.papugym.ui.theme.PapuOchre
import com.momez.papugym.ui.theme.PapuOchreDark
import com.momez.papugym.ui.theme.PapuSage
import com.momez.papugym.ui.theme.PapuSageLight
import com.momez.papugym.ui.theme.PapuSageMuted
import com.momez.papugym.ui.theme.PapuTextPrimary
import com.momez.papugym.ui.theme.PapuTextSecondary
import com.momez.papugym.ui.theme.PapuTextTertiary
import com.momez.papugym.ui.viewmodel.DayDetailUiState

@Composable
fun DayDetailScreen(
    state: DayDetailUiState,
    onBack: () -> Unit,
    onStartWorkout: () -> Unit,
    onExerciseHistoryClick: (Long) -> Unit
) {
    val totalSets = state.exercises.sumOf { it.targetSets }
    val isResuming = state.activeSessionForThisDay != null

    Scaffold(
        containerColor = PapuBg
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .statusBarsPadding(),
            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 12.dp)
        ) {
            // Barra superior limpia estilo Alpha Progression ("Cerrar" a la derecha)
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End
                ) {
                    Text(
                        text = "Cerrar",
                        color = PapuSageLight,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Medium,
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .clickable(onClick = onBack)
                            .padding(horizontal = 8.dp, vertical = 6.dp)
                    )
                }
            }

            // Título del día + subtítulo + botón pill Start arriba
            item {
                Spacer(Modifier.height(6.dp))
                Text(
                    text = state.dayName,
                    fontSize = 28.sp,
                    fontWeight = FontWeight.Bold,
                    color = PapuTextPrimary
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = "El papu plan  ·  ${state.exercises.size} ejercicios  ·  $totalSets series",
                    fontSize = 13.sp,
                    color = PapuTextSecondary
                )
                Spacer(Modifier.height(18.dp))
                Button(
                    onClick = onStartWorkout,
                    enabled = !state.isStarting && state.exercises.isNotEmpty(),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = PapuSage,
                        contentColor = Color.White
                    ),
                    shape = RoundedCornerShape(10.dp),
                    contentPadding = PaddingValues(horizontal = 24.dp, vertical = 11.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Timer,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = if (isResuming) "Continuar" else "Start",
                        fontSize = 15.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
                Spacer(Modifier.height(22.dp))
            }

            // Lista plana y limpia de ejercicios (sin tarjetas infladas)
            itemsIndexed(state.exercises, key = { _, ex -> ex.id }) { index, ex ->
                FlatDayExerciseRow(
                    exercise = ex,
                    onClick = { onExerciseHistoryClick(ex.exerciseId) }
                )
                if (index < state.exercises.lastIndex) {
                    HorizontalDivider(
                        color = PapuDivider,
                        thickness = 0.6.dp,
                        modifier = Modifier.padding(start = 58.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun FlatDayExerciseRow(
    exercise: RoutineDayExerciseEntity,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        // Cuadrito compacto de grupo muscular (en lugar de fotos pesadas)
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(44.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(if (exercise.isAssisted) PapuOchreDark else PapuCard)
        ) {
            Text(
                text = muscleTag(exercise.muscleGroup),
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                color = if (exercise.isAssisted) PapuOchre else PapuSageLight
            )
        }
        Spacer(Modifier.width(14.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = exercise.exerciseName,
                fontSize = 15.sp,
                fontWeight = FontWeight.SemiBold,
                color = PapuTextPrimary,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(Modifier.height(2.dp))
            val assistedSuffix = if (exercise.isAssisted) " · Asistido" else ""
            Text(
                text = "${exercise.muscleGroup} · ${exercise.targetSets}×${exercise.targetReps} reps$assistedSuffix",
                fontSize = 13.sp,
                color = PapuTextSecondary
            )
        }
        Text(
            text = "${exercise.defaultRestSeconds}s",
            fontSize = 12.sp,
            color = PapuTextTertiary
        )
    }
}

private fun muscleTag(muscleGroup: String): String {
    return when (muscleGroup.lowercase()) {
        "back" -> "ESP"
        "chest" -> "PEC"
        "quads" -> "CUA"
        "hamstrings" -> "ISQ"
        "glutes" -> "GLU"
        "shoulders", "rear delts" -> "HOM"
        "biceps" -> "BIC"
        "triceps" -> "TRI"
        "calves" -> "PAN"
        "abs" -> "ABS"
        else -> muscleGroup.take(3).uppercase()
    }
}
