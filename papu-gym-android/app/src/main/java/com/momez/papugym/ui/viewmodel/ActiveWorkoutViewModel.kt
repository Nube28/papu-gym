package com.momez.papugym.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.momez.papugym.data.local.ExerciseHistoryCacheEntity
import com.momez.papugym.data.local.RoutineDayExerciseEntity
import com.momez.papugym.data.local.SyncStatus
import com.momez.papugym.data.local.WorkoutSetEntity
import com.momez.papugym.data.remote.WorkoutSetDto
import com.momez.papugym.data.repository.ActiveSessionSyncStatus
import com.momez.papugym.data.repository.GymRepository
import com.momez.papugym.util.RestTimerNotifier
import com.momez.papugym.util.WorkoutMath
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class PlannedSetRow(
    val rowKey: String,
    val label: String,
    val isWarmup: Boolean,
    val weightKg: Double,
    val reps: Int,
    val estimated10RmKg: Double?,
    val completed: Boolean,
    val synced: Boolean,
    val isActiveRow: Boolean
)

data class RestTimerState(
    val running: Boolean = false,
    val remainingSeconds: Int = 0,
    val totalSeconds: Int = 0,
    val exerciseName: String = ""
)

data class ActiveWorkoutUiState(
    val sessionLocalId: String,
    val dayId: Long,
    val dayName: String = "Sesión",
    val exercises: List<RoutineDayExerciseEntity> = emptyList(),
    val selectedExerciseIndex: Int = 0,
    val rowsForSelected: List<PlannedSetRow> = emptyList(),
    val doneWorkingByExerciseId: Map<Long, Int> = emptyMap(),
    val previousDateForSelected: String? = null,
    val previousSetsForSelected: List<WorkoutSetDto> = emptyList(),
    val pendingSyncCount: Int = 0,
    val restTimer: RestTimerState = RestTimerState(),
    val feedbackMessage: String? = null,
    val isFinishing: Boolean = false,
    val closedRemotely: Boolean = false
) {
    val selectedExercise: RoutineDayExerciseEntity?
        get() = exercises.getOrNull(selectedExerciseIndex)
}

class ActiveWorkoutViewModel(
    private val sessionLocalId: String,
    private val dayId: Long,
    private val repository: GymRepository,
    private val restTimerNotifier: RestTimerNotifier
) : ViewModel() {

    private val dayName = MutableStateFlow("Sesión")
    private val selectedIndex = MutableStateFlow(0)
    private val rowOverrides = MutableStateFlow<Map<String, Pair<Double, Int>>>(emptyMap())
    private val extraWorkingRowsByExercise = MutableStateFlow<Map<Long, Int>>(emptyMap())
    private val pendingWarmupsByExercise = MutableStateFlow<Map<Long, Int>>(emptyMap())
    private val restTimer = MutableStateFlow(RestTimerState())
    private val feedbackMessage = MutableStateFlow<String?>(null)
    private val isFinishing = MutableStateFlow(false)
    private val closedRemotely = MutableStateFlow(false)

    private var timerJob: Job? = null
    private var foregroundSyncJob: Job? = null

    private val dbFlow = combine(
        dayName,
        repository.observeExercisesForDay(dayId),
        repository.observeSetsForSession(sessionLocalId),
        repository.observeAllHistory(),
        repository.observePendingSyncCount()
    ) { name, exercises, sets, historyList, pending ->
        WorkoutDbSnapshot(name, exercises, sets, historyList, pending)
    }

    private val editFlow = combine(
        selectedIndex,
        rowOverrides,
        extraWorkingRowsByExercise,
        pendingWarmupsByExercise
    ) { idx, overrides, extraWorking, pendingWarmups ->
        EditSnapshot(idx, overrides, extraWorking, pendingWarmups)
    }

    private val flagsFlow = combine(
        restTimer,
        feedbackMessage,
        isFinishing,
        closedRemotely
    ) { timer, feedback, finishing, closed ->
        FlagsSnapshot(timer, feedback, finishing, closed)
    }

    val uiState: StateFlow<ActiveWorkoutUiState> = combine(
        dbFlow,
        editFlow,
        flagsFlow
    ) { db, edit, flags ->
        val safeIdx = if (db.exercises.isEmpty()) 0 else edit.selectedIndex.coerceIn(0, db.exercises.lastIndex)
        val setsByExercise = db.sets.groupBy { it.exerciseId }
        val historyByExercise = db.historyList.associateBy { it.exerciseId }
        val doneWorkingMap = db.exercises.associate { ex ->
            ex.exerciseId to setsByExercise[ex.exerciseId].orEmpty().count { !it.isWarmup }
        }

        val currentExercise = db.exercises.getOrNull(safeIdx)
        val cachedHistory = currentExercise?.let { historyByExercise[it.exerciseId] }
        val previousSets = cachedHistory?.let { repository.parseCachedSets(it.setsJson) }.orEmpty()

        val rows = if (currentExercise != null) {
            buildRowsForExercise(
                exercise = currentExercise,
                loggedSets = setsByExercise[currentExercise.exerciseId].orEmpty(),
                previousSets = previousSets,
                overrides = edit.overrides,
                extraWorkingRows = edit.extraWorking[currentExercise.exerciseId] ?: 0,
                pendingWarmups = edit.pendingWarmups[currentExercise.exerciseId] ?: 0
            )
        } else {
            emptyList()
        }

        ActiveWorkoutUiState(
            sessionLocalId = sessionLocalId,
            dayId = dayId,
            dayName = db.dayName,
            exercises = db.exercises,
            selectedExerciseIndex = safeIdx,
            rowsForSelected = rows,
            doneWorkingByExerciseId = doneWorkingMap,
            previousDateForSelected = cachedHistory?.lastSessionDateIso,
            previousSetsForSelected = previousSets,
            pendingSyncCount = db.pending,
            restTimer = flags.timer,
            feedbackMessage = flags.feedback,
            isFinishing = flags.finishing,
            closedRemotely = flags.closed
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = ActiveWorkoutUiState(sessionLocalId = sessionLocalId, dayId = dayId)
    )

    init {
        viewModelScope.launch {
            repository.getDayById(dayId)?.let { dayName.value = it.name }
            val session = repository.getSessionByLocalId(sessionLocalId)
            repository.refreshHistoryForDay(
                dayId = dayId,
                excludeRemoteSessionId = session?.remoteId
            )
        }
    }

    fun selectExercise(index: Int) {
        selectedIndex.value = index
        feedbackMessage.value = null
    }

    fun updateRowWeight(row: PlannedSetRow, newWeight: Double) {
        rowOverrides.update { current ->
            val prev = current[row.rowKey]
            val reps = prev?.second ?: row.reps
            current + (row.rowKey to (newWeight to reps))
        }
    }

    fun updateRowReps(row: PlannedSetRow, newReps: Int) {
        rowOverrides.update { current ->
            val prev = current[row.rowKey]
            val weight = prev?.first ?: row.weightKg
            current + (row.rowKey to (weight to newReps.coerceAtLeast(1)))
        }
    }

    fun addWarmupRow() {
        val exId = uiState.value.selectedExercise?.exerciseId ?: return
        pendingWarmupsByExercise.update { map ->
            map + (exId to ((map[exId] ?: 0) + 1))
        }
    }

    fun addExtraWorkingRow() {
        val exId = uiState.value.selectedExercise?.exerciseId ?: return
        extraWorkingRowsByExercise.update { map ->
            map + (exId to ((map[exId] ?: 0) + 1))
        }
    }

    fun completeRow(row: PlannedSetRow) {
        val exercise = uiState.value.selectedExercise ?: return
        if (row.completed) return

        viewModelScope.launch {
            val result = repository.recordSet(
                sessionLocalId = sessionLocalId,
                exerciseId = exercise.exerciseId,
                isAssisted = exercise.isAssisted,
                weightKg = row.weightKg,
                reps = row.reps,
                isWarmup = row.isWarmup
            )
            result.onSuccess {
                feedbackMessage.value = null
                if (row.isWarmup) {
                    pendingWarmupsByExercise.update { map ->
                        val rem = ((map[exercise.exerciseId] ?: 1) - 1).coerceAtLeast(0)
                        map + (exercise.exerciseId to rem)
                    }
                }
                if (!row.isWarmup && exercise.defaultRestSeconds > 0) {
                    startRestTimer(exercise.exerciseName, exercise.defaultRestSeconds)
                }
            }.onFailure { err ->
                feedbackMessage.value = err.message ?: "Error al registrar serie"
            }
        }
    }

    fun startRestTimer(exerciseName: String, seconds: Int) {
        timerJob?.cancel()
        val initial = seconds.coerceAtLeast(10)
        restTimer.value = RestTimerState(
            running = true,
            remainingSeconds = initial,
            totalSeconds = initial,
            exerciseName = exerciseName
        )
        timerJob = viewModelScope.launch {
            while (restTimer.value.running && restTimer.value.remainingSeconds > 0) {
                delay(1_000)
                val next = restTimer.value.remainingSeconds - 1
                if (next <= 0) {
                    val name = restTimer.value.exerciseName
                    restTimer.value = RestTimerState()
                    restTimerNotifier.notifyRestFinished(name)
                    break
                } else {
                    restTimer.update { it.copy(remainingSeconds = next) }
                }
            }
        }
    }

    fun startManualRestForSelected() {
        val ex = uiState.value.selectedExercise ?: return
        startRestTimer(ex.exerciseName, ex.defaultRestSeconds.coerceAtLeast(60))
    }

    fun adjustRestTimer(deltaSeconds: Int) {
        val current = restTimer.value
        if (!current.running) return
        val next = current.remainingSeconds + deltaSeconds
        if (next <= 0) {
            skipRestTimer()
        } else {
            restTimer.value = current.copy(
                remainingSeconds = next,
                totalSeconds = maxOf(current.totalSeconds, next)
            )
        }
    }

    fun skipRestTimer() {
        timerJob?.cancel()
        restTimer.value = RestTimerState()
    }

    fun startForegroundSync() {
        if (foregroundSyncJob?.isActive == true) return
        foregroundSyncJob = viewModelScope.launch {
            while (true) {
                if (!isFinishing.value && !closedRemotely.value) {
                    val status = repository.syncActiveSession(sessionLocalId)
                    if (status == ActiveSessionSyncStatus.CLOSED_REMOTELY) {
                        skipRestTimer()
                        closedRemotely.value = true
                        break
                    }
                }
                delay(8_000)
            }
        }
    }

    fun stopForegroundSync() {
        foregroundSyncJob?.cancel()
        foregroundSyncJob = null
    }

    fun finishWorkout(notes: String?, onFinished: () -> Unit) {
        if (isFinishing.value) return
        viewModelScope.launch {
            isFinishing.value = true
            stopForegroundSync()
            skipRestTimer()
            repository.finishSession(sessionLocalId, notes)
            isFinishing.value = false
            onFinished()
        }
    }

    private fun buildRowsForExercise(
        exercise: RoutineDayExerciseEntity,
        loggedSets: List<WorkoutSetEntity>,
        previousSets: List<WorkoutSetDto>,
        overrides: Map<String, Pair<Double, Int>>,
        extraWorkingRows: Int,
        pendingWarmups: Int
    ): List<PlannedSetRow> {
        val rows = mutableListOf<PlannedSetRow>()
        val loggedWarmups = loggedSets.filter { it.isWarmup }
        val loggedWorking = loggedSets.filter { !it.isWarmup }
        val previousWorking = previousSets.filter { !it.isWarmup }

        val defaultReps = parseTargetReps(exercise.targetReps)
        val fallbackWeight = loggedWorking.lastOrNull()?.weightKg
            ?: previousWorking.firstOrNull()?.weightKg
            ?: if (exercise.isAssisted) -20.0 else 20.0

        var activeAssigned = false

        // 1. Warm-ups completados
        loggedWarmups.forEachIndexed { idx, ws ->
            rows += PlannedSetRow(
                rowKey = "${exercise.exerciseId}_w_done_$idx",
                label = "W",
                isWarmup = true,
                weightKg = ws.weightKg,
                reps = ws.reps,
                estimated10RmKg = WorkoutMath.estimate10Rm(ws.weightKg, ws.reps),
                completed = true,
                synced = ws.syncStatus == SyncStatus.SYNCED,
                isActiveRow = false
            )
        }

        // 2. Warm-ups pendientes añadidos manualmente
        for (i in 0 until pendingWarmups) {
            val key = "${exercise.exerciseId}_w_pending_${loggedWarmups.size + i}"
            val defaultWarmupWeight = if (exercise.isAssisted) fallbackWeight else (fallbackWeight * 0.6)
            val roundedWarmup = ((defaultWarmupWeight / 2.5).toInt() * 2.5)
            val override = overrides[key]
            val w = override?.first ?: roundedWarmup
            val r = override?.second ?: 8
            val isActive = !activeAssigned
            activeAssigned = true
            rows += PlannedSetRow(
                rowKey = key,
                label = "W",
                isWarmup = true,
                weightKg = w,
                reps = r,
                estimated10RmKg = WorkoutMath.estimate10Rm(w, r),
                completed = false,
                synced = true,
                isActiveRow = isActive
            )
        }

        // 3. Series de trabajo completadas
        loggedWorking.forEachIndexed { idx, ws ->
            rows += PlannedSetRow(
                rowKey = "${exercise.exerciseId}_s_done_$idx",
                label = (idx + 1).toString(),
                isWarmup = false,
                weightKg = ws.weightKg,
                reps = ws.reps,
                estimated10RmKg = WorkoutMath.estimate10Rm(ws.weightKg, ws.reps),
                completed = true,
                synced = ws.syncStatus == SyncStatus.SYNCED,
                isActiveRow = false
            )
        }

        // 4. Series de trabajo planeadas restantes
        val totalPlannedWorking = maxOf(exercise.targetSets, loggedWorking.size) + extraWorkingRows
        for (slot in loggedWorking.size until totalPlannedWorking) {
            val key = "${exercise.exerciseId}_s_$slot"
            val prevSlot = previousWorking.getOrNull(slot) ?: previousWorking.lastOrNull()
            val lastDone = loggedWorking.lastOrNull()
            val suggestedWeight = lastDone?.weightKg ?: prevSlot?.weightKg ?: fallbackWeight
            val suggestedReps = lastDone?.reps ?: prevSlot?.reps ?: defaultReps
            val override = overrides[key]
            val w = override?.first ?: suggestedWeight
            val r = override?.second ?: suggestedReps
            val isActive = !activeAssigned
            activeAssigned = true
            rows += PlannedSetRow(
                rowKey = key,
                label = (slot + 1).toString(),
                isWarmup = false,
                weightKg = w,
                reps = r,
                estimated10RmKg = WorkoutMath.estimate10Rm(w, r),
                completed = false,
                synced = true,
                isActiveRow = isActive
            )
        }

        return rows
    }

    private fun parseTargetReps(targetReps: String): Int {
        val digits = targetReps.takeWhile { it.isDigit() }
        return digits.toIntOrNull()?.coerceAtLeast(1) ?: 10
    }

    override fun onCleared() {
        stopForegroundSync()
        timerJob?.cancel()
        super.onCleared()
    }

    private data class WorkoutDbSnapshot(
        val dayName: String,
        val exercises: List<RoutineDayExerciseEntity>,
        val sets: List<WorkoutSetEntity>,
        val historyList: List<ExerciseHistoryCacheEntity>,
        val pending: Int
    )

    private data class EditSnapshot(
        val selectedIndex: Int,
        val overrides: Map<String, Pair<Double, Int>>,
        val extraWorking: Map<Long, Int>,
        val pendingWarmups: Map<Long, Int>
    )

    private data class FlagsSnapshot(
        val timer: RestTimerState,
        val feedback: String?,
        val finishing: Boolean,
        val closed: Boolean
    )

    class Factory(
        private val sessionLocalId: String,
        private val dayId: Long,
        private val repository: GymRepository,
        private val restTimerNotifier: RestTimerNotifier
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return ActiveWorkoutViewModel(sessionLocalId, dayId, repository, restTimerNotifier) as T
        }
    }
}
