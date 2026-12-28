package com.momez.papugym.api.controller;

import com.momez.papugym.api.dto.watch.WatchDayResponse;
import com.momez.papugym.api.dto.watch.WatchFinishSessionResponse;
import com.momez.papugym.api.dto.watch.WatchPlanResponse;
import com.momez.papugym.api.dto.watch.WatchSetRequest;
import com.momez.papugym.api.dto.watch.WatchSetResponse;
import com.momez.papugym.api.service.WatchWorkoutService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/watch")
@Tag(name = "Watch", description = "Endpoints compactos (< 2 KB, HTTP 200) optimizados para Huawei Watch GT 5")
public class WatchController {

    private final WatchWorkoutService watchWorkoutService;

    public WatchController(WatchWorkoutService watchWorkoutService) {
        this.watchWorkoutService = watchWorkoutService;
    }

    @GetMapping("/plan")
    @Operation(summary = "Obtiene el plan activo, sus días y la sesión abierta si existe (< 1 KB)")
    public WatchPlanResponse getWatchPlan() {
        return watchWorkoutService.getWatchPlan();
    }

    @GetMapping("/day/{dayId}")
    @Operation(summary = "Obtiene la rutina compacta del día para el reloj (< 2 KB)")
    public WatchDayResponse getWatchDay(@PathVariable Long dayId) {
        return watchWorkoutService.getWatchDay(dayId);
    }

    // Todos los POST de /api/v1/watch/** responden HTTP 200 OK por compatibilidad con @system.fetch en Lite Wearable
    @PostMapping("/sets")
    @Operation(summary = "Registra una serie desde el reloj con payload mínimo (HTTP 200)")
    public WatchSetResponse recordWatchSet(@Valid @RequestBody WatchSetRequest request) {
        return watchWorkoutService.recordWatchSet(request);
    }

    @PostMapping("/sessions/{sessionId}/finish")
    @Operation(summary = "Finaliza una sesión activa desde el reloj (HTTP 200)")
    public WatchFinishSessionResponse finishWatchSession(@PathVariable Long sessionId) {
        return watchWorkoutService.finishWatchSession(sessionId);
    }
}
