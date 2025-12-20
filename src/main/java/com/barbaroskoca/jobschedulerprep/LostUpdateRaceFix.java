package com.barbaroskoca.jobschedulerprep;

import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicInteger;

// Fix to compare: use AtomicInteger
public class LostUpdateRaceFix {
    static AtomicInteger counter = new AtomicInteger(0);

    public static void main(String[] args) throws Exception {
        int threads = 8;
        int incrementsPerThread = 1_000_000;

        ExecutorService pool = Executors.newFixedThreadPool(threads);
        CountDownLatch start = new CountDownLatch(1);
        CountDownLatch done = new CountDownLatch(threads);

        for (int t = 0; t < threads; t++) {
            pool.submit(() -> {
                try {
                    start.await();
                    for (int i = 0; i < incrementsPerThread; i++) {
                        counter.getAndIncrement(); // <- data race + non-atomic read/modify/write
                    }
                } catch (InterruptedException ignored) {
                } finally {
                    done.countDown();
                }
            });
        }

        start.countDown();
        done.await();
        pool.shutdown();

        int expected = threads * incrementsPerThread;
        System.out.println("Expected: " + expected);
        System.out.println("Actual:   " + counter.get());

        /* Result
        > Task :com.barbaroskoca.jobschedulerprep.LostUpdateRaceFix.main()
            Expected: 8000000
            Actual:   8000000
         */
    }
}