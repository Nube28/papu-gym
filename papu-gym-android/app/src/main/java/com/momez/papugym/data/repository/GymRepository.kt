package com.momez.papugym.data.repository

import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import com.momez.papugym.data.local.ExerciseHistoryCacheEntity
import com.momez.papugym.data.local.GymDao
import com.momez.papugym.data.local.RoutineDayEntity
import com.momez.papugym.data.local.RoutineDayExerciseEntity
import com.momez.papugym.data.local.RoutinePlanEntity
import com.momez.papugym.data.local.SessionEntity
import com.momez.papugym.data.local.SyncStatus
import com.momez.papugym.data.local.WorkoutSetEntity
import com.momez.papugym.data.remote.AnalyticsSetRowDto
import com.momez.papugym.data.remote.CreateSessionRequestDto
import com.momez.papugym.data.remote.CreateWorkoutSetRequestDto
import com.momez.papugym.data.remote.ExerciseHistoryDto
import com.momez.papugym.data.remote.FinishSessionRequestDto
import com.momez.papugym.data.remote.PapuGymApi
import com.momez.papugym.data.remote.WorkoutSetDto
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext
import retrofit2.HttpException
import java.net.ConnectException
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import java.time.LocalDate
import java.time.OffsetDateTime
import java.time.ZoneOffset
import java.util.Locale
import java.util.UUID

enum class SyncState {
    ONLINE,
    WAKING_UP,
    OFFLINE
}

enum class ActiveSessionSyncStatus {
    UPDATED,
    NO_CHANGE,
    CLOSED_REMOTELY,
    OFFLINE
}

data class SyncOutcome(
    val online: Boolean,
    val state: SyncState = if (online) SyncState.ONLINE else SyncState.OFFLINE,
    val message: String? = null
)

class GymRepository(
    private val dao: GymDao,
    private val api: PapuGymApi
) {
    private val gson = Gson()

    fun observeActivePlan(): Flow<RoutinePlanEntity?> = dao.observeActivePlan()
    fun observeDays(): Flow<List<RoutineDayEntity>> = dao.observeDays()
    fun observeAllDayExercises(): Flow<List<RoutineDayExerciseEntity>> = dao.observeAllDayExercises()
    fun observeExercisesForDay(dayId: Long): Flow<List<RoutineDayExerciseEntity>> = dao.observeExercisesForDay(dayId)
    fun observeActiveSession(): Flow<SessionEntity?> = dao.observeActiveSession()
    fun observeAllSessions(): Flow<List<SessionEntity>> = dao.observeAllSessions()
    fun observeSetsForSession(sessionLocalId: String): Flow<List<WorkoutSetEntity>> = dao.observeSetsForSession(sessionLocalId)
    fun observePendingSyncCount(): Flow<Int> = dao.observePendingSyncCount()
    fun observeAllHistory(): Flow<List<ExerciseHistoryCacheEntity>> = dao.observeAllHistory()

    suspend fun getDayById(dayId: Long): RoutineDayEntity? = withContext(Dispatchers.IO) {
        dao.getDayById(dayId)
    }

    suspend fun getSessionByLocalId(localId: String): SessionEntity? = withContext(Dispatchers.IO) {
        dao.getSessionByLocalId(localId)
    }

    suspend fun pingHealth(): Boolean = withContext(Dispatchers.IO) {
        try {
            api.checkHealth().isSuccessful
        } catch (_: Exception) {
            false
        }
    }

    /**
     * Sincroniza primero la cola pendiente local (offline -> servidor) y luego descarga
     * plan activo, historial reciente y sesión abierta (incluyendo series hechas desde el reloj).
     */
    suspend fun refreshAll(): SyncOutcome = withContext(Dispatchers.IO) {
        val pendingOk = syncPendingInternal()
        try {
            val plan = api.getActivePlan()
            val planEntity = RoutinePlanEntity(id = plan.id, name = plan.name)
            val dayEntities = plan.days.map { day ->
                RoutineDayEntity(
                    id = day.id,
                    planId = plan.id,
                    name = day.name,
                    dayOrder = day.dayOrder
                )
            }
            val exerciseEntities = plan.days.flatMap { day ->
                day.exercises.map { ex ->
                    RoutineDayExerciseEntity(
                        id = ex.id,
                        routineDayId = day.id,
                        exerciseId = ex.exerciseId,
                        exerciseName = ex.exerciseName,
                        muscleGroup = ex.muscleGroup,
                        isAssisted = ex.isAssisted,
                        targetSets = ex.targetSets,
                        targetReps = ex.targetReps,
                        defaultRestSeconds = ex.defaultRestSeconds,
                        displayOrder = ex.displayOrder
                    )
                }
            }
            dao.replacePlanCatalog(planEntity, dayEntities, exerciseEntities)

            val today = LocalDate.now(ZoneOffset.UTC)
            val from = today.minusDays(45).toString()
            val to = today.plusDays(1).toString()
            val recentSessions = api.listSessions(from = from, to = to)
            for (summary in recentSessions) {
                val existing = dao.getSessionByRemoteId(summary.id)
                if (existing == null) {
                    dao.upsertSession(
                        SessionEntity(
                            localId = "remote-${summary.id}",
                            remoteId = summary.id,
                            routineDayId = summary.routineDayId,
                            routineDayName = summary.routineDayName,
                            startedAtIso = summary.startedAt,
                            finishedAtIso = summary.finishedAt,
                            notes = summary.notes,
                            totalSets = summary.totalSets,
                            syncStatus = SyncStatus.SYNCED
                        )
                    )
                } else if (existing.syncStatus == SyncStatus.SYNCED) {
                    dao.upsertSession(
                        existing.copy(
                            finishedAtIso = summary.finishedAt,
                            notes = summary.notes,
                            totalSets = summary.totalSets,
                            routineDayName = summary.routineDayName ?: existing.routineDayName
                        )
                    )
                }
            }

            // Sincronizar sesión activa del servidor (por ejemplo iniciada en el Huawei Watch GT 5)
            val activeResponse = api.getActiveSession()
            if (activeResponse.isSuccessful && activeResponse.code() == 200) {
                val remoteActive = activeResponse.body()
                if (remoteActive != null) {
                    val existing = dao.getSessionByRemoteId(remoteActive.id)
                    val localId = existing?.localId ?: "remote-${remoteActive.id}"
                    dao.upsertSession(
                        SessionEntity(
                            localId = localId,
                            remoteId = remoteActive.id,
                            routineDayId = remoteActive.routineDayId,
                            routineDayName = remoteActive.routineDayName,
                            startedAtIso = remoteActive.startedAt,
                            finishedAtIso = remoteActive.finishedAt,
                            notes = remoteActive.notes,
                            totalSets = remoteActive.sets.size,
                            syncStatus = SyncStatus.SYNCED
                        )
                    )
                    for (remoteSet in remoteActive.sets) {
                        val existingSet = dao.getSetByRemoteId(remoteSet.id)
                        if (existingSet == null) {
                            dao.upsertSet(
                                WorkoutSetEntity(
                                    localId = "remote-set-${remoteSet.id}",
                                    remoteId = remoteSet.id,
                                    sessionLocalId = localId,
                                    exerciseId = remoteSet.exerciseId,
                                    setNumber = remoteSet.setNumber,
                                    weightKg = remoteSet.weightKg,
                                    reps = remoteSet.reps,
                                    isWarmup = remoteSet.isWarmup,
                                    completedAtIso = remoteSet.completedAt,
                                    syncStatus = SyncStatus.SYNCED
                                )
                            )
                        }
                    }
                }
            }

            SyncOutcome(
                online = true,
                state = SyncState.ONLINE,
                message = if (pendingOk) null else "Sincronizado con advertencias"
            )
        } catch (e: SocketTimeoutException) {
            SyncOutcome(
                online = false,
                state = SyncState.WAKING_UP,
                message = "El servidor estaba dormido y está arrancando..."
            )
        } catch (e: HttpException) {
            when (e.code()) {
                401, 403 -> SyncOutcome(
                    online = false,
                    state = SyncState.OFFLINE,
                    message = "X-API-Key inválida (${e.code()}). Revísala en ⚙️"
                )
                502, 503, 504 -> SyncOutcome(
                    online = false,
                    state = SyncState.WAKING_UP,
                    message = "Render está despertando el backend (${e.code()})..."
                )
                else -> SyncOutcome(
                    online = false,
                    state = SyncState.OFFLINE,
                    message = "Error del servidor (HTTP ${e.code()})"
                )
            }
        } catch (_: UnknownHostException) {
            SyncOutcome(
                online = false,
                state = SyncState.OFFLINE,
                message = "Modo offline (sin conexión a internet)"
            )
        } catch (_: ConnectException) {
            SyncOutcome(
                online = false,
                state = SyncState.OFFLINE,
                message = "Modo offline (no se pudo conectar al servidor)"
            )
        } catch (e: Exception) {
            SyncOutcome(
                online = false,
                state = SyncState.OFFLINE,
                message = "Modo offline (${e.localizedMessage ?: "sin conexión"})"
            )
        }
    }

    suspend fun refreshHistoryForDay(dayId: Long, excludeRemoteSessionId: Long?) = withContext(Dispatchers.IO) {
        val exercises = dao.getExercisesForDay(dayId)
        for (ex in exercises) {
            try {
                val dto = api.getLastSets(ex.exerciseId, excludeRemoteSessionId)
                val summary = formatLastSetsSummary(dto.sets)
                dao.upsertHistory(
                    ExerciseHistoryCacheEntity(
                        exerciseId = dto.exerciseId,
                        exerciseName = dto.exerciseName,
                        isAssisted = dto.isAssisted,
                        lastSessionDateIso = dto.lastSessionDate,
                        estimated10RmKg = dto.estimated10RmKg,
                        summaryLine = summary,
                        setsJson = gson.toJson(dto.sets)
                    )
                )
            } catch (_: Exception) {
                // Offline: conservar cache local previa sin romper la sesión
            }
        }
    }

    suspend fun startOrResumeSession(dayId: Long): SessionEntity = withContext(Dispatchers.IO) {
        val existingActive = dao.getActiveSession()
        if (existingActive != null && existingActive.routineDayId == dayId) {
            return@withContext existingActive
        }

        val day = dao.getDayById(dayId)
        val localId = UUID.randomUUID().toString()
        val nowIso = OffsetDateTime.now(ZoneOffset.UTC).toString()

        val pendingSession = SessionEntity(
            localId = localId,
            remoteId = null,
            routineDayId = dayId,
            routineDayName = day?.name,
            startedAtIso = nowIso,
            finishedAtIso = null,
            notes = null,
            syncStatus = SyncStatus.PENDING_CREATE
        )
        dao.upsertSession(pendingSession)

        try {
            val remote = api.startSession(CreateSessionRequestDto(routineDayId = dayId))
            val synced = pendingSession.copy(
                remoteId = remote.id,
                startedAtIso = remote.startedAt,
                routineDayName = remote.routineDayName ?: day?.name,
                syncStatus = SyncStatus.SYNCED
            )
            dao.upsertSession(synced)
            synced
        } catch (_: Exception) {
            pendingSession
        }
    }

    suspend fun recordSet(
        sessionLocalId: String,
        exerciseId: Long,
        isAssisted: Boolean,
        weightKg: Double,
        reps: Int,
        isWarmup: Boolean
    ): Result<WorkoutSetEntity> = withContext(Dispatchers.IO) {
        if (!isAssisted && weightKg < 0.0) {
            return@withContext Result.failure(
                IllegalArgumentException("Este ejercicio no es asistido y no acepta pesos negativos")
            )
        }
        if (reps < 1) {
            return@withContext Result.failure(
                IllegalArgumentException("Las repeticiones deben ser al menos 1")
            )
        }

        val session = dao.getSessionByLocalId(sessionLocalId)
            ?: return@withContext Result.failure(IllegalStateException("Sesión no encontrada"))

        val nextSetNumber = dao.getMaxSetNumber(sessionLocalId, exerciseId) + 1
        val localId = UUID.randomUUID().toString()
        val nowIso = OffsetDateTime.now(ZoneOffset.UTC).toString()

        val localSet = WorkoutSetEntity(
            localId = localId,
            remoteId = null,
            sessionLocalId = sessionLocalId,
            exerciseId = exerciseId,
            setNumber = nextSetNumber,
            weightKg = weightKg,
            reps = reps,
            isWarmup = isWarmup,
            completedAtIso = nowIso,
            syncStatus = SyncStatus.PENDING_CREATE
        )
        dao.upsertSet(localSet)
        Result.success(localSet)
    }

    suspend fun finishSession(sessionLocalId: String, notes: String?): SyncOutcome = withContext(Dispatchers.IO) {
        val session = dao.getSessionByLocalId(sessionLocalId)
            ?: return@withContext SyncOutcome(online = false, message = "Sesión no encontrada")

        val nowIso = OffsetDateTime.now(ZoneOffset.UTC).toString()
        val nextStatus = if (session.remoteId == null) {
            SyncStatus.PENDING_CREATE
        } else {
            SyncStatus.PENDING_FINISH
        }

        dao.upsertSession(
            session.copy(
                finishedAtIso = nowIso,
                notes = notes?.trim()?.ifBlank { null },
                syncStatus = nextStatus
            )
        )

        val synced = syncPendingInternal()
        if (synced) {
            SyncOutcome(online = true, message = "Sesión guardada y sincronizada")
        } else {
            SyncOutcome(online = false, message = "Sesión guardada en modo offline (pendiente de subir)")
        }
    }

    suspend fun syncPending(): Boolean = withContext(Dispatchers.IO) {
        syncPendingInternal()
    }

    /**
     * Sincronización ligera en primer plano durante una sesión activa:
     * sube pendientes locales, trae series nuevas hechas en el Watch GT 5 y detecta cierre remoto.
     */
    suspend fun syncActiveSession(sessionLocalId: String): ActiveSessionSyncStatus = withContext(Dispatchers.IO) {
        syncPendingInternal()
        val localSession = dao.getSessionByLocalId(sessionLocalId)
            ?: return@withContext ActiveSessionSyncStatus.NO_CHANGE

        val remoteId = localSession.remoteId
            ?: return@withContext ActiveSessionSyncStatus.OFFLINE

        try {
            val response = api.getActiveSession()
            if (response.code() == 204) {
                if (localSession.syncStatus == SyncStatus.SYNCED && localSession.finishedAtIso == null) {
                    dao.upsertSession(
                        localSession.copy(
                            finishedAtIso = OffsetDateTime.now(ZoneOffset.UTC).toString(),
                            syncStatus = SyncStatus.SYNCED
                        )
                    )
                    return@withContext ActiveSessionSyncStatus.CLOSED_REMOTELY
                }
                return@withContext ActiveSessionSyncStatus.NO_CHANGE
            }

            if (!response.isSuccessful) {
                return@withContext ActiveSessionSyncStatus.OFFLINE
            }

            val remoteActive = response.body() ?: return@withContext ActiveSessionSyncStatus.NO_CHANGE
            if (remoteActive.id != remoteId) {
                if (localSession.syncStatus == SyncStatus.SYNCED && localSession.finishedAtIso == null) {
                    dao.upsertSession(
                        localSession.copy(
                            finishedAtIso = OffsetDateTime.now(ZoneOffset.UTC).toString(),
                            syncStatus = SyncStatus.SYNCED
                        )
                    )
                    return@withContext ActiveSessionSyncStatus.CLOSED_REMOTELY
                }
                return@withContext ActiveSessionSyncStatus.NO_CHANGE
            }

            var addedAny = false
            for (remoteSet in remoteActive.sets) {
                val existing = dao.getSetByRemoteId(remoteSet.id)
                if (existing == null) {
                    dao.upsertSet(
                        WorkoutSetEntity(
                            localId = "remote-set-${remoteSet.id}",
                            remoteId = remoteSet.id,
                            sessionLocalId = sessionLocalId,
                            exerciseId = remoteSet.exerciseId,
                            setNumber = remoteSet.setNumber,
                            weightKg = remoteSet.weightKg,
                            reps = remoteSet.reps,
                            isWarmup = remoteSet.isWarmup,
                            completedAtIso = remoteSet.completedAt,
                            syncStatus = SyncStatus.SYNCED
                        )
                    )
                    addedAny = true
                }
            }

            if (addedAny) ActiveSessionSyncStatus.UPDATED else ActiveSessionSyncStatus.NO_CHANGE
        } catch (_: Exception) {
            ActiveSessionSyncStatus.OFFLINE
        }
    }

    suspend fun getExerciseHistory(exerciseId: Long, limit: Int = 15): Result<ExerciseHistoryDto> =
        withContext(Dispatchers.IO) {
            try {
                Result.success(api.getExerciseHistory(exerciseId, limit))
            } catch (e: Exception) {
                Result.failure(e)
            }
        }

    suspend fun getAnalyticsSets(): Result<List<AnalyticsSetRowDto>> =
        withContext(Dispatchers.IO) {
            try {
                syncPendingInternal()
                Result.success(api.getAnalyticsSets())
            } catch (e: Exception) {
                Result.failure(e)
            }
        }

    suspend fun getSessionSetsDetail(sessionLocalId: String): List<WorkoutSetEntity> =
        withContext(Dispatchers.IO) {
            val session = dao.getSessionByLocalId(sessionLocalId)
            val remoteId = session?.remoteId
            if (remoteId != null) {
                try {
                    val remote = api.getSessionById(remoteId)
                    for (remoteSet in remote.sets) {
                        val existing = dao.getSetByRemoteId(remoteSet.id)
                        if (existing == null) {
                            dao.upsertSet(
                                WorkoutSetEntity(
                                    localId = "remote-set-${remoteSet.id}",
                                    remoteId = remoteSet.id,
                                    sessionLocalId = sessionLocalId,
                                    exerciseId = remoteSet.exerciseId,
                                    setNumber = remoteSet.setNumber,
                                    weightKg = remoteSet.weightKg,
                                    reps = remoteSet.reps,
                                    isWarmup = remoteSet.isWarmup,
                                    completedAtIso = remoteSet.completedAt,
                                    syncStatus = SyncStatus.SYNCED
                                )
                            )
                        }
                    }
                    dao.upsertSession(
                        session.copy(
                            totalSets = remote.sets.size,
                            finishedAtIso = remote.finishedAt ?: session.finishedAtIso,
                            notes = remote.notes ?: session.notes
                        )
                    )
                } catch (_: Exception) {
                    // Offline: usar series ya cacheadas en Room
                }
            }
            dao.getSetsForSession(sessionLocalId)
        }

    fun parseCachedSets(setsJson: String): List<WorkoutSetDto> {
        return try {
            val type = object : TypeToken<List<WorkoutSetDto>>() {}.type
            gson.fromJson(setsJson, type) ?: emptyList()
        } catch (_: Exception) {
            emptyList()
        }
    }

    private suspend fun syncPendingInternal(): Boolean {
        var allOk = true

        // 1. Subir sesiones creadas offline
        val pendingSessions = dao.getPendingSessions()
        for (session in pendingSessions) {
            if (session.remoteId == null && session.routineDayId != null) {
                try {
                    val created = api.startSession(
                        CreateSessionRequestDto(
                            routineDayId = session.routineDayId,
                            notes = session.notes
                        )
                    )
                    val newStatus = if (session.finishedAtIso != null) {
                        SyncStatus.PENDING_FINISH
                    } else {
                        SyncStatus.SYNCED
                    }
                    dao.upsertSession(
                        session.copy(
                            remoteId = created.id,
                            syncStatus = newStatus
                        )
                    )
                } catch (_: Exception) {
                    allOk = false
                }
            }
        }

        // 2. Subir series pendientes cuyas sesiones ya tienen remoteId
        val pendingSets = dao.getPendingSets()
        for (set in pendingSets) {
            val parent = dao.getSessionByLocalId(set.sessionLocalId)
            val remoteSessionId = parent?.remoteId
            if (remoteSessionId == null) {
                allOk = false
                continue
            }
            try {
                val created = api.addSet(
                    sessionId = remoteSessionId,
                    request = CreateWorkoutSetRequestDto(
                        exerciseId = set.exerciseId,
                        setNumber = set.setNumber,
                        weightKg = set.weightKg,
                        reps = set.reps,
                        isWarmup = set.isWarmup
                    )
                )
                dao.upsertSet(
                    set.copy(
                        remoteId = created.id,
                        completedAtIso = created.completedAt,
                        syncStatus = SyncStatus.SYNCED
                    )
                )
            } catch (_: Exception) {
                allOk = false
            }
        }

        // 3. Finalizar sesiones cerradas offline (solo cuando todas sus series ya subieron)
        val remainingPendingSetsBySession = dao.getPendingSets()
            .groupBy { it.sessionLocalId }

        val sessionsToFinish = dao.getPendingSessions()
            .filter { it.remoteId != null && it.finishedAtIso != null }

        for (session in sessionsToFinish) {
            if (remainingPendingSetsBySession.containsKey(session.localId)) {
                allOk = false
                continue
            }
            try {
                val finished = api.finishSession(
                    sessionId = session.remoteId!!,
                    request = FinishSessionRequestDto(notes = session.notes)
                )
                dao.upsertSession(
                    session.copy(
                        finishedAtIso = finished.finishedAt ?: session.finishedAtIso,
                        syncStatus = SyncStatus.SYNCED
                    )
                )
            } catch (_: Exception) {
                allOk = false
            }
        }

        return allOk
    }

    private fun formatLastSetsSummary(sets: List<WorkoutSetDto>): String {
        if (sets.isEmpty()) return "Sin historial previo"
        return sets.joinToString("  ·  ") { s ->
            val w = formatCompactWeight(s.weightKg)
            val prefix = if (s.isWarmup) "W " else ""
            "$prefix${w}kg × ${s.reps}"
        }
    }

    private fun formatCompactWeight(weight: Double): String {
        return if (weight % 1.0 == 0.0) {
            weight.toInt().toString()
        } else {
            String.format(Locale.US, "%.1f", weight)
        }
    }
}
