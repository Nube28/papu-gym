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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CloudQueue
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.momez.papugym.data.local.RoutineDayExerciseEntity
import com.momez.papugym.data.remote.WorkoutSetDto
import com.momez.papugym.ui.components.PickerMode
import com.momez.papugym.ui.components.QuickValuePickerOverlay
import com.momez.papugym.ui.theme.PapuBg
import com.momez.papugym.ui.theme.PapuCard
import com.momez.papugym.ui.theme.PapuCardElevated
import com.momez.papugym.ui.theme.PapuCoral
import com.momez.papugym.ui.theme.PapuInputBg
import com.momez.papugym.ui.theme.PapuOchre
import com.momez.papugym.ui.theme.PapuOchreDark
import com.momez.papugym.ui.theme.PapuSage
import com.momez.papugym.ui.theme.PapuSageLight
import com.momez.papugym.ui.theme.PapuSageMuted
import com.momez.papugym.ui.theme.PapuTextPrimary
import com.momez.papugym.ui.theme.PapuTextSecondary
import com.momez.papugym.ui.theme.PapuTextTertiary
import com.momez.papugym.ui.viewmodel.ActiveWorkoutUiState
import com.momez.papugym.ui.viewmodel.PlannedSetRow
import com.momez.papugym.ui.viewmodel.RestTimerState
import com.momez.papugym.util.WorkoutMath
import kotlin.math.roundToInt

private data class ActivePickerRequest(
    val row: PlannedSetRow,
    val mode: PickerMode,
    val allowNegative: Boolean
)

@Composable
fun ActiveWorkoutScreen(
    state: ActiveWorkoutUiState,
    onBack: () -> Unit,
    onSelectExercise: (Int) -> Unit,
    onUpdateRowWeight: (PlannedSetRow, Double) -> Unit,
    onUpdateRowReps: (PlannedSetRow, Int) -> Unit,
    onAddWarmup: () -> Unit,
    onAddExtraSet: () -> Unit,
    onCompleteRow: (PlannedSetRow) -> Unit,
    onOpenExerciseHistory: (Long) -> Unit,
    onStartManualTimer: () -> Unit,
    onAdjustRestTimer: (Int) -> Unit,
    onSkipRestTimer: () -> Unit,
    onFinishWorkout: (String?) -> Unit
) {
    var showFinishDialog by remember { mutableStateOf(false) }
    var activePicker by remember { mutableStateOf<ActivePickerRequest?>(null) }

    val selectedExercise = state.selectedExercise

    Box(modifier = Modifier.fillMaxSize()) {
        Scaffold(
            containerColor = PapuBg,
            bottomBar = {
                RestTimerFooter(
                    timer = state.restTimer,
                    onStartManual = onStartManualTimer,
                    onSub15 = { onAdjustRestTimer(-15) },
                    onAdd15 = { onAdjustRestTimer(15) },
                    onSkip = onSkipRestTimer
                )
            }
        ) { innerPadding ->
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .statusBarsPadding()
            ) {
                // Barra superior minimalista
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(onClick = onBack) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = "Volver",
                                tint = PapuTextPrimary
                            )
                        }
                        Column {
                            Text(
                                text = state.dayName,
                                fontSize = 17.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = PapuTextPrimary
                            )
                            if (state.pendingSyncCount > 0) {
                                Text(
                                    text = "${state.pendingSyncCount} offline",
                                    fontSize = 11.sp,
                                    color = PapuOchre
                                )
                            }
                        }
                    }

                    Text(
                        text = "Terminar",
                        color = PapuCoral,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .clickable(enabled = !state.isFinishing) { showFinishDialog = true }
                            .padding(horizontal = 12.dp, vertical = 8.dp)
                    )
                }

                // Carrusel horizontal de ejercicios (igual que las miniaturas superiores de Alpha Progression)
                ExerciseSwitcherStrip(
                    exercises = state.exercises,
                    selectedIndex = state.selectedExerciseIndex,
                    doneWorkingByExerciseId = state.doneWorkingByExerciseId,
                    onSelect = onSelectExercise
                )

                if (state.feedbackMessage != null) {
                    Surface(
                        color = PapuOchreDark,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 18.dp, vertical = 6.dp)
                    ) {
                        Text(
                            text = state.feedbackMessage,
                            color = PapuOchre,
                            fontSize = 13.sp,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                        )
                    }
                }

                if (selectedExercise != null) {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(horizontal = 18.dp, vertical = 14.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        // Encabezado del ejercicio activo
                        item {
                            Column(modifier = Modifier.fillMaxWidth()) {
                                Text(
                                    text = selectedExercise.exerciseName,
                                    fontSize = 20.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = PapuSageLight
                                )
                                Spacer(Modifier.height(3.dp))
                                val assistedText = if (selectedExercise.isAssisted) " · Asistido" else ""
                                Text(
                                    text = "${selectedExercise.muscleGroup} · ${selectedExercise.targetSets}×${selectedExercise.targetReps} reps$assistedText",
                                    fontSize = 13.sp,
                                    color = PapuTextSecondary
                                )
                                Spacer(Modifier.height(12.dp))
                                Surface(
                                    color = PapuCard,
                                    shape = RoundedCornerShape(8.dp),
                                    modifier = Modifier.clickable(onClick = onAddWarmup)
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Add,
                                            contentDescription = null,
                                            tint = PapuTextSecondary,
                                            modifier = Modifier.size(14.dp)
                                        )
                                        Spacer(Modifier.width(5.dp))
                                        Text(
                                            text = "Warm-up set",
                                            fontSize = 12.sp,
                                            color = PapuTextSecondary,
                                            fontWeight = FontWeight.Medium
                                        )
                                    }
                                }
                            }
                        }

                        // Encabezado de tabla (# | KG | REPS | 10RM | ✓)
                        item {
                            SetTableHeaderRow()
                        }

                        // Filas de series
                        itemsIndexed(state.rowsForSelected, key = { _, row -> row.rowKey }) { _, row ->
                            SetTableRow(
                                row = row,
                                onTapWeight = {
                                    if (!row.completed) {
                                        activePicker = ActivePickerRequest(
                                            row = row,
                                            mode = PickerMode.WEIGHT,
                                            allowNegative = selectedExercise.isAssisted
                                        )
                                    }
                                },
                                onTapReps = {
                                    if (!row.completed) {
                                        activePicker = ActivePickerRequest(
                                            row = row,
                                            mode = PickerMode.REPS,
                                            allowNegative = false
                                        )
                                    }
                                },
                                onTapCheck = { onCompleteRow(row) }
                            )
                        }

                        // Botón discreto para añadir serie adicional
                        item {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.Start
                            ) {
                                Text(
                                    text = "+ Agregar serie",
                                    color = PapuTextSecondary,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Medium,
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(8.dp))
                                        .clickable(onClick = onAddExtraSet)
                                        .padding(vertical = 6.dp, horizontal = 4.dp)
                                )
                            }
                        }

                        // Bloque "Sesión anterior" tocable (igual al recuadro de Alpha Progression)
                        item {
                            Spacer(Modifier.height(6.dp))
                            PreviousSessionTableCard(
                                dateIso = state.previousDateForSelected,
                                dayName = state.dayName,
                                sets = state.previousSetsForSelected,
                                onClick = { onOpenExerciseHistory(selectedExercise.exerciseId) }
                            )
                        }
                    }
                }
            }
        }

        // Overlay propio de selector rápido + teclado numérico (KG o REPS)
        val picker = activePicker
        if (picker != null) {
            QuickValuePickerOverlay(
                mode = picker.mode,
                initialValue = if (picker.mode == PickerMode.REPS) picker.row.reps.toDouble() else picker.row.weightKg,
                allowNegative = picker.allowNegative,
                onDismiss = { activePicker = null },
                onConfirm = { value ->
                    if (picker.mode == PickerMode.WEIGHT) {
                        onUpdateRowWeight(picker.row, value)
                    } else {
                        onUpdateRowReps(picker.row, value.roundToInt())
                    }
                    activePicker = null
                }
            )
        }
    }

    if (showFinishDialog) {
        FinishWorkoutDialog(
            onDismiss = { showFinishDialog = false },
            onConfirm = { notes ->
                showFinishDialog = false
                onFinishWorkout(notes)
            }
        )
    }
}

@Composable
private fun ExerciseSwitcherStrip(
    exercises: List<RoutineDayExerciseEntity>,
    selectedIndex: Int,
    doneWorkingByExerciseId: Map<Long, Int>,
    onSelect: (Int) -> Unit
) {
    LazyRow(
        modifier = Modifier.fillMaxWidth(),
        contentPadding = PaddingValues(horizontal = 18.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        itemsIndexed(exercises, key = { _, ex -> ex.id }) { index, ex ->
            val selected = index == selectedIndex
            val done = doneWorkingByExerciseId[ex.exerciseId] ?: 0
            val finished = done >= ex.targetSets

            Surface(
                color = when {
                    selected -> PapuCardElevated
                    finished -> PapuSageMuted
                    else -> PapuCard
                },
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier
                    .width(96.dp)
                    .height(54.dp)
                    .clickable { onSelect(index) }
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 9.dp, vertical = 7.dp),
                    verticalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "${index + 1}",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (selected) PapuSageLight else PapuTextTertiary
                        )
                        Text(
                            text = "$done/${ex.targetSets}",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = if (finished) PapuSageLight else PapuTextSecondary
                        )
                    }
                    Text(
                        text = ex.exerciseName,
                        fontSize = 11.sp,
                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                        color = if (selected) PapuTextPrimary else PapuTextSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@Composable
private fun SetTableHeaderRow() {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 4.dp, vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text("#", fontSize = 12.sp, color = PapuTextTertiary, fontWeight = FontWeight.SemiBold, modifier = Modifier.width(34.dp))
        Text("KG", fontSize = 12.sp, color = PapuTextTertiary, fontWeight = FontWeight.SemiBold, textAlign = TextAlign.Center, modifier = Modifier.weight(1f))
        Text("REPS", fontSize = 12.sp, color = PapuTextTertiary, fontWeight = FontWeight.SemiBold, textAlign = TextAlign.Center, modifier = Modifier.weight(1f))
        Text("10RM", fontSize = 12.sp, color = PapuTextTertiary, fontWeight = FontWeight.SemiBold, textAlign = TextAlign.Center, modifier = Modifier.width(62.dp))
        Spacer(Modifier.width(56.dp))
    }
}

@Composable
private fun SetTableRow(
    row: PlannedSetRow,
    onTapWeight: () -> Unit,
    onTapReps: () -> Unit,
    onTapCheck: () -> Unit
) {
    val textColor = when {
        row.isActiveRow -> PapuTextPrimary
        row.completed -> PapuTextSecondary
        else -> PapuTextTertiary
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 4.dp, vertical = 3.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        // Columna # (con pequeño punto indicador en la fila activa)
        Row(
            modifier = Modifier.width(34.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = row.label,
                fontSize = 15.sp,
                fontWeight = if (row.isActiveRow) FontWeight.Bold else FontWeight.Medium,
                color = if (row.isWarmup) PapuOchre else textColor
            )
            if (row.isActiveRow) {
                Spacer(Modifier.width(4.dp))
                Box(
                    modifier = Modifier
                        .size(6.dp)
                        .clip(CircleShape)
                        .background(PapuSageLight)
                )
            }
        }

        // Columna KG
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .weight(1f)
                .padding(horizontal = 4.dp)
        ) {
            if (row.isActiveRow) {
                Surface(
                    color = PapuInputBg,
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(38.dp)
                        .clickable(onClick = onTapWeight)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text(
                            text = WorkoutMath.formatKg(row.weightKg),
                            fontSize = 15.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = PapuTextPrimary
                        )
                    }
                }
            } else {
                Text(
                    text = WorkoutMath.formatKg(row.weightKg),
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Medium,
                    color = textColor,
                    textAlign = TextAlign.Center,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(8.dp))
                        .clickable(enabled = !row.completed, onClick = onTapWeight)
                        .padding(vertical = 8.dp)
                )
            }
        }

        // Columna REPS
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .weight(1f)
                .padding(horizontal = 4.dp)
        ) {
            if (row.isActiveRow) {
                Surface(
                    color = PapuInputBg,
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(38.dp)
                        .clickable(onClick = onTapReps)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text(
                            text = row.reps.toString(),
                            fontSize = 15.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = PapuTextPrimary
                        )
                    }
                }
            } else {
                Text(
                    text = row.reps.toString(),
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Medium,
                    color = textColor,
                    textAlign = TextAlign.Center,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(8.dp))
                        .clickable(enabled = !row.completed, onClick = onTapReps)
                        .padding(vertical = 8.dp)
                )
            }
        }

        // Columna 10RM en vivo
        Text(
            text = row.estimated10RmKg?.let { WorkoutMath.formatKg(it) } ?: "—",
            fontSize = 14.sp,
            color = PapuTextSecondary,
            textAlign = TextAlign.Center,
            modifier = Modifier.width(62.dp)
        )

        // Columna acción ✓
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier.width(56.dp)
        ) {
            when {
                row.completed && row.synced -> {
                    Icon(
                        imageVector = Icons.Default.Check,
                        contentDescription = "Completada",
                        tint = PapuSageLight,
                        modifier = Modifier.size(20.dp)
                    )
                }

                row.completed && !row.synced -> {
                    Icon(
                        imageVector = Icons.Default.CloudQueue,
                        contentDescription = "Guardada offline",
                        tint = PapuOchre,
                        modifier = Modifier.size(19.dp)
                    )
                }

                row.isActiveRow -> {
                    Surface(
                        color = PapuSage,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .width(48.dp)
                            .height(36.dp)
                            .clickable(onClick = onTapCheck)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Default.Check,
                                contentDescription = "Guardar serie",
                                tint = Color.White,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }

                else -> {
                    Spacer(Modifier.size(20.dp))
                }
            }
        }
    }
}

@Composable
private fun PreviousSessionTableCard(
    dateIso: String?,
    dayName: String,
    sets: List<WorkoutSetDto>,
    onClick: () -> Unit
) {
    Surface(
        color = PapuCard,
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                val dateLabel = WorkoutMath.formatShortDate(dateIso)
                Text(
                    text = if (dateLabel.isNotBlank()) "$dateLabel · $dayName" else "Historial del ejercicio",
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Medium,
                    color = PapuTextSecondary
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = "Gráfica",
                        fontSize = 12.sp,
                        color = PapuSageLight,
                        fontWeight = FontWeight.Medium
                    )
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                        contentDescription = null,
                        tint = PapuSageLight,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }

            if (sets.isEmpty()) {
                Spacer(Modifier.height(8.dp))
                Text(
                    text = "Sin sesiones previas registradas todavía.",
                    fontSize = 13.sp,
                    color = PapuTextTertiary
                )
            } else {
                Spacer(Modifier.height(10.dp))
                Row(modifier = Modifier.fillMaxWidth()) {
                    Text("#", fontSize = 11.sp, color = PapuTextTertiary, modifier = Modifier.width(34.dp))
                    Text("KG", fontSize = 11.sp, color = PapuTextTertiary, textAlign = TextAlign.Center, modifier = Modifier.weight(1f))
                    Text("REPS", fontSize = 11.sp, color = PapuTextTertiary, textAlign = TextAlign.Center, modifier = Modifier.weight(1f))
                    Text("10RM", fontSize = 11.sp, color = PapuTextTertiary, textAlign = TextAlign.End, modifier = Modifier.width(64.dp))
                }
                Spacer(Modifier.height(6.dp))
                sets.forEach { s ->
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
                            color = PapuTextSecondary,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.weight(1f)
                        )
                        Text(
                            text = s.reps.toString(),
                            fontSize = 13.sp,
                            color = PapuTextSecondary,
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
}

@Composable
private fun RestTimerFooter(
    timer: RestTimerState,
    onStartManual: () -> Unit,
    onSub15: () -> Unit,
    onAdd15: () -> Unit,
    onSkip: () -> Unit
) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .fillMaxWidth()
            .background(PapuBg)
            .navigationBarsPadding()
            .padding(vertical = 12.dp, horizontal = 18.dp)
    ) {
        if (!timer.running) {
            Surface(
                color = PapuCard,
                shape = CircleShape,
                modifier = Modifier
                    .size(48.dp)
                    .clickable(onClick = onStartManual)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Default.Timer,
                        contentDescription = "Iniciar descanso",
                        tint = PapuTextSecondary,
                        modifier = Modifier.size(22.dp)
                    )
                }
            }
        } else {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Surface(
                    color = PapuCardElevated,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.clickable(onClick = onSub15)
                ) {
                    Text(
                        text = "-15s",
                        color = PapuTextSecondary,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
                    )
                }

                // Pill verde salvia del temporizador (igual a Alpha Progression)
                Surface(
                    color = PapuSage,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.clickable(onClick = onSkip)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 22.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Default.Timer,
                            contentDescription = "Saltar descanso",
                            tint = Color.White,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = WorkoutMath.formatTimer(timer.remainingSeconds),
                            color = Color.White,
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }

                Surface(
                    color = PapuCardElevated,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.clickable(onClick = onAdd15)
                ) {
                    Text(
                        text = "+15s",
                        color = PapuTextSecondary,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun FinishWorkoutDialog(
    onDismiss: () -> Unit,
    onConfirm: (String?) -> Unit
) {
    var notes by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = PapuCardElevated,
        title = { Text("¿Terminar sesión?", color = PapuTextPrimary, fontWeight = FontWeight.SemiBold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Se cerrará el entrenamiento y se sincronizarán tus series.",
                    style = MaterialTheme.typography.bodySmall,
                    color = PapuTextSecondary
                )
                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it.take(500) },
                    label = { Text("Notas (opcional)") },
                    maxLines = 3,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(notes.ifBlank { null }) },
                colors = ButtonDefaults.buttonColors(containerColor = PapuSage, contentColor = Color.White)
            ) {
                Text("Finalizar", fontWeight = FontWeight.SemiBold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancelar", color = PapuTextSecondary)
            }
        }
    )
}
