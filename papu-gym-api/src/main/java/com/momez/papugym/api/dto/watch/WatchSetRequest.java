package com.momez.papugym.api.dto.watch;

import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

import java.math.BigDecimal;

public record WatchSetRequest(
        @JsonProperty("sid")
        Long sessionId,

        @JsonProperty("did")
        Long routineDayId,

        @NotNull(message = "eid es obligatorio")
        @JsonProperty("eid")
        Long exerciseId,

        @NotNull(message = "w es obligatorio")
        @DecimalMin(value = "-999.99", message = "w no puede ser menor a -999.99")
        @DecimalMax(value = "999.99", message = "w no puede ser mayor a 999.99")
        @JsonProperty("w")
        BigDecimal weightKg,

        @NotNull(message = "r es obligatorio")
        @Min(value = 1, message = "r debe ser mayor o igual a 1")
        @Max(value = 500, message = "r no puede exceder 500")
        @JsonProperty("r")
        Integer reps,

        @JsonProperty("wu")
        Boolean warmup
) {
    public boolean warmupOrFalse() {
        return Boolean.TRUE.equals(warmup);
    }
}
