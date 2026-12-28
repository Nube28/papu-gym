package com.momez.papugym.api.dto;

import java.math.BigDecimal;
import java.time.OffsetDateTime;

public record AnalyticsSetRowResponse(
        Long setId,
        Long sessionId,
        OffsetDateTime sessionDate,
        String routineDayName,
        Long exerciseId,
        String exerciseName,
        String muscleGroup,
        boolean isAssisted,
        int setNumber,
        boolean isWarmup,
        BigDecimal weightKg,
        int reps,
        BigDecimal estimated10RmKg,
        String sessionNotes
) {
}
