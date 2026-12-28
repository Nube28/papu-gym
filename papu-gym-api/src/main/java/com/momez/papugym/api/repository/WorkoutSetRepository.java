package com.momez.papugym.api.repository;

import com.momez.papugym.api.entity.WorkoutSet;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;

public interface WorkoutSetRepository extends JpaRepository<WorkoutSet, Long> {

    List<WorkoutSet> findBySessionIdOrderByCompletedAtAscIdAsc(Long sessionId);

    List<WorkoutSet> findBySessionIdAndExerciseIdOrderBySetNumberAscIdAsc(Long sessionId, Long exerciseId);

    @Query("""
            SELECT COALESCE(MAX(ws.setNumber), 0)
            FROM WorkoutSet ws
            WHERE ws.session.id = :sessionId
              AND ws.exercise.id = :exerciseId
            """)
    short findMaxSetNumber(@Param("sessionId") Long sessionId, @Param("exerciseId") Long exerciseId);

    @Query("""
            SELECT ws.session.id
            FROM WorkoutSet ws
            WHERE ws.exercise.id = :exerciseId
              AND (:excludeSessionId IS NULL OR ws.session.id <> :excludeSessionId)
            ORDER BY ws.session.startedAt DESC, ws.completedAt DESC, ws.id DESC
            """)
    List<Long> findLatestSessionIdsByExerciseId(
            @Param("exerciseId") Long exerciseId,
            @Param("excludeSessionId") Long excludeSessionId,
            Pageable pageable
    );

    @Query(value = """
            SELECT DISTINCT ON (exercise_id) *
            FROM workout_sets
            WHERE exercise_id IN (:exerciseIds)
              AND is_warmup = FALSE
            ORDER BY exercise_id, completed_at DESC, id DESC
            """, nativeQuery = true)
    List<WorkoutSet> findLatestWorkingSetsByExerciseIds(@Param("exerciseIds") Collection<Long> exerciseIds);

    @Query("""
            SELECT ws.session.id, COUNT(ws.id)
            FROM WorkoutSet ws
            WHERE ws.session.id IN :sessionIds
            GROUP BY ws.session.id
            """)
    List<Object[]> countSetsBySessionIds(@Param("sessionIds") Collection<Long> sessionIds);

    @Query("""
            SELECT ws.exercise.id, COUNT(ws.id)
            FROM WorkoutSet ws
            WHERE ws.session.id = :sessionId
              AND ws.warmup = false
            GROUP BY ws.exercise.id
            """)
    List<Object[]> countWorkingSetsByExerciseInSession(@Param("sessionId") Long sessionId);

    @Query("""
            SELECT ws
            FROM WorkoutSet ws
            JOIN FETCH ws.session s
            LEFT JOIN FETCH s.routineDay
            WHERE ws.exercise.id = :exerciseId
            ORDER BY s.startedAt DESC, ws.setNumber ASC, ws.id ASC
            """)
    List<WorkoutSet> findAllWithSessionByExerciseId(@Param("exerciseId") Long exerciseId);

    @Query("""
            SELECT ws
            FROM WorkoutSet ws
            JOIN FETCH ws.session s
            LEFT JOIN FETCH s.routineDay
            JOIN FETCH ws.exercise e
            ORDER BY s.startedAt DESC, e.id ASC, ws.setNumber ASC, ws.id ASC
            """)
    List<WorkoutSet> findAllForAnalytics();
}
