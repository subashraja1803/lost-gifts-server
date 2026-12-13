package com.lostgifts.server.service;

import com.lostgifts.server.config.AppProperties;
import com.lostgifts.server.util.JwtUtil;
import io.jsonwebtoken.Claims;
import org.springframework.stereotype.Service;

import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Tracks active login sessions with a sliding inactivity timeout (default 8 hours).
 */
@Service
public class SessionService {

    private final JwtUtil jwtUtil;
    private final long maxInactivityMs;
    private final Map<String, SessionEntry> activeSessions = new ConcurrentHashMap<>();

    public SessionService(JwtUtil jwtUtil, AppProperties properties) {
        this.jwtUtil = jwtUtil;
        this.maxInactivityMs = properties.getSessionInactivityMs();
    }

    public void createSession(String token, String username) {
        long now = System.currentTimeMillis();
        activeSessions.put(token, new SessionEntry(username, now, false));
    }

    /**
     * Validates the token and updates {@code lastActivityAt} if still within the inactivity window.
     */
    public Optional<String> validateAndTouch(String token) {
        Optional<Claims> claimsOpt = jwtUtil.parseClaims(token);
        if (claimsOpt.isEmpty()) {
            return Optional.empty();
        }
        Claims claims = claimsOpt.get();
        String username = claims.get("username", String.class);
        if (username == null || username.isBlank()) {
            return Optional.empty();
        }

        long now = System.currentTimeMillis();
        SessionEntry existing = activeSessions.get(token);
        if (existing != null) {
            if (existing.revoked()) {
                return Optional.empty();
            }
            if (now - existing.lastActivityAt() > maxInactivityMs) {
                activeSessions.remove(token);
                return Optional.empty();
            }
            activeSessions.put(token, new SessionEntry(username, now, false));
            return Optional.of(username);
        }

        // Token was issued before a server restart; enforce max inactivity from issuedAt if available.
        long issuedAt = claims.getIssuedAt() != null ? claims.getIssuedAt().getTime() : now;
        if (now - issuedAt > maxInactivityMs) {
            return Optional.empty();
        }
        activeSessions.put(token, new SessionEntry(username, now, false));
        return Optional.of(username);
    }

    public void invalidateSession(String token) {
        if (token != null && !token.isBlank()) {
            SessionEntry existing = activeSessions.get(token);
            String username = existing != null ? existing.username() : "";
            activeSessions.put(token, new SessionEntry(username, System.currentTimeMillis(), true));
        }
    }

    private record SessionEntry(String username, long lastActivityAt, boolean revoked) {
    }
}
