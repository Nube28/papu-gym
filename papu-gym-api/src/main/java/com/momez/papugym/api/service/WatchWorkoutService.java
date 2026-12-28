package com.momez.papugym.api.service;

import com.momez.papugym.api.dto.watch.WatchDayResponse;
import com.momez.papugym.api.dto.watch.WatchDaySummary;
import com.momez.papugym.api.dto.watch.WatchExerciseItem;
import com.momez.papugym.api.dto.watch.WatchFinishSessionResponse;
import com.momez.papugym.api.dto.watch.WatchPlanResponse;
import com.momez.papugym.api.dto.watch.WatchSetRequest;
import com.momez.papugym.api.dto.watch.WatchSetResponse;
import com.momez.papugym.api.entity.RoutineDay;
import com.momez.papugym.api.entity.RoutineDayExercise;
import com.momez.papugym.api.entity.RoutinePlan;
import com.momez.papugym.api.entity.WorkoutSession;
import com.momez.papugym.api.entity.WorkoutSet;
import com.momez.papugym.api.exception.InvalidWorkoutDataException;
import com.momez.papugym.api.exception.ResourceNotFoundException;
import com.momez.papugym.api.repository.RoutineDayExerciseRepository;
import com.momez.papugym.api.repository.RoutineDayRepository;
import com.momez.papugym.api.repository.RoutinePlanRepository;
import com.momez.papugym.api.repository.WorkoutSessionRepository;
import com.momez.papugym.api.repository.WorkoutSetRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
public class WatchWorkoutService {

    private final RoutinePlanRepository routinePlanRepository;
    private final RoutineDayRepository routineDayRepository;
    private final RoutineDayExerciseRepository routineDayExerciseRepository;
    private final WorkoutSessionRepository workoutSessionRepository;
    private final WorkoutSetRepository workoutSetRepository;
    private final WorkoutSessionService workoutSessionService;

    public WatchWorkoutService(
            RoutinePlanRepository routinePlanRepository,
            RoutineDayRepository routineDayRepository,
            RoutineDayExerciseRepository routineDayExerciseRepository,
            WorkoutSessionRepository workoutSessionRepository,
            WorkoutSetRepository workoutSetRepository,
            WorkoutSessionService workoutSessionService
    ) {
        this.routinePlanRepository = routinePlanRepository;
        this.routineDayRepository = routineDayRepository;
        this.routineDayExerciseRepository = routineDayExerciseRepository;
        this.workoutSessionRepository = workoutSessionRepository;
        this.workoutSetRepository = workoutSetRepository;
        this.workoutSessionService = workoutSessionService;
    }

    @Transactional(readOnly = true)
    public WatchPlanResponse getWatchPlan() {
        RoutinePlan plan = routinePlanRepository.findByActiveTrue()
                .orElseThrow(() -> new ResourceNotFoundException("No existe un plan de rutina activo"));

        List<RoutineDay> days = routineDayRepository.findByPlanIdOrderByDayOrderAsc(plan.getId());
        Map<Long, Long> exerciseCountByDayId = countExercisesByDayId(days);

        WorkoutSession openSession = workoutSessionRepository
                .findFirstByFinishedAtIsNullOrderByStartedAtDesc()
                .orElse(null);

        Long activeSid = openSession != null ? openSession.getId() : null;
        Long activeDayId = (openSession != null && openSession.getRoutineDay() != null)
                ? openSession.getRoutineDay().getId()
                : null;

        List<WatchDaySummary> daySummaries = days.stream()
                .map(d -> new WatchDaySummary(
                        d.getId(),
                        d.getName(),
                        exerciseCountByDayId.getOrDefault(d.getId(), 0L).intValue()
                ))
                .toList();

        return new WatchPlanResponse(
                plan.getId(),
                plan.getName(),
                plan.getCurrentWeek(),
                activeSid,
                activeDayId,
                daySummaries
        );
    }

    @Transactional(readOnly = true)
    public WatchDayResponse getWatchDay(Long dayId) {
        RoutineDay day = routineDayRepository.findWithPlanById(dayId)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Día de rutina no encontrado con id: " + dayId));

        List<RoutineDayExercise> dayExercises = routineDayExerciseRepository
                .findByRoutineDayIdOrderByDisplayOrderAsc(dayId);

        Long activeSessionId = workoutSessionRepository
                .findFirstByRoutineDayIdAndFinishedAtIsNullOrderByStartedAtDesc(dayId)
                .map(WorkoutSession::getId)
                .orElse(null);

        Map<Long, WorkoutSet> latestSetsByExerciseId = loadLatestWorkingSets(dayExercises);
        Map<Long, Integer> doneSetsByExerciseId = loadDoneWorkingSetsInSession(activeSessionId);

        List<WatchExerciseItem> items = dayExercises.stream()
                .map(rde -> {
                    Long exerciseId = rde.getExercise().getId();
                    WorkoutSet lastSet = latestSetsByExerciseId.get(exerciseId);
                    return new WatchExerciseItem(
                            exerciseId,
                            rde.getExercise().getShortName(),
                            rde.getExercise().isAssisted(),
                            rde.getTargetSets(),
                            rde.getTargetReps(),
                            rde.getDefaultRestSeconds(),
                            lastSet != null ? lastSet.getWeightKg() : null,
                            lastSet != null ? (int) lastSet.getReps() : null,
                            doneSetsByExerciseId.getOrDefault(exerciseId, 0)
                    );
                })
                .toList();

        return new WatchDayResponse(
                day.getId(),
                day.getName(),
                day.getPlan().getCurrentWeek(),
                activeSessionId,
                items
        );
    }

    @Transactional
    public WatchSetResponse recordWatchSet(WatchSetRequest request) {
        WorkoutSession session = resolveSession(request);

        WorkoutSet saved = workoutSessionService.recordSet(
                session,
                request.exerciseId(),
                null,
                request.weightKg(),
                request.reps(),
                request.warmupOrFalse()
        );

        return new WatchSetResponse(
                saved.getId(),
                session.getId(),
                saved.getSetNumber(),
                true
        );
    }

    @Transactional
    public WatchFinishSessionResponse finishWatchSession(Long sessionId) {
        workoutSessionService.finishSession(sessionId, null);
        return new WatchFinishSessionResponse(sessionId, true);
    }

    private WorkoutSession resolveSession(WatchSetRequest request) {
        if (request.sessionId() != null) {
            return workoutSessionRepository.findById(request.sessionId())
                    .orElseThrow(() -> new ResourceNotFoundException(
                            "Sesión de entrenamiento no encontrada con id: " + request.sessionId()));
        }

        if (request.routineDayId() == null) {
            throw new InvalidWorkoutDataException("Debe enviar 'sid' (sessionId) o 'did' (routineDayId)");
        }

        return workoutSessionRepository
                .findFirstByRoutineDayIdAndFinishedAtIsNullOrderByStartedAtDesc(request.routineDayId())
                .orElseGet(() -> {
                    RoutineDay day = routineDayRepository.findById(request.routineDayId())
                            .orElseThrow(() -> new ResourceNotFoundException(
                                    "Día de rutina no encontrado con id: " + request.routineDayId()));
                    WorkoutSession newSession = new WorkoutSession();
                    newSession.setRoutineDay(day);
                    newSession.setStartedAt(OffsetDateTime.now(ZoneOffset.UTC));
                    return workoutSessionRepository.save(newSession);
                });
    }

    private Map<Long, Long> countExercisesByDayId(List<RoutineDay> days) {
        if (days.isEmpty()) {
            return Collections.emptyMap();
        }
        List<Long> dayIds = days.stream().map(RoutineDay::getId).toList();
        return routineDayExerciseRepository
                .findByRoutineDayIdInOrderByRoutineDayIdAscDisplayOrderAsc(dayIds)
                .stream()
                .collect(Collectors.groupingBy(
                        rde -> rde.getRoutineDay().getId(),
                        Collectors.counting()
                ));
    }

    private Map<Long, Integer> loadDoneWorkingSetsInSession(Long activeSessionId) {
        if (activeSessionId == null) {
            return Collections.emptyMap();
        }
        Map<Long, Integer> counts = new HashMap<>();
        for (Object[] row : workoutSetRepository.countWorkingSetsByExerciseInSession(activeSessionId)) {
            counts.put((Long) row[0], ((Number) row[1]).intValue());
        }
        return counts;
    }

    private Map<Long, WorkoutSet> loadLatestWorkingSets(List<RoutineDayExercise> dayExercises) {
        if (dayExercises.isEmpty()) {
            return Collections.emptyMap();
        }
        List<Long> exerciseIds = dayExercises.stream()
                .map(rde -> rde.getExercise().getId())
                .distinct()
                .toList();

        return workoutSetRepository.findLatestWorkingSetsByExerciseIds(exerciseIds)
                .stream()
                .collect(Collectors.toMap(
                        ws -> ws.getExercise().getId(),
                        Function.identity(),
                        (first, ignored) -> first
                ));
    }
}
