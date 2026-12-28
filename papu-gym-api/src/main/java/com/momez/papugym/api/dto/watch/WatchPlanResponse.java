package com.momez.papugym.api.dto.watch;

import java.util.List;

public record WatchPlanResponse(
        Long planId,
        String plan,
        int week,
        Long activeSid,
        Long activeDayId,
        List<WatchDaySummary> days
) {
}
