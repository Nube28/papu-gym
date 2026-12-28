package com.momez.papugym.api.dto.watch;

import com.fasterxml.jackson.annotation.JsonProperty;

public record WatchFinishSessionResponse(
        @JsonProperty("sid")
        Long sessionId,

        @JsonProperty("ok")
        boolean ok
) {
}
