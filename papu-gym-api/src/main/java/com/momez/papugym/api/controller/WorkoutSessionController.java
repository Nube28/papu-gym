package com.momez.papugym.api.controller;

import com.momez.papugym.api.dto.CreateSessionRequest;
import com.momez.papugym.api.dto.CreateWorkoutSetRequest;
import com.momez.papugym.api.dto.FinishSessionRequest;
import com.momez.papugym.api.dto.SessionResponse;
import com.momez.papugym.api.dto.SessionSummaryResponse;
import com.momez.papugym.api.dto.WorkoutSetResponse;
import com.momez.papugym.api.service.WorkoutSessionService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;
import java.util.List;

@RestController
@RequestMapping("/api/v1/sessions")
@Tag(name = "Sessions", description = "Registro de sesiones y series de entrenamiento")
public class WorkoutSessionController {

    private final WorkoutSessionService workoutSessionService;

    public WorkoutSessionController(WorkoutSessionService workoutSessionService) {
        this.workoutSessionService = workoutSessionService;
    }

    @GetMapping("/active")
    @Operation(summary = "Obtiene la sesión en curso (con series de reloj o celular) o 204 si no hay ninguna")
    public ResponseEntity<SessionResponse> getActiveSession() {
        return workoutSessionService.getActiveSession()
                .map(ResponseEntity::ok)
                .orElseGet(() -> ResponseEntity.noContent().build());
    }

    @GetMapping("/{id}")
    @Operation(summary = "Obtiene el detalle completo y series de una sesión específica")
    public SessionResponse getSessionById(@PathVariable Long id) {
        return workoutSessionService.getSessionById(id);
    }

    @GetMapping
    @Operation(summary = "Lista sesiones en un rango de fechas para el calendario semanal e historial")
    public List<SessionSummaryResponse> listSessions(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to
    ) {
        return workoutSessionService.listSessions(from, to);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Inicia una nueva sesión de entrenamiento para un día de rutina")
    public SessionResponse startSession(@Valid @RequestBody CreateSessionRequest request) {
        return workoutSessionService.startSession(request);
    }

    @PatchMapping("/{id}/finish")
    @Operation(summary = "Finaliza una sesión de entrenamiento en curso")
    public SessionResponse finishSession(
            @PathVariable Long id,
            @Valid @RequestBody(required = false) FinishSessionRequest request
    ) {
        return workoutSessionService.finishSession(id, request);
    }

    @PostMapping("/{id}/sets")
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Registra una serie en la sesión (soporta pesos negativos para asistidos)")
    public WorkoutSetResponse addSet(
            @PathVariable Long id,
            @Valid @RequestBody CreateWorkoutSetRequest request
    ) {
        return workoutSessionService.addSet(id, request);
    }
}
