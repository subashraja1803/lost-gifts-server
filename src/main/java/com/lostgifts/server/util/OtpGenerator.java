package com.lostgifts.server.util;

import java.security.SecureRandom;

/**
 * Generates cryptographically strong numeric OTP codes.
 */
public final class OtpGenerator {

    private static final SecureRandom SECURE_RANDOM = new SecureRandom();

    private OtpGenerator() {
    }

    public static String generateNumericOtp(int digits) {
        if (digits <= 0) {
            throw new IllegalArgumentException("OTP length must be positive");
        }
        StringBuilder sb = new StringBuilder(digits);
        for (int i = 0; i < digits; i++) {
            sb.append(SECURE_RANDOM.nextInt(10));
        }
        return sb.toString();
    }
}
