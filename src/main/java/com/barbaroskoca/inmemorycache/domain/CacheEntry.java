package com.barbaroskoca.inmemorycache.domain;

public class CacheEntry<V> {
    private final V value;
    private final long expireTimeMillis;
    final long MAX_TTL_1HOUR_SECONDS = 3600;

    public CacheEntry(V value) {
        this.value = value;
        this.expireTimeMillis = System.currentTimeMillis() + (MAX_TTL_1HOUR_SECONDS * 1000);
    }

    public CacheEntry(V value, long ttlSeconds) {
        this.value = value;
        this.expireTimeMillis = System.currentTimeMillis() + (ttlSeconds * 1000);
    }

    public V getValue() {
        return value;
    }

    public boolean isExpired() {
        return System.currentTimeMillis() > expireTimeMillis;
    }
}