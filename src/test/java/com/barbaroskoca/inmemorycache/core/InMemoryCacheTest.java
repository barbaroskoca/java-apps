package com.barbaroskoca.inmemorycache.core;

import org.junit.jupiter.api.*;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

public class InMemoryCacheTest {

    private InMemoryCache<String, String> cache;

    @BeforeEach
    void setUp() {
        cache = new InMemoryCache<>();
    }

    @AfterEach
    void tearDown() {
        if(this.cache != null) {
            this.cache.shutdown();
        }
    }

    @Test
    void testPutAndGetNotExpired() {
        String key = "TestKey";
        String value = "TestValue";
        long ttlInSecs = 10;

        cache.put(key, value, ttlInSecs);

        String retrievedValue = cache.get(key);

        assertEquals(value, retrievedValue, "Should retrieve value before expired");
    }


    @Test
    void testGetExpiredEntry() throws InterruptedException {
        String key = "ExpiredKey";
        String value = "Expired Value";
        long ttlInSecs = 2;

        cache.put(key, value, ttlInSecs);

        Thread.sleep(4000);

        String retrievedValue = cache.get(key);

        assertNull(retrievedValue, "Should retrieve null value for expired record");
    }

    @Test
    void testPutAndGetNoWithoutExpiry() throws InterruptedException {
        String key = "ExpiredKey";
        String value = "Expired Value";

        cache.put(key, value);

        Thread.sleep(4000);

        String retrievedValue = cache.get(key);

        assertEquals(value, retrievedValue, "Should retrieve value no expiry");
    }

    @Test
    void testHitMissMetrics() {
        String key1 = "Key1";
        String key2 = "Key2";

        // 1. Initial miss
        assertNull(cache.get(key1));
        assertEquals(0, cache.getStats().getHits());
        assertEquals(1, cache.getStats().getMisses());

        // 2. Put and Hit
        cache.put(key1, "Val1");
        assertEquals("Val1", cache.get(key1));
        assertEquals(1, cache.getStats().getHits());
        assertEquals(1, cache.getStats().getMisses());

        // 3. Second hit
        assertEquals("Val1", cache.get(key1));
        assertEquals(2, cache.getStats().getHits());
        assertEquals(1, cache.getStats().getMisses());

        // 4. Second Miss
        assertNull(cache.get(key2));
        assertEquals(2, cache.getStats().getHits());
        assertEquals(2, cache.getStats().getMisses());

        // 5. Check ratio
        assertEquals(4, cache.getStats().getTotalRequests());
        assertEquals(0.5, cache.getStats().getHitRatio());
    }

    @Test
    void testLRUEviction() {
        cache = new InMemoryCache<>(2);
        cache.put("Key1", "Val1");
        cache.put("Key2", "Val2");

        // K1 moved to first
        assertEquals("Val1", cache.get( "Key1"));

        cache.put( "Key3", "Val3");

        assertNull(cache.get("K2"), "K2 should be evicted (LRU)");
        assertEquals("Val1", cache.get("Key1"), "Key1 should still exist (MRU)");
        assertEquals("Val3", cache.get("Key3"), "Key3 should still exist (Newest)");

    }
}

