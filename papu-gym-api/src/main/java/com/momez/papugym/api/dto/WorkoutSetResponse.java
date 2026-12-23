package com.momez.papugym.api.dto;

import java.math.BigDecimal;
import java.time.OffsetDateTime;

public record WorkoutSetResponse(
        Long id,
        Long sessionId,
        Long exerciseId,
        int setNumber,
        BigDecimal weightKg,
        int reps,
        boolean isWarmup,
        OffsetDateTime completedAt
) {
}
