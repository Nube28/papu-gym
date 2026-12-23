package com.momez.papugym.api.dto;

import java.util.List;

public record ActivePlanResponse(
        Long id,
        String name,
        int currentWeek,
        List<RoutineDayResponse> days
) {
}
