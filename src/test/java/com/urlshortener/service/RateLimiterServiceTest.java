package com.urlshortener.service;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class RateLimiterServiceTest {

    private RateLimiterService rateLimiter;

    @BeforeEach
    void setUp() {
        rateLimiter = new RateLimiterService(3, 60); // capacity 3, 1 token/sec refill
    }

    @Test
    void withinCapacity_requestsAllowed() {
        assertTrue(rateLimiter.allowRequest("1.1.1.1"));
        assertTrue(rateLimiter.allowRequest("1.1.1.1"));
        assertTrue(rateLimiter.allowRequest("1.1.1.1"));
    }

    @Test
    void beyondCapacity_requestRejected() {
        rateLimiter.allowRequest("2.2.2.2");
        rateLimiter.allowRequest("2.2.2.2");
        rateLimiter.allowRequest("2.2.2.2");

        assertFalse(rateLimiter.allowRequest("2.2.2.2"), "4th request should be rejected");
    }

    @Test
    void differentIps_haveIndependentBuckets() {
        // drain IP-A
        rateLimiter.allowRequest("3.3.3.3");
        rateLimiter.allowRequest("3.3.3.3");
        rateLimiter.allowRequest("3.3.3.3");

        // IP-B is unaffected
        assertTrue(rateLimiter.allowRequest("4.4.4.4"));
    }
}
