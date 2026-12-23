package com.momez.papugym.api.service;

import com.momez.papugym.api.dto.ExerciseLastSetsResponse;
import com.momez.papugym.api.dto.WorkoutSetResponse;
import com.momez.papugym.api.entity.Exercise;
import com.momez.papugym.api.entity.WorkoutSession;
import com.momez.papugym.api.entity.WorkoutSet;
import com.momez.papugym.api.exception.ResourceNotFoundException;
import com.momez.papugym.api.repository.ExerciseRepository;
import com.momez.papugym.api.repository.WorkoutSessionRepository;
import com.momez.papugym.api.repository.WorkoutSetRepository;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.MathContext;
import java.math.RoundingMode;
import java.time.OffsetDateTime;
import java.util.List;

@Service
public class ExerciseHistoryService {

    private static final BigDecimal EPLEY_DIVISOR = BigDecimal.valueOf(30);
    private static final BigDecimal TEN_RM_FACTOR = BigDecimal.valueOf(4)
            .divide(BigDecimal.valueOf(3), MathContext.DECIMAL64);

    private final ExerciseRepository exerciseRepository;
    private final WorkoutSessionRepository workoutSessionRepository;
    private final WorkoutSetRepository workoutSetRepository;

    public ExerciseHistoryService(
            ExerciseRepository exerciseRepository,
            WorkoutSessionRepository workoutSessionRepository,
            WorkoutSetRepository workoutSetRepository
    ) {
        this.exerciseRepository = exerciseRepository;
        this.workoutSessionRepository = workoutSessionRepository;
        this.workoutSetRepository = workoutSetRepository;
    }

    @Transactional(readOnly = true)
    public ExerciseLastSetsResponse getLastSets(Long exerciseId, Long excludeSessionId) {
        Exercise exercise = exerciseRepository.findById(exerciseId)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Ejercicio no encontrado con id: " + exerciseId));

        List<Long> latestSessionIds = workoutSetRepository.findLatestSessionIdsByExerciseId(
                exerciseId,
                excludeSessionId,
                PageRequest.of(0, 1)
        );

        if (latestSessionIds.isEmpty()) {
            return new ExerciseLastSetsResponse(
                    exercise.getId(),
                    exercise.getName(),
                    exercise.isAssisted(),
                    null,
                    null,
                    null,
                    List.of()
            );
        }

        Long lastSessionId = latestSessionIds.getFirst();
        WorkoutSession lastSession = workoutSessionRepository.findById(lastSessionId)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Sesión de entrenamiento no encontrada con id: " + lastSessionId));

        List<WorkoutSet> sets = workoutSetRepository
                .findBySessionIdAndExerciseIdOrderBySetNumberAscIdAsc(lastSessionId, exerciseId);

        BigDecimal estimated10RmKg = calculateEstimated10Rm(sets);
        OffsetDateTime lastSessionDate = lastSession.getFinishedAt() != null
                ? lastSession.getFinishedAt()
                : lastSession.getStartedAt();

        List<WorkoutSetResponse> setResponses = sets.stream()
                .map(WorkoutSessionService::toWorkoutSetResponse)
                .toList();

        return new ExerciseLastSetsResponse(
                exercise.getId(),
                exercise.getName(),
                exercise.isAssisted(),
                lastSession.getId(),
                lastSessionDate,
                estimated10RmKg,
                setResponses
        );
    }

    /**
     * Calcula el 10RM estimado (fórmula de Epley) sobre las series de trabajo con peso positivo.
     * Para ejercicios asistidos con contrapeso negativo (<= 0 kg), devuelve null al no incluir peso corporal.
     */
    public BigDecimal calculateEstimated10Rm(List<WorkoutSet> sets) {
        BigDecimal max10Rm = null;

        for (WorkoutSet set : sets) {
            if (set.isWarmup() || set.getWeightKg() == null || set.getWeightKg().compareTo(BigDecimal.ZERO) <= 0) {
                continue;
            }
            if (set.getReps() < 1) {
                continue;
            }

            BigDecimal oneRm = calculateEpley1Rm(set.getWeightKg(), set.getReps());
            BigDecimal tenRm = oneRm.divide(TEN_RM_FACTOR, MathContext.DECIMAL64);

            if (max10Rm == null || tenRm.compareTo(max10Rm) > 0) {
                max10Rm = tenRm;
            }
        }

        return max10Rm != null ? max10Rm.setScale(2, RoundingMode.HALF_UP) : null;
    }

    private BigDecimal calculateEpley1Rm(BigDecimal weightKg, int reps) {
        if (reps == 1) {
            return weightKg;
        }
        BigDecimal multiplier = BigDecimal.ONE.add(
                BigDecimal.valueOf(reps).divide(EPLEY_DIVISOR, MathContext.DECIMAL64),
                MathContext.DECIMAL64
        );
        return weightKg.multiply(multiplier, MathContext.DECIMAL64);
    }
}
