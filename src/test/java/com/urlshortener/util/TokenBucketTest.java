package com.urlshortener.util;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class TokenBucketTest {

    @Test
    void fullBucket_allowsUpToCapacityRequests() {
        TokenBucket bucket = new TokenBucket(3, 60);

        assertTrue(bucket.tryConsume());
        assertTrue(bucket.tryConsume());
        assertTrue(bucket.tryConsume());
    }

    @Test
    void emptyBucket_rejectsNextRequest() {
        TokenBucket bucket = new TokenBucket(1, 1); // capacity 1, slow refill

        assertTrue(bucket.tryConsume());   // drains it
        assertFalse(bucket.tryConsume());  // bucket empty — rejected
    }

    @Test
    void afterWaiting_tokensRefill_andRequestAllowed() throws InterruptedException {
        // 120 tokens/min = 2/sec → 0.5 sec per token, wait 600 ms to be safe
        TokenBucket bucket = new TokenBucket(1, 120);

        bucket.tryConsume(); // drain
        Thread.sleep(600);

        assertTrue(bucket.tryConsume(), "bucket should have refilled after 600 ms");
    }
}
