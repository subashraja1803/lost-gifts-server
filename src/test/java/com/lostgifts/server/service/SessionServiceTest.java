package com.lostgifts.server.service;

import com.lostgifts.server.config.AppProperties;
import com.lostgifts.server.util.JwtUtil;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SessionServiceTest {

    @Test
    void sessionExpiresAfterInactivityTimeoutAndCanBeInvalidated() throws InterruptedException {
        AppProperties props = new AppProperties();
        props.setJwtSecret("this-is-a-32-byte-jwt-secret-key!");
        props.setSessionInactivityMs(60L);

        JwtUtil jwtUtil = new JwtUtil(props);
        SessionService sessionService = new SessionService(jwtUtil, props);

        String token = jwtUtil.generateToken("alice");
        sessionService.createSession(token, "alice");

        assertEquals("alice", sessionService.validateAndTouch(token).orElseThrow());

        Thread.sleep(90L);
        assertTrue(sessionService.validateAndTouch(token).isEmpty());

        String token2 = jwtUtil.generateToken("bob");
        sessionService.createSession(token2, "bob");
        sessionService.invalidateSession(token2);
        assertTrue(sessionService.validateAndTouch(token2).isEmpty());
    }
}
