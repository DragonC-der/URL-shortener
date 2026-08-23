package com.urlshortener.cache;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class LruCacheTest {

    private LruCache<String, String> cache;

    @BeforeEach
    void setUp() {
        cache = new LruCache<>(3); // fresh cache before every test
    }

    @Test
    void get_returnsNull_whenKeyNotPresent() {
        assertNull(cache.get("missing"));
    }

    @Test
    void put_thenGet_returnsStoredValue() {
        cache.put("key1", "value1");
        assertEquals("value1", cache.get("key1"));
    }

    @Test
    void eviction_removesLeastRecentlyUsed() {
        cache.put("a", "1");
        cache.put("b", "2");
        cache.put("c", "3");

        // access "a" — promotes it to most-recently-used
        // LRU order is now: b → c → a
        cache.get("a");

        // "d" triggers eviction — "b" is LRU so it goes
        cache.put("d", "4");

        assertNull(cache.get("b"),     "b should be evicted as LRU");
        assertNotNull(cache.get("a"), "a was accessed so it should survive");
    }

    @Test
    void put_existingKey_updatesValueWithoutGrowingCache() {
        cache.put("a", "old");
        cache.put("a", "new");

        assertEquals("new", cache.get("a"));
        assertEquals(1, cache.size()); // no duplicate entry
    }

    @Test
    void invalidate_removesKey() {
        cache.put("a", "1");
        cache.invalidate("a");
        assertNull(cache.get("a"));
    }
}
