package com.lostgifts.server.dto;

import jakarta.validation.constraints.Size;

public record UpdateProfilePictureRequest(
        @Size(max = 500000, message = "Profile picture payload is too large")
        String profilePicture
) {
}
