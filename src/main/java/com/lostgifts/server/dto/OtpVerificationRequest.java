package com.lostgifts.server.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record OtpVerificationRequest(
        @NotBlank(message = "otp is required")
        @Size(min = 6, max = 6, message = "otp must be exactly 6 characters")
        String otp
) {
}
