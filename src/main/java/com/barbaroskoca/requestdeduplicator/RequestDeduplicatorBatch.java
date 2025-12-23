package com.barbaroskoca.requestdeduplicator;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.*;
import java.util.concurrent.atomic.LongAdder;
import java.util.function.Supplier;

class BatchItem<K, V> {
    public final K key;
    // This future is returned to the original client when they call deduplicate()
    public final CompletableFuture<V> clientFuture;

    public BatchItem(K key) {
        this.key = key;
        this.clientFuture = new CompletableFuture<>();
    }
}

public class RequestDeduplicatorBatch<K, V> {
    private final ConcurrentMap<K, CompletableFuture<V>> inFlightRequests = new ConcurrentHashMap<>();
    private final ScheduledExecutorService scheduler = Executors.newSingleThreadScheduledExecutor();

    // Batching fields
    private final LinkedBlockingQueue<BatchItem<K, V>> batchQueue = new LinkedBlockingQueue<>();

    // Batch Configs
    private long batchIntervalMs = 50;
    private final int batchSizeLimit = 100;

    // A future to hold the periodic batch processing task will store anything
    private ScheduledFuture<?> batchProcessorFuture;

    // We will expose an interface to let batch inserts
    public interface BulkOperation<K, V> {
        Map<K, V> fetchBulk(List<K> keys);
    }

    private final BulkOperation<K, V> bulkOperation;

    // Use a fixed-size pool for the expensive I/O operation
    private final ExecutorService bulkOperationExecutor =
            Executors.newFixedThreadPool(Math.min(10, Runtime.getRuntime().availableProcessors() * 2));

    // --- Metrics ---
    private final LongAdder totalRequests = new LongAdder();
    private final LongAdder bulkExecutions = new LongAdder();

    public RequestDeduplicatorBatch(BulkOperation<K,V> bulkOperation, long batchIntervalMs) {
        this.bulkOperation = bulkOperation;
        this.startBatchProcessor();
        this.batchIntervalMs = batchIntervalMs;
    }

    public void startBatchProcessor() {
        batchProcessorFuture = scheduler.scheduleAtFixedRate(this::processBatch,
                batchIntervalMs,
                batchIntervalMs,
                TimeUnit.MILLISECONDS);
    }

    public void processBatch() {
        if(batchQueue.isEmpty()) {
            return;
        }

        // 1. Drain the queue up to the limit
        List<BatchItem<K, V>> batchItems = new ArrayList<>(batchSizeLimit);
        batchQueue.drainTo(batchItems, batchSizeLimit);

        if (batchItems.isEmpty()) {
            return;
        }

        CompletableFuture.runAsync(() -> {
        // Request counter for metrics
        bulkExecutions.increment();

        // 2. Extract batch item keys
        List<K> keysToFetch = batchItems.stream().map(item -> item.key).toList();
        try {
            // 3. Execute the expensive queue operation
            Map<K,V> results = bulkOperation.fetchBulk(keysToFetch);

            // 4. Complete client futures from batch item
            for(BatchItem<K, V> item : batchItems) {
                V result = results.get(item.key);

                // Check for key
                if(result != null) {
                    item.clientFuture.complete(result);
                } else {
                    item.clientFuture.completeExceptionally(new RuntimeException("Result key is missing" + item.key));
                }

                // IMPORTANT cleanup the main map to complete batch operation

                this.inFlightRequests.remove(item.key);
            }
        } catch (Exception e) {
            // Handle bulk failure
            for(BatchItem<K, V> item : batchItems) {
                item.clientFuture.completeExceptionally(e);
                this.inFlightRequests.remove(item.key);
            }
        }
        }, bulkOperationExecutor); // <--- Execute on the dedicated pool
    }

    public CompletableFuture<V> deduplicate(K key, Supplier<CompletableFuture<V>> operation) {
        // request counter for metrics
        totalRequests.increment();

        CompletableFuture<V> future = inFlightRequests.computeIfAbsent(key, k->{
            System.out.println("Starting operation for key with batch: " + k);

            BatchItem<K, V> item = new BatchItem<>(k);
            batchQueue.offer(item);

            // this will be completed later with batch processor
            return item.clientFuture;
        });

        return future;
    }

    public void shutdown() {
        this.scheduler.shutdown();
    }

    public Metrics getMetrics() {
        long requests = totalRequests.sum();
        long executions = bulkExecutions.sum();

        return new Metrics(requests, executions);
    }

    public record Metrics(
            long totalRequests,
            long bulkExecutions
    ) {
        public long getAvoidedCalls() {
            return Math.max(0, totalRequests - bulkExecutions);
        }
    }

}
