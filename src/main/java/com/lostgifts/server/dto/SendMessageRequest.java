package com.lostgifts.server.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record SendMessageRequest(
        @NotBlank(message = "text is required")
        @Size(max = 1000, message = "text must be at most 1000 characters")
        String text
) {
}
