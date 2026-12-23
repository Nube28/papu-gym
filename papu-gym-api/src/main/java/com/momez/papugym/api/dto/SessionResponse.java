package com.momez.papugym.api.dto;

import java.time.OffsetDateTime;
import java.util.List;

public record SessionResponse(
        Long id,
        Long routineDayId,
        String routineDayName,
        OffsetDateTime startedAt,
        OffsetDateTime finishedAt,
        String notes,
        List<WorkoutSetResponse> sets
) {
}
