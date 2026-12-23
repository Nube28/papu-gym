package com.momez.papugym.api.service;

import com.momez.papugym.api.entity.WorkoutSet;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class ExerciseHistoryServiceTest {

    private final ExerciseHistoryService service = new ExerciseHistoryService(null, null, null);

    @Test
    void calculatesExactIdentityForTenReps() {
        WorkoutSet set = setOf("60.00", 10, false);

        BigDecimal estimated10Rm = service.calculateEstimated10Rm(List.of(set));

        assertThat(estimated10Rm).isEqualByComparingTo("60.00");
    }

    @Test
    void picksHighestWorkingSetAndIgnoresWarmupSets() {
        WorkoutSet warmup = setOf("100.00", 12, true);
        WorkoutSet working1 = setOf("80.00", 8, false);  // 1RM = 101.333, 10RM = 76.00
        WorkoutSet working2 = setOf("80.00", 10, false); // 1RM = 106.667, 10RM = 80.00

        BigDecimal estimated10Rm = service.calculateEstimated10Rm(List.of(warmup, working1, working2));

        assertThat(estimated10Rm).isEqualByComparingTo("80.00");
    }

    @Test
    void returnsNullForAssistedNegativeWeights() {
        WorkoutSet assisted1 = setOf("-24.00", 10, false);
        WorkoutSet assisted2 = setOf("-32.00", 12, false);

        BigDecimal estimated10Rm = service.calculateEstimated10Rm(List.of(assisted1, assisted2));

        assertThat(estimated10Rm).isNull();
    }

    private WorkoutSet setOf(String weightKg, int reps, boolean warmup) {
        WorkoutSet ws = new WorkoutSet();
        ws.setWeightKg(new BigDecimal(weightKg));
        ws.setReps((short) reps);
        ws.setWarmup(warmup);
        return ws;
    }
}
