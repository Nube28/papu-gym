package com.momez.papugym.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.momez.papugym.data.local.RoutineDayEntity
import com.momez.papugym.data.local.RoutineDayExerciseEntity
import com.momez.papugym.data.local.SessionEntity
import com.momez.papugym.data.remote.ServerConfigStore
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

data class WeekDayCell(
    val date: LocalDate,
    val shortLabel: String,
    val dayOfMonth: Int,
    val isToday: Boolean,
    val trained: Boolean
)

data class DayCardItem(
    val day: RoutineDayEntity,
    val exerciseCount: Int,
    val musclePreview: String
)

data class HomeUiState(
    val planName: String = "El papu plan",
    val weekCells: List<WeekDayCell> = emptyList(),
    val days: List<DayCardItem> = emptyList(),
    val activeSession: SessionEntity? = null,
    val pendingSyncCount: Int = 0,
    val isRefreshing: Boolean = false,
    val statusBanner: String? = null,
    val isOffline: Boolean = false,
    val currentBaseUrl: String = "",
    val currentApiKey: String = ""
)

class HomeViewModel(
    private val repository: GymRepository,
    private val configStore: ServerConfigStore
) : ViewModel() {

    private val isRefreshing = MutableStateFlow(false)
    private val statusBanner = MutableStateFlow<String?>(null)
    private val isOffline = MutableStateFlow(false)
    private val configRevision = MutableStateFlow(0)

    private val dbFlow = combine(
        repository.observeActivePlan(),
        repository.observeDays(),
        repository.observeAllDayExercises(),
        repository.observeActiveSession(),
        repository.observeAllSessions()
    ) { plan, days, allExercises, activeSession, allSessions ->
        DbSnapshot(plan?.name, days, allExercises, activeSession, allSessions)
    }

    val uiState: StateFlow<HomeUiState> = combine(
        dbFlow,
        repository.observePendingSyncCount(),
        isRefreshing,
        statusBanner,
        isOffline
    ) { snap, pendingCount, refreshing, banner, offline ->
        val exercisesByDay = snap.allExercises.groupBy { it.routineDayId }
        val dayCards = snap.days.map { day ->
            val list = exercisesByDay[day.id].orEmpty()
            val muscles = list.map { it.muscleGroup }.distinct().take(3).joinToString(" · ")
            DayCardItem(
                day = day,
                exerciseCount = list.size,
                musclePreview = muscles.ifBlank { "Sin ejercicios" }
            )
        }

        val trainedDates = snap.allSessions.mapNotNull { parseLocalDate(it.startedAtIso) }.toSet()
        HomeUiState(
            planName = snap.planName ?: "El papu plan",
            weekCells = buildCurrentWeekCells(trainedDates),
            days = dayCards,
            activeSession = snap.activeSession,
            pendingSyncCount = pendingCount,
            isRefreshing = refreshing,
            statusBanner = banner,
            isOffline = offline,
            currentBaseUrl = configStore.getBaseUrl(),
            currentApiKey = configStore.getApiKey()
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = HomeUiState(
            weekCells = buildCurrentWeekCells(emptySet()),
            currentBaseUrl = configStore.getBaseUrl(),
            currentApiKey = configStore.getApiKey()
        )
    )

    init {
        refresh()
    }

    fun refresh() {
        if (isRefreshing.value) return
        viewModelScope.launch {
            isRefreshing.value = true
            val outcome = repository.refreshAll()
            isOffline.value = !outcome.online
            statusBanner.value = outcome.message
            isRefreshing.value = false
        }
    }

    fun saveServerConfig(baseUrl: String, apiKey: String) {
        configStore.save(baseUrl, apiKey)
        configRevision.value += 1
        refresh()
    }

    private fun parseLocalDate(iso: String): LocalDate? {
        return try {
            OffsetDateTime.parse(iso)
                .atZoneSameInstant(ZoneId.systemDefault())
                .toLocalDate()
        } catch (_: Exception) {
            null
        }
    }

    private fun buildCurrentWeekCells(trainedDates: Set<LocalDate>): List<WeekDayCell> {
        val today = LocalDate.now()
        val monday = today.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
        val labels = listOf("L", "M", "X", "J", "V", "S", "D")
        return (0..6).map { offset ->
            val date = monday.plusDays(offset.toLong())
            WeekDayCell(
                date = date,
                shortLabel = labels[offset],
                dayOfMonth = date.dayOfMonth,
                isToday = date == today,
                trained = trainedDates.contains(date)
            )
        }
    }

    private data class DbSnapshot(
        val planName: String?,
        val days: List<RoutineDayEntity>,
        val allExercises: List<RoutineDayExerciseEntity>,
        val activeSession: SessionEntity?,
        val allSessions: List<SessionEntity>
    )

    class Factory(
        private val repository: GymRepository,
        private val configStore: ServerConfigStore
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return HomeViewModel(repository, configStore) as T
        }
    }
}
