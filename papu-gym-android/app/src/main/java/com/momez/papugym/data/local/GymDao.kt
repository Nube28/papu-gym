package com.momez.papugym.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import kotlinx.coroutines.flow.Flow

@Dao
interface GymDao {

    @Query("SELECT * FROM routine_plans LIMIT 1")
    fun observeActivePlan(): Flow<RoutinePlanEntity?>

    @Query("SELECT * FROM routine_days ORDER BY dayOrder ASC")
    fun observeDays(): Flow<List<RoutineDayEntity>>

    @Query("SELECT * FROM routine_days WHERE id = :dayId LIMIT 1")
    suspend fun getDayById(dayId: Long): RoutineDayEntity?

    @Query("SELECT * FROM routine_day_exercises ORDER BY routineDayId ASC, displayOrder ASC")
    fun observeAllDayExercises(): Flow<List<RoutineDayExerciseEntity>>

    @Query("SELECT * FROM routine_day_exercises WHERE routineDayId = :dayId ORDER BY displayOrder ASC")
    fun observeExercisesForDay(dayId: Long): Flow<List<RoutineDayExerciseEntity>>

    @Query("SELECT * FROM routine_day_exercises WHERE routineDayId = :dayId ORDER BY displayOrder ASC")
    suspend fun getExercisesForDay(dayId: Long): List<RoutineDayExerciseEntity>

    @Query("DELETE FROM routine_day_exercises")
    suspend fun clearDayExercises()

    @Query("DELETE FROM routine_days")
    suspend fun clearDays()

    @Query("DELETE FROM routine_plans")
    suspend fun clearPlans()

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPlan(plan: RoutinePlanEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertDays(days: List<RoutineDayEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertDayExercises(exercises: List<RoutineDayExerciseEntity>)

    @Transaction
    suspend fun replacePlanCatalog(
        plan: RoutinePlanEntity,
        days: List<RoutineDayEntity>,
        exercises: List<RoutineDayExerciseEntity>
    ) {
        clearDayExercises()
        clearDays()
        clearPlans()
        insertPlan(plan)
        insertDays(days)
        insertDayExercises(exercises)
    }

    // --- Sessions ---

    @Query("SELECT * FROM workout_sessions WHERE finishedAtIso IS NULL ORDER BY startedAtIso DESC LIMIT 1")
    fun observeActiveSession(): Flow<SessionEntity?>

    @Query("SELECT * FROM workout_sessions WHERE finishedAtIso IS NULL ORDER BY startedAtIso DESC LIMIT 1")
    suspend fun getActiveSession(): SessionEntity?

    @Query("SELECT * FROM workout_sessions ORDER BY startedAtIso DESC")
    fun observeAllSessions(): Flow<List<SessionEntity>>

    @Query("SELECT * FROM workout_sessions WHERE localId = :localId LIMIT 1")
    suspend fun getSessionByLocalId(localId: String): SessionEntity?

    @Query("SELECT * FROM workout_sessions WHERE remoteId = :remoteId LIMIT 1")
    suspend fun getSessionByRemoteId(remoteId: Long): SessionEntity?

    @Query("SELECT * FROM workout_sessions WHERE syncStatus != 'SYNCED' ORDER BY startedAtIso ASC")
    suspend fun getPendingSessions(): List<SessionEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertSession(session: SessionEntity)

    // --- Sets ---

    @Query("SELECT * FROM workout_sets WHERE sessionLocalId = :sessionLocalId ORDER BY completedAtIso ASC")
    fun observeSetsForSession(sessionLocalId: String): Flow<List<WorkoutSetEntity>>

    @Query("SELECT * FROM workout_sets WHERE sessionLocalId = :sessionLocalId ORDER BY completedAtIso ASC")
    suspend fun getSetsForSession(sessionLocalId: String): List<WorkoutSetEntity>

    @Query("SELECT COALESCE(MAX(setNumber), 0) FROM workout_sets WHERE sessionLocalId = :sessionLocalId AND exerciseId = :exerciseId")
    suspend fun getMaxSetNumber(sessionLocalId: String, exerciseId: Long): Int

    @Query("SELECT * FROM workout_sets WHERE syncStatus != 'SYNCED' ORDER BY completedAtIso ASC")
    suspend fun getPendingSets(): List<WorkoutSetEntity>

    @Query("SELECT * FROM workout_sets WHERE remoteId = :remoteId LIMIT 1")
    suspend fun getSetByRemoteId(remoteId: Long): WorkoutSetEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertSet(set: WorkoutSetEntity)

    @Query(
        """
        SELECT (SELECT COUNT(*) FROM workout_sessions WHERE syncStatus != 'SYNCED')
             + (SELECT COUNT(*) FROM workout_sets WHERE syncStatus != 'SYNCED')
        """
    )
    fun observePendingSyncCount(): Flow<Int>

    // --- History cache ---

    @Query("SELECT * FROM exercise_history_cache")
    fun observeAllHistory(): Flow<List<ExerciseHistoryCacheEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertHistory(cache: ExerciseHistoryCacheEntity)
}
