package com.barbaroskoca.requestdeduplicator;

/*
    With using ConcurrentHashMap<Key, CompletableFuture<V>> in Jav ensures for a given key:
    1. Only one thread performs the expensive operation (the request)
    2. Subsequent threads requesting the same key efficiently wait for the result of the in-flight operation without re-executing it.

    Implementation Strategy:

    1. The core method: deduplicate(Key key, Supplier<CompletableFuture<V>> operations
    Typically computeIfAbsent wille be use on the map. This method is atomic and ensures those:
        a. If the key is present: It returns existing CompletableFuture<V>. The requesting thread just waits on this existing future.
        b. If the key is absent: It atomically computes a new value, inserts into the map and returns it.

    2. Handling completion and cleanup:
    One future is completed it's crucial to clean up the map. whenComplete (or handle) method can be used from CompleteFuture.

 */

import java.util.concurrent.*;
import java.util.function.Supplier;

public class RequestDeduplicator<K, V> {

    // Core logic
    private final ConcurrentMap<K, CompletableFuture<V>> inFlightRequests = new ConcurrentHashMap<>();

    // A poole for cleanup ops
    private final Executor cleanupExecutor = ForkJoinPool.commonPool();

    // Configure the operation timeout
    private final long operationTimeoutSeconds = 5;

    // Using a Scheduled service for Timeout management.
    private final ScheduledExecutorService scheduler = Executors.newSingleThreadScheduledExecutor();

    public CompletableFuture<V> deduplicate(K key, Supplier<CompletableFuture<V>> operation) {
        CompletableFuture<V> future = inFlightRequests.computeIfAbsent(key, k->{
           System.out.println("Starting operation for key: " + k);
           CompletableFuture<V> resultFuture = operation.get();
                   // handling the timeout for now 5 seconds

            CompletableFuture<V> timedFuture = resultFuture
                   .orTimeout(operationTimeoutSeconds, TimeUnit.SECONDS);

           // handles success or failure/exception
           resultFuture.whenCompleteAsync((result, throwable) -> {
              System.out.println("Cleaning up key: " + k + ". Success: " + (throwable == null));
              inFlightRequests.remove(k);
           }, cleanupExecutor);
           return resultFuture;
        });

        return future;
    }

    public void shutdown() {
        this.scheduler.shutdown();
    }
}
