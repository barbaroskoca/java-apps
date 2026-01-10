package com.barbaroskoca.circuitbreaker;

import java.time.Duration;
import java.time.Instant;
import java.util.concurrent.Callable;
import java.util.concurrent.ConcurrentLinkedDeque;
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

    // Track sliding window of errors
    private static class CallRecord {
        final Instant timestamp;
        final boolean success;

        CallRecord(Instant timestamp, boolean success) {
            this.timestamp = timestamp;
            this.success = success;
        }
    }

    public CircuitBreaker(int failureThreshold, int successThreshold, Duration timeout, Duration windowSize) {
        this(failureThreshold, successThreshold, timeout, windowSize, 5);
    }

    public CircuitBreaker(int failureThreshold, int successThreshold, Duration timeout, Duration windowSize, int halfOpenProbeLimit) {
        this.failureThreshold = failureThreshold;
        this.successThreshold = successThreshold;
        this.timeout = timeout;
        this.windowSize = windowSize;
        this.halfOpenProbeLimit = halfOpenProbeLimit;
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
                if (fallback != null) {
                    return executeFallback(fallback);
                }
                throw new CircuitBreakerOpenException("Circuit breaker is HALF_OPEN - probe limit reached");
            }
            // Increment the count for the allowed probe
            halfOpenCallCount.incrementAndGet();
        }

        // reject requests if the state is open - use fallback if available
        if (currentState == State.OPEN) {
            if (fallback != null) {
                return executeFallback(fallback);
            }
            throw new CircuitBreakerOpenException("Circuit breaker is OPEN");
        }

        try {
            T result = operation.call();
            onSuccess();
            return result;
        } catch (Exception e) {
            onFailure();
            // Use fallback if available
            if (fallback != null) {
                return executeFallback(fallback);
            }
            throw e;
        }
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
            System.out.println("Executing fallback (Thread: " + Thread.currentThread().getName() + ")");
            return fallback.call();
        } catch (Exception e) {
            System.err.println("Fallback execution failed: " + e.getMessage());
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
        State currentState = state.get();
        if(currentState == State.HALF_OPEN) {
            int successes = successCount.incrementAndGet();

            if (successes >= successThreshold) {
                if (transitionState(State.HALF_OPEN, State.CLOSED)) {
                    reset();
                }
            }
        } else if (currentState == State.CLOSED) {
            // Reset the failure count
            failureCount.set(0);
        }
    }

    private void onFailure() {
        recordCall(false);
        lastFailureTime = Instant.now();

        State currentState = state.get();

        if (currentState == State.HALF_OPEN) {
            // Any failure in HALF_OPEN state will OPEN the cb
            if (transitionState(State.HALF_OPEN, State.OPEN)) {
                reset();
            }
        } else if (currentState == State.CLOSED) {
            int failures = failureCount.incrementAndGet();

            if (failures >= failureThreshold) {
                transitionState(State.CLOSED, State.OPEN);
            }
        }
    }

    // Atomic state transation
    private boolean transitionState(State expectedState, State newState) {
        boolean success = state.compareAndSet(expectedState, newState);
        if (success) {
            System.out.println("Circuit breaker state changed: " + expectedState + " -> " + newState +
                    " (Thread: " + Thread.currentThread().getName() + ")");
        }
        return success;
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

    public static void main(String[] args) throws InterruptedException {
        CircuitBreaker breaker = new CircuitBreaker(
                3,
                2,
                Duration.ofSeconds(2),
                Duration.ofSeconds(10),
                2
        );

        System.out.println("=== Testing Circuit Breaker with Fallback Handling ===\n");

        // Example 1: Simple fallback
        System.out.println("--- Example 1: Without Fallback ---");
        for (int i = 0; i < 5; i++) {
            try {
                String result = breaker.execute(() -> {
                    if (Math.random() < 0.8) {
                        throw new RuntimeException("Service failed");
                    }
                    return "Primary Service Success";
                });
                System.out.println("Call " + i + ": " + result);
            } catch (Exception e) {
                System.out.println("Call " + i + ": " + e.getMessage());
            }
            Thread.sleep(500);
        }

        System.out.println("\n--- Example 2: With Fallback ---");
        // Reset for next example
        Thread.sleep(3000);

        for (int i = 0; i < 5; i++) {
            try {
                String result = breaker.execute(
                        // Primary operation
                        () -> {
                            if (Math.random() < 0.8) {
                                throw new RuntimeException("Service failed");
                            }
                            return "Primary Service Success";
                        },
                        // Fallback operation
                        () -> "Fallback Response: Using cached data"
                );
                System.out.println("Call " + i + ": " + result);
            } catch (Exception e) {
                System.out.println("Call " + i + ": " + e.getMessage());
            }
            Thread.sleep(500);
        }

        System.out.println("\n--- Example 3: Fallback with Different Data Types ---");

        // Create a fresh circuit breaker for this example
        CircuitBreaker freshBreaker = new CircuitBreaker(
                3,
                2,
                Duration.ofSeconds(2),
                Duration.ofSeconds(10),
                2
        );

        // Example with Integer return type
        try {
            Integer result = freshBreaker.execute(
                    () -> {
                        throw new RuntimeException("Service failed");
                    },
                    () -> -1  // Fallback returns default value
            );
            System.out.println("API call result: " + result + (result == -1 ? " (fallback)" : ""));
        } catch (Exception e) {
            System.out.println("Error: " + e.getMessage());
        }

        System.out.println("\n=== Final State: " + breaker.getState() + " ===");
    }
}