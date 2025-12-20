package com.barbaroskoca.jobschedulerprep;

import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

// Fix to compare: synchronize the whole operation
public class CheckThenActRaceFix {
    static int balance = 100;
    // Local object added
    static final Object lock = new Object();

    static void withdraw(int amount) {
        //  synchronized (lock) wrapped
        synchronized (lock) {
            if (balance >= amount) {         // check
                Thread.yield();                // widen the race window
                balance -= amount;             // act
            }
        }
    }

    public static void main(String[] args) throws Exception {
        ExecutorService pool = Executors.newFixedThreadPool(2);
        CountDownLatch start = new CountDownLatch(1);

        Runnable r = () -> {
            try {
                start.await();
                for (int i = 0; i < 100_000; i++) withdraw(1);
            } catch (InterruptedException ignored) {}
        };

        pool.submit(r);
        pool.submit(r);

        start.countDown();
        pool.shutdown();
        pool.awaitTermination(10, TimeUnit.SECONDS);

        System.out.println("Final balance: " + balance);

        /* result
            > Task :com.barbaroskoca.jobschedulerprep.CheckThenActRaceFix.main()
            Final balance: 0
         */
    }
}
