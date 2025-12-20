package com.barbaroskoca.jobschedulerprep.countertest;

import java.util.concurrent.atomic.LongAdder;

/*
Pros: scales better under contention
Cons: sum() is not a single atomic “instant” snapshot (usually fine for counters)
 */

public final class AdderCounter {
    private final LongAdder adder = new LongAdder();

    public void increment() {
        adder.increment();
    }

    public void add(long delta) {
        adder.add(delta);
    }

    public long get() {
        return adder.sum();
    }

    public void reset() {
        adder.reset();
    }
}

