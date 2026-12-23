package com.momez.papugym.api.dto;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.List;

public record ExerciseLastSetsResponse(
        Long exerciseId,
        String exerciseName,
        boolean isAssisted,
        Long lastSessionId,
        OffsetDateTime lastSessionDate,
        BigDecimal estimated10RmKg,
        List<WorkoutSetResponse> sets
) {
}
