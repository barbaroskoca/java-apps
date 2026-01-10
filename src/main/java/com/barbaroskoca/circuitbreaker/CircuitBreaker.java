package com.barbaroskoca.circuitbreaker;

import java.time.Duration;
import java.time.Instant;
import java.util.concurrent.Callable;
import java.util.concurrent.ConcurrentLinkedDeque;
import java.util.concurrent.ThreadLocalRandom;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;

public class CircuitBreaker {
    // Circuit breaker state
    public enum State {
        CLOSED, // Requests allowed pass through
        OPEN, // Requests are blocked
        HALF_OPEN // Testing if the service recovered
    }

    private final AtomicReference<State> state = new AtomicReference<>(State.CLOSED);
    private final AtomicInteger failureCount = new AtomicInteger(0);
    private final AtomicInteger successCount = new AtomicInteger(0);
    private volatile Instant lastFailureTime;

    // Add probes in Half Open state
    AtomicInteger halfOpenCallCount = new AtomicInteger(0);

    // Metrics tracking
    private final CircuitBreakerMetrics metrics = new CircuitBreakerMetrics();

    // Track sliding window of errors
    private final ConcurrentLinkedDeque<CallRecord> slidingWindow = new ConcurrentLinkedDeque<>();

    // Configuration
    private final int failureThreshold;
    private final int successThreshold;
    private final Duration timeout; // The timeout for half open test

    // Track sliding window of errors
    private final Duration windowSize;

    // Add probes in Half Open state
    private final int halfOpenProbeLimit;

    // Retry configuration
    private final RetryConfig retryConfig;

    // Track sliding window of errors
    private static class CallRecord {
        final Instant timestamp;
        final boolean success;

        CallRecord(Instant timestamp, boolean success) {
            this.timestamp = timestamp;
            this.success = success;
        }
    }

    /**
     * Metrics for monitoring circuit breaker performance
     */
    public static class CircuitBreakerMetrics {
        private final AtomicInteger totalSuccesses = new AtomicInteger(0);
        private final AtomicInteger totalFailures = new AtomicInteger(0);
        private final AtomicInteger totalRequests = new AtomicInteger(0);
        private final AtomicInteger openCount = new AtomicInteger(0);
        private final AtomicInteger halfOpenCount = new AtomicInteger(0);
        private final AtomicInteger rejectedRequests = new AtomicInteger(0);
        private final AtomicInteger fallbackExecutions = new AtomicInteger(0);
        private final AtomicInteger successfulRetries = new AtomicInteger(0);
        private volatile Instant lastOpenTime;
        private volatile Instant lastClosedTime;

        public int getTotalSuccesses() {
            return totalSuccesses.get();
        }

        public int getTotalFailures() {
            return totalFailures.get();
        }

        public int getTotalRequests() {
            return totalRequests.get();
        }

        public int getOpenCount() {
            return openCount.get();
        }

        public int getHalfOpenCount() {
            return halfOpenCount.get();
        }

        public int getRejectedRequests() {
            return rejectedRequests.get();
        }

        public int getFallbackExecutions() {
            return fallbackExecutions.get();
        }

        public int getSuccessfulRetries() {
            return successfulRetries.get();
        }

        public double getFailurePercentage() {
            int total = totalRequests.get();
            if (total == 0) return 0.0;
            return (totalFailures.get() * 100.0) / total;
        }

        public double getSuccessPercentage() {
            int total = totalRequests.get();
            if (total == 0) return 0.0;
            return (totalSuccesses.get() * 100.0) / total;
        }

        public Instant getLastOpenTime() {
            return lastOpenTime;
        }

        public Instant getLastClosedTime() {
            return lastClosedTime;
        }

        void recordSuccess() {
            totalSuccesses.incrementAndGet();
            totalRequests.incrementAndGet();
        }

        void recordFailure() {
            totalFailures.incrementAndGet();
            totalRequests.incrementAndGet();
        }

        void recordOpen(Instant timestamp) {
            openCount.incrementAndGet();
            lastOpenTime = timestamp;
        }

        void recordHalfOpen() {
            halfOpenCount.incrementAndGet();
        }

        void recordClosed(Instant timestamp) {
            lastClosedTime = timestamp;
        }

        void recordRejection() {
            rejectedRequests.incrementAndGet();
        }

        void recordFallback() {
            fallbackExecutions.incrementAndGet();
        }

        void recordSuccessfulRetry() {
            successfulRetries.incrementAndGet();
        }

        public String getFormattedMetrics() {
            return String.format(
                    "Total Requests: %d | Successes: %d (%.2f%%) | Failures: %d (%.2f%%) | " +
                            "Circuit Opened: %d times | Half-Open: %d times | Rejected: %d | " +
                            "Fallbacks: %d | Successful Retries: %d",
                    getTotalRequests(), getTotalSuccesses(), getSuccessPercentage(),
                    getTotalFailures(), getFailurePercentage(), getOpenCount(),
                    getHalfOpenCount(), getRejectedRequests(), getFallbackExecutions(),
                    getSuccessfulRetries()
            );
        }
    }

    /**
     * Configuration for retry behavior with exponential backoff and jitter
     */
    public static class RetryConfig {
        private final int maxRetries;
        private final Duration initialDelay;
        private final Duration maxDelay;
        private final double jitterFactor; // 0.0 to 1.0
        private final double backoffMultiplier;

        public RetryConfig(int maxRetries, Duration initialDelay, Duration maxDelay,
                           double jitterFactor, double backoffMultiplier) {
            this.maxRetries = maxRetries;
            this.initialDelay = initialDelay;
            this.maxDelay = maxDelay;
            this.jitterFactor = Math.min(1.0, Math.max(0.0, jitterFactor));
            this.backoffMultiplier = backoffMultiplier;
        }

        public static RetryConfig defaultConfig() {
            return new RetryConfig(3, Duration.ofMillis(100), Duration.ofSeconds(5), 0.5, 2.0);
        }

        public static RetryConfig noRetry() {
            return new RetryConfig(0, Duration.ZERO, Duration.ZERO, 0.0, 1.0);
        }
    }

    public CircuitBreaker(int failureThreshold, int successThreshold, Duration timeout, Duration windowSize) {
        this(failureThreshold, successThreshold, timeout, windowSize, 5, RetryConfig.noRetry());
    }

    public CircuitBreaker(int failureThreshold, int successThreshold, Duration timeout,
                          Duration windowSize, int halfOpenProbeLimit) {
        this(failureThreshold, successThreshold, timeout, windowSize, halfOpenProbeLimit, RetryConfig.noRetry());
    }

    public CircuitBreaker(int failureThreshold, int successThreshold, Duration timeout,
                          Duration windowSize, int halfOpenProbeLimit, RetryConfig retryConfig) {
        this.failureThreshold = failureThreshold;
        this.successThreshold = successThreshold;
        this.timeout = timeout;
        this.windowSize = windowSize;
        this.halfOpenProbeLimit = halfOpenProbeLimit;
        this.retryConfig = retryConfig;
    }

    // Executor
    public <T> T execute(Callable<T> operation) throws Exception {
        return execute(operation, null);
    }

    // Executor with fallback
    public <T> T execute(Callable<T> operation, Callable<T> fallback) throws Exception {
        State currentState = state.get();

        // Check if half open state can be tested - use atomic transition
        if (currentState == State.OPEN) {
            boolean shouldAttemptReset = lastFailureTime != null &&
                    Instant.now().isAfter(lastFailureTime.plus(timeout));
            if (shouldAttemptReset) {
                logEvent("ATTEMPTING_HALF_OPEN", "Timeout elapsed, attempting to test service recovery");
                // Atomic transition: only one thread will successfully transition from OPEN to HALF_OPEN
                if (transitionState(State.OPEN, State.HALF_OPEN)) {
                    currentState = State.HALF_OPEN;
                } else {
                    // Another thread already transitioned, get the current state
                    currentState = state.get();
                }
            }
        }

        // HALF_OPEN state logic: Allow a limited number of probes
        if (currentState == State.HALF_OPEN) {
            // Only allow a limited number of calls (probes)
            if (halfOpenCallCount.get() >= halfOpenProbeLimit) {
                // Reject if the probe limit is reached - use fallback if available
                logEvent("PROBE_LIMIT_REACHED", "Probe limit exceeded: " + halfOpenCallCount.get() + "/" + halfOpenProbeLimit);
                metrics.recordRejection();
                if (fallback != null) {
                    return executeFallback(fallback);
                }
                throw new CircuitBreakerOpenException("Circuit breaker is HALF_OPEN - probe limit reached");
            }
            // Increment the count for the allowed probe
            int probeCount = halfOpenCallCount.incrementAndGet();
            logEvent("PROBE_ATTEMPT", "Allowing probe " + probeCount + "/" + halfOpenProbeLimit);
        }

        // reject requests if the state is open - use fallback if available
        if (currentState == State.OPEN) {
            logEvent("REQUEST_REJECTED", "Circuit is OPEN, rejecting request");
            metrics.recordRejection();
            if (fallback != null) {
                return executeFallback(fallback);
            }
            throw new CircuitBreakerOpenException("Circuit breaker is OPEN");
        }

        // Execute with retry logic
        return executeWithRetry(operation, fallback);
    }

    /**
     * Executes the operation with retry logic using exponential backoff and jitter
     */
    private <T> T executeWithRetry(Callable<T> operation, Callable<T> fallback) throws Exception {
        Exception lastException = null;
        int attempt = 0;

        while (attempt <= retryConfig.maxRetries) {
            try {
                T result = operation.call();
                onSuccess();

                if (attempt > 0) {
                    logEvent("RETRY_SUCCESS", "Operation succeeded on retry attempt " + attempt);
                    metrics.recordSuccessfulRetry();
                }

                return result;
            } catch (Exception e) {
                lastException = e;
                attempt++;

                // Don't retry if we've exhausted attempts
                if (attempt > retryConfig.maxRetries) {
                    break;
                }

                // Calculate delay with exponential backoff and jitter
                long delayMs = calculateRetryDelay(attempt);

                logEvent("RETRY_SCHEDULED", "Retry " + attempt + "/" + retryConfig.maxRetries +
                        " scheduled after " + delayMs + "ms");

                try {
                    Thread.sleep(delayMs);
                } catch (InterruptedException ie) {
                    Thread.currentThread().interrupt();
                    throw new RuntimeException("Retry interrupted", ie);
                }
            }
        }

        // All retries exhausted
        onFailure();
        logEvent("RETRIES_EXHAUSTED", "All " + retryConfig.maxRetries + " retry attempts failed");

        // Use fallback if available
        if (fallback != null) {
            return executeFallback(fallback);
        }

        throw lastException;
    }

    /**
     * Calculates retry delay with exponential backoff and jitter
     * Formula: min(maxDelay, initialDelay * (backoffMultiplier ^ (attempt - 1))) * (1 ± jitter)
     */
    private long calculateRetryDelay(int attempt) {
        // Calculate base delay with exponential backoff
        long baseDelayMs = retryConfig.initialDelay.toMillis();
        double multiplier = Math.pow(retryConfig.backoffMultiplier, attempt - 1);
        long delayMs = (long) (baseDelayMs * multiplier);

        // Cap at max delay
        delayMs = Math.min(delayMs, retryConfig.maxDelay.toMillis());

        // Apply jitter: randomize between (1 - jitter) and (1 + jitter)
        if (retryConfig.jitterFactor > 0) {
            double jitterRange = retryConfig.jitterFactor;
            double jitterMultiplier = 1.0 + (ThreadLocalRandom.current().nextDouble() * 2 - 1) * jitterRange;
            delayMs = (long) (delayMs * jitterMultiplier);
        }

        return Math.max(0, delayMs);
    }

    /**
     * Executes the fallback operation.
     * Fallback failures are logged but don't affect circuit breaker state.
     *
     * @param fallback The fallback operation to execute
     * @return The result of the fallback operation
     * @throws Exception if the fallback also fails
     */
    private <T> T executeFallback(Callable<T> fallback) throws Exception {
        try {
            logEvent("FALLBACK_EXECUTING", "Executing fallback operation");
            metrics.recordFallback();
            T result = fallback.call();
            logEvent("FALLBACK_SUCCESS", "Fallback executed successfully");
            return result;
        } catch (Exception e) {
            logEvent("FALLBACK_FAILED", "Fallback execution failed: " + e.getMessage());
            throw new FallbackFailedException("Both primary operation and fallback failed", e);
        }
    }

    public static class CircuitBreakerOpenException extends RuntimeException {
        public CircuitBreakerOpenException(String message) {
            super(message);
        }
    }

    public static class FallbackFailedException extends RuntimeException {
        public FallbackFailedException(String message, Throwable cause) {
            super(message, cause);
        }
    }

    private void cleanupOldRecords (Instant now) {
        Instant cutoff = now.minus(windowSize);
        while(!slidingWindow.isEmpty() && slidingWindow.peekFirst().timestamp.isBefore(cutoff)) {
            slidingWindow.pollFirst();
        }
    }

    private void recordCall(boolean success) {
        Instant now = Instant.now();
        slidingWindow.addLast(new CallRecord(now, success));
        cleanupOldRecords(now);
    }

    private void onSuccess() {
        recordCall(true);
        metrics.recordSuccess();
        State currentState = state.get();
        if(currentState == State.HALF_OPEN) {
            int successes = successCount.incrementAndGet();
            logEvent("SUCCESS_IN_HALF_OPEN", "Success count: " + successes + "/" + successThreshold);

            if (successes >= successThreshold) {
                if (transitionState(State.HALF_OPEN, State.CLOSED)) {
                    reset();
                    logEvent("CIRCUIT_RECOVERED", "Circuit breaker recovered and reset");
                }
            }
        } else if (currentState == State.CLOSED) {
            // Reset the failure count
            failureCount.set(0);
            logEvent("SUCCESS_IN_CLOSED", "Failure count reset");
        }
    }

    private void onFailure() {
        recordCall(false);
        metrics.recordFailure();
        lastFailureTime = Instant.now();

        State currentState = state.get();

        if (currentState == State.HALF_OPEN) {
            // Any failure in HALF_OPEN state will OPEN the cb
            logEvent("FAILURE_IN_HALF_OPEN", "Probe failed, reopening circuit");
            if (transitionState(State.HALF_OPEN, State.OPEN)) {
                reset();
            }
        } else if (currentState == State.CLOSED) {
            int failures = failureCount.incrementAndGet();
            logEvent("FAILURE_IN_CLOSED", "Failure count: " + failures + "/" + failureThreshold);

            if (failures >= failureThreshold) {
                logEvent("THRESHOLD_EXCEEDED", "Failure threshold reached, opening circuit");
                transitionState(State.CLOSED, State.OPEN);
            }
        }
    }

    // Atomic state transition with comprehensive logging
    private boolean transitionState(State expectedState, State newState) {
        boolean success = state.compareAndSet(expectedState, newState);
        if (success) {
            logStateTransition(expectedState, newState, true);
        } else {
            logStateTransition(expectedState, newState, false);
        }
        return success;
    }

    /**
     * Logs state transitions with detailed context
     */
    private void logStateTransition(State from, State to, boolean successful) {
        String timestamp = Instant.now().toString();
        String threadName = Thread.currentThread().getName();

        if (successful) {
            // Record metrics for state transitions
            if (to == State.OPEN) {
                metrics.recordOpen(Instant.now());
            } else if (to == State.HALF_OPEN) {
                metrics.recordHalfOpen();
            } else if (to == State.CLOSED) {
                metrics.recordClosed(Instant.now());
            }

            System.out.println(String.format(
                    "[%s][STATE_TRANSITION][%s] %s -> %s | Failures: %d, Successes: %d, Window Size: %d, Probes: %d",
                    timestamp, threadName, from, to,
                    getFailureCountInWindow(), successCount.get(), getTotalCallsOnWindow(), halfOpenCallCount.get()
            ));
        } else {
            System.out.println(String.format(
                    "[%s][STATE_TRANSITION_FAILED][%s] Attempted %s -> %s (another thread changed state)",
                    timestamp, threadName, from, to
            ));
        }
    }

    /**
     * Logs general circuit breaker events
     */
    private void logEvent(String eventType, String details) {
        String timestamp = Instant.now().toString();
        String threadName = Thread.currentThread().getName();
        System.out.println(String.format(
                "[%s][%s][%s] %s | State: %s",
                timestamp, eventType, threadName, details, state.get()
        ));
    }

    private void checkSlidingWindowThreshold() {
        Instant now = Instant.now();
        cleanupOldRecords(now);

        long failures = slidingWindow.stream()
                .filter(record -> !record.success)
                .count();

        if (failures >= failureThreshold) {
            transitionState(State.CLOSED, State.OPEN);
        }
    }

    private void reset() {
        failureCount.set(0);
        successCount.set(0);
        slidingWindow.clear();
        halfOpenCallCount.set(0);
        logEvent("CIRCUIT_RESET", "All counters and windows cleared");
    }

    public State getState() {
        return state.get();
    }

    public int getFailureCountInWindow() {
        Instant now = Instant.now();
        cleanupOldRecords(now);
        return (int) slidingWindow.stream()
                .filter(record -> !record.success)
                .count();
    }

    public int getTotalCallsOnWindow() {
        Instant now = Instant.now();
        cleanupOldRecords(now);
        return slidingWindow.size();
    }

    public int getCurrentProbeAttempts() {
        return halfOpenCallCount.get();
    }

    /**
     * Get the current metrics for this circuit breaker
     */
    public CircuitBreakerMetrics getMetrics() {
        return metrics;
    }

    /**
     * Print a formatted summary of circuit breaker metrics
     */
    public void printMetrics() {
        System.out.println("\n=== Circuit Breaker Metrics ===");
        System.out.println(metrics.getFormattedMetrics());
        System.out.println("Current State: " + getState());
        System.out.println("Failures in Window: " + getFailureCountInWindow() + "/" + getTotalCallsOnWindow());
        if (metrics.getLastOpenTime() != null) {
            System.out.println("Last Opened: " + metrics.getLastOpenTime());
        }
        if (metrics.getLastClosedTime() != null) {
            System.out.println("Last Closed: " + metrics.getLastClosedTime());
        }
        System.out.println("================================\n");
    }

    public static void main(String[] args) throws InterruptedException {
        System.out.println("=== Testing Circuit Breaker with Retry, Jitter and Fallback ===\n");

        // Example 1: With retry and jitter
        System.out.println("--- Example 1: With Retry Strategy (3 attempts, exponential backoff) ---");
        CircuitBreaker retryBreaker = new CircuitBreaker(
                3,
                2,
                Duration.ofSeconds(5),
                Duration.ofSeconds(10),
                2,
                new RetryConfig(3, Duration.ofMillis(100), Duration.ofSeconds(2), 0.3, 2.0)
        );

        AtomicInteger attemptCounter = new AtomicInteger(0);
        try {
            String result = retryBreaker.execute(() -> {
                int attempt = attemptCounter.incrementAndGet();
                System.out.println("  Primary operation attempt: " + attempt);
                if (attempt < 3) {
                    throw new RuntimeException("Temporary failure");
                }
                return "Success after retries!";
            });
            System.out.println("Result: " + result + "\n");
        } catch (Exception e) {
            System.out.println("Failed: " + e.getMessage() + "\n");
        }

        // Example 2: Retry with fallback
        System.out.println("--- Example 2: Retry Exhausted, Using Fallback ---");
        CircuitBreaker fallbackBreaker = new CircuitBreaker(
                5,
                2,
                Duration.ofSeconds(5),
                Duration.ofSeconds(10),
                2,
                new RetryConfig(2, Duration.ofMillis(50), Duration.ofSeconds(1), 0.5, 2.0)
        );

        try {
            String result = fallbackBreaker.execute(
                    () -> {
                        System.out.println("  Primary operation always fails");
                        throw new RuntimeException("Service unavailable");
                    },
                    () -> "Fallback data from cache"
            );
            System.out.println("Result: " + result + "\n");
        } catch (Exception e) {
            System.out.println("Failed: " + e.getMessage() + "\n");
        }

        // Example 3: No retry configuration
        System.out.println("--- Example 3: Without Retry (Immediate Failure) ---");
        CircuitBreaker noRetryBreaker = new CircuitBreaker(
                3,
                2,
                Duration.ofSeconds(5),
                Duration.ofSeconds(10),
                2,
                RetryConfig.noRetry()
        );

        try {
            String result = noRetryBreaker.execute(() -> {
                System.out.println("  Single attempt, no retry");
                throw new RuntimeException("Immediate failure");
            });
            System.out.println("Result: " + result + "\n");
        } catch (Exception e) {
            System.out.println("Failed immediately: " + e.getMessage() + "\n");
        }

        // Example 4: Demonstrating jitter variance
        System.out.println("--- Example 4: Demonstrating Jitter Variance ---");
        RetryConfig jitterConfig = new RetryConfig(3, Duration.ofMillis(200), Duration.ofSeconds(3), 0.5, 2.0);
        System.out.println("Simulating 5 retry sequences to show jitter variation:");

        for (int i = 0; i < 5; i++) {
            System.out.print("  Sequence " + (i + 1) + " delays: ");
            CircuitBreaker jitterBreaker = new CircuitBreaker(10, 2, Duration.ofSeconds(5),
                    Duration.ofSeconds(10), 2, jitterConfig);
            for (int attempt = 1; attempt <= 3; attempt++) {
                long delay = jitterBreaker.calculateRetryDelay(attempt);
                System.out.print(delay + "ms ");
            }
            System.out.println();
        }

        System.out.println("\n=== Tests Complete ===");

        // Print metrics for all examples
        System.out.println("\n--- Metrics Summary ---");
        System.out.println("\nRetry Breaker Metrics:");
        retryBreaker.printMetrics();

        System.out.println("Fallback Breaker Metrics:");
        fallbackBreaker.printMetrics();

        System.out.println("No Retry Breaker Metrics:");
        noRetryBreaker.printMetrics();
    }
}