package com.momez.papugym.api.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record CreateSessionRequest(
        @NotNull(message = "routineDayId es obligatorio")
        Long routineDayId,

        @Size(max = 500, message = "notes no puede exceder 500 caracteres")
        String notes
) {
}
