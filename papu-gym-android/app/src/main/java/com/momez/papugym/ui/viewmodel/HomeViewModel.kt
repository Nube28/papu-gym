package com.momez.papugym.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.momez.papugym.data.local.RoutineDayEntity
import com.momez.papugym.data.local.RoutineDayExerciseEntity
import com.momez.papugym.data.local.SessionEntity
import com.momez.papugym.data.local.WorkoutSetEntity
import com.momez.papugym.data.remote.ServerConfigStore
import com.momez.papugym.data.repository.GymRepository
import com.momez.papugym.data.repository.SyncState
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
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
import java.time.temporal.ChronoUnit
import java.time.temporal.TemporalAdjusters

data class WeekDayCell(
    val date: LocalDate,
    val shortLabel: String,
    val dayOfMonth: Int,
    val isToday: Boolean,
    val trained: Boolean,
    val sessions: List<SessionEntity> = emptyList()
)

data class DayCardItem(
    val day: RoutineDayEntity,
    val exerciseCount: Int,
    val musclePreview: String,
    val lastDoneLabel: String?
)

data class RecentSessionItem(
    val session: SessionEntity,
    val dateLabel: String,
    val dayOfWeekLabel: String,
    val musclePreview: String
)

data class SessionDetailState(
    val session: SessionEntity,
    val isLoading: Boolean = true,
    val groupedSets: List<SessionExerciseGroup> = emptyList()
)

data class SessionExerciseGroup(
    val exerciseId: Long,
    val exerciseName: String,
    val isAssisted: Boolean,
    val sets: List<WorkoutSetEntity>
)

data class ServerWakeupState(
    val active: Boolean = false,
    val remainingSeconds: Int = 0,
    val totalSeconds: Int = DEFAULT_ESTIMATE_SECONDS,
    val readyToRetry: Boolean = false
) {
    companion object {
        const val DEFAULT_ESTIMATE_SECONDS = 90
    }
}

data class HomeUiState(
    val planName: String = "El papu plan",
    val weekCells: List<WeekDayCell> = emptyList(),
    val selectedCalendarDate: LocalDate? = null,
    val days: List<DayCardItem> = emptyList(),
    val recentSessions: List<RecentSessionItem> = emptyList(),
    val activeSession: SessionEntity? = null,
    val inspectingSession: SessionDetailState? = null,
    val pendingSyncCount: Int = 0,
    val isRefreshing: Boolean = false,
    val statusBanner: String? = null,
    val isOffline: Boolean = false,
    val wakeup: ServerWakeupState = ServerWakeupState(),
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
    private val wakeupState = MutableStateFlow(ServerWakeupState())
    private val selectedCalendarDate = MutableStateFlow<LocalDate?>(null)
    private val inspectingSession = MutableStateFlow<SessionDetailState?>(null)
    private val configRevision = MutableStateFlow(0)

    private var wakeupTimerJob: Job? = null
    private var healthPollJob: Job? = null
    private var latestExerciseCatalog: Map<Long, RoutineDayExerciseEntity> = emptyMap()

    private val dbFlow = combine(
        repository.observeActivePlan(),
        repository.observeDays(),
        repository.observeAllDayExercises(),
        repository.observeActiveSession(),
        repository.observeAllSessions()
    ) { plan, days, allExercises, activeSession, allSessions ->
        DbSnapshot(plan?.name, days, allExercises, activeSession, allSessions)
    }

    private val statusFlow = combine(
        isRefreshing,
        statusBanner,
        isOffline,
        wakeupState,
        configRevision
    ) { refreshing, banner, offline, wakeup, _ ->
        StatusSnapshot(refreshing, banner, offline, wakeup)
    }

    private val uiSelectionFlow = combine(
        selectedCalendarDate,
        inspectingSession,
        repository.observePendingSyncCount()
    ) { selDate, inspect, pending ->
        SelectionSnapshot(selDate, inspect, pending)
    }

    val uiState: StateFlow<HomeUiState> = combine(
        dbFlow,
        statusFlow,
        uiSelectionFlow
    ) { snap, st, sel ->
        val exercisesByDay = snap.allExercises.groupBy { it.routineDayId }
        latestExerciseCatalog = snap.allExercises.associateBy { it.exerciseId }

        val sessionsByDate = snap.allSessions
            .mapNotNull { s -> parseLocalDate(s.startedAtIso)?.let { it to s } }
            .groupBy({ it.first }, { it.second })

        val lastDateByDayId = mutableMapOf<Long, LocalDate>()
        for (s in snap.allSessions) {
            val dId = s.routineDayId ?: continue
            val d = parseLocalDate(s.startedAtIso) ?: continue
            val prev = lastDateByDayId[dId]
            if (prev == null || d.isAfter(prev)) {
                lastDateByDayId[dId] = d
            }
        }

        val today = LocalDate.now()
        val dayCards = snap.days.map { day ->
            val list = exercisesByDay[day.id].orEmpty()
            val muscles = list.map { it.muscleGroup }.distinct().take(3).joinToString(" · ")
            val lastDone = lastDateByDayId[day.id]?.let { formatRelativeDone(it, today) }
            DayCardItem(
                day = day,
                exerciseCount = list.size,
                musclePreview = muscles.ifBlank { "Sin ejercicios" },
                lastDoneLabel = lastDone
            )
        }

        val recent = snap.allSessions.take(6).map { s ->
            val localDate = parseLocalDate(s.startedAtIso)
            val muscles = s.routineDayId?.let { dId ->
                exercisesByDay[dId].orEmpty().map { it.muscleGroup }.distinct().take(2).joinToString(" · ")
            }.orEmpty()
            RecentSessionItem(
                session = s,
                dateLabel = localDate?.let { formatDateShort(it) } ?: "",
                dayOfWeekLabel = localDate?.let { spanishDayShort(it.dayOfWeek) } ?: "",
                musclePreview = muscles
            )
        }

        HomeUiState(
            planName = snap.planName ?: "El papu plan",
            weekCells = buildCurrentWeekCells(sessionsByDate),
            selectedCalendarDate = sel.selectedDate,
            days = dayCards,
            recentSessions = recent,
            activeSession = snap.activeSession,
            inspectingSession = sel.inspecting,
            pendingSyncCount = sel.pending,
            isRefreshing = st.refreshing,
            statusBanner = st.banner,
            isOffline = st.offline,
            wakeup = st.wakeup,
            currentBaseUrl = configStore.getBaseUrl(),
            currentApiKey = configStore.getApiKey()
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = HomeUiState(
            weekCells = buildCurrentWeekCells(emptyMap()),
            currentBaseUrl = configStore.getBaseUrl(),
            currentApiKey = configStore.getApiKey()
        )
    )

    init {
        refresh()
    }

    fun selectCalendarDate(date: LocalDate) {
        selectedCalendarDate.value = if (selectedCalendarDate.value == date) null else date
    }

    fun inspectSession(session: SessionEntity) {
        inspectingSession.value = SessionDetailState(session = session, isLoading = true)
        viewModelScope.launch {
            val sets = repository.getSessionSetsDetail(session.localId)
            val grouped = sets.groupBy { it.exerciseId }.map { (exId, list) ->
                val meta = latestExerciseCatalog[exId]
                SessionExerciseGroup(
                    exerciseId = exId,
                    exerciseName = meta?.exerciseName ?: "Ejercicio #$exId",
                    isAssisted = meta?.isAssisted ?: false,
                    sets = list.sortedBy { it.setNumber }
                )
            }
            inspectingSession.value = SessionDetailState(
                session = session.copy(totalSets = if (sets.isNotEmpty()) sets.size else session.totalSets),
                isLoading = false,
                groupedSets = grouped
            )
        }
    }

    fun dismissSessionInspection() {
        inspectingSession.value = null
    }

    fun refresh() {
        if (isRefreshing.value) return
        viewModelScope.launch {
            isRefreshing.value = true

            val slowStartDetector = launch {
                delay(3_500)
                if (isRefreshing.value && !wakeupState.value.active) {
                    startWakeupCountdown(ServerWakeupState.DEFAULT_ESTIMATE_SECONDS)
                }
            }

            val outcome = repository.refreshAll()
            slowStartDetector.cancel()
            isRefreshing.value = false

            when (outcome.state) {
                SyncState.ONLINE -> {
                    stopWakeupTracking()
                    isOffline.value = false
                    statusBanner.value = outcome.message
                }

                SyncState.WAKING_UP -> {
                    isOffline.value = false
                    statusBanner.value = null
                    if (!wakeupState.value.active || wakeupState.value.readyToRetry) {
                        startWakeupCountdown(75)
                    }
                    startHealthPolling()
                }

                SyncState.OFFLINE -> {
                    stopWakeupTracking()
                    isOffline.value = true
                    statusBanner.value = outcome.message
                }
            }
        }
    }

    fun retryAfterWakeup() {
        healthPollJob?.cancel()
        healthPollJob = null
        refresh()
    }

    fun saveServerConfig(baseUrl: String, apiKey: String) {
        stopWakeupTracking()
        configStore.save(baseUrl, apiKey)
        configRevision.value += 1
        refresh()
    }

    private fun startWakeupCountdown(seconds: Int) {
        wakeupTimerJob?.cancel()
        val total = seconds.coerceAtLeast(15)
        wakeupState.value = ServerWakeupState(
            active = true,
            remainingSeconds = total,
            totalSeconds = total,
            readyToRetry = false
        )
        wakeupTimerJob = viewModelScope.launch {
            var remaining = total
            while (remaining > 0 && wakeupState.value.active) {
                delay(1_000)
                remaining -= 1
                wakeupState.value = wakeupState.value.copy(
                    remainingSeconds = remaining,
                    readyToRetry = remaining <= 0
                )
            }
        }
    }

    private fun startHealthPolling() {
        if (healthPollJob?.isActive == true) return
        healthPollJob = viewModelScope.launch {
            while (wakeupState.value.active) {
                delay(8_000)
                if (!wakeupState.value.active) break
                if (repository.pingHealth()) {
                    stopWakeupTracking()
                    refresh()
                    break
                }
            }
        }
    }

    private fun stopWakeupTracking() {
        wakeupTimerJob?.cancel()
        wakeupTimerJob = null
        healthPollJob?.cancel()
        healthPollJob = null
        wakeupState.value = ServerWakeupState()
    }

    override fun onCleared() {
        stopWakeupTracking()
        super.onCleared()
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

    private fun formatRelativeDone(date: LocalDate, today: LocalDate): String {
        val diff = ChronoUnit.DAYS.between(date, today).toInt()
        val dow = spanishDayShort(date.dayOfWeek)
        return when {
            diff <= 0 -> "Hoy ($dow)"
            diff == 1 -> "Ayer ($dow)"
            diff < 7 -> "Hace $diff días ($dow)"
            else -> formatDateShort(date)
        }
    }

    private fun formatDateShort(date: LocalDate): String {
        val months = listOf("Ene", "Feb", "Mar", "Abr", "May", "Jun", "Jul", "Ago", "Sep", "Oct", "Nov", "Dic")
        return "${spanishDayShort(date.dayOfWeek)} ${date.dayOfMonth} ${months[date.monthValue - 1]}"
    }

    private fun spanishDayShort(dayOfWeek: DayOfWeek): String {
        return when (dayOfWeek) {
            DayOfWeek.MONDAY -> "Lun"
            DayOfWeek.TUESDAY -> "Mar"
            DayOfWeek.WEDNESDAY -> "Mié"
            DayOfWeek.THURSDAY -> "Jue"
            DayOfWeek.FRIDAY -> "Vie"
            DayOfWeek.SATURDAY -> "Sáb"
            DayOfWeek.SUNDAY -> "Dom"
        }
    }

    private fun buildCurrentWeekCells(sessionsByDate: Map<LocalDate, List<SessionEntity>>): List<WeekDayCell> {
        val today = LocalDate.now()
        val monday = today.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
        val labels = listOf("Lu", "Ma", "Mi", "Ju", "Vi", "Sa", "Do")
        return (0..6).map { offset ->
            val date = monday.plusDays(offset.toLong())
            val sessions = sessionsByDate[date].orEmpty()
            WeekDayCell(
                date = date,
                shortLabel = labels[offset],
                dayOfMonth = date.dayOfMonth,
                isToday = date == today,
                trained = sessions.isNotEmpty(),
                sessions = sessions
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

    private data class StatusSnapshot(
        val refreshing: Boolean,
        val banner: String?,
        val offline: Boolean,
        val wakeup: ServerWakeupState
    )

    private data class SelectionSnapshot(
        val selectedDate: LocalDate?,
        val inspecting: SessionDetailState?,
        val pending: Int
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
