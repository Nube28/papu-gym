package com.momez.papugym.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CloudQueue
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.momez.papugym.data.local.ExerciseHistoryCacheEntity
import com.momez.papugym.data.local.RoutineDayExerciseEntity
import com.momez.papugym.data.local.SyncStatus
import com.momez.papugym.data.local.WorkoutSetEntity
import com.momez.papugym.ui.theme.PapuAmber
import com.momez.papugym.ui.theme.PapuAmberDark
import com.momez.papugym.ui.theme.PapuBg
import com.momez.papugym.ui.theme.PapuBlue
import com.momez.papugym.ui.theme.PapuCard
import com.momez.papugym.ui.theme.PapuCardElevated
import com.momez.papugym.ui.theme.PapuGreen
import com.momez.papugym.ui.theme.PapuGreenDark
import com.momez.papugym.ui.theme.PapuOutline
import com.momez.papugym.ui.theme.PapuRed
import com.momez.papugym.ui.theme.PapuTextPrimary
import com.momez.papugym.ui.theme.PapuTextSecondary
import com.momez.papugym.ui.viewmodel.ActiveWorkoutUiState
import com.momez.papugym.ui.viewmodel.RestTimerState
import com.momez.papugym.ui.viewmodel.SetDraft
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ActiveWorkoutScreen(
    state: ActiveWorkoutUiState,
    onBack: () -> Unit,
    onWeightChange: (Long, String) -> Unit,
    onAdjustWeight: (RoutineDayExerciseEntity, Double) -> Unit,
    onToggleSign: (RoutineDayExerciseEntity) -> Unit,
    onRepsChange: (Long, String) -> Unit,
    onAdjustReps: (Long, Int) -> Unit,
    onToggleWarmup: (Long) -> Unit,
    onLogSet: (RoutineDayExerciseEntity) -> Unit,
    onAdjustRestTimer: (Int) -> Unit,
    onSkipRestTimer: () -> Unit,
    onFinishWorkout: (String?) -> Unit
) {
    var showFinishDialog by remember { mutableStateOf(false) }

    Scaffold(
        containerColor = PapuBg,
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = state.dayName,
                            fontWeight = FontWeight.Bold,
                            color = PapuTextPrimary
                        )
                        if (state.pendingSyncCount > 0) {
                            Text(
                                text = "${state.pendingSyncCount} cambios offline",
                                style = MaterialTheme.typography.labelSmall,
                                color = PapuAmber
                            )
                        }
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Volver",
                            tint = PapuTextPrimary
                        )
                    }
                },
                actions = {
                    Button(
                        onClick = { showFinishDialog = true },
                        enabled = !state.isFinishing,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = PapuRed,
                            contentColor = Color.White
                        ),
                        shape = RoundedCornerShape(12.dp),
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
                        modifier = Modifier.padding(end = 8.dp)
                    ) {
                        Text("Terminar", fontWeight = FontWeight.Bold)
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = PapuBg)
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            // Temporizador de descanso persistente
            if (state.restTimer.running) {
                RestTimerBar(
                    timer = state.restTimer,
                    onSub15 = { onAdjustRestTimer(-15) },
                    onAdd15 = { onAdjustRestTimer(15) },
                    onSkip = onSkipRestTimer
                )
            }

            // Mensaje de error de validación
            if (state.feedbackMessage != null) {
                Surface(
                    color = PapuAmberDark,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 6.dp),
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Text(
                        text = state.feedbackMessage,
                        color = PapuAmber,
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                    )
                }
            }

            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                items(state.exercises, key = { it.id }) { ex ->
                    val logged = state.setsByExerciseId[ex.exerciseId].orEmpty()
                    val draft = state.drafts[ex.exerciseId] ?: SetDraft("20", "10", false)
                    val history = state.historyByExerciseId[ex.exerciseId]

                    WorkoutExerciseCard(
                        exercise = ex,
                        loggedSets = logged,
                        history = history,
                        draft = draft,
                        onWeightChange = { onWeightChange(ex.exerciseId, it) },
                        onAdjustWeight = { onAdjustWeight(ex, it) },
                        onToggleSign = { onToggleSign(ex) },
                        onRepsChange = { onRepsChange(ex.exerciseId, it) },
                        onAdjustReps = { onAdjustReps(ex.exerciseId, it) },
                        onToggleWarmup = { onToggleWarmup(ex.exerciseId) },
                        onLogSet = { onLogSet(ex) }
                    )
                }
            }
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
private fun RestTimerBar(
    timer: RestTimerState,
    onSub15: () -> Unit,
    onAdd15: () -> Unit,
    onSkip: () -> Unit
) {
    val progress = if (timer.totalSeconds > 0) {
        timer.remainingSeconds.toFloat() / timer.totalSeconds.toFloat()
    } else 0f

    Card(
        colors = CardDefaults.cardColors(containerColor = PapuGreenDark),
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 6.dp)
            .border(1.dp, PapuGreen.copy(alpha = 0.6f), RoundedCornerShape(16.dp))
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Default.Timer, contentDescription = null, tint = PapuGreen)
                    Spacer(Modifier.width(8.dp))
                    Column {
                        Text(
                            text = formatTimer(timer.remainingSeconds),
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.ExtraBold,
                            color = PapuGreen
                        )
                        Text(
                            text = timer.exerciseName,
                            style = MaterialTheme.typography.labelSmall,
                            color = PapuTextPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    OutlinedButton(
                        onClick = onSub15,
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                        shape = RoundedCornerShape(10.dp)
                    ) { Text("-15s", color = PapuTextPrimary) }
                    OutlinedButton(
                        onClick = onAdd15,
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                        shape = RoundedCornerShape(10.dp)
                    ) { Text("+15s", color = PapuTextPrimary) }
                    TextButton(onClick = onSkip) {
                        Text("Saltar", color = PapuGreen, fontWeight = FontWeight.Bold)
                    }
                }
            }
            Spacer(Modifier.height(8.dp))
            LinearProgressIndicator(
                progress = { progress.coerceIn(0f, 1f) },
                color = PapuGreen,
                trackColor = PapuCard,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(5.dp)
            )
        }
    }
}

@Composable
private fun WorkoutExerciseCard(
    exercise: RoutineDayExerciseEntity,
    loggedSets: List<WorkoutSetEntity>,
    history: ExerciseHistoryCacheEntity?,
    draft: SetDraft,
    onWeightChange: (String) -> Unit,
    onAdjustWeight: (Double) -> Unit,
    onToggleSign: () -> Unit,
    onRepsChange: (String) -> Unit,
    onAdjustReps: (Int) -> Unit,
    onToggleWarmup: () -> Unit,
    onLogSet: () -> Unit
) {
    val workingDone = loggedSets.count { !it.isWarmup }

    Card(
        colors = CardDefaults.cardColors(containerColor = PapuCard),
        shape = RoundedCornerShape(18.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            // Título + contador de series
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = exercise.exerciseName,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = PapuTextPrimary
                    )
                    Spacer(Modifier.height(2.dp))
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = "Meta ${exercise.targetSets} × ${exercise.targetReps} · ${exercise.defaultRestSeconds}s",
                            style = MaterialTheme.typography.labelMedium,
                            color = PapuTextSecondary
                        )
                        if (exercise.isAssisted) {
                            Surface(color = PapuAmberDark, shape = RoundedCornerShape(6.dp)) {
                                Text(
                                    text = "ASISTIDO (-kg)",
                                    color = PapuAmber,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                )
                            }
                        }
                    }
                }
                Surface(
                    color = if (workingDone >= exercise.targetSets) PapuGreenDark else PapuCardElevated,
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Text(
                        text = "$workingDone/${exercise.targetSets}",
                        color = if (workingDone >= exercise.targetSets) PapuGreen else PapuTextPrimary,
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                    )
                }
            }

            // Tarjeta referencia sesión anterior + 10RM
            if (history != null && history.summaryLine != "Sin historial previo") {
                Spacer(Modifier.height(10.dp))
                Surface(
                    color = PapuCardElevated,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "SESIÓN ANTERIOR",
                                style = MaterialTheme.typography.labelSmall,
                                color = PapuTextSecondary,
                                fontWeight = FontWeight.SemiBold
                            )
                            if (history.estimated10RmKg != null) {
                                Text(
                                    text = "10RM: ${String.format(Locale.US, "%.1f", history.estimated10RmKg)} kg",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = PapuGreen,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                        Spacer(Modifier.height(3.dp))
                        Text(
                            text = history.summaryLine,
                            style = MaterialTheme.typography.bodySmall,
                            color = PapuTextPrimary
                        )
                    }
                }
            }

            // Series ya registradas en esta sesión
            if (loggedSets.isNotEmpty()) {
                Spacer(Modifier.height(12.dp))
                loggedSets.forEach { set ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = if (set.isWarmup) "W" else "#${set.setNumber}",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = if (set.isWarmup) PapuAmber else PapuBlue,
                                modifier = Modifier.width(28.dp)
                            )
                            Text(
                                text = "${formatKg(set.weightKg)} kg  ×  ${set.reps} reps",
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = PapuTextPrimary
                            )
                        }
                        if (set.syncStatus == SyncStatus.SYNCED) {
                            Icon(
                                imageVector = Icons.Default.Check,
                                contentDescription = "Sincronizada",
                                tint = PapuGreen,
                                modifier = Modifier.size(18.dp)
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Default.CloudQueue,
                                contentDescription = "Pendiente offline",
                                tint = PapuAmber,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            }

            Spacer(Modifier.height(12.dp))
            HorizontalDivider(color = PapuOutline)
            Spacer(Modifier.height(12.dp))

            // Fila 1: Controles rápidos de KG (soporta negativos en asistidos)
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                QuickStepButton("-2.5") { onAdjustWeight(-2.5) }
                OutlinedTextField(
                    value = draft.weightText,
                    onValueChange = onWeightChange,
                    label = { Text("KG") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    textStyle = MaterialTheme.typography.bodyLarge.copy(
                        fontWeight = FontWeight.Bold,
                        textAlign = TextAlign.Center
                    ),
                    modifier = Modifier.weight(1f)
                )
                QuickStepButton("+2.5") { onAdjustWeight(2.5) }
                if (exercise.isAssisted) {
                    QuickStepButton("±") { onToggleSign() }
                }
            }

            Spacer(Modifier.height(10.dp))

            // Fila 2: REPS + Warmup + Check ✓
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                QuickStepButton("-1") { onAdjustReps(-1) }
                OutlinedTextField(
                    value = draft.repsText,
                    onValueChange = onRepsChange,
                    label = { Text("REPS") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    textStyle = MaterialTheme.typography.bodyLarge.copy(
                        fontWeight = FontWeight.Bold,
                        textAlign = TextAlign.Center
                    ),
                    modifier = Modifier.weight(1f)
                )
                QuickStepButton("+1") { onAdjustReps(1) }
                FilterChip(
                    selected = draft.isWarmup,
                    onClick = onToggleWarmup,
                    label = { Text("W", fontWeight = FontWeight.Bold) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = PapuAmberDark,
                        selectedLabelColor = PapuAmber
                    )
                )
                Button(
                    onClick = onLogSet,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = PapuGreen,
                        contentColor = Color.Black
                    ),
                    shape = RoundedCornerShape(14.dp),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp)
                ) {
                    Icon(Icons.Default.Check, contentDescription = "Registrar serie")
                }
            }
        }
    }
}

@Composable
private fun QuickStepButton(label: String, onClick: () -> Unit) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .height(48.dp)
            .background(PapuCardElevated, RoundedCornerShape(12.dp))
    ) {
        TextButton(
            onClick = onClick,
            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp)
        ) {
            Text(
                text = label,
                color = PapuTextPrimary,
                fontWeight = FontWeight.Bold,
                style = MaterialTheme.typography.labelLarge
            )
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
        title = { Text("¿Terminar sesión?", color = PapuTextPrimary, fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Se cerrará la sesión actual y se sincronizarán todas las series pendientes.",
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
                colors = ButtonDefaults.buttonColors(containerColor = PapuGreen, contentColor = Color.Black)
            ) {
                Text("Finalizar", fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancelar", color = PapuTextSecondary)
            }
        }
    )
}

private fun formatTimer(totalSeconds: Int): String {
    val safe = totalSeconds.coerceAtLeast(0)
    val min = safe / 60
    val sec = safe % 60
    return String.format(Locale.US, "%02d:%02d", min, sec)
}

private fun formatKg(weight: Double): String {
    return if (weight % 1.0 == 0.0) {
        weight.toInt().toString()
    } else {
        String.format(Locale.US, "%.1f", weight)
    }
}
