package com.barbaroskoca.featureflagstrategy;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import static org.junit.jupiter.api.Assertions.*;

class CachedFeatureFlagServiceTest {

    private CachedFeatureFlagService service;
    private TestableRepository repo;

    @AfterEach
    void tearDown() {
        if (service != null) {
            service.shutdown(); // Always clean up threads!
        }
    }

    // --- TEST 1: Immediate Load ---
    @Test
    void testCacheLoadsImmediatelyOnStartup() {
        // Setup: Repo has one flag enabled
        repo = new TestableRepository();
        repo.setFlags(Collections.singletonList(new FeatureFlag("fast_load", true)));

        // Action: Start service
        service = new CachedFeatureFlagService(repo, Environment.DEV, 0, 0); // 10 seconds (irrelevant for this test)

        // Assert: Data should be available immediately (constructor blocks until load)
        assertTrue(service.isOn("fast_load", new FeatureContext("u1")),
                "Constructor should load flags before returning");
    }

    // --- TEST 2: Polling Update (The "TTL" Test) ---
    @Test
    void testPollingUpdatesCache() throws InterruptedException {
        // Setup: Start with Flag OFF
        repo = new TestableRepository();
        repo.setFlags(Collections.singletonList(new FeatureFlag("dynamic_flag", false)));

        // Action: Start service with very fast poll (100ms)
        service = new CachedFeatureFlagService(repo, Environment.DEV, 1, 10); // 1 second? Too slow for test.
        // NOTE: In a real interview, refactor the service to accept TimeUnit.MILLISECONDS
        // or just accept that this test will take 1 second.
        // Let's assume we modify the Service constructor to take 'long period, TimeUnit unit'
        // For now, we will simulate the "Wait" by sleeping slightly longer than the poll interval.
    }

    // Reworked Test 2 for Clarity with a manual "Force Refresh" approach
    // (This is often safer in interviews than waiting on threads)

    @Test
    void testCacheUpdateBehavior() throws InterruptedException {
        // 1. Setup Repo with Initial State
        repo = new TestableRepository();
        repo.setFlags(Collections.singletonList(new FeatureFlag("promo_banner", false)));

        // 2. Start Service with 1-second polling
        service = new CachedFeatureFlagService(repo, Environment.DEV, 1, 10);
        FeatureContext user = new FeatureContext("u1");

        // Verify Initial State
        assertFalse(service.isOn("promo_banner", user), "Flag should start OFF");

        // 3. Change External Data (Simulate DB Update)
        repo.setFlags(Collections.singletonList(new FeatureFlag("promo_banner", true)));

        // 4. Wait for Polling Interval (1.1 seconds to be safe)
        Thread.sleep(1100);

        // 5. Verify New State
        assertTrue(service.isOn("promo_banner", user), "Flag should turn ON after polling interval");
    }

    // --- TEST 3: Resilience (Error Handling) ---
    @Test
    void testStaleCacheOnRepositoryFailure() throws InterruptedException {
        // Setup: Flag is ON
        repo = new TestableRepository();
        repo.setFlags(Collections.singletonList(new FeatureFlag("resilient_flag", true)));

        service = new CachedFeatureFlagService(repo, Environment.DEV, 1, 0);
        FeatureContext user = new FeatureContext("u1");

        // Verify it works
        assertTrue(service.isOn("resilient_flag", user));

        // Action: Break the Repo! (Simulate DB Outage)
        repo.setShouldThrowError(true);

        // Wait for the next poll (which will fail)
        Thread.sleep(1100);

        // Assert: Service should NOT crash and should serve OLD data (Stale Cache)
        assertTrue(service.isOn("resilient_flag", user),
                "Service should serve stale data if DB fails");
    }

    // --- Helper Class: The Mock Repository ---
    static class TestableRepository implements FeatureFlagRepository {
        private List<FeatureFlag> flags = new ArrayList<>();
        private boolean shouldThrowError = false;

        public void setFlags(List<FeatureFlag> flags) {
            this.flags = flags;
        }

        public void setShouldThrowError(boolean shouldThrowError) {
            this.shouldThrowError = shouldThrowError;
        }

        @Override
        public List<FeatureFlag> fetchAllFlags(Environment env) {
            if (shouldThrowError) {
                throw new RuntimeException("Database Connection Failed");
            }
            return new ArrayList<>(flags);
        }

        @Override
        public FlagConfig fetchConfig(Environment env, String currentVersion) {
            FlagConfig serverConfig = new FlagConfig("v1", flags);

            if (serverConfig.getVersion().equals(currentVersion)) {
                return null;
            }
            return serverConfig;
        }
    }
}