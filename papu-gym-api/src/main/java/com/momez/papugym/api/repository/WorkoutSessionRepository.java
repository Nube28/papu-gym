package com.momez.papugym.api.repository;

import com.momez.papugym.api.entity.WorkoutSession;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.Optional;

public interface WorkoutSessionRepository extends JpaRepository<WorkoutSession, Long> {

    Optional<WorkoutSession> findFirstByRoutineDayIdAndFinishedAtIsNullOrderByStartedAtDesc(Long routineDayId);

    @EntityGraph(attributePaths = {"routineDay"})
    Optional<WorkoutSession> findFirstByFinishedAtIsNullOrderByStartedAtDesc();

    @EntityGraph(attributePaths = {"routineDay"})
    Optional<WorkoutSession> findWithRoutineDayById(Long id);

    @EntityGraph(attributePaths = {"routineDay"})
    List<WorkoutSession> findByStartedAtBetweenOrderByStartedAtDesc(OffsetDateTime from, OffsetDateTime to);
}
