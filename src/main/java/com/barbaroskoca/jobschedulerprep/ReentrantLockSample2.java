package com.barbaroskoca.jobschedulerprep;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.locks.Condition;
import java.util.concurrent.locks.Lock;
import java.util.concurrent.locks.ReentrantLock;

class Buffer {
    private static final int CAPACITY = 5;
    private final List<Integer> buffer = new ArrayList<>();

    // 1. ReentrantLock instance
    private final Lock lock = new ReentrantLock();

    // 2. Condition for Producers (waiting for space)
    private final Condition notFull = lock.newCondition();

    // 3. Condition for Consumers (waiting for items)
    private final Condition notEmpty = lock.newCondition();

    // --- Producer Method ---
    public void produce(int item) throws InterruptedException {
        lock.lock(); // Acquire the lock
        try {
            // A. Check if buffer is full. If so, wait on the 'notFull' condition.
            while (buffer.size() == CAPACITY) {
                System.out.println("Producer: Buffer is FULL. Waiting...");
                notFull.await(); // Releases the lock and waits until signaled
            }

            // B. Add the item
            buffer.add(item);
            System.out.println("Producer: Added item " + item + ". Size: " + buffer.size());

            // C. Signal waiting Consumer threads that there is now an item.
            notEmpty.signal(); // Only wakes up consumers waiting on the 'notEmpty' condition

        } finally {
            lock.unlock(); // Always release the lock
        }
    }

    // --- Consumer Method ---
    public int consume() throws InterruptedException {
        lock.lock(); // Acquire the lock
        try {
            // A. Check if buffer is empty. If so, wait on the 'notEmpty' condition.
            while (buffer.isEmpty()) {
                System.out.println("Consumer: Buffer is EMPTY. Waiting...");
                notEmpty.await(); // Releases the lock and waits until signaled
            }

            // B. Remove the item
            int item = buffer.remove(0);
            System.out.println("Consumer: Consumed item " + item + ". Size: " + buffer.size());

            // C. Signal waiting Producer threads that there is now space.
            notFull.signal(); // Only wakes up producers waiting on the 'notFull' condition
            return item;

        } finally {
            lock.unlock(); // Always release the lock
        }
    }
}

public class ReentrantLockSample2 {
    public static void main(String[] args) throws InterruptedException {
        Buffer sharedBuffer = new Buffer();
        ExecutorService service = Executors.newFixedThreadPool(4);

        // Start 2 Producers
        for (int i = 0; i < 2; i++) {
            final int producerId = i;
            service.submit(() -> {
                try {
                    for (int j = 0; j < 5; j++) {
                        sharedBuffer.produce(producerId * 10 + j);
                        TimeUnit.MILLISECONDS.sleep(100);
                    }
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                }
            });
        }

        // Start 2 Consumers
        for (int i = 0; i < 2; i++) {
            service.submit(() -> {
                try {
                    for (int j = 0; j < 5; j++) {
                        sharedBuffer.consume();
                        TimeUnit.MILLISECONDS.sleep(300); // Consumers work slower
                    }
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                }
            });
        }

        service.shutdown();
        service.awaitTermination(5, TimeUnit.SECONDS);
    }
}