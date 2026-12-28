package com.momez.papugym.api.service;

import com.momez.papugym.api.dto.CreateSessionRequest;
import com.momez.papugym.api.dto.CreateWorkoutSetRequest;
import com.momez.papugym.api.dto.FinishSessionRequest;
import com.momez.papugym.api.dto.SessionResponse;
import com.momez.papugym.api.dto.SessionSummaryResponse;
import com.momez.papugym.api.dto.WorkoutSetResponse;
import com.momez.papugym.api.entity.Exercise;
import com.momez.papugym.api.entity.RoutineDay;
import com.momez.papugym.api.entity.WorkoutSession;
import com.momez.papugym.api.entity.WorkoutSet;
import com.momez.papugym.api.exception.BusinessConflictException;
import com.momez.papugym.api.exception.InvalidWorkoutDataException;
import com.momez.papugym.api.exception.ResourceNotFoundException;
import com.momez.papugym.api.repository.ExerciseRepository;
import com.momez.papugym.api.repository.RoutineDayRepository;
import com.momez.papugym.api.repository.WorkoutSessionRepository;
import com.momez.papugym.api.repository.WorkoutSetRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

@Service
public class WorkoutSessionService {

    private final WorkoutSessionRepository workoutSessionRepository;
    private final WorkoutSetRepository workoutSetRepository;
    private final RoutineDayRepository routineDayRepository;
    private final ExerciseRepository exerciseRepository;

    public WorkoutSessionService(
            WorkoutSessionRepository workoutSessionRepository,
            WorkoutSetRepository workoutSetRepository,
            RoutineDayRepository routineDayRepository,
            ExerciseRepository exerciseRepository
    ) {
        this.workoutSessionRepository = workoutSessionRepository;
        this.workoutSetRepository = workoutSetRepository;
        this.routineDayRepository = routineDayRepository;
        this.exerciseRepository = exerciseRepository;
    }

    @Transactional(readOnly = true)
    public Optional<SessionResponse> getActiveSession() {
        return workoutSessionRepository.findFirstByFinishedAtIsNullOrderByStartedAtDesc()
                .map(session -> {
                    List<WorkoutSet> sets = workoutSetRepository
                            .findBySessionIdOrderByCompletedAtAscIdAsc(session.getId());
                    return toSessionResponse(session, sets);
                });
    }

    @Transactional(readOnly = true)
    public SessionResponse getSessionById(Long sessionId) {
        WorkoutSession session = workoutSessionRepository.findWithRoutineDayById(sessionId)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Sesión de entrenamiento no encontrada con id: " + sessionId));
        List<WorkoutSet> sets = workoutSetRepository
                .findBySessionIdOrderByCompletedAtAscIdAsc(session.getId());
        return toSessionResponse(session, sets);
    }

    @Transactional(readOnly = true)
    public List<SessionSummaryResponse> listSessions(LocalDate fromDate, LocalDate toDate) {
        LocalDate effectiveTo = toDate != null ? toDate : LocalDate.now(ZoneOffset.UTC);
        LocalDate effectiveFrom = fromDate != null ? fromDate : effectiveTo.minusDays(30);

        OffsetDateTime from = effectiveFrom.atStartOfDay().atOffset(ZoneOffset.UTC);
        OffsetDateTime to = effectiveTo.plusDays(1).atStartOfDay().atOffset(ZoneOffset.UTC).minusNanos(1);

        List<WorkoutSession> sessions = workoutSessionRepository
                .findByStartedAtBetweenOrderByStartedAtDesc(from, to);

        Map<Long, Integer> setCounts = loadSetCounts(sessions);

        return sessions.stream()
                .map(s -> {
                    RoutineDay day = s.getRoutineDay();
                    return new SessionSummaryResponse(
                            s.getId(),
                            day != null ? day.getId() : null,
                            day != null ? day.getName() : null,
                            s.getStartedAt(),
                            s.getFinishedAt(),
                            setCounts.getOrDefault(s.getId(), 0),
                            s.getNotes()
                    );
                })
                .toList();
    }

    private Map<Long, Integer> loadSetCounts(List<WorkoutSession> sessions) {
        if (sessions.isEmpty()) {
            return Collections.emptyMap();
        }
        List<Long> ids = sessions.stream().map(WorkoutSession::getId).toList();
        Map<Long, Integer> counts = new HashMap<>();
        for (Object[] row : workoutSetRepository.countSetsBySessionIds(ids)) {
            counts.put((Long) row[0], ((Number) row[1]).intValue());
        }
        return counts;
    }

    @Transactional
    public SessionResponse startSession(CreateSessionRequest request) {
        RoutineDay routineDay = routineDayRepository.findById(request.routineDayId())
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Día de rutina no encontrado con id: " + request.routineDayId()));

        WorkoutSession session = new WorkoutSession();
        session.setRoutineDay(routineDay);
        session.setStartedAt(OffsetDateTime.now(ZoneOffset.UTC));
        session.setNotes(request.notes());

        WorkoutSession saved = workoutSessionRepository.save(session);
        return toSessionResponse(saved, List.of());
    }

    @Transactional
    public SessionResponse finishSession(Long sessionId, FinishSessionRequest request) {
        WorkoutSession session = workoutSessionRepository.findWithRoutineDayById(sessionId)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Sesión de entrenamiento no encontrada con id: " + sessionId));

        if (session.getFinishedAt() != null) {
            throw new BusinessConflictException("La sesión " + sessionId + " ya fue finalizada");
        }

        session.setFinishedAt(OffsetDateTime.now(ZoneOffset.UTC));
        if (request != null && request.notes() != null) {
            session.setNotes(request.notes());
        }

        WorkoutSession saved = workoutSessionRepository.save(session);
        List<WorkoutSet> sets = workoutSetRepository.findBySessionIdOrderByCompletedAtAscIdAsc(saved.getId());
        return toSessionResponse(saved, sets);
    }

    @Transactional
    public WorkoutSetResponse addSet(Long sessionId, CreateWorkoutSetRequest request) {
        WorkoutSession session = workoutSessionRepository.findById(sessionId)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Sesión de entrenamiento no encontrada con id: " + sessionId));

        WorkoutSet saved = recordSet(
                session,
                request.exerciseId(),
                request.setNumber(),
                request.weightKg(),
                request.reps(),
                request.warmupOrFalse()
        );
        return toWorkoutSetResponse(saved);
    }

    @Transactional
    public WorkoutSet recordSet(
            WorkoutSession session,
            Long exerciseId,
            Integer requestedSetNumber,
            BigDecimal weightKg,
            int reps,
            boolean warmup
    ) {
        if (session.getFinishedAt() != null) {
            throw new BusinessConflictException(
                    "No se pueden agregar series a la sesión finalizada con id: " + session.getId());
        }

        Exercise exercise = exerciseRepository.findById(exerciseId)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Ejercicio no encontrado con id: " + exerciseId));

        if (!exercise.isAssisted() && weightKg.compareTo(BigDecimal.ZERO) < 0) {
            throw new InvalidWorkoutDataException(
                    "El ejercicio '" + exercise.getName() + "' no es asistido y no acepta pesos negativos");
        }

        short setNumber = (requestedSetNumber != null)
                ? requestedSetNumber.shortValue()
                : (short) (workoutSetRepository.findMaxSetNumber(session.getId(), exerciseId) + 1);

        WorkoutSet workoutSet = new WorkoutSet();
        workoutSet.setSession(session);
        workoutSet.setExercise(exercise);
        workoutSet.setSetNumber(setNumber);
        workoutSet.setWeightKg(weightKg.setScale(2, RoundingMode.HALF_UP));
        workoutSet.setReps((short) reps);
        workoutSet.setWarmup(warmup);
        workoutSet.setCompletedAt(OffsetDateTime.now(ZoneOffset.UTC));

        return workoutSetRepository.save(workoutSet);
    }

    public static WorkoutSetResponse toWorkoutSetResponse(WorkoutSet ws) {
        return new WorkoutSetResponse(
                ws.getId(),
                ws.getSession().getId(),
                ws.getExercise().getId(),
                ws.getSetNumber(),
                ws.getWeightKg(),
                ws.getReps(),
                ws.isWarmup(),
                ws.getCompletedAt()
        );
    }

    private SessionResponse toSessionResponse(WorkoutSession session, List<WorkoutSet> sets) {
        RoutineDay routineDay = session.getRoutineDay();
        return new SessionResponse(
                session.getId(),
                routineDay != null ? routineDay.getId() : null,
                routineDay != null ? routineDay.getName() : null,
                session.getStartedAt(),
                session.getFinishedAt(),
                session.getNotes(),
                sets.stream().map(WorkoutSessionService::toWorkoutSetResponse).toList()
        );
    }
}
