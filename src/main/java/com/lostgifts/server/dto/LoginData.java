package com.lostgifts.server.dto;

public record LoginData(
        String token,
        String username,
        String email,
        String fullName,
        String profilePicture
) {
}
