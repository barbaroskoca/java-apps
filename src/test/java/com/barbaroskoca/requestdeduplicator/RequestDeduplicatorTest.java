package com.barbaroskoca.requestdeduplicator;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Supplier;

import static org.junit.jupiter.api.Assertions.*;

public class RequestDeduplicatorTest {
    private RequestDeduplicator<String, String> deduplicator;
    private AtomicInteger executionCount;
    private final String TEST_KEY = "Test-Key-123";
    private final String SUCCESS_RESULT = "Data fetched";

    @BeforeEach
    void setUp() {
        deduplicator = new RequestDeduplicator<>();
        executionCount = new AtomicInteger(0);
    }


    private CompletableFuture<String> expensiveOperation() {
        executionCount.incrementAndGet();

        return CompletableFuture.supplyAsync(() -> {
            try {
                Thread.sleep(50);
                return SUCCESS_RESULT;
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                throw new RuntimeException("Operation interrupted", e);
            }
        });
    }

    @Test
    void singleRequest_shouldExecuteOnce() throws ExecutionException, InterruptedException {
        CompletableFuture<String> future = deduplicator.deduplicate(TEST_KEY, this::expensiveOperation);

        assertEquals(SUCCESS_RESULT, future.get());
    }

    @Test
    void concurrentRequests_shouldExecuteOnceAndAllGetSameResult() throws InterruptedException, ExecutionException {
        int NUM_THREADS = 10;

        ExecutorService executor = Executors.newFixedThreadPool(NUM_THREADS);
        CompletionService<String> completionService = new ExecutorCompletionService<>(executor);

        // Submit 10 tasks
        for (int i = 0; i < NUM_THREADS; i++) {
            completionService.submit(() -> deduplicator.deduplicate(TEST_KEY, this::expensiveOperation).get());
        }

        // Wait for all 10 results
        for (int i = 0; i < NUM_THREADS; i++) {
            Future<String> resultFuture = completionService.take();
            assertEquals(SUCCESS_RESULT, resultFuture.get());
        }

        executor.shutdown();
        assertTrue(executor.awaitTermination(1, TimeUnit.SECONDS));

        assertEquals(1, executionCount.get(), "Despite 10 requests, should have one operation executed.");
    }

    @Test
    void failedRequest_shouldCleanupAndAllowRerun() throws InterruptedException, ExecutionException {
        // A failing operation to simulate
        Supplier<CompletableFuture<String>> failingOperation = () -> {
            executionCount.incrementAndGet();
            return CompletableFuture.failedFuture(new RuntimeException("Simulated network error"));
        };

        CompletableFuture<String> firstFuture = deduplicator.deduplicate(TEST_KEY, failingOperation);

        ExecutionException firstException = assertThrows(ExecutionException.class, firstFuture::get);

        assertTrue(firstException.getCause().getMessage().contains("Simulated network error"));
        assertEquals(1, executionCount.get(), "Should only called once");

        // Wait for a moment let cleanup the handler (whenComplete)
        Thread.sleep(200);

        CompletableFuture<String> secondFuture = deduplicator.deduplicate(TEST_KEY, this::expensiveOperation);

        assertEquals(SUCCESS_RESULT, secondFuture.get());

        assertEquals(2, executionCount.get(), "The op must run after the cleanup");
    }
}
