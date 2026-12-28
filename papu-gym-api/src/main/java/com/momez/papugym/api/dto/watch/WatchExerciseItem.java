package com.momez.papugym.api.dto.watch;

import java.math.BigDecimal;

public record WatchExerciseItem(
        Long id,
        String n,
        boolean asst,
        int ts,
        String tr,
        int rest,
        BigDecimal lw,
        Integer lr,
        int dn
) {
}
