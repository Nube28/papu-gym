package com.momez.papugym.api.controller;

import com.momez.papugym.api.dto.ExerciseHistoryResponse;
import com.momez.papugym.api.dto.ExerciseLastSetsResponse;
import com.momez.papugym.api.service.ExerciseHistoryService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/exercises")
@Tag(name = "Exercises", description = "Historial de ejercicios y métricas calculadas")
public class ExerciseController {

    private final ExerciseHistoryService exerciseHistoryService;

    public ExerciseController(ExerciseHistoryService exerciseHistoryService) {
        this.exerciseHistoryService = exerciseHistoryService;
    }

    @GetMapping("/{id}/last-sets")
    @Operation(summary = "Obtiene las series de la última sesión del ejercicio y su 10RM estimado")
    public ExerciseLastSetsResponse getLastSets(
            @PathVariable Long id,
            @RequestParam(required = false) Long excludeSessionId
    ) {
        return exerciseHistoryService.getLastSets(id, excludeSessionId);
    }

    @GetMapping("/{id}/history")
    @Operation(summary = "Obtiene el historial cronológico y progresión 10RM del ejercicio para gráfica")
    public ExerciseHistoryResponse getHistory(
            @PathVariable Long id,
            @RequestParam(defaultValue = "15") int limit
    ) {
        return exerciseHistoryService.getExerciseHistory(id, limit);
    }
}
