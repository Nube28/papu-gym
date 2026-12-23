package com.momez.papugym.api.dto.watch;

import java.util.List;

public record WatchDayResponse(
        Long dayId,
        String day,
        int week,
        Long sid,
        List<WatchExerciseItem> ex
) {
}
