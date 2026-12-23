package com.momez.papugym.api.service;

import com.momez.papugym.api.dto.ActivePlanResponse;
import com.momez.papugym.api.dto.RoutineDayExerciseResponse;
import com.momez.papugym.api.dto.RoutineDayResponse;
import com.momez.papugym.api.entity.RoutineDay;
import com.momez.papugym.api.entity.RoutineDayExercise;
import com.momez.papugym.api.entity.RoutinePlan;
import com.momez.papugym.api.exception.ResourceNotFoundException;
import com.momez.papugym.api.repository.RoutineDayExerciseRepository;
import com.momez.papugym.api.repository.RoutineDayRepository;
import com.momez.papugym.api.repository.RoutinePlanRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Service
public class RoutinePlanService {

    private final RoutinePlanRepository routinePlanRepository;
    private final RoutineDayRepository routineDayRepository;
    private final RoutineDayExerciseRepository routineDayExerciseRepository;

    public RoutinePlanService(
            RoutinePlanRepository routinePlanRepository,
            RoutineDayRepository routineDayRepository,
            RoutineDayExerciseRepository routineDayExerciseRepository
    ) {
        this.routinePlanRepository = routinePlanRepository;
        this.routineDayRepository = routineDayRepository;
        this.routineDayExerciseRepository = routineDayExerciseRepository;
    }

    @Transactional(readOnly = true)
    public ActivePlanResponse getActivePlan() {
        RoutinePlan activePlan = routinePlanRepository.findByActiveTrue()
                .orElseThrow(() -> new ResourceNotFoundException("No existe un plan de rutina activo"));

        List<RoutineDay> days = routineDayRepository.findByPlanIdOrderByDayOrderAsc(activePlan.getId());
        Map<Long, List<RoutineDayExercise>> exercisesByDayId = loadExercisesByDayId(days);

        List<RoutineDayResponse> dayResponses = days.stream()
                .map(day -> new RoutineDayResponse(
                        day.getId(),
                        day.getName(),
                        day.getDayOrder(),
                        exercisesByDayId.getOrDefault(day.getId(), List.of()).stream()
                                .map(this::toExerciseResponse)
                                .toList()
                ))
                .toList();

        return new ActivePlanResponse(
                activePlan.getId(),
                activePlan.getName(),
                activePlan.getCurrentWeek(),
                dayResponses
        );
    }

    private Map<Long, List<RoutineDayExercise>> loadExercisesByDayId(List<RoutineDay> days) {
        if (days.isEmpty()) {
            return Collections.emptyMap();
        }
        List<Long> dayIds = days.stream().map(RoutineDay::getId).toList();
        return routineDayExerciseRepository
                .findByRoutineDayIdInOrderByRoutineDayIdAscDisplayOrderAsc(dayIds)
                .stream()
                .collect(Collectors.groupingBy(rde -> rde.getRoutineDay().getId()));
    }

    private RoutineDayExerciseResponse toExerciseResponse(RoutineDayExercise rde) {
        return new RoutineDayExerciseResponse(
                rde.getId(),
                rde.getExercise().getId(),
                rde.getExercise().getName(),
                rde.getExercise().getMuscleGroup(),
                rde.getExercise().isAssisted(),
                rde.getTargetSets(),
                rde.getTargetReps(),
                rde.getDefaultRestSeconds(),
                rde.getDisplayOrder()
        );
    }
}
