package com.momez.papugym.data.remote

import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.PATCH
import retrofit2.http.POST
import retrofit2.http.Path
import retrofit2.http.Query

interface PapuGymApi {

    @GET("actuator/health")
    suspend fun checkHealth(): Response<Unit>

    @GET("api/v1/plans/active")
    suspend fun getActivePlan(): ActivePlanDto

    @GET("api/v1/sessions/active")
    suspend fun getActiveSession(): Response<SessionResponseDto>

    @GET("api/v1/sessions/{id}")
    suspend fun getSessionById(
        @Path("id") sessionId: Long
    ): SessionResponseDto

    @GET("api/v1/sessions")
    suspend fun listSessions(
        @Query("from") from: String,
        @Query("to") to: String
    ): List<SessionSummaryDto>

    @POST("api/v1/sessions")
    suspend fun startSession(
        @Body request: CreateSessionRequestDto
    ): SessionResponseDto

    @PATCH("api/v1/sessions/{id}/finish")
    suspend fun finishSession(
        @Path("id") sessionId: Long,
        @Body request: FinishSessionRequestDto? = null
    ): SessionResponseDto

    @POST("api/v1/sessions/{id}/sets")
    suspend fun addSet(
        @Path("id") sessionId: Long,
        @Body request: CreateWorkoutSetRequestDto
    ): WorkoutSetDto

    @GET("api/v1/exercises/{id}/last-sets")
    suspend fun getLastSets(
        @Path("id") exerciseId: Long,
        @Query("excludeSessionId") excludeSessionId: Long? = null
    ): ExerciseLastSetsDto

    @GET("api/v1/exercises/{id}/history")
    suspend fun getExerciseHistory(
        @Path("id") exerciseId: Long,
        @Query("limit") limit: Int = 15
    ): ExerciseHistoryDto

    @GET("api/v1/analytics/sets")
    suspend fun getAnalyticsSets(): List<AnalyticsSetRowDto>
}
