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