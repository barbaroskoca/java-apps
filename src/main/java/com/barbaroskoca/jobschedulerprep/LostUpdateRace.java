package com.barbaroskoca.jobschedulerprep;

import java.util.concurrent.*;

// final count is less than expected because increments are not atomic.
public class LostUpdateRace {
    static int counter = 0;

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
                        counter++; // <- data race + non-atomic read/modify/write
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
        System.out.println("Actual:   " + counter);

        /* Result
        > Task :com.barbaroskoca.jobschedulerprep.LostUpdateRace.main()
        Expected: 8000000
        Actual:   1851351
         */
    }
}
