package com.barbaroskoca.circuitbreaker;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.DisplayName;
import static org.junit.jupiter.api.Assertions.*;

import java.time.Duration;
import java.util.concurrent.Callable;

class CircuitBreakerTest {

    private CircuitBreaker breaker;
    private static final int FAILURE_THRESHOLD = 3;
    private static final int SUCCESS_THRESHOLD = 2;
    private static final Duration TIMEOUT = Duration.ofSeconds(5);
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
    @DisplayName("Should transition to OPEN after reaching failure threshold")
    void shouldTransitionToOpenAfterFailureThreshold() {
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
    @DisplayName("Should transition to HALF_OPEN after timeout")
    void shouldTransitionToHalfOpenAfterTimeout() throws Exception {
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
    @DisplayName("Should transition from HALF_OPEN to CLOSED after success threshold")
    void shouldTransitionToClosedFromHalfOpen() throws Exception {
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
    @DisplayName("Should transition from HALF_OPEN to OPEN on failure")
    void shouldTransitionToOpenFromHalfOpenOnFailure() throws Exception {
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
}