package com.momez.papugym.api.dto;

import java.time.OffsetDateTime;

public record SessionSummaryResponse(
        Long id,
        Long routineDayId,
        String routineDayName,
        OffsetDateTime startedAt,
        OffsetDateTime finishedAt,
        int totalSets,
        String notes
) {
}
