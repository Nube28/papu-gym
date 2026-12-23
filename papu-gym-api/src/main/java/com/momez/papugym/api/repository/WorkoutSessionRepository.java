package com.momez.papugym.api.repository;

import com.momez.papugym.api.entity.WorkoutSession;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface WorkoutSessionRepository extends JpaRepository<WorkoutSession, Long> {

    Optional<WorkoutSession> findFirstByRoutineDayIdAndFinishedAtIsNullOrderByStartedAtDesc(Long routineDayId);

    @EntityGraph(attributePaths = {"routineDay"})
    Optional<WorkoutSession> findWithRoutineDayById(Long id);
}
