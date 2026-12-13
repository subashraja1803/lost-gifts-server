package com.lostgifts.server.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record ReportItemRequest(
        @NotBlank(message = "reason is required")
        @Size(max = 120, message = "reason must be at most 120 characters")
        String reason,

        @Size(max = 500, message = "details must be at most 500 characters")
        String details
) {
}
