package com.barbaroskoca.jobschedulerprep;

import java.util.ArrayDeque;
import java.util.Queue;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.locks.Condition;
import java.util.concurrent.locks.ReentrantLock;

public class ReentrantLockSample {

    // A bounded buffer (like a task queue)
    static class BoundedBuffer<T> {
        private final Queue<T> queue = new ArrayDeque<>();
        private final int capacity;

        private final ReentrantLock lock = new ReentrantLock(true); // set true for fairness if needed
        private final Condition notEmpty = lock.newCondition();
        private final Condition notFull  = lock.newCondition();

        BoundedBuffer(int capacity) {
            if (capacity <= 0) throw new IllegalArgumentException("capacity must be > 0");
            this.capacity = capacity;
        }

        public void put(T item) throws InterruptedException {
            lock.lock();
            try {
                while (queue.size() == capacity) {
                    // buffer full: producers wait
                    notFull.await();
                }
                queue.add(item);
                // buffer now has something: wake one consumer
                notEmpty.signal();
            } finally {
                lock.unlock();
            }
        }

        public T take() throws InterruptedException {
            lock.lock();
            try {
                while (queue.isEmpty()) {
                    // buffer empty: consumers wait
                    notEmpty.await();
                }
                T item = queue.remove();
                // buffer now has space: wake one producer
                notFull.signal();
                return item;
            } finally {
                lock.unlock();
            }
        }

        public int size() {
            lock.lock();
            try {
                return queue.size();
            } finally {
                lock.unlock();
            }
        }
    }

    public static void main(String[] args) throws InterruptedException {
        BoundedBuffer<String> buffer = new BoundedBuffer<>(5);

        ExecutorService pool = Executors.newFixedThreadPool(6);

        // 2 producers: generate "jobs"
        for (int p = 1; p <= 2; p++) {
            final int producerId = p;
            pool.submit(() -> {
                int i = 0;
                try {
                    while (!Thread.currentThread().isInterrupted()) {
                        String job = "P" + producerId + "-job-" + i++;
                        buffer.put(job);
                        System.out.println("Produced: " + job + " (size=" + buffer.size() + ")");
                        Thread.sleep(150); // simulate work to produce
                    }
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                }
            });
        }

        // 4 consumers: process "jobs"
        for (int c = 1; c <= 4; c++) {
            final int consumerId = c;
            pool.submit(() -> {
                try {
                    while (!Thread.currentThread().isInterrupted()) {
                        String job = buffer.take();
                        System.out.println("  Consumed by C" + consumerId + ": " + job + " (size=" + buffer.size() + ")");
                        Thread.sleep(300); // simulate processing time
                    }
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                }
            });
        }

        // Let it run briefly, then shut down
        Thread.sleep(3000);
        pool.shutdownNow();
        pool.awaitTermination(2, TimeUnit.SECONDS);
        System.out.println("Done.");
    }
}
