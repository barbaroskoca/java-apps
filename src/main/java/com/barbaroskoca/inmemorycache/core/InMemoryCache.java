package com.barbaroskoca.inmemorycache.core;
import com.barbaroskoca.inmemorycache.domain.CacheEntry;
import com.barbaroskoca.inmemorycache.domain.CacheStats;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;

public class InMemoryCache<K, V> {
    final Map<K, CacheEntry<V>> cacheMap;
    // For background cleaning task
    private ScheduledExecutorService scheduler = Executors.newSingleThreadScheduledExecutor();

    private final long SCHEDULE_PERIOD_SECS = 1;

    private final CacheStats stats;

    public InMemoryCache() {
        // concurrent has map handles the thread safety
        this.cacheMap = new ConcurrentHashMap<>();
        this.startBackgroundCleaner();
        this.stats = new CacheStats();

    }

    public void put(K key,V value) {
        CacheEntry<V> entry = new CacheEntry<>(value);
        cacheMap.put(key, entry);
    }

    public void put(K key,V value, long ttlSeconds) {
        CacheEntry<V> entry = new CacheEntry<>(value, ttlSeconds);
        cacheMap.put(key, entry);
    }

    public V get(K key) {
        CacheEntry<V> entry = cacheMap.get(key);

        // key not found
        if(entry == null) {
            stats.recordMiss();
            return null;
        }

        // key expired
        if(entry.isExpired()) {
            cacheMap.remove(key);
            stats.recordMiss();
            return null;
        }

        stats.recordHit();
        return entry.getValue();
    }

    public void remove(K key) {
        cacheMap.remove(key);
    }

    private void startBackgroundCleaner() {
        scheduler.scheduleAtFixedRate(this::backgroundCleaner, SCHEDULE_PERIOD_SECS, SCHEDULE_PERIOD_SECS, TimeUnit.SECONDS);
    }

    private void backgroundCleaner() {
        System.out.println("Scheduler working " + System.currentTimeMillis());
        for (Map.Entry<K, CacheEntry<V>> entry: this.cacheMap.entrySet()) {
            K key = entry.getKey();
            CacheEntry<V> cacheEntry = entry.getValue();
            if(cacheEntry != null && cacheEntry.isExpired()) {
                cacheMap.remove(key, cacheEntry);
            }
        }
    }

    public void shutdown() {
        scheduler.shutdown();
    }

    public CacheStats getStats() {
        return this.stats;
    }
}
