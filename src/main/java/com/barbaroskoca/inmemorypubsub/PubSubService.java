package com.barbaroskoca.inmemorypubsub;

import java.util.Map;
import java.util.Set;
import java.util.concurrent.*;

// This is the Broker
public class PubSubService {
    // In memory cache will be thread safe
    private final Map<String, Set<Subscriber>> topics = new ConcurrentHashMap<>();

    // To make message delivery async  wil have a thread pool
    private final ExecutorService executor;

    // Drop policy will be implemented to handle slow consumer
    public PubSubService() {
        // 1. We define a max queue size (e.g., 100 messages)
        BlockingQueue<Runnable> queue = new ArrayBlockingQueue<>(100);

        // 2. We define a "RejectedExecutionHandler"
        // DiscardOldestPolicy: If full, drop the oldest message in the queue
        this.executor = new ThreadPoolExecutor(
                10, 10, 0L, TimeUnit.MILLISECONDS,
                queue,
                new ThreadPoolExecutor.DiscardOldestPolicy()
        );
    }

    public PubSubService(ExecutorService executor) {
        this.executor = executor;
    }

    public void subscribe(String topic, Subscriber subscriber) {
        topics.computeIfAbsent(topic, k -> ConcurrentHashMap.newKeySet()).add(subscriber);
        System.out.println("Subscriber " + subscriber.getId() + " joined " + topic);
    }

    public void unsubscribe(String topic, Subscriber subscriber) {
        Set<Subscriber> subscribers = topics.get(topic);
        if (subscribers != null) {
            subscribers.remove(subscriber);
        }
    }

    // Broadcast a message to all subscribers in a topic
    public void publish(String topic, Object message) {
        Set<Subscriber> subscribers = topics.get(topic);
        if (subscribers == null || subscribers.isEmpty()) {
            System.out.println("No subscribers found for topic " + topic);
            return;
        }

        // this slows down the event -> Fixed with ASYNC delivery
        for (Subscriber sub : subscribers) {
            // Async delivery
            executor.submit(() -> {
                try {
                    sub.onMessage(topic, message);
                } catch (Exception e) {
                    System.err.println("Error notifying subscriber: " + sub.getId());
                }

            });
        }
    }

    // !! we have to shut down executor
    public void shutdown(){
        executor.shutdown();
    }


}
