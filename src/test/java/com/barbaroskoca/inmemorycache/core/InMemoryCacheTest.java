package com.barbaroskoca.inmemorycache.core;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

public class InMemoryCacheTest {

    @Test
    void testPutAndGetNotExpired() {
        InMemoryCache<String, String> cache = new InMemoryCache<>();
        String key = "TestKey";
        String value = "TestValue";
        long ttlInSecs = 10;

        cache.put(key, value, ttlInSecs);

        String retrievedValue = cache.get(key);

        assertEquals(value, retrievedValue, "Should retrieve value before expired");
    }


    @Test
    void testGetExpiredEntry() throws InterruptedException {
        InMemoryCache<String, String> cache = new InMemoryCache<>();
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
        InMemoryCache<String, String> cache = new InMemoryCache<>();
        String key = "ExpiredKey";
        String value = "Expired Value";

        cache.put(key, value);

        Thread.sleep(4000);

        String retrievedValue = cache.get(key);

        assertEquals(value, retrievedValue, "Should retrieve value no expiry");
    }
}

