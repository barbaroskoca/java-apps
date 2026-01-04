package com.barbaroskoca.inmemorycache.core;

import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

class CacheEntry<V> {
    private final V value;

    public CacheEntry(V value) {
        this.value = value;
    }

    public V getValue() {
        return this.value;
    }
}

public class Sec<K,V> {
    private final Map<K,CacheEntry<V>> memory;

    public Sec() {
        this.memory = new ConcurrentHashMap<>();
    }

    public void put(K key, V value) {
        this.memory.put(key, new CacheEntry<>(value));
    }

    public V get(K key) {

        CacheEntry<V> entry = memory.get(key);

        if (entry == null) {
            return null;
        }

        return entry.getValue();
    }
}
