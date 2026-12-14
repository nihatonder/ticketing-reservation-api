package com.nonder.ticketing.security;

import org.junit.jupiter.api.Test;

import java.time.Instant;

import static org.assertj.core.api.Assertions.assertThat;

class RateLimitTest {

    private static final int LIMIT = 10;
    private static final Instant NOW = Instant.parse("2026-01-01T10:00:00Z");

    private final RateLimitConfig rateLimit = new RateLimitConfig(LIMIT);

    @Test
    void testRequestsOverTheLimitAreRejected() {
        useUpTheLimit("10.0.0.1");

        assertThat(rateLimit.isAllowed("10.0.0.1", NOW)).isFalse();
    }

    @Test
    void testEachIpHasItsOwnLimit() {
        useUpTheLimit("10.0.0.1");

        assertThat(rateLimit.isAllowed("10.0.0.2", NOW)).isTrue();
    }

    @Test
    void testRequestsAreAllowedAgainAfterOneMinute() {
        useUpTheLimit("10.0.0.1");

        assertThat(rateLimit.isAllowed("10.0.0.1", NOW.plusSeconds(59))).isFalse();
        assertThat(rateLimit.isAllowed("10.0.0.1", NOW.plusSeconds(60))).isTrue();
    }

    private void useUpTheLimit(String ip) {
        for (int i = 0; i < LIMIT; i++) {
            assertThat(rateLimit.isAllowed(ip, NOW)).isTrue();
        }
    }
}