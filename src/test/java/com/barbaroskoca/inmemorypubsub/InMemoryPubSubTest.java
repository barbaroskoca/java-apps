package com.barbaroskoca.inmemorypubsub;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

public class InMemoryPubSubTest {
    private PubSubService broker;

    @BeforeEach
    void setUp() {
        broker = new PubSubService();
    }

    @AfterEach
    void tearDown() {
        broker.shutdown();
    }

    @Test
    void testSingleSubscriberAndPublish() throws InterruptedException {
        // Thread safe
        AtomicInteger receivedCount = new AtomicInteger(0);

        // To wait for async operation
        CountDownLatch latch = new CountDownLatch(1);

        Subscriber sub = new Subscriber() {
            @Override
            public void onMessage(String topic, Object message) {
                receivedCount.incrementAndGet();

                latch.countDown();
            }

            @Override
            public String getId() {
                return "sub1";
            }
        };

        broker.subscribe("news", sub);

        broker.publish("news", "Breaking News!");


        // 2 seconds for background thread
        boolean completed = latch.await(2, TimeUnit.SECONDS);

        assertTrue(completed, "Test timed out - message never reached to subscriber");
        assertEquals(1, receivedCount.get(), "Subscriber should only get one message!");
    }

    @Test
    void testUnSubscribe() throws InterruptedException {
        AtomicInteger receivedCount = new AtomicInteger(0);

        Subscriber sub = new Subscriber() {
            @Override
            public void onMessage(String topic, Object message) {
                receivedCount.incrementAndGet();
            }

            @Override
            public String getId() {
                return "sub1";
            }
        };

        broker.subscribe("news", sub);

        broker.unsubscribe("news", sub);

        broker.publish("news", "Hi!");

        // Added delay for the threads
        Thread.sleep(100);

        assertEquals(0, receivedCount.get(), "Should not receive a message after unsubscribe");

    }

    @Test
    void testTopicIsolation() throws InterruptedException {
        AtomicInteger receivedCount = new AtomicInteger(0);

        Subscriber sub = new Subscriber() {
            @Override
            public void onMessage(String topic, Object message) {
                receivedCount.incrementAndGet();
            }

            @Override
            public String getId() {
                return "sub1";
            }
        };

        broker.subscribe("news", sub);

        broker.publish("weather", "Rainy");

        // Added delay for the threads
        Thread.sleep(100);

        assertEquals(0, receivedCount.get(), "Should not receive a message from other topic");
    }

    @Test
    void testSlowSubscriberHandling() throws InterruptedException {
        // A broker with a tiny queue for testing
        BlockingQueue<Runnable> queue = new ArrayBlockingQueue<>(1);
        ExecutorService executor = new ThreadPoolExecutor(1, 1, 0, TimeUnit.MILLISECONDS,
                queue, new ThreadPoolExecutor.DiscardPolicy());

        PubSubService fastBroker = new PubSubService(executor);

        AtomicInteger count = new AtomicInteger(0);
        Subscriber slowSub = new Subscriber() {
            @Override
            public void onMessage(String t, Object m) {
                try { Thread.sleep(500); } catch (InterruptedException e) {} // Very slow
                count.incrementAndGet();
            }
            @Override public String getId() { return "slow-poke"; }
        };

        fastBroker.subscribe("traffic", slowSub);

        // Publish 10 messages very fast
        for (int i = 0; i < 10; i++) {
            fastBroker.publish("traffic", "msg-" + i);
        }

        // Because the queue is only 1 and we use DiscardPolicy,
        // most messages should have been dropped.
        assertTrue(count.get() < 10, "Should have dropped messages due to slowness");
    }
}
