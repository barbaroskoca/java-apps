package com.barbaroskoca.inmemorycache.core;
import com.barbaroskoca.inmemorycache.domain.CacheEntry;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

public class InMemoryCache<K, V> {
    final Map<K, CacheEntry<V>> cacheMap;

    public InMemoryCache() {
        // concurrent has map handles the thread safety
        this.cacheMap = new ConcurrentHashMap<>();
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
            return null;
        }

        // key expired
        if(entry.isExpired()) {
            cacheMap.remove(key);
            return null;
        }

        return entry.getValue();
    }

    public void remove(K key) {
        cacheMap.remove(key);
    }
}
