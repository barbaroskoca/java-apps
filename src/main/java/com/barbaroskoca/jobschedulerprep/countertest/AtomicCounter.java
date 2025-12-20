package com.barbaroskoca.jobschedulerprep.countertest;

import java.util.concurrent.atomic.AtomicLong;

/*
Pros: simple, efficient, no explicit locks
Cons: under extreme contention, can still be a hotspot
 */

public final class AtomicCounter {
    private final AtomicLong value = new AtomicLong(0L);

    public long incrementAndGet() {
        return value.incrementAndGet();
    }

    public long addAndGet(long delta) {
        return value.addAndGet(delta);
    }

    public long get() {
        return value.get();
    }

    public void reset() {
        value.set(0L);
    }
}
