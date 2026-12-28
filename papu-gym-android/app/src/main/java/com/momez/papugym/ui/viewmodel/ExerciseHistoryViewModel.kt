package com.momez.papugym.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.momez.papugym.data.remote.ExerciseHistoryDto
import com.momez.papugym.data.repository.GymRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

data class ExerciseHistoryUiState(
    val isLoading: Boolean = true,
    val history: ExerciseHistoryDto? = null,
    val errorMessage: String? = null
)

class ExerciseHistoryViewModel(
    private val exerciseId: Long,
    private val repository: GymRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(ExerciseHistoryUiState())
    val uiState: StateFlow<ExerciseHistoryUiState> = _uiState.asStateFlow()

    init {
        load()
    }

    fun load() {
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isLoading = true, errorMessage = null)
            val result = repository.getExerciseHistory(exerciseId, limit = 20)
            result.onSuccess { dto ->
                _uiState.value = ExerciseHistoryUiState(
                    isLoading = false,
                    history = dto,
                    errorMessage = null
                )
            }.onFailure { err ->
                _uiState.value = ExerciseHistoryUiState(
                    isLoading = false,
                    history = _uiState.value.history,
                    errorMessage = "No se pudo cargar el historial (${err.localizedMessage ?: "sin conexión"})"
                )
            }
        }
    }

    class Factory(
        private val exerciseId: Long,
        private val repository: GymRepository
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return ExerciseHistoryViewModel(exerciseId, repository) as T
        }
    }
}
