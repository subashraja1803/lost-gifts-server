package com.lostgifts.server.repository;

import com.lostgifts.server.config.AppProperties;
import com.lostgifts.server.model.PendingRegistration;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.time.Instant;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Thread-safe in-memory store for pending OTP registrations with TTL cleanup.
 */
@Component
public class PendingRegistrationStore {

    private final Map<String, PendingRegistration> pendingByOtp = new ConcurrentHashMap<>();
    private final Map<String, String> otpByEmail = new ConcurrentHashMap<>();
    private final Duration ttl;

    public PendingRegistrationStore(AppProperties properties) {
        this.ttl = Duration.ofMinutes(Math.max(1, properties.getOtpExpirationMinutes()));
    }

    public void save(PendingRegistration registration) {
        purgeExpired();
        String previousOtp = otpByEmail.put(registration.email(), registration.otp());
        if (previousOtp != null) {
            pendingByOtp.remove(previousOtp);
        }
        pendingByOtp.put(registration.otp(), registration);
    }

    public Optional<PendingRegistration> findValidByOtp(String otp) {
        purgeExpired();
        PendingRegistration pending = pendingByOtp.get(otp);
        if (pending == null || isExpired(pending)) {
            if (pending != null) {
                remove(pending);
            }
            return Optional.empty();
        }
        return Optional.of(pending);
    }

    public void remove(PendingRegistration registration) {
        pendingByOtp.remove(registration.otp(), registration);
        otpByEmail.remove(registration.email(), registration.otp());
    }

    private void purgeExpired() {
        pendingByOtp.values().removeIf(entry -> {
            if (isExpired(entry)) {
                otpByEmail.remove(entry.email(), entry.otp());
                return true;
            }
            return false;
        });
    }

    private boolean isExpired(PendingRegistration registration) {
        return Instant.now().isAfter(registration.createdAt().plus(ttl));
    }
}
