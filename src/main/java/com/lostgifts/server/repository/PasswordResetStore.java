package com.lostgifts.server.repository;

import com.lostgifts.server.config.AppProperties;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.time.Instant;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Thread-safe in-memory store for forgot-password OTP codes keyed by email with TTL expiry.
 */
@Component
public class PasswordResetStore {

    private final Map<String, ResetEntry> entriesByEmail = new ConcurrentHashMap<>();
    private final Duration ttl;

    public PasswordResetStore(AppProperties properties) {
        this.ttl = Duration.ofMinutes(Math.max(1, properties.getOtpExpirationMinutes()));
    }

    public void save(String email, String otp) {
        purgeExpired();
        entriesByEmail.put(normalizeEmail(email), new ResetEntry(otp, Instant.now()));
    }

    public boolean isValid(String email, String otp) {
        purgeExpired();
        ResetEntry entry = entriesByEmail.get(normalizeEmail(email));
        if (entry == null || isExpired(entry)) {
            if (entry != null) {
                entriesByEmail.remove(normalizeEmail(email), entry);
            }
            return false;
        }
        return entry.otp().equals(otp);
    }

    public boolean verifyAndConsume(String email, String otp) {
        String key = normalizeEmail(email);
        if (!isValid(key, otp)) {
            return false;
        }
        entriesByEmail.remove(key);
        return true;
    }

    private void purgeExpired() {
        entriesByEmail.values().removeIf(this::isExpired);
    }

    private boolean isExpired(ResetEntry entry) {
        return Instant.now().isAfter(entry.createdAt().plus(ttl));
    }

    private static String normalizeEmail(String email) {
        return email == null ? "" : email.trim().toLowerCase();
    }

    private record ResetEntry(String otp, Instant createdAt) {
    }
}
