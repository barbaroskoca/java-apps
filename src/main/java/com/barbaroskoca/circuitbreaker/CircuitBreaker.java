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

    // Track sliding window of errors
    private final ConcurrentLinkedDeque<CallRecord> slidingWindow = new ConcurrentLinkedDeque<>();

    // Configuration
    private final int failureThreshold;
    private final int successThreshold;
    private final Duration timeout; // The timeout for half open test

    // Track sliding window of errors
    private final Duration windowSize;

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
        this.failureThreshold = failureThreshold;
        this.successThreshold = successThreshold;
        this.timeout = timeout;
        this.windowSize = windowSize;
    }

    // Executor

    public <T> T execute(Callable<T> operation) throws Exception {
        State currentState = state.get();

        // Check if half open state can be tested
        if(currentState == State.OPEN) {
            boolean shouldAttemptReset = lastFailureTime != null &&
                    Instant.now().isAfter(lastFailureTime.plus(timeout));
            if(shouldAttemptReset) {
                setState(State.HALF_OPEN);
                currentState = State.HALF_OPEN;
            }
        }

        // reject requests if the state is open
        if(currentState == State.OPEN) {
            throw new CircuitBreakerOpenException("Circuit breaker is OPEN");
        }

        try {
            T result = operation.call();
            onSuccess();

            return result;
        } catch (Exception e) {
            onFailure();
            throw e;
        }
    }

    public static class CircuitBreakerOpenException extends RuntimeException {
        public CircuitBreakerOpenException(String message) {
            super(message);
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
                setState(State.CLOSED);
                reset();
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
            setState(State.OPEN);
            reset();
        } else if (currentState == State.CLOSED) {
            int failures = failureCount.incrementAndGet();

            if(failures >= failureThreshold) {
                setState(State.OPEN);
            }
        }
    }

    private void checkSlidingWindowThreshold() {
        Instant now = Instant.now();
        cleanupOldRecords(now);

        long failures = slidingWindow.stream()
                .filter(record -> !record.success)
                .count();

        if (failures >= failureThreshold) {
            setState(State.OPEN);
        }
    }

    private void setState(State state) {
        State oldState = this.state.getAndSet(state);

        System.out.println("Circuit breaker state changed: " + oldState + " to " + state);
    }

    private void reset() {
        failureCount.set(0);
        successCount.set(0);
        slidingWindow.clear();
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

    public static void main(String[] args) throws InterruptedException {
        CircuitBreaker breaker = new CircuitBreaker(
                3,
                2,
                Duration.ofSeconds(2),
                Duration.ofSeconds(10)
        );

        for (int i = 0; i < 10; i++) {
            try {
                String result = breaker.execute(() -> {
                    // Simulate random fails
                    if (Math.random() < 0.7) {
                        throw new RuntimeException("Service failed");
                    }
                    return "Success";
                });
                System.out.println("Call " + i + ":" + result + "(Breaker State: " + breaker.getState() + ")");
            } catch (Exception e) {
                System.out.println("Call " + i + ":" + e.getMessage() + "(Breaker State: " + breaker.getState() + ")");
            }

            Thread.sleep(1000);
        }
    }

}
