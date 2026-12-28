package com.momez.papugym.api.service;

import com.momez.papugym.api.dto.AnalyticsSetRowResponse;
import com.momez.papugym.api.entity.Exercise;
import com.momez.papugym.api.entity.WorkoutSession;
import com.momez.papugym.api.entity.WorkoutSet;
import com.momez.papugym.api.repository.WorkoutSetRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.List;

@Service
public class AnalyticsService {

    private final WorkoutSetRepository workoutSetRepository;
    private final ExerciseHistoryService exerciseHistoryService;

    public AnalyticsService(
            WorkoutSetRepository workoutSetRepository,
            ExerciseHistoryService exerciseHistoryService
    ) {
        this.workoutSetRepository = workoutSetRepository;
        this.exerciseHistoryService = exerciseHistoryService;
    }

    @Transactional(readOnly = true)
    public List<AnalyticsSetRowResponse> getAllSetRows() {
        List<WorkoutSet> sets = workoutSetRepository.findAllForAnalytics();
        return sets.stream().map(ws -> {
            WorkoutSession session = ws.getSession();
            Exercise ex = ws.getExercise();
            OffsetDateTime date = session.getFinishedAt() != null
                    ? session.getFinishedAt()
                    : session.getStartedAt();
            BigDecimal est10Rm = ws.isWarmup()
                    ? null
                    : exerciseHistoryService.calculateEstimated10Rm(List.of(ws));

            return new AnalyticsSetRowResponse(
                    ws.getId(),
                    session.getId(),
                    date,
                    session.getRoutineDay() != null ? session.getRoutineDay().getName() : null,
                    ex.getId(),
                    ex.getName(),
                    ex.getMuscleGroup(),
                    ex.isAssisted(),
                    ws.getSetNumber(),
                    ws.isWarmup(),
                    ws.getWeightKg(),
                    ws.getReps(),
                    est10Rm,
                    session.getNotes()
            );
        }).toList();
    }
}
