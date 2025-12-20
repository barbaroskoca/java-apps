package com.barbaroskoca.jobschedulerprep.countertest;

import java.util.concurrent.*;

public class CounterTest {

    public static void main(String[] args) throws Exception {



        long startTestAtomic = System.nanoTime();
        testAtomic();
        long endTestAtomic = System.nanoTime();

        long d2 = (endTestAtomic - startTestAtomic) / 1_000_000;

        System.out.println("TestAtomic took:" + d2 + "ms");

        long startTestAdder = System.nanoTime();
        testAdder();
        long endTestAdder = System.nanoTime();

        long d3 = (endTestAdder - startTestAdder) / 1_000_000;

        System.out.println("TestAdder took:" + d3 + " ms");

        long startTestSynchronized = System.nanoTime();
        testSynchronized();
        long endTestSynchronized = System.nanoTime();

        long d1 = (endTestSynchronized - startTestSynchronized) / 1_000_000;
        System.out.println("TestSynchronize took:" + d1 + "ms");
    }

    private static void testSynchronized() throws Exception {
        SynchronizedCounter c = new SynchronizedCounter();
        runTest("SynchronizedCounter", c::incrementAndGet, c::get);
    }

    private static void testAtomic() throws Exception {
        AtomicCounter c = new AtomicCounter();
        runTest("AtomicCounter", c::incrementAndGet, c::get);
    }

    private static void testAdder() throws Exception {
        AdderCounter c = new AdderCounter();
        runTest("AdderCounter", () -> { c.increment(); return 0L; }, c::get);
    }

    private static void runTest(String name, Callable<Long> inc, Callable<Long> get) throws Exception {
        int threads = 100;
        int perThread = 500_000;
        long expected = (long) threads * perThread;

        ExecutorService pool = Executors.newFixedThreadPool(threads);
        CountDownLatch start = new CountDownLatch(1);
        CountDownLatch done = new CountDownLatch(threads);

        for (int t = 0; t < threads; t++) {
            pool.submit(() -> {
                try {
                    start.await();
                    for (int i = 0; i < perThread; i++) inc.call();
                } finally {
                    done.countDown();
                }
                return null;
            });
        }

        start.countDown();
        done.await();
        pool.shutdown();

        long actual = get.call();
        System.out.println(name + " -> Expected=" + expected + ", Actual=" + actual);


        /*

        > Task :com.barbaroskoca.jobschedulerprep.countertest.CounterTest.main()
        AtomicCounter -> Expected=50000000, Actual=50000000
        TestAtomic took:3644ms
        AdderCounter -> Expected=50000000, Actual=50000000
        TestAdder took:164 ms
        Disconnected from the target VM, address: 'localhost:59721', transport: 'socket'
        SynchronizedCounter -> Expected=50000000, Actual=50000000
        TestSynchronize took:7260ms
         */
    }
}
