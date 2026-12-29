package com.codeforge.backend.config;

import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.web.server.ResponseStatusException;

import static org.junit.jupiter.api.Assertions.*;

class JudgeRateLimitsTests {
    @Test
    void submitCooldownSeparatesAccountsAndIgnoresHistoryReads() {
        var limit = new JudgeRateLimits.Cooldown(5);
        var request = new MockHttpServletRequest("POST", "/api/submissions");
        var response = new MockHttpServletResponse();
        request.setUserPrincipal(() -> "1");
        assertTrue(limit.preHandle(request, response, this));
        request.setMethod("GET");
        assertTrue(limit.preHandle(request, response, this));
        request.setMethod("POST");
        var error = assertThrows(ResponseStatusException.class, () -> limit.preHandle(request, response, this));
        assertEquals(429, error.getStatusCode().value());
        assertNotNull(response.getHeader("Retry-After"));
        request.setUserPrincipal(() -> "2");
        assertTrue(limit.preHandle(request, response, this));
    }
}
