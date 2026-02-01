package com.barbaroskoca.featureflagstrategy;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class MultiEnvTest {

    @Test
    void testEnvironmentsAreIsolated() {
        // --- SETUP ---
        MockEnvRepository repo = new MockEnvRepository();

        // Define: "NewFeature" is ON in DEV, but OFF in PROD
        FeatureFlag devFlag = new FeatureFlag("new_feature", true);
        FeatureFlag prodFlag = new FeatureFlag("new_feature", false); // Off!

        repo.setMockData(Environment.DEV, new FlagConfig("v1", Arrays.asList(devFlag)));
        repo.setMockData(Environment.PROD, new FlagConfig("v1", Arrays.asList(prodFlag)));

        // --- EXECUTE ---
        MultiEnvFlagService devService = new MultiEnvFlagService(repo, Environment.DEV);
        MultiEnvFlagService prodService = new MultiEnvFlagService(repo, Environment.PROD);

        FeatureContext user = new FeatureContext("user1");

        // --- ASSERT ---
        assertTrue(devService.isOn("new_feature", user), "Dev should have feature ON");
        assertFalse(prodService.isOn("new_feature", user), "Prod should have feature OFF");
    }

    @Test
    void testVersioningOptimization() {
        MockEnvRepository repo = new MockEnvRepository();
        repo.setMockData(Environment.DEV, new FlagConfig("v1", Collections.emptyList()));

        MultiEnvFlagService service = new MultiEnvFlagService(repo, Environment.DEV);

        // Call load again
        service.loadConfig();

        // In an interview, you'd add a "callCount" integer to the MockRepository
        // to prove that if version matches, we didn't do expensive DB work.
        assertEquals(1, repo.fetchCallCount, "Should assume no-op if version matches"); // Conceptual assertion
    }

    @Test
    void testPushAndRollbackWorkflow() {
        // 1. Setup Repo with V1 (Initial State)
        MockEnvRepository repo = new MockEnvRepository();
        repo.setMockData(Environment.PROD, new FlagConfig("v1", Collections.emptyList()));

        MultiEnvFlagService service = new MultiEnvFlagService(repo, Environment.PROD);

        assertEquals("v1", service.getCurrentVersion(), "Should start with v1");

        // 2. PUSH: Received V2 update via Webhook
        FlagConfig v2Config = new FlagConfig("v2", Collections.emptyList());
        service.onPushReceived(v2Config);

        assertEquals("v2", service.getCurrentVersion(), "Should update to v2 immediately");
        assertEquals(1, service.getHistorySize(), "History should contain v1");

        // 3. PUSH: Received V3 update
        FlagConfig v3Config = new FlagConfig("v3", Collections.emptyList());
        service.onPushReceived(v3Config);

        assertEquals("v3", service.getCurrentVersion());
        assertEquals(2, service.getHistorySize(), "History should contain v1, v2");

        // 4. ROLLBACK: V3 is bad! Revert!
        boolean success = service.rollback();

        assertTrue(success);
        assertEquals("v2", service.getCurrentVersion(), "Should be back to v2");
        assertEquals(1, service.getHistorySize(), "v2 is active, so history contains only v1");
    }

    // Simple Mock for the Interview
    static class MockEnvRepository implements FeatureFlagRepository {
        java.util.Map<Environment, FlagConfig> data = new java.util.HashMap<>();
        int fetchCallCount = 0; // For testing optimization
        private List<FeatureFlag> flags = new ArrayList<>();
        private boolean shouldThrowError = false;


        void setMockData(Environment env, FlagConfig config) {
            data.put(env, config);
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
            FlagConfig serverConfig = data.get(env);
            if (serverConfig != null && serverConfig.getVersion().equals(currentVersion)) {
                return null;
            }
            fetchCallCount++;
            return serverConfig;
        }
    }


}