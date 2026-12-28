package com.momez.papugym.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.momez.papugym.data.local.ExerciseHistoryCacheEntity
import com.momez.papugym.data.local.RoutineDayExerciseEntity
import com.momez.papugym.data.local.SessionEntity
import com.momez.papugym.data.repository.GymRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class DayDetailUiState(
    val dayId: Long,
    val dayName: String = "Entrenamiento",
    val exercises: List<RoutineDayExerciseEntity> = emptyList(),
    val historyByExerciseId: Map<Long, ExerciseHistoryCacheEntity> = emptyMap(),
    val activeSessionForThisDay: SessionEntity? = null,
    val isStarting: Boolean = false
)

class DayDetailViewModel(
    private val dayId: Long,
    private val repository: GymRepository
) : ViewModel() {

    private val dayName = MutableStateFlow("Entrenamiento")
    private val isStarting = MutableStateFlow(false)

    val uiState: StateFlow<DayDetailUiState> = combine(
        dayName,
        repository.observeExercisesForDay(dayId),
        repository.observeAllHistory(),
        repository.observeActiveSession(),
        isStarting
    ) { name, exercises, historyList, activeSession, starting ->
        DayDetailUiState(
            dayId = dayId,
            dayName = name,
            exercises = exercises,
            historyByExerciseId = historyList.associateBy { it.exerciseId },
            activeSessionForThisDay = activeSession?.takeIf { it.routineDayId == dayId },
            isStarting = starting
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = DayDetailUiState(dayId = dayId)
    )

    init {
        viewModelScope.launch {
            repository.getDayById(dayId)?.let { dayName.value = it.name }
            repository.refreshHistoryForDay(dayId = dayId, excludeRemoteSessionId = null)
        }
    }

    fun startOrResume(onReady: (sessionLocalId: String, dayId: Long) -> Unit) {
        if (isStarting.value) return
        viewModelScope.launch {
            isStarting.value = true
            val session = repository.startOrResumeSession(dayId)
            isStarting.value = false
            onReady(session.localId, dayId)
        }
    }

    class Factory(
        private val dayId: Long,
        private val repository: GymRepository
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return DayDetailViewModel(dayId, repository) as T
        }
    }
}
