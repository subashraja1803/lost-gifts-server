package com.lostgifts.server.util;

import com.lostgifts.server.config.AppProperties;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.junit.jupiter.api.Test;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class JwtUtilTest {

    @Test
    void generateTokenContainsUsernameAndEightHourExpiry() {
        AppProperties props = new AppProperties();
        String secret = "this-is-a-32-byte-jwt-secret-key!";
        props.setJwtSecret(secret);
        props.setJwtExpirationMs(8 * 60 * 60 * 1000L);

        JwtUtil jwtUtil = new JwtUtil(props);
        String token = jwtUtil.generateToken("alice123");

        SecretKey key = Keys.hmacShaKeyFor(secret.getBytes(StandardCharsets.UTF_8));
        Claims claims = Jwts.parser().verifyWith(key).build().parseSignedClaims(token).getPayload();

        assertEquals("alice123", claims.get("username", String.class));
        assertNotNull(claims.getExpiration());
        long ttlMs = claims.getExpiration().getTime() - claims.getIssuedAt().getTime();
        assertTrue(ttlMs >= 7 * 60 * 60 * 1000L && ttlMs <= 8 * 60 * 60 * 1000L);
    }

    @Test
    void generateTokenSupportsShortSecretViaRfc2104ZeroPadding() {
        AppProperties props = new AppProperties();
        String shortSecret = "short-key";
        props.setJwtSecret(shortSecret);

        JwtUtil jwtUtil = new JwtUtil(props);
        String token = jwtUtil.generateToken("bob");

        byte[] padded = Arrays.copyOf(shortSecret.getBytes(StandardCharsets.UTF_8), 32);
        Claims claims = Jwts.parser()
                .verifyWith(Keys.hmacShaKeyFor(padded))
                .build()
                .parseSignedClaims(token)
                .getPayload();

        assertEquals("bob", claims.get("username", String.class));
    }

    @Test
    void generateTokenThrowsWhenSecretMissing() {
        AppProperties props = new AppProperties();
        JwtUtil jwtUtil = new JwtUtil(props);
        assertThrows(IllegalStateException.class, () -> jwtUtil.generateToken("alice"));
    }
}
