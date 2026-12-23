package com.momez.papugym.api.dto;

import jakarta.validation.constraints.Size;

public record FinishSessionRequest(
        @Size(max = 500, message = "notes no puede exceder 500 caracteres")
        String notes
) {
}
