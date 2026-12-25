package com.codeforge.backend.testcase.service;

import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import static com.codeforge.backend.common.error.ErrorCode.TEST_CASE_SYNC_COOLDOWN;

final class TestCaseSyncCooldownException extends ResponseStatusException {
    private static final long serialVersionUID = 1L;


    private final HttpHeaders headers = new HttpHeaders();

    TestCaseSyncCooldownException(long retryAfterSeconds) {
        super(HttpStatus.TOO_MANY_REQUESTS, TEST_CASE_SYNC_COOLDOWN);
        headers.set(HttpHeaders.RETRY_AFTER, Long.toString(retryAfterSeconds));
    }

    @Override
    public HttpHeaders getHeaders() {
        return headers;
    }
}
