package com.lostgifts.server.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;

public record UpdateRequestStatusRequest(
        @NotBlank(message = "status is required")
        @Pattern(
                regexp = "^(PENDING|ACCEPTED|RETURNED|DECLINED)$",
                message = "status must be PENDING, ACCEPTED, RETURNED, or DECLINED"
        )
        String status
) {
}
