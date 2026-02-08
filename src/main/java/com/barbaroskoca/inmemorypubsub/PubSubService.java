package com.barbaroskoca.inmemorypubsub;

import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

// This is the Broker
public class PubSubService {
    // In memory cache will be thread safe
    private final Map<String, Set<Subscriber>> topics = new ConcurrentHashMap<>();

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

        // this slows down the event
        for (Subscriber sub : subscribers) {
            sub.onMessage(topic, message);
        }
    }

}
