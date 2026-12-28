package com.momez.papugym.data.repository

import com.momez.papugym.data.local.ExerciseHistoryCacheEntity
import com.momez.papugym.data.local.GymDao
import com.momez.papugym.data.local.RoutineDayEntity
import com.momez.papugym.data.local.RoutineDayExerciseEntity
import com.momez.papugym.data.local.RoutinePlanEntity
import com.momez.papugym.data.local.SessionEntity
import com.momez.papugym.data.local.SyncStatus
import com.momez.papugym.data.local.WorkoutSetEntity
import com.momez.papugym.data.remote.CreateSessionRequestDto
import com.momez.papugym.data.remote.CreateWorkoutSetRequestDto
import com.momez.papugym.data.remote.FinishSessionRequestDto
import com.momez.papugym.data.remote.PapuGymApi
import com.momez.papugym.data.remote.WorkoutSetDto
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext
import java.time.LocalDate
import java.time.OffsetDateTime
import java.time.ZoneOffset
import java.util.Locale
import java.util.UUID

data class SyncOutcome(
    val online: Boolean,
    val message: String? = null
)

class GymRepository(
    private val dao: GymDao,
    private val api: PapuGymApi
) {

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
                            syncStatus = SyncStatus.SYNCED
                        )
                    )
                } else if (existing.syncStatus == SyncStatus.SYNCED) {
                    dao.upsertSession(
                        existing.copy(
                            finishedAtIso = summary.finishedAt,
                            notes = summary.notes,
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
                message = if (pendingOk) null else "Sincronizado con advertencias"
            )
        } catch (e: Exception) {
            SyncOutcome(
                online = false,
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
                        summaryLine = summary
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

        // Intentar sincronizar de inmediato si hay red
        syncPendingInternal()

        val latest = dao.getPendingSets().find { it.localId == localId } ?: localSet.copy(syncStatus = SyncStatus.SYNCED)
        Result.success(latest)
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
