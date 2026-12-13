package com.lostgifts.server.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record ResetPasswordRequest(
        @NotBlank(message = "email is required")
        @Email(regexp = "^[^\\s@]+@[^\\s@]+\\.[^\\s@]+$", message = "email must be valid")
        String email,

        @NotBlank(message = "otp is required")
        @Size(min = 6, max = 6, message = "otp must be exactly 6 characters")
        String otp,

        @NotBlank(message = "newPassword is required")
        String newPassword
) {
}
