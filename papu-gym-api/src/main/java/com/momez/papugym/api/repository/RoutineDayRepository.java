package com.momez.papugym.api.repository;

import com.momez.papugym.api.entity.RoutineDay;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface RoutineDayRepository extends JpaRepository<RoutineDay, Long> {

    List<RoutineDay> findByPlanIdOrderByDayOrderAsc(Long planId);

    @EntityGraph(attributePaths = {"plan"})
    Optional<RoutineDay> findWithPlanById(Long id);
}
