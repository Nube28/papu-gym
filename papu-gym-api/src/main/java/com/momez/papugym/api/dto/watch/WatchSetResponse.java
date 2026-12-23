package com.momez.papugym.api.dto.watch;

import com.fasterxml.jackson.annotation.JsonProperty;

public record WatchSetResponse(
        @JsonProperty("id")
        Long setId,

        @JsonProperty("sid")
        Long sessionId,

        @JsonProperty("n")
        int setNumber,

        @JsonProperty("ok")
        boolean ok
) {
}
