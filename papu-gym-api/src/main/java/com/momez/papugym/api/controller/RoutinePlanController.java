package com.momez.papugym.api.controller;

import com.momez.papugym.api.dto.ActivePlanResponse;
import com.momez.papugym.api.service.RoutinePlanService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/plans")
@Tag(name = "Plans", description = "Gestión del plan de rutina activo")
public class RoutinePlanController {

    private final RoutinePlanService routinePlanService;

    public RoutinePlanController(RoutinePlanService routinePlanService) {
        this.routinePlanService = routinePlanService;
    }

    @GetMapping("/active")
    @Operation(summary = "Obtiene el plan activo con sus días y ejercicios ordenados")
    public ActivePlanResponse getActivePlan() {
        return routinePlanService.getActivePlan();
    }
}
