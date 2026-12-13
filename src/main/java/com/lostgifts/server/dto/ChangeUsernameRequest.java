package com.lostgifts.server.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record ChangeUsernameRequest(
        @NotBlank(message = "newUsername is required")
        @Pattern(regexp = "^[a-zA-Z0-9]+$", message = "newUsername must be alphanumeric")
        @Size(max = 30, message = "newUsername must be at most 30 characters")
        String newUsername
) {
}
