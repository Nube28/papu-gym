package com.momez.papugym.data.remote

import com.google.gson.annotations.SerializedName

data class ActivePlanDto(
    val id: Long,
    val name: String,
    val currentWeek: Int,
    val days: List<RoutineDayDto>
)

data class RoutineDayDto(
    val id: Long,
    val name: String,
    val dayOrder: Int,
    val exercises: List<RoutineDayExerciseDto>
)

data class RoutineDayExerciseDto(
    val id: Long,
    val exerciseId: Long,
    val exerciseName: String,
    val muscleGroup: String,
    val isAssisted: Boolean,
    val targetSets: Int,
    val targetReps: String,
    val defaultRestSeconds: Int,
    val displayOrder: Int
)

data class CreateSessionRequestDto(
    val routineDayId: Long,
    val notes: String? = null
)

data class FinishSessionRequestDto(
    val notes: String? = null
)

data class SessionResponseDto(
    val id: Long,
    val routineDayId: Long?,
    val routineDayName: String?,
    val startedAt: String,
    val finishedAt: String?,
    val notes: String?,
    val sets: List<WorkoutSetDto> = emptyList()
)

data class SessionSummaryDto(
    val id: Long,
    val routineDayId: Long?,
    val routineDayName: String?,
    val startedAt: String,
    val finishedAt: String?,
    val totalSets: Int,
    val notes: String?
)

data class CreateWorkoutSetRequestDto(
    val exerciseId: Long,
    val setNumber: Int?,
    val weightKg: Double,
    val reps: Int,
    @SerializedName("isWarmup")
    val isWarmup: Boolean
)

data class WorkoutSetDto(
    val id: Long,
    val sessionId: Long,
    val exerciseId: Long,
    val setNumber: Int,
    val weightKg: Double,
    val reps: Int,
    val isWarmup: Boolean,
    val completedAt: String
)

data class ExerciseLastSetsDto(
    val exerciseId: Long,
    val exerciseName: String,
    val isAssisted: Boolean,
    val lastSessionId: Long?,
    val lastSessionDate: String?,
    val estimated10RmKg: Double?,
    val sets: List<WorkoutSetDto> = emptyList()
)

data class ExerciseSessionHistoryDto(
    val sessionId: Long,
    val routineDayName: String?,
    val sessionDate: String?,
    val estimated10RmKg: Double?,
    val sets: List<WorkoutSetDto> = emptyList()
)

data class ExerciseHistoryDto(
    val exerciseId: Long,
    val exerciseName: String,
    val equipment: String?,
    val isAssisted: Boolean,
    val totalWorkouts: Int,
    val latestWeightKg: Double?,
    val best10RmKg: Double?,
    val sessions: List<ExerciseSessionHistoryDto> = emptyList()
)

data class AnalyticsSetRowDto(
    val setId: Long,
    val sessionId: Long,
    val sessionDate: String?,
    val routineDayName: String?,
    val exerciseId: Long,
    val exerciseName: String,
    val muscleGroup: String,
    val isAssisted: Boolean,
    val setNumber: Int,
    val isWarmup: Boolean,
    val weightKg: Double,
    val reps: Int,
    val estimated10RmKg: Double?,
    val sessionNotes: String?
)
