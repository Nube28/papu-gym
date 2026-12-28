package com.momez.papugym.data.local

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

object SyncStatus {
    const val SYNCED = "SYNCED"
    const val PENDING_CREATE = "PENDING_CREATE"
    const val PENDING_FINISH = "PENDING_FINISH"
}

@Entity(tableName = "routine_plans")
data class RoutinePlanEntity(
    @PrimaryKey val id: Long,
    val name: String
)

@Entity(
    tableName = "routine_days",
    indices = [Index("planId")]
)
data class RoutineDayEntity(
    @PrimaryKey val id: Long,
    val planId: Long,
    val name: String,
    val dayOrder: Int
)

@Entity(
    tableName = "routine_day_exercises",
    indices = [Index("routineDayId"), Index("exerciseId")]
)
data class RoutineDayExerciseEntity(
    @PrimaryKey val id: Long,
    val routineDayId: Long,
    val exerciseId: Long,
    val exerciseName: String,
    val muscleGroup: String,
    val isAssisted: Boolean,
    val targetSets: Int,
    val targetReps: String,
    val defaultRestSeconds: Int,
    val displayOrder: Int
)

@Entity(
    tableName = "workout_sessions",
    indices = [Index("remoteId"), Index("startedAtIso")]
)
data class SessionEntity(
    @PrimaryKey val localId: String,
    val remoteId: Long?,
    val routineDayId: Long?,
    val routineDayName: String?,
    val startedAtIso: String,
    val finishedAtIso: String?,
    val notes: String?,
    val totalSets: Int = 0,
    val syncStatus: String
)

@Entity(
    tableName = "workout_sets",
    indices = [Index("sessionLocalId"), Index("exerciseId"), Index("remoteId")]
)
data class WorkoutSetEntity(
    @PrimaryKey val localId: String,
    val remoteId: Long?,
    val sessionLocalId: String,
    val exerciseId: Long,
    val setNumber: Int,
    val weightKg: Double,
    val reps: Int,
    val isWarmup: Boolean,
    val completedAtIso: String,
    val syncStatus: String
)

@Entity(tableName = "exercise_history_cache")
data class ExerciseHistoryCacheEntity(
    @PrimaryKey val exerciseId: Long,
    val exerciseName: String,
    val isAssisted: Boolean,
    val lastSessionDateIso: String?,
    val estimated10RmKg: Double?,
    val summaryLine: String,
    val setsJson: String = "[]"
)
