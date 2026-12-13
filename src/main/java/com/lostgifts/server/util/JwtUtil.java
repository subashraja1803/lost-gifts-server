package com.lostgifts.server.util;

import com.lostgifts.server.config.AppProperties;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.springframework.stereotype.Component;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.Date;
import java.util.Optional;
import java.util.UUID;

/**
 * Issues and verifies HS256 JWT tokens carrying the authenticated user's username.
 */
@Component
public class JwtUtil {

    private static final int MIN_HS256_KEY_BYTES = 32;
    private final AppProperties properties;

    public JwtUtil(AppProperties properties) {
        this.properties = properties;
    }

    public String generateToken(String username) {
        SecretKey key = signingKey();
        Date now = new Date();
        Date expiry = new Date(now.getTime() + properties.getJwtExpirationMs());

        return Jwts.builder()
                .id(UUID.randomUUID().toString())
                .claim("username", username)
                .issuedAt(now)
                .expiration(expiry)
                .signWith(key, Jwts.SIG.HS256)
                .compact();
    }

    public Optional<Claims> parseClaims(String token) {
        if (token == null || token.isBlank()) {
            return Optional.empty();
        }
        try {
            Claims claims = Jwts.parser()
                    .verifyWith(signingKey())
                    .build()
                    .parseSignedClaims(token)
                    .getPayload();
            return Optional.of(claims);
        } catch (JwtException | IllegalArgumentException ex) {
            return Optional.empty();
        }
    }

    private SecretKey signingKey() {
        String secret = properties.getJwtSecret();
        if (secret == null || secret.isEmpty()) {
            throw new IllegalStateException("JWT_PVT_KEY is not configured");
        }
        byte[] rawBytes = secret.getBytes(StandardCharsets.UTF_8);
        byte[] keyBytes = rawBytes.length < MIN_HS256_KEY_BYTES
                ? Arrays.copyOf(rawBytes, MIN_HS256_KEY_BYTES)
                : rawBytes;
        return Keys.hmacShaKeyFor(keyBytes);
    }
}
