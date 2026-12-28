package com.momez.papugym.api.controller;

import com.momez.papugym.api.dto.AnalyticsSetRowResponse;
import com.momez.papugym.api.service.AnalyticsService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/v1/analytics")
@Tag(name = "Analytics", description = "Datos agregados para gráficas de progreso y exportación a Excel")
public class AnalyticsController {

    private final AnalyticsService analyticsService;

    public AnalyticsController(AnalyticsService analyticsService) {
        this.analyticsService = analyticsService;
    }

    @GetMapping("/sets")
    @Operation(summary = "Devuelve todas las series registradas con su 10RM para gráficas y exportación CSV/Excel")
    public List<AnalyticsSetRowResponse> getAllSetsForAnalytics() {
        return analyticsService.getAllSetRows();
    }
}
