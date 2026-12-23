package com.momez.papugym.api.repository;

import com.momez.papugym.api.entity.RoutineDayExercise;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Collection;
import java.util.List;

public interface RoutineDayExerciseRepository extends JpaRepository<RoutineDayExercise, Long> {

    @EntityGraph(attributePaths = {"exercise"})
    List<RoutineDayExercise> findByRoutineDayIdOrderByDisplayOrderAsc(Long routineDayId);

    @EntityGraph(attributePaths = {"exercise"})
    List<RoutineDayExercise> findByRoutineDayIdInOrderByRoutineDayIdAscDisplayOrderAsc(Collection<Long> routineDayIds);
}
