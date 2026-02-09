package com.barbaroskoca.inmemorypubsub;

import org.junit.jupiter.api.Test;

import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.assertEquals;

public class InMemoryPubSubLoadTest {
    @Test
    void highConcurrencyLoadTest() throws InterruptedException {
        // It crashed with 10 publisher so incread to 50
        int numPublishers = 10;
        int numSubscribers = 100;
        int messagesPerPublisher = 1_000;
        int totalExpectedMessages = numPublishers * messagesPerPublisher * numSubscribers;

        BlockingQueue<Runnable> queue = new ArrayBlockingQueue<>(1);
        ExecutorService executor = new ThreadPoolExecutor(1, 1, 0, TimeUnit.MILLISECONDS,
                queue, new ThreadPoolExecutor.CallerRunsPolicy());

        PubSubService broker = new PubSubService(executor); // Using the async version
        AtomicInteger totalReceived = new AtomicInteger(0);
        CountDownLatch startLatch = new CountDownLatch(1);
        CountDownLatch allDoneLatch = new CountDownLatch(totalExpectedMessages);

        // 1. Create Subscribers
        for (int i = 0; i < numSubscribers; i++) {
            final String id = "Sub-" + i;
            broker.subscribe("TOPIC", new Subscriber() {
                @Override
                public void onMessage(String topic, Object msg) {
                    totalReceived.incrementAndGet();
                    allDoneLatch.countDown();
                }
                @Override public String getId() { return id; }
            });
        }

        // 2. Prepare Publishers
        ExecutorService publisherExecutor = Executors.newFixedThreadPool(numPublishers);
        for (int i = 0; i < numPublishers; i++) {
            publisherExecutor.submit(() -> {
                try {
                    startLatch.await(); // Wait for the "Go" signal
                    for (int j = 0; j < messagesPerPublisher; j++) {
                        broker.publish("TOPIC", "Payload-" + j);
                    }
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                }
            });
        }

        // 3. START THE RACE
        long startTime = System.currentTimeMillis();
        startLatch.countDown();

        // 4. Wait for all messages to be processed (timeout after 30 seconds)
        boolean finished = allDoneLatch.await(30, TimeUnit.SECONDS);
        long endTime = System.currentTimeMillis();

        // 5. Cleanup
        publisherExecutor.shutdown();
        broker.shutdown();

        // 6. Report
        System.out.println("Load Test Results:");
        System.out.println("Total Messages Processed: " + totalReceived.get());
        System.out.println("Time Taken: " + (endTime - startTime) + "ms");

        assertEquals(totalExpectedMessages, totalReceived.get(), "Lost messages during high load!");
    }
}
