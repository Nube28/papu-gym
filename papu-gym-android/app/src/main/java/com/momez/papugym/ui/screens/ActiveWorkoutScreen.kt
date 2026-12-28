package com.momez.papugym.ui.screens

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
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
import com.momez.papugym.ui.components.ExerciseIcon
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
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch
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
    onAddWarmup: (Long) -> Unit,
    onAddExtraSet: (Long) -> Unit,
    onCompleteRow: (RoutineDayExerciseEntity, PlannedSetRow) -> Unit,
    onOpenExerciseHistory: (Long) -> Unit,
    onStartManualTimer: () -> Unit,
    onAdjustRestTimer: (Int) -> Unit,
    onSkipRestTimer: () -> Unit,
    onFinishWorkout: (String?) -> Unit
) {
    var showFinishDialog by remember { mutableStateOf(false) }
    var activePicker by remember { mutableStateOf<ActivePickerRequest?>(null) }

    val coroutineScope = rememberCoroutineScope()
    val stripListState = rememberLazyListState()
    val pageCount = state.exercises.size
    val pagerState = rememberPagerState(
        initialPage = state.selectedExerciseIndex.coerceIn(0, (pageCount - 1).coerceAtLeast(0)),
        pageCount = { pageCount }
    )

    // Sincronizar swipe del HorizontalPager -> ViewModel + carrusel superior
    LaunchedEffect(pagerState) {
        snapshotFlow { pagerState.currentPage }
            .distinctUntilChanged()
            .collect { page ->
                if (page != state.selectedExerciseIndex && page in state.exercises.indices) {
                    onSelectExercise(page)
                }
                if (page in state.exercises.indices) {
                    stripListState.animateScrollToItem(page)
                }
            }
    }

    // Sincronizar auto-avance (3/3) o selección del ViewModel -> HorizontalPager con slide natural (~360ms)
    LaunchedEffect(state.selectedExerciseIndex, pageCount) {
        if (pageCount > 0) {
            val target = state.selectedExerciseIndex.coerceIn(0, pageCount - 1)
            if (pagerState.currentPage != target) {
                pagerState.animateScrollToPage(
                    page = target,
                    animationSpec = tween(durationMillis = 360, easing = FastOutSlowInEasing)
                )
            }
            stripListState.animateScrollToItem(target)
        }
    }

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
                // Barra superior ultra compacta
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(44.dp)
                        .padding(horizontal = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(onClick = onBack, modifier = Modifier.size(38.dp)) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = "Volver",
                                tint = PapuTextPrimary,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        Text(
                            text = state.dayName,
                            fontSize = 16.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = PapuTextPrimary
                        )
                        if (state.pendingSyncCount > 0) {
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = "${state.pendingSyncCount} offline",
                                fontSize = 11.sp,
                                color = PapuOchre
                            )
                        }
                    }

                    Text(
                        text = "Terminar",
                        color = PapuCoral,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .clickable(enabled = !state.isFinishing) { showFinishDialog = true }
                            .padding(horizontal = 10.dp, vertical = 6.dp)
                    )
                }

                // Tira horizontal limpia de tus íconos dibujados + barrita fina debajo (sin tapar el ícono)
                LazyRow(
                    state = stripListState,
                    modifier = Modifier.fillMaxWidth(),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    itemsIndexed(state.exercises, key = { _, ex -> ex.id }) { index, ex ->
                        val selected = index == pagerState.currentPage
                        val done = state.doneWorkingByExerciseId[ex.exerciseId] ?: 0
                        val targetSets = ex.targetSets.coerceAtLeast(1)
                        val progressFraction = (done.toFloat() / targetSets.toFloat()).coerceIn(0f, 1f)
                        val finished = done >= targetSets

                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier
                                .width(52.dp)
                                .clickable {
                                    onSelectExercise(index)
                                    coroutineScope.launch {
                                        pagerState.animateScrollToPage(
                                            page = index,
                                            animationSpec = tween(durationMillis = 360, easing = FastOutSlowInEasing)
                                        )
                                    }
                                }
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(50.dp)
                                    .clip(RoundedCornerShape(11.dp))
                                    .border(
                                        width = if (selected) 1.5.dp else 0.dp,
                                        color = if (selected) PapuSageLight else Color.Transparent,
                                        shape = RoundedCornerShape(11.dp)
                                    )
                            ) {
                                ExerciseIcon(
                                    exerciseName = ex.exerciseName,
                                    isAssisted = ex.isAssisted,
                                    size = 50.dp,
                                    containerColor = when {
                                        selected -> PapuCardElevated
                                        finished -> PapuSageMuted
                                        else -> PapuCard
                                    }
                                )
                            }
                            Spacer(Modifier.height(4.dp))
                            Box(
                                modifier = Modifier
                                    .width(40.dp)
                                    .height(3.dp)
                                    .clip(RoundedCornerShape(2.dp))
                                    .background(PapuCardElevated)
                            ) {
                                if (progressFraction > 0f) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth(progressFraction)
                                            .height(3.dp)
                                            .clip(RoundedCornerShape(2.dp))
                                            .background(if (finished) PapuSageLight else PapuSage)
                                    )
                                }
                            }
                        }
                    }
                }

                if (state.feedbackMessage != null) {
                    Surface(
                        color = PapuOchreDark,
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 4.dp)
                    ) {
                        Text(
                            text = state.feedbackMessage,
                            color = PapuOchre,
                            fontSize = 12.sp,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                        )
                    }
                }

                // Cuerpo deslizable con un dedo (HorizontalPager) — vista compacta que cabe sin scroll
                if (pageCount > 0) {
                    HorizontalPager(
                        state = pagerState,
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                    ) { page ->
                        val exercise = state.exercises[page]
                        val rows = state.rowsByExerciseId[exercise.exerciseId].orEmpty()
                        val prevSets = state.previousSetsByExerciseId[exercise.exerciseId].orEmpty()
                        val prevDate = state.previousDateByExerciseId[exercise.exerciseId]

                        CompactExercisePage(
                            exercise = exercise,
                            dayName = state.dayName,
                            pageIndex = page,
                            totalPages = pageCount,
                            rows = rows,
                            previousDateIso = prevDate,
                            previousSets = prevSets,
                            onAddWarmup = { onAddWarmup(exercise.exerciseId) },
                            onAddExtraSet = { onAddExtraSet(exercise.exerciseId) },
                            onTapWeight = { row ->
                                if (!row.completed) {
                                    activePicker = ActivePickerRequest(
                                        row = row,
                                        mode = PickerMode.WEIGHT,
                                        allowNegative = exercise.isAssisted
                                    )
                                }
                            },
                            onTapReps = { row ->
                                if (!row.completed) {
                                    activePicker = ActivePickerRequest(
                                        row = row,
                                        mode = PickerMode.REPS,
                                        allowNegative = false
                                    )
                                }
                            },
                            onTapCheck = { row -> onCompleteRow(exercise, row) },
                            onOpenHistory = { onOpenExerciseHistory(exercise.exerciseId) }
                        )
                    }
                }
            }
        }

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
private fun CompactExercisePage(
    exercise: RoutineDayExerciseEntity,
    dayName: String,
    pageIndex: Int,
    totalPages: Int,
    rows: List<PlannedSetRow>,
    previousDateIso: String?,
    previousSets: List<WorkoutSetDto>,
    onAddWarmup: () -> Unit,
    onAddExtraSet: () -> Unit,
    onTapWeight: (PlannedSetRow) -> Unit,
    onTapReps: (PlannedSetRow) -> Unit,
    onTapCheck: (PlannedSetRow) -> Unit,
    onOpenHistory: () -> Unit
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        // Encabezado compacto: título + meta + botón Warm-up en 2 líneas
        item {
            Column(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = exercise.exerciseName,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold,
                        color = PapuSageLight,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = "${pageIndex + 1}/$totalPages",
                        fontSize = 12.sp,
                        color = PapuTextTertiary
                    )
                }
                Spacer(Modifier.height(4.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    val assisted = if (exercise.isAssisted) " · Asistido" else ""
                    Text(
                        text = "${exercise.muscleGroup} · ${exercise.targetSets}×${exercise.targetReps}$assisted",
                        fontSize = 12.sp,
                        color = PapuTextSecondary
                    )
                    Surface(
                        color = PapuCard,
                        shape = RoundedCornerShape(7.dp),
                        modifier = Modifier.clickable(onClick = onAddWarmup)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Default.Add,
                                contentDescription = null,
                                tint = PapuTextSecondary,
                                modifier = Modifier.size(13.dp)
                            )
                            Spacer(Modifier.width(3.dp))
                            Text(
                                text = "Warm-up",
                                fontSize = 11.sp,
                                color = PapuTextSecondary,
                                fontWeight = FontWeight.Medium
                            )
                        }
                    }
                }
            }
        }

        // Encabezado de tabla (# | KG | REPS | 10RM | ✓)
        item {
            SetTableHeaderRow()
        }

        // Filas compactas de series
        itemsIndexed(rows, key = { _, row -> row.rowKey }) { _, row ->
            SetTableRow(
                row = row,
                onTapWeight = { onTapWeight(row) },
                onTapReps = { onTapReps(row) },
                onTapCheck = { onTapCheck(row) }
            )
        }

        // Botón discreto + serie
        item {
            Text(
                text = "+ Agregar serie",
                color = PapuTextTertiary,
                fontSize = 12.sp,
                fontWeight = FontWeight.Medium,
                modifier = Modifier
                    .clip(RoundedCornerShape(6.dp))
                    .clickable(onClick = onAddExtraSet)
                    .padding(vertical = 3.dp, horizontal = 4.dp)
            )
        }

        // Bloque "Sesión anterior" compacto visible sin scrollear
        item {
            Spacer(Modifier.height(4.dp))
            PreviousSessionTableCard(
                dateIso = previousDateIso,
                dayName = dayName,
                sets = previousSets,
                onClick = onOpenHistory
            )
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
        Text("#", fontSize = 11.sp, color = PapuTextTertiary, fontWeight = FontWeight.SemiBold, modifier = Modifier.width(30.dp))
        Text("KG", fontSize = 11.sp, color = PapuTextTertiary, fontWeight = FontWeight.SemiBold, textAlign = TextAlign.Center, modifier = Modifier.weight(1f))
        Text("REPS", fontSize = 11.sp, color = PapuTextTertiary, fontWeight = FontWeight.SemiBold, textAlign = TextAlign.Center, modifier = Modifier.weight(1f))
        Text("10RM", fontSize = 11.sp, color = PapuTextTertiary, fontWeight = FontWeight.SemiBold, textAlign = TextAlign.Center, modifier = Modifier.width(56.dp))
        Spacer(Modifier.width(50.dp))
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
            .padding(horizontal = 4.dp, vertical = 1.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(
            modifier = Modifier.width(30.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = row.label,
                fontSize = 14.sp,
                fontWeight = if (row.isActiveRow) FontWeight.Bold else FontWeight.Medium,
                color = if (row.isWarmup) PapuOchre else textColor
            )
            if (row.isActiveRow) {
                Spacer(Modifier.width(3.dp))
                Box(
                    modifier = Modifier
                        .size(5.dp)
                        .clip(CircleShape)
                        .background(PapuSageLight)
                )
            }
        }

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
                        .height(34.dp)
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
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Medium,
                    color = textColor,
                    textAlign = TextAlign.Center,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(8.dp))
                        .clickable(enabled = !row.completed, onClick = onTapWeight)
                        .padding(vertical = 6.dp)
                )
            }
        }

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
                        .height(34.dp)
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
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Medium,
                    color = textColor,
                    textAlign = TextAlign.Center,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(8.dp))
                        .clickable(enabled = !row.completed, onClick = onTapReps)
                        .padding(vertical = 6.dp)
                )
            }
        }

        Text(
            text = row.estimated10RmKg?.let { WorkoutMath.formatKg(it) } ?: "—",
            fontSize = 13.sp,
            color = PapuTextSecondary,
            textAlign = TextAlign.Center,
            modifier = Modifier.width(56.dp)
        )

        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier.width(50.dp)
        ) {
            when {
                row.completed && row.synced -> {
                    Icon(
                        imageVector = Icons.Default.Check,
                        contentDescription = "Completada",
                        tint = PapuSageLight,
                        modifier = Modifier.size(18.dp)
                    )
                }

                row.completed && !row.synced -> {
                    Icon(
                        imageVector = Icons.Default.CloudQueue,
                        contentDescription = "Guardada offline",
                        tint = PapuOchre,
                        modifier = Modifier.size(18.dp)
                    )
                }

                row.isActiveRow -> {
                    Surface(
                        color = PapuSage,
                        shape = RoundedCornerShape(9.dp),
                        modifier = Modifier
                            .width(44.dp)
                            .height(34.dp)
                            .clickable(onClick = onTapCheck)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Default.Check,
                                contentDescription = "Guardar serie",
                                tint = Color.White,
                                modifier = Modifier.size(19.dp)
                            )
                        }
                    }
                }

                else -> {
                    Spacer(Modifier.size(18.dp))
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
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
    ) {
        Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                val dateLabel = WorkoutMath.formatShortDate(dateIso)
                Text(
                    text = if (dateLabel.isNotBlank()) "$dateLabel · $dayName" else "Sesión anterior",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium,
                    color = PapuTextSecondary
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = "Historial",
                        fontSize = 11.sp,
                        color = PapuSageLight,
                        fontWeight = FontWeight.Medium
                    )
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                        contentDescription = null,
                        tint = PapuSageLight,
                        modifier = Modifier.size(15.dp)
                    )
                }
            }

            if (sets.isEmpty()) {
                Spacer(Modifier.height(4.dp))
                Text(
                    text = "Sin sesiones previas registradas.",
                    fontSize = 12.sp,
                    color = PapuTextTertiary
                )
            } else {
                Spacer(Modifier.height(6.dp))
                Row(modifier = Modifier.fillMaxWidth()) {
                    Text("#", fontSize = 10.sp, color = PapuTextTertiary, modifier = Modifier.width(28.dp))
                    Text("KG", fontSize = 10.sp, color = PapuTextTertiary, textAlign = TextAlign.Center, modifier = Modifier.weight(1f))
                    Text("REPS", fontSize = 10.sp, color = PapuTextTertiary, textAlign = TextAlign.Center, modifier = Modifier.weight(1f))
                    Text("10RM", fontSize = 10.sp, color = PapuTextTertiary, textAlign = TextAlign.End, modifier = Modifier.width(56.dp))
                }
                Spacer(Modifier.height(3.dp))
                sets.forEach { s ->
                    val est = WorkoutMath.estimate10Rm(s.weightKg, s.reps)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 2.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = if (s.isWarmup) "W" else s.setNumber.toString(),
                            fontSize = 12.sp,
                            color = if (s.isWarmup) PapuOchre else PapuTextTertiary,
                            modifier = Modifier.width(28.dp)
                        )
                        Text(
                            text = WorkoutMath.formatKg(s.weightKg),
                            fontSize = 12.sp,
                            color = PapuTextSecondary,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.weight(1f)
                        )
                        Text(
                            text = s.reps.toString(),
                            fontSize = 12.sp,
                            color = PapuTextSecondary,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.weight(1f)
                        )
                        Text(
                            text = est?.let { WorkoutMath.formatKg(it) } ?: "—",
                            fontSize = 12.sp,
                            color = PapuTextSecondary,
                            textAlign = TextAlign.End,
                            modifier = Modifier.width(56.dp)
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
            .padding(vertical = 8.dp, horizontal = 16.dp)
    ) {
        if (!timer.running) {
            Surface(
                color = PapuCard,
                shape = CircleShape,
                modifier = Modifier
                    .size(44.dp)
                    .clickable(onClick = onStartManual)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Default.Timer,
                        contentDescription = "Iniciar descanso",
                        tint = PapuTextSecondary,
                        modifier = Modifier.size(20.dp)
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
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp)
                    )
                }

                Surface(
                    color = PapuSage,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.clickable(onClick = onSkip)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 20.dp, vertical = 9.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Default.Timer,
                            contentDescription = "Saltar descanso",
                            tint = Color.White,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(7.dp))
                        Text(
                            text = WorkoutMath.formatTimer(timer.remainingSeconds),
                            color = Color.White,
                            fontSize = 17.sp,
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
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp)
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
