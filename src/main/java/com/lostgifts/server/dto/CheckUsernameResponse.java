package com.lostgifts.server.dto;

import com.fasterxml.jackson.annotation.JsonProperty;

public record CheckUsernameResponse(
        @JsonProperty("isUnique")
        boolean isUnique
) {
}
