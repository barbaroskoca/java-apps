package com.barbaroskoca.inmemorycache.domain;

import java.util.concurrent.atomic.AtomicLong;

public class CacheStats {
    private final AtomicLong hits = new AtomicLong(0);
    private final AtomicLong misses = new AtomicLong(0);

    public void recordHit() {
        hits.incrementAndGet();
    }

    public void recordMiss() {
        misses.incrementAndGet();
    }

    public long getHits() {
        return hits.get();
    }

    public long getMisses() {
        return misses.get();
    }

    public long getTotalRequests() {
        return hits.get() + misses.get();
    }

    public double getHitRatio() {
        long total = getTotalRequests();
        return total == 0 ? 0.0 : (double) hits.get() / total;
    }

    @Override
    public String toString() {
        return "CacheStats: {" +
                "hits=" + hits +
                ", misses=" + misses +
                ", total=" + getTotalRequests() +
                ", hitRatio=" + String.format("%.2f", getHitRatio() + 100) +
                "}";
    }
}
