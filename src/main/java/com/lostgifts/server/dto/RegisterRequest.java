package com.lostgifts.server.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record RegisterRequest(
        @NotBlank(message = "username is required")
        @Pattern(regexp = "^[a-zA-Z0-9]+$", message = "username must be alphanumeric")
        @Size(max = 30, message = "username must be at most 30 characters")
        String username,

        @NotBlank(message = "password is required")
        String password,

        @NotBlank(message = "email is required")
        @Email(regexp = "^[^\\s@]+@[^\\s@]+\\.[^\\s@]+$", message = "email must be valid")
        String email,

        @NotBlank(message = "fullName is required")
        @Size(max = 50, message = "fullName must be at most 50 characters")
        String fullName
) {
}
