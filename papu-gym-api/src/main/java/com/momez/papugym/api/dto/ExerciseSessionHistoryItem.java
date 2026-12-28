package com.momez.papugym.api.dto;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.List;

public record ExerciseSessionHistoryItem(
        Long sessionId,
        String routineDayName,
        OffsetDateTime sessionDate,
        BigDecimal estimated10RmKg,
        List<WorkoutSetResponse> sets
) {
}
