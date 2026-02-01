package com.barbaroskoca.featureflagstrategy;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class MultiEnvTest {

    TestAuditLogger logger = new TestAuditLogger();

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
        MultiEnvFlagService devService = new MultiEnvFlagService(repo, Environment.DEV, logger);
        MultiEnvFlagService prodService = new MultiEnvFlagService(repo, Environment.PROD, logger);

        FeatureContext user = new FeatureContext("user1");

        // --- ASSERT ---
        assertTrue(devService.isOn("new_feature", user), "Dev should have feature ON");
        assertFalse(prodService.isOn("new_feature", user), "Prod should have feature OFF");
    }

    @Test
    void testVersioningOptimization() {
        MockEnvRepository repo = new MockEnvRepository();
        repo.setMockData(Environment.DEV, new FlagConfig("v1", Collections.emptyList()));

        MultiEnvFlagService service = new MultiEnvFlagService(repo, Environment.DEV, logger);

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

        MultiEnvFlagService service = new MultiEnvFlagService(repo, Environment.PROD, logger);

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

    @Test
    void testAuditLogsAreRecorded() {
        // --- SETUP ---
        MockEnvRepository repo = new MockEnvRepository();
        repo.setMockData(Environment.PROD, new FlagConfig("v1", Collections.emptyList()));

        // 1. Start Service (Transitions v0 -> v1)
        MultiEnvFlagService service = new MultiEnvFlagService(repo, Environment.PROD, logger);

        // Assert Startup Log
        // Note: Startup transitions from "0" -> "v1"
        assertEquals(1, logger.logs.size());
        assertTrue(logger.logs.get(0).contains("UPDATE: 0 -> v1"));

        // 2. Push Update (Transitions v1 -> v2)
        service.onPushReceived(new FlagConfig("v2", Collections.emptyList()));

        assertEquals(2, logger.logs.size());
        assertEquals("[PROD] UPDATE: v1 -> v2", logger.logs.get(1));

        // 3. Rollback (Transitions v2 -> v1)
        service.rollback();

        assertEquals(3, logger.logs.size());
        assertEquals("[PROD] ROLLBACK: v2 -> v1", logger.logs.get(2));
    }

    @Test
    void testFallbackBehavior() {
        // --- SETUP ---
        // Repo is empty (No flags defined)
        MockEnvRepository repo = new MockEnvRepository();
        repo.setMockData(Environment.PROD, new FlagConfig("v1", Collections.emptyList()));

        // No AuditLogger needed for this specific test, passing null is fine if constructor handles it
        // or use a dummy implementation.
        MultiEnvFlagService service = new MultiEnvFlagService(repo, Environment.PROD, new DummyLogger());
        FeatureContext user = new FeatureContext("user1");

        // --- TEST 1: Flag is Missing -> Fail Closed (False) ---
        boolean defaultFalse = service.isOn("missing_flag", user, false);
        assertFalse(defaultFalse, "Should return false (default) when flag is missing");

        // Scenario: A critical kill-switch. If we can't find it, assume we should run normally (True).
        boolean defaultTrue = service.isOn("missing_flag", user, true);
        assertTrue(defaultTrue, "Should return true (default) when flag is missing");
    }

    @Test
    void testFallbackIgnoredIfFlagExists() {
        MockEnvRepository repo = new MockEnvRepository();
        FeatureFlag existingFlag = new FeatureFlag("known_flag", false); // Defined as OFF
        repo.setMockData(Environment.PROD, new FlagConfig("v1", Collections.singletonList(existingFlag)));

        MultiEnvFlagService service = new MultiEnvFlagService(repo, Environment.PROD, new DummyLogger());
        FeatureContext user = new FeatureContext("user1");


        boolean result = service.isOn("known_flag", user, true);

        assertFalse(result, "Should use real flag value (false) even if default is true");
    }

    // Dummy Logger for test
    static class DummyLogger implements AuditLogger {
        public void logChange(String env, String p, String n, String a) {}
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

    static class TestAuditLogger implements AuditLogger {
        List<String> logs = new ArrayList<>();

        @Override
        public void logChange(String env, String prev, String curr, String action) {
            // Format: "[PROD] UPDATE: v1 -> v2"
            logs.add(String.format("[%s] %s: %s -> %s", env, action, prev, curr));
        }
    }


}