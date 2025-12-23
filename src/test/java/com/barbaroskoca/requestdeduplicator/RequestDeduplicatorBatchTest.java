package com.barbaroskoca.requestdeduplicator;

import org.junit.jupiter.api.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import static org.junit.jupiter.api.Assertions.*;

class RequestDeduplicatorBatchTest {

    private RequestDeduplicatorBatch<String, String> deduplicator;
    private AtomicInteger bulkExecutionCount;
    private MockBulkOperation mockBulkOperation;
    private ExecutorService threadPool;

    // Use a short interval for testing efficiency
    private static final long TEST_BATCH_INTERVAL_MS = 20;

    /**
     * Mock implementation of the BulkOperation interface to track executions.
     */
    private class MockBulkOperation implements RequestDeduplicatorBatch.BulkOperation<String, String> {
        @Override
        public Map<String, String> fetchBulk(List<String> keys) {
            bulkExecutionCount.incrementAndGet();
            System.out.println("--- Executing BULK Operation with " + keys.size() + " keys ---");

            // Simulate processing time
            try {
                Thread.sleep(10);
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
        // Initialize the deduplicator with the specific interval for testing
        deduplicator = new RequestDeduplicatorBatch<>(mockBulkOperation, TEST_BATCH_INTERVAL_MS);
        threadPool = Executors.newFixedThreadPool(10);
    }

    @AfterEach
    void tearDown() throws InterruptedException {
        // Stop the background scheduler
        deduplicator.shutdown();
        threadPool.shutdownNow();
        assertTrue(threadPool.awaitTermination(1, TimeUnit.SECONDS), "Thread pool failed to terminate.");
    }

    // --- 1. Batching Test: Multiple Keys Batched Together ---

    @Test
    @DisplayName("Requests for different keys should be grouped into a single batch operation")
    void multipleKeys_shouldExecuteInSingleBatch() throws ExecutionException, InterruptedException {
        // Arrange
        int NUM_KEYS = 5;
        List<String> keys = List.of("K1", "K2", "K3", "K4", "K5");
        List<CompletableFuture<String>> futures = new java.util.ArrayList<>();

        // ACT: Submit all requests quickly before the first batch interval ends
        for (String key : keys) {
            CompletableFuture<String> clientFuture = deduplicator.deduplicate(key, null);

            // Supplier is not needed in the batching logic, but the interface requires it.
            futures.add(clientFuture);
        }

        // Wait for the batch processor to run (wait slightly longer than the interval)
        Thread.sleep(TEST_BATCH_INTERVAL_MS * 2);

        // ASSERT
        // Check results
        for (int i = 0; i < NUM_KEYS; i++) {
            assertEquals("Result for " + keys.get(i), futures.get(i).get(), "All futures must receive their correct result.");
        }

        // CRITICAL ASSERTION: Ensure the expensive bulk operation ran only once
        assertEquals(1, bulkExecutionCount.get(), "All " + NUM_KEYS + " requests should have been grouped into 1 batch.");
    }

    // --- 2. Deduplication and Batching Combined Test ---

    @Test
    @DisplayName("Concurrent requests for same key should be deduplicated AND batched")
    void concurrentSameKeyRequests_shouldDeduplicateAndBatchOnce() throws InterruptedException, ExecutionException {
        // Arrange
        int NUM_THREADS = 10;
        final String DEDUP_KEY = "Single-Resource";

        // ACT
        // 10 threads request the SAME key simultaneously
        CompletionService<String> completionService = new ExecutorCompletionService<>(threadPool);

        for (int i = 0; i < NUM_THREADS; i++) {
            completionService.submit(() -> deduplicator.deduplicate(DEDUP_KEY, null).get());
        }

        // Wait for the batch processor to run
        Thread.sleep(TEST_BATCH_INTERVAL_MS * 2);

        // ASSERT
        // Collect all results (which should all be the same)
        for (int i = 0; i < NUM_THREADS; i++) {
            Future<String> resultFuture = completionService.take();
            assertEquals("Result for " + DEDUP_KEY, resultFuture.get(), "All threads must receive the result.");
        }

        // CRITICAL ASSERTION: The key was requested 10 times, but should only be processed 1 time.
        assertEquals(1, bulkExecutionCount.get(), "Deduplication must ensure only 1 entry is added to the batch, leading to 1 bulk execution.");
    }

    // --- 3. Sequential Batching Test ---

    @Test
    @DisplayName("Requests arriving far apart should result in separate batch executions")
    void sequentialRequests_shouldResultInSeparateBatches() throws Exception {
        // ACT 1: Submit first request and wait for the batch to execute
        CompletableFuture<String> future1 = deduplicator.deduplicate("Seq1", null);
        Thread.sleep(TEST_BATCH_INTERVAL_MS * 2); // Wait for first batch run

        // ASSERT 1
        assertEquals("Result for Seq1", future1.get());
        assertEquals(1, bulkExecutionCount.get(), "First request should result in Batch 1.");

        // ACT 2: Submit second request and wait for the next batch to execute
        CompletableFuture<String> future2 = deduplicator.deduplicate("Seq2", null);
        Thread.sleep(TEST_BATCH_INTERVAL_MS * 2); // Wait for second batch run

        // ASSERT 2
        assertEquals("Result for Seq2", future2.get());
        assertEquals(2, bulkExecutionCount.get(), "Second request should result in Batch 2.");
    }
}
