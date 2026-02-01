package com.barbaroskoca.featureflagstrategy;

import org.junit.jupiter.api.Test;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import static org.junit.jupiter.api.Assertions.*;

public class AuditLoggerTest {
    // A simple in-memory logger for testing
    static class TestAuditLogger implements AuditLogger {
        List<String> logs = new ArrayList<>();

        @Override
        public void logChange(String env, String prev, String curr, String action) {
            // Format: "[PROD] UPDATE: v1 -> v2"
            logs.add(String.format("[%s] %s: %s -> %s", env, action, prev, curr));
        }
    }

    @Test
    void testAuditLogsAreRecorded() {
        // --- SETUP ---
        MockEnvRepository repo = new MockEnvRepository();
        repo.setMockData(Environment.PROD, new FlagConfig("v1", Collections.emptyList()));

        TestAuditLogger logger = new TestAuditLogger(); // Capture logs here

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
