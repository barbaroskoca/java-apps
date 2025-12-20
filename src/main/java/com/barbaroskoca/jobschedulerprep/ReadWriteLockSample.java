package com.barbaroskoca.jobschedulerprep;

import java.time.Instant;
import java.util.Collections;
import java.util.HashMap;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.locks.Lock;
import java.util.concurrent.locks.ReadWriteLock;
import java.util.concurrent.locks.ReentrantReadWriteLock;

// A config store example
public final class ReadWriteLockSample {
    private final ReadWriteLock rw = new ReentrantReadWriteLock(/* fair = */ false);
    private final Lock read = rw.readLock();
    private final Lock write = rw.writeLock();

    // Treat this map as immutable from readers' perspective.
    // We replace the whole reference on reload.
    private volatile Map<String, String> config = Collections.emptyMap();
    private volatile Instant lastReload = Instant.EPOCH;

    /**
     * Read-mostly path used by request threads.
     */
    public String get(String key) {
        Objects.requireNonNull(key, "key");
        read.lock();
        try {
            return config.get(key);
        } finally {
            read.unlock();
        }
    }

    public String getOrDefault(String key, String defaultValue) {
        Objects.requireNonNull(key, "key");
        read.lock();
        try {
            return config.getOrDefault(key, defaultValue);
        } finally {
            read.unlock();
        }
    }

    /**
     * For diagnostics/metrics: returns a point-in-time view.
     */
    public Map<String, String> snapshot() {
        read.lock();
        try {
            // defensive copy so callers can't mutate internal state
            return new HashMap<>(config);
        } finally {
            read.unlock();
        }
    }

    public Instant lastReloadTime() {
        // Volatile is enough for this simple field.
        return lastReload;
    }

    /**
     * Reload config atomically.
     * You'd call this from a scheduled task, admin endpoint, file watcher, etc.
     */
    public void reloadFrom(Map<String, String> newConfig) {
        Objects.requireNonNull(newConfig, "newConfig");

        // Prepare outside the lock if it's expensive (parsing, IO, validation).
        Map<String, String> prepared = Collections.unmodifiableMap(new HashMap<>(newConfig));
        Instant now = Instant.now();

        write.lock();
        try {
            // Single atomic publish of the new config map reference.
            config = prepared;
            lastReload = now;
        } finally {
            write.unlock();
        }
    }
}

