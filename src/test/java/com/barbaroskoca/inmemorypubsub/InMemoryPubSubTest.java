package com.barbaroskoca.inmemorypubsub;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.assertEquals;

public class InMemoryPubSubTest {
    private PubSubService broker;

    @BeforeEach
    void setUp() {
        broker = new PubSubService();
    }

    @Test
    void testSingleSubscriberAndPublish() {
        // Thread safe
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

        broker.publish("news", "Breaking News!");

        assertEquals(1, receivedCount.get(), "Subscriber should only get one message!");
    }

    @Test
    void testUnSubscribe() {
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

        assertEquals(0, receivedCount.get(), "Should not receive a message after unsubscribe");

    }

    @Test
    void testTopicIsolation() {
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

        assertEquals(0, receivedCount.get(), "Should not receive a message from other topic");
    }
}
