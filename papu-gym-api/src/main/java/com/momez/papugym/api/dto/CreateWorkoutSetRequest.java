package com.momez.papugym.api.dto;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

import java.math.BigDecimal;

public record CreateWorkoutSetRequest(
        @NotNull(message = "exerciseId es obligatorio")
        Long exerciseId,

        @Min(value = 1, message = "setNumber debe ser mayor o igual a 1")
        @Max(value = 100, message = "setNumber no puede exceder 100")
        Integer setNumber,

        @NotNull(message = "weightKg es obligatorio")
        @DecimalMin(value = "-999.99", message = "weightKg no puede ser menor a -999.99")
        @DecimalMax(value = "999.99", message = "weightKg no puede ser mayor a 999.99")
        BigDecimal weightKg,

        @NotNull(message = "reps es obligatorio")
        @Min(value = 1, message = "reps debe ser mayor o igual a 1")
        @Max(value = 500, message = "reps no puede exceder 500")
        Integer reps,

        Boolean isWarmup
) {
    public boolean warmupOrFalse() {
        return Boolean.TRUE.equals(isWarmup);
    }
}
