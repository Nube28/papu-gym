package com.momez.papugym.api.dto;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.List;

public record ExerciseHistoryResponse(
        Long exerciseId,
        String exerciseName,
        String equipment,
        boolean isAssisted,
        int totalWorkouts,
        BigDecimal latestWeightKg,
        BigDecimal best10RmKg,
        List<ExerciseSessionHistoryItem> sessions
) {
}
