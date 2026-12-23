package com.momez.papugym.api.dto;

import java.util.List;

public record RoutineDayResponse(
        Long id,
        String name,
        int dayOrder,
        List<RoutineDayExerciseResponse> exercises
) {
}
