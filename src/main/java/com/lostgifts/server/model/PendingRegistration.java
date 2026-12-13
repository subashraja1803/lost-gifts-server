package com.lostgifts.server.model;

import java.time.Instant;

/**
 * In-memory representation of a registration awaiting OTP verification.
 */
public record PendingRegistration(
        String username,
        String email,
        String encryptedPassword,
        String fullName,
        String otp,
        Instant createdAt
) {
}
