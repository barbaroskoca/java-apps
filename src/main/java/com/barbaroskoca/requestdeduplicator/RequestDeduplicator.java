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

import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;
import java.util.function.Supplier;

public class RequestDeduplicator<K, V> {

    // Core logic
    private final ConcurrentMap<K, CompletableFuture<V>> inFlightRequests = new ConcurrentHashMap<>();

    public CompletableFuture<V> deduplicate(K key, Supplier<CompletableFuture<V>> operation) {
        CompletableFuture<V> future = inFlightRequests.computeIfAbsent(key, k->{
           System.out.println("Starting operation for key: " + k);
           CompletableFuture<V> resultFuture = operation.get();

           // handles success or failure/exception
           resultFuture.whenComplete((result, throwable) -> {
              System.out.println("Cleaning up key: " + k + ". Success: " + (throwable == null));
              inFlightRequests.remove(k);
           });
           return resultFuture;
        });

        return future;
    }
}
