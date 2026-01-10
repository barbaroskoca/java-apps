package com.barbaroskoca.circuitbreaker;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import static org.junit.jupiter.api.Assertions.*;

import java.time.Duration;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicInteger;

class CircuitBreakerTest {

    private CircuitBreaker breaker;
    private static final int FAILURE_THRESHOLD = 3;
    private static final int SUCCESS_THRESHOLD = 2;
    private static final Duration TIMEOUT = Duration.ofSeconds(1);
    private static final Duration WINDOW_SIZE = Duration.ofSeconds(10);

    @BeforeEach
    void setUp() {
        breaker = new CircuitBreaker(
                FAILURE_THRESHOLD,
                SUCCESS_THRESHOLD,
                TIMEOUT,
                WINDOW_SIZE
        );
    }

    @Nested
    @DisplayName("Basic State Transitions")
    class BasicStateTransitions {

        @Test
        @DisplayName("Circuit breaker should start in CLOSED state")
        void shouldStartInClosedState() {
            assertEquals(CircuitBreaker.State.CLOSED, breaker.getState());
        }

        @Test
        @DisplayName("Successful calls should remain in CLOSED state")
        void successfulCallsShouldRemainClosed() throws Exception {
            for (int i = 0; i < 5; i++) {
                String result = breaker.execute(() -> "success");
                assertEquals("success", result);
            }
            assertEquals(CircuitBreaker.State.CLOSED, breaker.getState());
        }

        @Test
        @DisplayName("Should transition CLOSED -> OPEN after reaching failure threshold")
        void shouldTransitionClosedToOpen() {
            // Execute failures up to threshold
            for (int i = 0; i < FAILURE_THRESHOLD; i++) {
                try {
                    breaker.execute(() -> {
                        throw new RuntimeException("Service failure");
                    });
                } catch (Exception e) {
                    // Expected
                }
            }

            assertEquals(CircuitBreaker.State.OPEN, breaker.getState());
        }

        @Test
        @DisplayName("Should reject calls when in OPEN state")
        void shouldRejectCallsInOpenState() {
            // Trip the circuit breaker
            for (int i = 0; i < FAILURE_THRESHOLD; i++) {
                try {
                    breaker.execute(() -> {
                        throw new RuntimeException("Service failure");
                    });
                } catch (Exception e) {
                    // Expected
                }
            }

            // Verify calls are rejected
            assertThrows(CircuitBreaker.CircuitBreakerOpenException.class, () -> {
                breaker.execute(() -> "success");
            });
        }

        @Test
        @DisplayName("Should transition OPEN -> HALF_OPEN after timeout")
        void shouldTransitionOpenToHalfOpen() throws Exception {
            // Trip the circuit breaker
            for (int i = 0; i < FAILURE_THRESHOLD; i++) {
                try {
                    breaker.execute(() -> {
                        throw new RuntimeException("Service failure");
                    });
                } catch (Exception e) {
                    // Expected
                }
            }

            assertEquals(CircuitBreaker.State.OPEN, breaker.getState());

            // Wait for timeout
            Thread.sleep(TIMEOUT.toMillis() + 100);

            // Next call should transition to HALF_OPEN
            try {
                breaker.execute(() -> "success");
            } catch (Exception e) {
                // May succeed or fail, but should transition
            }

            assertEquals(CircuitBreaker.State.HALF_OPEN, breaker.getState());
        }

        @Test
        @DisplayName("Should transition HALF_OPEN -> CLOSED after success threshold")
        void shouldTransitionHalfOpenToClosed() throws Exception {
            // Trip the circuit breaker
            for (int i = 0; i < FAILURE_THRESHOLD; i++) {
                try {
                    breaker.execute(() -> {
                        throw new RuntimeException("Service failure");
                    });
                } catch (Exception e) {
                    // Expected
                }
            }

            // Wait for timeout
            Thread.sleep(TIMEOUT.toMillis() + 100);

            // Execute successful calls to reach success threshold
            for (int i = 0; i < SUCCESS_THRESHOLD; i++) {
                breaker.execute(() -> "success");
            }

            assertEquals(CircuitBreaker.State.CLOSED, breaker.getState());
        }

        @Test
        @DisplayName("Should transition HALF_OPEN -> OPEN on failure")
        void shouldTransitionHalfOpenToOpen() throws Exception {
            // Trip the circuit breaker
            for (int i = 0; i < FAILURE_THRESHOLD; i++) {
                try {
                    breaker.execute(() -> {
                        throw new RuntimeException("Service failure");
                    });
                } catch (Exception e) {
                    // Expected
                }
            }

            // Wait for timeout
            Thread.sleep(TIMEOUT.toMillis() + 100);

            // Execute one successful call to enter HALF_OPEN
            breaker.execute(() -> "success");
            assertEquals(CircuitBreaker.State.HALF_OPEN, breaker.getState());

            // Execute a failing call
            try {
                breaker.execute(() -> {
                    throw new RuntimeException("Service failure");
                });
            } catch (Exception e) {
                // Expected
            }

            assertEquals(CircuitBreaker.State.OPEN, breaker.getState());
        }

        @Test
        @DisplayName("Should complete full cycle: CLOSED -> OPEN -> HALF_OPEN -> CLOSED")
        void shouldCompleteFullCycle() throws Exception {
            // Start in CLOSED
            assertEquals(CircuitBreaker.State.CLOSED, breaker.getState());

            // Transition to OPEN
            for (int i = 0; i < FAILURE_THRESHOLD; i++) {
                try {
                    breaker.execute(() -> {
                        throw new RuntimeException("Service failure");
                    });
                } catch (Exception e) {
                    // Expected
                }
            }
            assertEquals(CircuitBreaker.State.OPEN, breaker.getState());

            // Wait for timeout
            Thread.sleep(TIMEOUT.toMillis() + 100);

            // Transition to HALF_OPEN
            breaker.execute(() -> "success");
            assertEquals(CircuitBreaker.State.HALF_OPEN, breaker.getState());

            // Transition back to CLOSED
            for (int i = 1; i < SUCCESS_THRESHOLD; i++) {
                breaker.execute(() -> "success");
            }
            assertEquals(CircuitBreaker.State.CLOSED, breaker.getState());
        }
    }

    @Nested
    @DisplayName("Sliding Window Tests")
    class SlidingWindowTests {

        @Test
        @DisplayName("Should track failures in sliding window")
        void shouldTrackFailuresInSlidingWindow() {
            // Execute some failures
            for (int i = 0; i < 2; i++) {
                try {
                    breaker.execute(() -> {
                        throw new RuntimeException("Service failure");
                    });
                } catch (Exception e) {
                    // Expected
                }
            }

            assertEquals(2, breaker.getFailureCountInWindow());
            assertEquals(2, breaker.getTotalCallsOnWindow());
            assertEquals(CircuitBreaker.State.CLOSED, breaker.getState());
        }

        @Test
        @DisplayName("Should handle mixed success and failure calls")
        void shouldHandleMixedCalls() throws Exception {
            // Execute mixed calls
            breaker.execute(() -> "success");

            try {
                breaker.execute(() -> {
                    throw new RuntimeException("Service failure");
                });
            } catch (Exception e) {
                // Expected
            }

            breaker.execute(() -> "success");

            try {
                breaker.execute(() -> {
                    throw new RuntimeException("Service failure");
                });
            } catch (Exception e) {
                // Expected
            }

            assertEquals(2, breaker.getFailureCountInWindow());
            assertEquals(4, breaker.getTotalCallsOnWindow());
            assertEquals(CircuitBreaker.State.CLOSED, breaker.getState());
        }

        @Test
        @DisplayName("Should clear sliding window on reset")
        void shouldClearSlidingWindowOnReset() throws Exception {
            // Execute some calls
            for (int i = 0; i < 2; i++) {
                try {
                    breaker.execute(() -> {
                        throw new RuntimeException("Service failure");
                    });
                } catch (Exception e) {
                    // Expected
                }
            }

            assertTrue(breaker.getTotalCallsOnWindow() > 0);

            // Trip and reset by going through HALF_OPEN to CLOSED
            try {
                breaker.execute(() -> {
                    throw new RuntimeException("Service failure");
                });
            } catch (Exception e) {
                // Expected
            }

            // Wait and recover
            Thread.sleep(TIMEOUT.toMillis() + 100);

            for (int i = 0; i < SUCCESS_THRESHOLD; i++) {
                breaker.execute(() -> "success");
            }

            // Window should be cleared after reset
            assertEquals(0, breaker.getFailureCountInWindow());
        }
    }

    @Nested
    @DisplayName("Half-Open Probe Tests")
    class HalfOpenProbeTests {

        @Test
        @DisplayName("Should limit probes in HALF_OPEN state")
        void shouldLimitProbesInHalfOpen() throws Exception {
            // Use high success threshold so we stay in HALF_OPEN
            CircuitBreaker limitedBreaker = new CircuitBreaker(
                    FAILURE_THRESHOLD, 10, TIMEOUT, WINDOW_SIZE, 2
            );

            // Trip the circuit
            for (int i = 0; i < FAILURE_THRESHOLD; i++) {
                try {
                    limitedBreaker.execute(() -> {
                        throw new RuntimeException("Service failure");
                    });
                } catch (Exception e) {
                    // Expected
                }
            }

            // Wait for timeout
            Thread.sleep(TIMEOUT.toMillis() + 100);

            // First probe should succeed
            limitedBreaker.execute(() -> "success");
            assertEquals(CircuitBreaker.State.HALF_OPEN, limitedBreaker.getState());

            // Second probe should succeed
            limitedBreaker.execute(() -> "success");
            assertEquals(CircuitBreaker.State.HALF_OPEN, limitedBreaker.getState());

            // Third probe should be rejected (probe limit = 2)
            assertThrows(CircuitBreaker.CircuitBreakerOpenException.class, () -> {
                limitedBreaker.execute(() -> "success");
            });
        }

        @Test
        @DisplayName("Should track probe attempts")
        void shouldTrackProbeAttempts() throws Exception {
            // Trip the circuit
            for (int i = 0; i < FAILURE_THRESHOLD; i++) {
                try {
                    breaker.execute(() -> {
                        throw new RuntimeException("Service failure");
                    });
                } catch (Exception e) {
                    // Expected
                }
            }

            // Wait for timeout
            Thread.sleep(TIMEOUT.toMillis() + 100);

            assertEquals(0, breaker.getCurrentProbeAttempts());

            // Execute probe
            breaker.execute(() -> "success");
            assertTrue(breaker.getCurrentProbeAttempts() > 0);
        }
    }

    @Nested
    @DisplayName("Retry Strategy Tests")
    class RetryStrategyTests {

        @Test
        @DisplayName("Should retry failed operations")
        void shouldRetryFailedOperations() throws Exception {
            CircuitBreaker retryBreaker = new CircuitBreaker(
                    FAILURE_THRESHOLD, SUCCESS_THRESHOLD, TIMEOUT, WINDOW_SIZE, 5,
                    new CircuitBreaker.RetryConfig(3, Duration.ofMillis(10),
                            Duration.ofMillis(100), 0.3, 2.0)
            );

            AtomicInteger attempts = new AtomicInteger(0);

            String result = retryBreaker.execute(() -> {
                int attempt = attempts.incrementAndGet();
                if (attempt < 3) {
                    throw new RuntimeException("Temporary failure");
                }
                return "Success on retry";
            });

            assertEquals("Success on retry", result);
            assertEquals(3, attempts.get());
        }

        @Test
        @DisplayName("Should exhaust retries and fail")
        void shouldExhaustRetriesAndFail() {
            CircuitBreaker retryBreaker = new CircuitBreaker(
                    FAILURE_THRESHOLD, SUCCESS_THRESHOLD, TIMEOUT, WINDOW_SIZE, 5,
                    new CircuitBreaker.RetryConfig(2, Duration.ofMillis(10),
                            Duration.ofMillis(100), 0.3, 2.0)
            );

            AtomicInteger attempts = new AtomicInteger(0);

            assertThrows(RuntimeException.class, () -> {
                retryBreaker.execute(() -> {
                    attempts.incrementAndGet();
                    throw new RuntimeException("Persistent failure");
                });
            });

            assertEquals(3, attempts.get()); // Initial + 2 retries
        }

        @Test
        @DisplayName("Should not retry when retry is disabled")
        void shouldNotRetryWhenDisabled() {
            CircuitBreaker noRetryBreaker = new CircuitBreaker(
                    FAILURE_THRESHOLD, SUCCESS_THRESHOLD, TIMEOUT, WINDOW_SIZE, 5,
                    CircuitBreaker.RetryConfig.noRetry()
            );

            AtomicInteger attempts = new AtomicInteger(0);

            assertThrows(RuntimeException.class, () -> {
                noRetryBreaker.execute(() -> {
                    attempts.incrementAndGet();
                    throw new RuntimeException("Failure");
                });
            });

            assertEquals(1, attempts.get()); // Only initial attempt
        }
    }

    @Nested
    @DisplayName("Fallback Tests")
    class FallbackTests {

        @Test
        @DisplayName("Should use fallback when operation fails")
        void shouldUseFallbackOnFailure() throws Exception {
            String result = breaker.execute(
                    () -> {
                        throw new RuntimeException("Primary failed");
                    },
                    () -> "Fallback response"
            );

            assertEquals("Fallback response", result);
        }

        @Test
        @DisplayName("Should use fallback when circuit is OPEN")
        void shouldUseFallbackWhenOpen() throws Exception {
            // Trip the circuit
            for (int i = 0; i < FAILURE_THRESHOLD; i++) {
                try {
                    breaker.execute(() -> {
                        throw new RuntimeException("Service failure");
                    });
                } catch (Exception e) {
                    // Expected
                }
            }

            // Circuit is now OPEN, fallback should be used
            String result = breaker.execute(
                    () -> "Primary",
                    () -> "Fallback"
            );

            assertEquals("Fallback", result);
        }

        @Test
        @DisplayName("Should throw exception when both primary and fallback fail")
        void shouldThrowWhenBothFail() {
            assertThrows(CircuitBreaker.FallbackFailedException.class, () -> {
                breaker.execute(
                        () -> {
                            throw new RuntimeException("Primary failed");
                        },
                        () -> {
                            throw new RuntimeException("Fallback failed");
                        }
                );
            });
        }

        @Test
        @DisplayName("Should prefer primary over fallback when primary succeeds")
        void shouldPreferPrimaryOverFallback() throws Exception {
            String result = breaker.execute(
                    () -> "Primary success",
                    () -> "Fallback"
            );

            assertEquals("Primary success", result);
        }
    }

    @Nested
    @DisplayName("Metrics Tests")
    class MetricsTests {

        @Test
        @DisplayName("Should track total successes")
        void shouldTrackTotalSuccesses() throws Exception {
            for (int i = 0; i < 5; i++) {
                breaker.execute(() -> "success");
            }

            assertEquals(5, breaker.getMetrics().getTotalSuccesses());
        }

        @Test
        @DisplayName("Should track total failures")
        void shouldTrackTotalFailures() {
            for (int i = 0; i < 3; i++) {
                try {
                    breaker.execute(() -> {
                        throw new RuntimeException("failure");
                    });
                } catch (Exception e) {
                    // Expected
                }
            }

            assertEquals(3, breaker.getMetrics().getTotalFailures());
        }

        @Test
        @DisplayName("Should calculate failure percentage correctly")
        void shouldCalculateFailurePercentage() throws Exception {
            // 3 successes, 2 failures = 40% failure rate
            breaker.execute(() -> "success");
            breaker.execute(() -> "success");
            breaker.execute(() -> "success");

            try {
                breaker.execute(() -> {
                    throw new RuntimeException("failure");
                });
            } catch (Exception e) {
                // Expected
            }

            try {
                breaker.execute(() -> {
                    throw new RuntimeException("failure");
                });
            } catch (Exception e) {
                // Expected
            }

            assertEquals(40.0, breaker.getMetrics().getFailurePercentage(), 0.01);
            assertEquals(60.0, breaker.getMetrics().getSuccessPercentage(), 0.01);
        }

        @Test
        @DisplayName("Should track circuit open count")
        void shouldTrackOpenCount() throws Exception {
            // First trip
            for (int i = 0; i < FAILURE_THRESHOLD; i++) {
                try {
                    breaker.execute(() -> {
                        throw new RuntimeException("failure");
                    });
                } catch (Exception e) {
                    // Expected
                }
            }

            assertEquals(1, breaker.getMetrics().getOpenCount());

            // Recover and trip again
            Thread.sleep(TIMEOUT.toMillis() + 100);
            for (int i = 0; i < SUCCESS_THRESHOLD; i++) {
                breaker.execute(() -> "success");
            }

            // Trip again
            for (int i = 0; i < FAILURE_THRESHOLD; i++) {
                try {
                    breaker.execute(() -> {
                        throw new RuntimeException("failure");
                    });
                } catch (Exception e) {
                    // Expected
                }
            }

            assertEquals(2, breaker.getMetrics().getOpenCount());
        }

        @Test
        @DisplayName("Should track rejected requests")
        void shouldTrackRejectedRequests() {
            // Trip the circuit
            for (int i = 0; i < FAILURE_THRESHOLD; i++) {
                try {
                    breaker.execute(() -> {
                        throw new RuntimeException("failure");
                    });
                } catch (Exception e) {
                    // Expected
                }
            }

            // Try to execute while OPEN
            for (int i = 0; i < 3; i++) {
                try {
                    breaker.execute(() -> "success");
                } catch (CircuitBreaker.CircuitBreakerOpenException e) {
                    // Expected
                } catch (Exception e) {
                    throw new RuntimeException(e);
                }
            }

            assertEquals(3, breaker.getMetrics().getRejectedRequests());
        }

        @Test
        @DisplayName("Should track fallback executions")
        void shouldTrackFallbackExecutions() throws Exception {
            for (int i = 0; i < 3; i++) {
                breaker.execute(
                        () -> {
                            throw new RuntimeException("failure");
                        },
                        () -> "fallback"
                );
            }

            assertEquals(3, breaker.getMetrics().getFallbackExecutions());
        }

        @Test
        @DisplayName("Should track successful retries")
        void shouldTrackSuccessfulRetries() throws Exception {
            CircuitBreaker retryBreaker = new CircuitBreaker(
                    FAILURE_THRESHOLD, SUCCESS_THRESHOLD, TIMEOUT, WINDOW_SIZE, 5,
                    new CircuitBreaker.RetryConfig(3, Duration.ofMillis(10),
                            Duration.ofMillis(100), 0.3, 2.0)
            );

            AtomicInteger attempts = new AtomicInteger(0);

            retryBreaker.execute(() -> {
                if (attempts.incrementAndGet() < 2) {
                    throw new RuntimeException("failure");
                }
                return "success";
            });

            assertEquals(1, retryBreaker.getMetrics().getSuccessfulRetries());
        }
    }

    @Nested
    @DisplayName("Concurrent Access Tests")
    class ConcurrentAccessTests {

        @Test
        @DisplayName("Should handle concurrent calls safely")
        void shouldHandleConcurrentCallsSafely() throws Exception {
            ExecutorService executor = Executors.newFixedThreadPool(10);
            CountDownLatch latch = new CountDownLatch(10);
            AtomicInteger successCount = new AtomicInteger(0);
            AtomicInteger failureCount = new AtomicInteger(0);

            for (int i = 0; i < 10; i++) {
                final int index = i;
                executor.submit(() -> {
                    try {
                        breaker.execute(() -> {
                            if (index % 2 == 0) {
                                return "success";
                            } else {
                                throw new RuntimeException("failure");
                            }
                        });
                        successCount.incrementAndGet();
                    } catch (Exception e) {
                        failureCount.incrementAndGet();
                    } finally {
                        latch.countDown();
                    }
                });
            }

            latch.await();
            executor.shutdown();

            assertEquals(10, successCount.get() + failureCount.get());
        }

        @Test
        @DisplayName("Should transition state atomically under concurrent load")
        void shouldTransitionStateAtomically() throws Exception {
            ExecutorService executor = Executors.newFixedThreadPool(5);
            CountDownLatch latch = new CountDownLatch(FAILURE_THRESHOLD);

            // Attempt to trip circuit with concurrent failures
            for (int i = 0; i < FAILURE_THRESHOLD; i++) {
                executor.submit(() -> {
                    try {
                        breaker.execute(() -> {
                            throw new RuntimeException("failure");
                        });
                    } catch (Exception e) {
                        // Expected
                    } finally {
                        latch.countDown();
                    }
                });
            }

            latch.await();
            executor.shutdown();

            assertEquals(CircuitBreaker.State.OPEN, breaker.getState());
        }
    }

    @Nested
    @DisplayName("Edge Cases")
    class EdgeCases {

        @Test
        @DisplayName("Should throw exception from callable")
        void shouldThrowExceptionFromCallable() {
            RuntimeException expectedException = new RuntimeException("Test exception");

            Exception thrown = assertThrows(RuntimeException.class, () -> {
                breaker.execute(() -> {
                    throw expectedException;
                });
            });

            assertEquals("Test exception", thrown.getMessage());
        }

        @Test
        @DisplayName("Should return value from callable")
        void shouldReturnValueFromCallable() throws Exception {
            String expected = "test value";
            String actual = breaker.execute(() -> expected);

            assertEquals(expected, actual);
        }

        @Test
        @DisplayName("Should handle null return value")
        void shouldHandleNullReturnValue() throws Exception {
            String result = breaker.execute(() -> null);
            assertNull(result);
        }

        @Test
        @DisplayName("Should handle different return types")
        void shouldHandleDifferentReturnTypes() throws Exception {
            Integer intResult = breaker.execute(() -> 42);
            assertEquals(42, intResult);

            Boolean boolResult = breaker.execute(() -> true);
            assertTrue(boolResult);

            Double doubleResult = breaker.execute(() -> 3.14);
            assertEquals(3.14, doubleResult, 0.001);
        }
    }
}