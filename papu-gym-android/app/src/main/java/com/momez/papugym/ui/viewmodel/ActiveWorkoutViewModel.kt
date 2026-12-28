package com.momez.papugym.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.momez.papugym.data.local.ExerciseHistoryCacheEntity
import com.momez.papugym.data.local.RoutineDayExerciseEntity
import com.momez.papugym.data.local.WorkoutSetEntity
import com.momez.papugym.data.repository.ActiveSessionSyncStatus
import com.momez.papugym.data.repository.GymRepository
import com.momez.papugym.util.RestTimerNotifier
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.Locale
import kotlin.math.roundToInt

data class SetDraft(
    val weightText: String,
    val repsText: String,
    val isWarmup: Boolean = false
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
    val setsByExerciseId: Map<Long, List<WorkoutSetEntity>> = emptyMap(),
    val historyByExerciseId: Map<Long, ExerciseHistoryCacheEntity> = emptyMap(),
    val drafts: Map<Long, SetDraft> = emptyMap(),
    val pendingSyncCount: Int = 0,
    val restTimer: RestTimerState = RestTimerState(),
    val feedbackMessage: String? = null,
    val isFinishing: Boolean = false,
    val closedRemotely: Boolean = false
)

class ActiveWorkoutViewModel(
    private val sessionLocalId: String,
    private val dayId: Long,
    private val repository: GymRepository,
    private val restTimerNotifier: RestTimerNotifier
) : ViewModel() {

    private val dayName = MutableStateFlow("Sesión")
    private val drafts = MutableStateFlow<Map<Long, SetDraft>>(emptyMap())
    private val restTimer = MutableStateFlow(RestTimerState())
    private val feedbackMessage = MutableStateFlow<String?>(null)
    private val isFinishing = MutableStateFlow(false)
    private val closedRemotely = MutableStateFlow(false)

    private var timerJob: Job? = null
    private var foregroundSyncJob: Job? = null

    private val dataFlow = combine(
        dayName,
        repository.observeExercisesForDay(dayId),
        repository.observeSetsForSession(sessionLocalId),
        repository.observeAllHistory(),
        repository.observePendingSyncCount()
    ) { name, exercises, sets, historyList, pending ->
        WorkoutDbSnapshot(name, exercises, sets, historyList, pending)
    }

    private val uiFlagsFlow = combine(
        feedbackMessage,
        isFinishing,
        closedRemotely
    ) { feedback, finishing, closed ->
        UiFlags(feedback, finishing, closed)
    }

    val uiState: StateFlow<ActiveWorkoutUiState> = combine(
        dataFlow,
        drafts,
        restTimer,
        uiFlagsFlow
    ) { snap, currentDrafts, timer, flags ->
        val setsMap = snap.sets.groupBy { it.exerciseId }
        val historyMap = snap.historyList.associateBy { it.exerciseId }

        val resolvedDrafts = snap.exercises.associate { ex ->
            val existing = currentDrafts[ex.exerciseId]
            val draft = existing ?: defaultDraftFor(ex, setsMap[ex.exerciseId].orEmpty())
            ex.exerciseId to draft
        }

        ActiveWorkoutUiState(
            sessionLocalId = sessionLocalId,
            dayId = dayId,
            dayName = snap.dayName,
            exercises = snap.exercises,
            setsByExerciseId = setsMap,
            historyByExerciseId = historyMap,
            drafts = resolvedDrafts,
            pendingSyncCount = snap.pending,
            restTimer = timer,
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

    fun updateWeightText(exerciseId: Long, text: String) {
        val cleaned = text.filter { it.isDigit() || it == '.' || it == '-' }
        updateDraft(exerciseId) { it.copy(weightText = cleaned) }
    }

    fun adjustWeight(exercise: RoutineDayExerciseEntity, delta: Double) {
        updateDraft(exercise.exerciseId) { draft ->
            val current = draft.weightText.toDoubleOrNull() ?: if (exercise.isAssisted) -20.0 else 20.0
            var next = ((current + delta) * 10.0).roundToInt() / 10.0
            if (!exercise.isAssisted && next < 0.0) {
                next = 0.0
            }
            next = next.coerceIn(-999.9, 999.9)
            draft.copy(weightText = formatWeightInput(next))
        }
    }

    fun toggleWeightSign(exercise: RoutineDayExerciseEntity) {
        if (!exercise.isAssisted) return
        updateDraft(exercise.exerciseId) { draft ->
            val current = draft.weightText.toDoubleOrNull() ?: 20.0
            val flipped = if (current == 0.0) -20.0 else -current
            draft.copy(weightText = formatWeightInput(flipped))
        }
    }

    fun updateRepsText(exerciseId: Long, text: String) {
        val cleaned = text.filter { it.isDigit() }.take(3)
        updateDraft(exerciseId) { it.copy(repsText = cleaned) }
    }

    fun adjustReps(exerciseId: Long, delta: Int) {
        updateDraft(exerciseId) { draft ->
            val current = draft.repsText.toIntOrNull() ?: 10
            val next = (current + delta).coerceIn(1, 200)
            draft.copy(repsText = next.toString())
        }
    }

    fun toggleWarmup(exerciseId: Long) {
        updateDraft(exerciseId) { it.copy(isWarmup = !it.isWarmup) }
    }

    fun logSet(exercise: RoutineDayExerciseEntity) {
        val draft = uiState.value.drafts[exercise.exerciseId] ?: return
        val weight = draft.weightText.toDoubleOrNull()
        val reps = draft.repsText.toIntOrNull()

        if (weight == null) {
            feedbackMessage.value = "Ingresa un peso válido en kg"
            return
        }
        if (reps == null || reps < 1) {
            feedbackMessage.value = "Ingresa repeticiones válidas (>= 1)"
            return
        }

        viewModelScope.launch {
            val result = repository.recordSet(
                sessionLocalId = sessionLocalId,
                exerciseId = exercise.exerciseId,
                isAssisted = exercise.isAssisted,
                weightKg = weight,
                reps = reps,
                isWarmup = draft.isWarmup
            )
            result.onSuccess {
                feedbackMessage.value = null
                updateDraft(exercise.exerciseId) { it.copy(isWarmup = false) }
                if (!draft.isWarmup && exercise.defaultRestSeconds > 0) {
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

    fun clearFeedback() {
        feedbackMessage.value = null
    }

    private fun updateDraft(exerciseId: Long, transform: (SetDraft) -> SetDraft) {
        val currentMap = uiState.value.drafts
        val base = currentMap[exerciseId] ?: SetDraft("20", "10", false)
        drafts.update { it + (exerciseId to transform(base)) }
    }

    private fun defaultDraftFor(
        exercise: RoutineDayExerciseEntity,
        loggedSets: List<WorkoutSetEntity>
    ): SetDraft {
        val last = loggedSets.lastOrNull()
        val weight = last?.weightKg ?: if (exercise.isAssisted) -20.0 else 20.0
        val reps = last?.reps ?: parseTargetReps(exercise.targetReps)
        return SetDraft(
            weightText = formatWeightInput(weight),
            repsText = reps.toString(),
            isWarmup = false
        )
    }

    private fun parseTargetReps(targetReps: String): Int {
        val digits = targetReps.takeWhile { it.isDigit() }
        return digits.toIntOrNull()?.coerceAtLeast(1) ?: 10
    }

    private fun formatWeightInput(value: Double): String {
        return if (value % 1.0 == 0.0) {
            value.toInt().toString()
        } else {
            String.format(Locale.US, "%.1f", value)
        }
    }

    override fun onCleared() {
        stopForegroundSync()
        timerJob?.cancel()
        super.onCleared()
    }

    private data class UiFlags(
        val feedback: String?,
        val finishing: Boolean,
        val closed: Boolean
    )

    private data class WorkoutDbSnapshot(
        val dayName: String,
        val exercises: List<RoutineDayExerciseEntity>,
        val sets: List<WorkoutSetEntity>,
        val historyList: List<ExerciseHistoryCacheEntity>,
        val pending: Int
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
