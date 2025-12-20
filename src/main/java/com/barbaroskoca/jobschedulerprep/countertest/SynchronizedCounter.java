package com.barbaroskoca.jobschedulerprep.countertest;

/*
    Pros: very easy, obviously correct
    Cons: one lock, can bottleneck with many threads
 */

public final class SynchronizedCounter {
    private long value;

    public synchronized long incrementAndGet() {
        value++;
        return value;
    }

    public synchronized long get() {
        return value;
    }

    public synchronized void reset() {
        value = 0L;
    }
}
