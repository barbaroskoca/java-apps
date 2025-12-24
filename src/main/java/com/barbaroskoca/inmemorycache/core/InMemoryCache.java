package com.barbaroskoca.inmemorycache.core;
import com.barbaroskoca.inmemorycache.domain.CacheEntry;
import com.barbaroskoca.inmemorycache.domain.CacheStats;

import java.util.Map;
import java.util.concurrent.*;

public class InMemoryCache<K, V> {
    final Map<K, CacheEntry<V>> cacheMap;
    // For background cleaning task
    private ScheduledExecutorService scheduler = Executors.newSingleThreadScheduledExecutor();

    private final long SCHEDULE_PERIOD_SECS = 1;

    private final CacheStats stats;

    // Improve caching with adding LRU Eviction
    private final int capacity;

    // Stores the item for quick lookup and removal
    private final ConcurrentLinkedDeque<K> linkedDeque;

    public InMemoryCache(int capacity) {
        // concurrent has map handles the thread safety
        this.cacheMap = new ConcurrentHashMap<>();
        this.startBackgroundCleaner();
        this.stats = new CacheStats();

        this.capacity = capacity > 0 ? capacity : 1000;
        this.linkedDeque = new ConcurrentLinkedDeque<>();
    }

    // for backward compatibility we will keep default constructor
    public InMemoryCache() {
        this(1000);
    }

    public void updateLinkedDeque(K key) {
        // To reorder the key to first level, we will remove and add
        linkedDeque.remove(key);
        linkedDeque.addFirst(key);
    }

    public void evictOverLimit() {
        if(cacheMap.size() > capacity) {
            K keyToEvict = linkedDeque.peekLast();

            if(keyToEvict != null) {
                CacheEntry entry = cacheMap.remove(keyToEvict);

                if (entry != null) {
                    linkedDeque.removeLast();
                    System.out.println("LRI Eviction: Removed key: " + keyToEvict);
                }
            }
        }
    }

    public void put(K key,V value) {
        CacheEntry<V> entry = new CacheEntry<>(value);
        cacheMap.put(key, entry);

        updateLinkedDeque(key);

        evictOverLimit();
    }

    public void put(K key,V value, long ttlSeconds) {
        CacheEntry<V> entry = new CacheEntry<>(value, ttlSeconds);
        cacheMap.put(key, entry);



        evictOverLimit();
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

            // remove from the deque
            linkedDeque.remove(key);
            stats.recordMiss();
            return null;
        }

        updateLinkedDeque(key);

        stats.recordHit();
        return entry.getValue();
    }

    public void remove(K key) {
        cacheMap.remove(key);
        linkedDeque.remove(key);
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
