package com.barbaroskoca.requestdeduplicator;

import org.junit.jupiter.api.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import static org.junit.jupiter.api.Assertions.*;

class RequestDeduplicatorBatchStressTest {

    private RequestDeduplicatorBatch<String, String> deduplicator;
    private AtomicInteger bulkExecutionCount;
    private MockBulkOperation mockBulkOperation;
    private ExecutorService clientThreadPool;

    private static final int NUM_CALLERS = 1000;
    private static final String STRESS_KEY = "High-Volume-Resource";
    private static final long TEST_BATCH_INTERVAL_MS = 20;

    /**
     * Mock implementation of the BulkOperation interface to track executions.
     */
    private class MockBulkOperation implements RequestDeduplicatorBatch.BulkOperation<String, String> {
        @Override
        public Map<String, String> fetchBulk(List<String> keys) {
            bulkExecutionCount.incrementAndGet();
            System.out.println("--- Executing BULK Operation with " + keys.size() + " keys ---");

            // Simulate a significant network/IO delay
            try {
                Thread.sleep(100);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }

            // Return a result for every key
            return keys.stream()
                    .collect(Collectors.toMap(
                            key -> key,
                            key -> "Result for " + key
                    ));
        }
    }

    @BeforeEach
    void setUp() {
        bulkExecutionCount = new AtomicInteger(0);
        mockBulkOperation = new MockBulkOperation();
        // The RequestDeduplicatorBatch now uses the bulkOperationExecutor for I/O tasks.
        deduplicator = new RequestDeduplicatorBatch<>(mockBulkOperation, TEST_BATCH_INTERVAL_MS);

        // Use a client pool slightly larger than the number of callers for rapid submission
        clientThreadPool = Executors.newFixedThreadPool(NUM_CALLERS + 10);
    }

    @AfterEach
    void tearDown() throws InterruptedException {
        // Shut down both the deduplicator's internal schedulers/pools and the client pool
        deduplicator.shutdown();
        clientThreadPool.shutdownNow();
        assertTrue(clientThreadPool.awaitTermination(2, TimeUnit.SECONDS), "Client pool failed to terminate.");
    }

    @Test
    @DisplayName("1000 concurrent requests for the same key must execute the bulk operation exactly once")
    void highConcurrency_sameKey_shouldDeduplicatePerfectly() throws InterruptedException, ExecutionException, TimeoutException {

        // Arrange
        // We will store the future that each caller receives
        CompletableFuture<String>[] receivedFutures = new CompletableFuture[NUM_CALLERS];

        // This barrier ensures all threads start calling deduplicate() at the same instant
        CyclicBarrier startingGate = new CyclicBarrier(NUM_CALLERS);

        // ACT: Submit 1000 tasks
        // Each task simulates a client making the deduplicate call
        for (int i = 0; i < NUM_CALLERS; i++) {
            final int index = i;
            clientThreadPool.submit(() -> {
                try {
                    // Wait for all 1000 threads to be ready
                    startingGate.await();

                    // All threads hit this line simultaneously
                    CompletableFuture<String> future = deduplicator.deduplicate(STRESS_KEY, null);

                    // Store the future returned by the deduplicator
                    receivedFutures[index] = future;

                } catch (Exception e) {
                    throw new RuntimeException("Test thread failed.", e);
                }
            });
        }

        // Allow a short delay for all threads to hit the barrier and release their futures
        Thread.sleep(100);

        // Wait for the batch processor to execute and complete all futures
        long startTime = System.currentTimeMillis();

        // Wait for the completion of the first future (the others should finish around the same time)
        // Set a generous timeout to catch complete system hangs, but expect it to be fast.
        String expectedResult = receivedFutures[0].get(5, TimeUnit.SECONDS);

        long endTime = System.currentTimeMillis();

        // ASSERT 1: Verify the time taken (a subjective performance check)
        System.out.println("Total Time for " + NUM_CALLERS + " requests: " + (endTime - startTime) + "ms");

        // ASSERT 2: CRITICAL - Verify all futures received the correct result
        for (int i = 0; i < NUM_CALLERS; i++) {
            // .join() is acceptable here because we know the futures should be complete
            assertEquals(expectedResult, receivedFutures[i].join(), "Caller " + i + " did not receive the correct result.");
        }

        // ASSERT 3: The core test—Deduplication must be perfect
        assertEquals(1, bulkExecutionCount.get(), "Despite " + NUM_CALLERS + " callers, the bulk operation must run ONLY ONCE.");

        // ASSERT 4: Verify the metrics
        RequestDeduplicatorBatch.Metrics metrics = deduplicator.getMetrics();

        System.out.println("\n--- Deduplicator Metrics ---");
        System.out.println("Total Requests: " + metrics.totalRequests());
        System.out.println("Bulk Executions: " + metrics.bulkExecutions());
        System.out.println("Calls Avoided: " + metrics.getAvoidedCalls());
        System.out.println("Deduplication Efficiency: " +
                (100.0 * metrics.getAvoidedCalls() / metrics.totalRequests()) + "%");

// Critical Metric Assertions:
        assertEquals(NUM_CALLERS, metrics.totalRequests(),
                "Total requests metric should match the number of callers.");
        assertEquals(1, metrics.bulkExecutions(),
                "Bulk executions must be 1 due to perfect deduplication and batching.");
        assertEquals(NUM_CALLERS - 1, metrics.getAvoidedCalls(),
                "Avoided calls should be N-1.");
    }
}
