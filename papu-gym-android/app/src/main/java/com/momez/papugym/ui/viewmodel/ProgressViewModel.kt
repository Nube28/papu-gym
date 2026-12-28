package com.momez.papugym.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.momez.papugym.data.remote.AnalyticsSetRowDto
import com.momez.papugym.data.repository.GymRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.OffsetDateTime
import java.time.ZoneId
import java.time.temporal.TemporalAdjusters

enum class ProgressPeriod(val label: String, val daysBack: Long?) {
    ONE_MONTH("1M", 30L),
    THREE_MONTHS("3M", 90L),
    ALL("Todo", null)
}

data class WeeklyBarPoint(
    val weekStart: LocalDate,
    val label: String,
    val workingSets: Int,
    val sessionsCount: Int
)

data class ExerciseOptionItem(
    val exerciseId: Long,
    val exerciseName: String,
    val isAssisted: Boolean,
    val totalSets: Int
)

data class ExerciseTrendPoint(
    val dateLabel: String,
    val value: Double
)

data class MuscleBreakdownItem(
    val muscleGroup: String,
    val workingSets: Int,
    val fraction: Float
)

data class ProgressUiState(
    val isLoading: Boolean = true,
    val errorMessage: String? = null,
    val period: ProgressPeriod = ProgressPeriod.ONE_MONTH,
    val totalSessions: Int = 0,
    val totalWorkingSets: Int = 0,
    val totalVolumeKg: Double = 0.0,
    val weeklyBars: List<WeeklyBarPoint> = emptyList(),
    val exerciseOptions: List<ExerciseOptionItem> = emptyList(),
    val selectedExerciseId: Long? = null,
    val selectedExerciseName: String = "",
    val selectedExerciseAssisted: Boolean = false,
    val selectedExerciseBest: Double? = null,
    val selectedExerciseDelta: Double? = null,
    val selectedExercisePoints: List<ExerciseTrendPoint> = emptyList(),
    val muscleBreakdown: List<MuscleBreakdownItem> = emptyList(),
    val allRowsForExport: List<AnalyticsSetRowDto> = emptyList()
)

class ProgressViewModel(
    private val repository: GymRepository
) : ViewModel() {

    private val rawRows = MutableStateFlow<List<AnalyticsSetRowDto>>(emptyList())
    private val isLoading = MutableStateFlow(true)
    private val errorMessage = MutableStateFlow<String?>(null)
    private val selectedPeriod = MutableStateFlow(ProgressPeriod.ONE_MONTH)
    private val selectedExerciseId = MutableStateFlow<Long?>(null)

    val uiState: StateFlow<ProgressUiState> = combine(
        rawRows,
        isLoading,
        errorMessage,
        selectedPeriod,
        selectedExerciseId
    ) { rows, loading, error, period, chosenExId ->
        buildState(rows, loading, error, period, chosenExId)
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = ProgressUiState()
    )

    init {
        refresh()
    }

    fun refresh() {
        viewModelScope.launch {
            isLoading.value = true
            errorMessage.value = null
            repository.getAnalyticsSets()
                .onSuccess { rows ->
                    rawRows.value = rows
                    isLoading.value = false
                }
                .onFailure { err ->
                    isLoading.value = false
                    errorMessage.value = "No se pudieron cargar datos (${err.localizedMessage ?: "sin conexión"})"
                }
        }
    }

    fun selectPeriod(period: ProgressPeriod) {
        selectedPeriod.value = period
    }

    fun selectExercise(exerciseId: Long) {
        selectedExerciseId.value = exerciseId
    }

    private fun buildState(
        allRows: List<AnalyticsSetRowDto>,
        loading: Boolean,
        error: String?,
        period: ProgressPeriod,
        chosenExId: Long?
    ): ProgressUiState {
        val cutoff = period.daysBack?.let { LocalDate.now().minusDays(it) }
        val filtered = allRows.filter { row ->
            if (cutoff == null) true
            else {
                val d = parseLocalDate(row.sessionDate)
                d == null || !d.isBefore(cutoff)
            }
        }

        val working = filtered.filter { !it.isWarmup }
        val totalSessions = filtered.map { it.sessionId }.distinct().size
        val totalWorkingSets = working.size
        val totalVolume = working.filter { it.weightKg > 0.0 }.sumOf { it.weightKg * it.reps }

        // Barras de series de trabajo por semana (últimas 8 semanas con datos)
        val byWeek = working
            .mapNotNull { row ->
                val d = parseLocalDate(row.sessionDate) ?: return@mapNotNull null
                val monday = d.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
                monday to row
            }
            .groupBy({ it.first }, { it.second })

        val weeklyBars = byWeek.entries
            .sortedBy { it.key }
            .takeLast(8)
            .map { (weekStart, weekRows) ->
                WeeklyBarPoint(
                    weekStart = weekStart,
                    label = formatDayMonth(weekStart),
                    workingSets = weekRows.size,
                    sessionsCount = weekRows.map { it.sessionId }.distinct().size
                )
            }

        // Opciones de ejercicios entrenados ordenados por cantidad de series
        val exerciseOptions = working
            .groupBy { it.exerciseId }
            .map { (exId, list) ->
                val sample = list.first()
                ExerciseOptionItem(
                    exerciseId = exId,
                    exerciseName = sample.exerciseName,
                    isAssisted = sample.isAssisted,
                    totalSets = list.size
                )
            }
            .sortedByDescending { it.totalSets }

        val activeExId = chosenExId?.takeIf { id -> exerciseOptions.any { it.exerciseId == id } }
            ?: exerciseOptions.firstOrNull()?.exerciseId

        val activeExMeta = exerciseOptions.find { it.exerciseId == activeExId }
        val exRows = if (activeExId != null) working.filter { it.exerciseId == activeExId } else emptyList()

        // Progresión cronológica por sesión del ejercicio elegido
        val points = exRows
            .groupBy { it.sessionId }
            .values
            .mapNotNull { sessionRows ->
                val date = parseLocalDate(sessionRows.first().sessionDate) ?: return@mapNotNull null
                val metric = if (activeExMeta?.isAssisted == true) {
                    sessionRows.maxOfOrNull { it.weightKg }
                } else {
                    sessionRows.mapNotNull { it.estimated10RmKg }.maxOrNull()
                        ?: sessionRows.maxOfOrNull { it.weightKg }
                }
                metric?.let { date to ExerciseTrendPoint(formatDayMonth(date), it) }
            }
            .sortedBy { it.first }
            .map { it.second }

        val bestVal = points.maxOfOrNull { it.value }
        val deltaVal = if (points.size >= 2) points.last().value - points.first().value else null

        // Distribución por grupo muscular
        val muscleCounts = working
            .groupBy { it.muscleGroup }
            .mapValues { it.value.size }
            .entries
            .sortedByDescending { it.value }
        val maxMuscle = muscleCounts.firstOrNull()?.value?.coerceAtLeast(1) ?: 1
        val muscleBreakdown = muscleCounts.map { (muscle, count) ->
            MuscleBreakdownItem(
                muscleGroup = muscle,
                workingSets = count,
                fraction = count.toFloat() / maxMuscle.toFloat()
            )
        }

        return ProgressUiState(
            isLoading = loading,
            errorMessage = error,
            period = period,
            totalSessions = totalSessions,
            totalWorkingSets = totalWorkingSets,
            totalVolumeKg = totalVolume,
            weeklyBars = weeklyBars,
            exerciseOptions = exerciseOptions,
            selectedExerciseId = activeExId,
            selectedExerciseName = activeExMeta?.exerciseName.orEmpty(),
            selectedExerciseAssisted = activeExMeta?.isAssisted ?: false,
            selectedExerciseBest = bestVal,
            selectedExerciseDelta = deltaVal,
            selectedExercisePoints = points,
            muscleBreakdown = muscleBreakdown,
            allRowsForExport = allRows
        )
    }

    private fun parseLocalDate(iso: String?): LocalDate? {
        if (iso.isNullOrBlank()) return null
        return try {
            OffsetDateTime.parse(iso).atZoneSameInstant(ZoneId.systemDefault()).toLocalDate()
        } catch (_: Exception) {
            null
        }
    }

    private fun formatDayMonth(date: LocalDate): String {
        val months = listOf("Ene", "Feb", "Mar", "Abr", "May", "Jun", "Jul", "Ago", "Sep", "Oct", "Nov", "Dic")
        return "${date.dayOfMonth} ${months[date.monthValue - 1]}"
    }

    class Factory(
        private val repository: GymRepository
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return ProgressViewModel(repository) as T
        }
    }
}
