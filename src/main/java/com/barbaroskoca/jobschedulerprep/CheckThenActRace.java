package com.barbaroskoca.jobschedulerprep;

import java.util.concurrent.*;

// Inconsistent logic:
// What you’ll see: code that “should” never go negative or exceed a limit sometimes does.
public class CheckThenActRace {
    static int balance = 100;

    static void withdraw(int amount) {
        if (balance >= amount) {         // check
            Thread.yield();                // widen the race window
            balance -= amount;             // act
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
            > Task :com.barbaroskoca.jobschedulerprep.CheckThenActRace.main()
            Final balance: -1
         */
    }
}
