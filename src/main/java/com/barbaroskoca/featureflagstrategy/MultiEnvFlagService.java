package com.barbaroskoca.featureflagstrategy;

import java.util.concurrent.ConcurrentLinkedDeque;
import java.util.concurrent.atomic.AtomicReference;
import java.util.Collections;
import java.util.Deque;

public class MultiEnvFlagService {

    private final FeatureFlagRepository repository;
    private final Environment environment;

    private final AtomicReference<FlagConfig> currentConfig;

    // Version History (Last 10 changes)
    private final Deque<FlagConfig> history = new ConcurrentLinkedDeque<>();
    private static final int MAX_HISTORY_SIZE = 10;

    private final AuditLogger auditLogger;

    public MultiEnvFlagService(FeatureFlagRepository repository, Environment environment, AuditLogger auditLogger) {
        this.repository = repository;
        this.environment = environment;
        this.auditLogger = auditLogger;

        // Initialize with default/empty
        this.currentConfig = new AtomicReference<>(
                new FlagConfig("0", Collections.emptyList())
        );

        loadConfig();
    }

    public boolean isOn(String flagKey, FeatureContext context) {
        return isOn(flagKey, context, false);
    }

    public boolean isOn(String flagKey, FeatureContext context, boolean defaultValue) {
        try {
            // Safety Check: If config is totally empty/null (e.g., during startup error)
            FlagConfig config = currentConfig.get();
            if (config == null || config.getFlags() == null) {
                return defaultValue;
            }

            return config.getFlags().stream()
                    .filter(f -> f.getKey().equals(flagKey))
                    .findFirst()
                    .map(f -> f.isEnabled(context))
                    .orElse(defaultValue); // <--- HERE is the logic

        } catch (Exception e) {
            // "Fail-Safe": If anything crashes during evaluation, return the default
            System.err.println("Error evaluating flag '" + flagKey + "': " + e.getMessage());
            return defaultValue;
        }
    }

    // --- UPDATE STRATEGY 1: PULL (Polling) ---
    public void loadConfig() {
        String currentVersion = currentConfig.get().getVersion();
        FlagConfig newConfig = repository.fetchConfig(environment, currentVersion);

        if (newConfig != null) {
            System.out.println("[POLL] Found new version: " + newConfig.getVersion());
            applyUpdate(newConfig);
        }
    }

    // --- UPDATE STRATEGY 2: PUSH (Webhook / Event) ---
    public void onPushReceived(FlagConfig pushConfig) {
        // 1. Validation: Ensure this push is for our environment
        // (Assuming FlagConfig has an environment field, or we trust the source)

        // 2. Version Check: Don't apply older versions
        String currentVersion = currentConfig.get().getVersion();
        if (pushConfig.getVersion().compareTo(currentVersion) <= 0) {
            System.out.println("[PUSH] Ignored stale version: " + pushConfig.getVersion());
            return;
        }

        System.out.println("[PUSH] Received update: " + pushConfig.getVersion());
        applyUpdate(pushConfig);
    }
    // --- CORE LOGIC: History & State Management ---
    private synchronized void applyUpdate(FlagConfig newConfig) {
        FlagConfig oldConfig = currentConfig.get();

        if (!oldConfig.getVersion().equals("0")) {
            history.push(oldConfig);
        }

        // B. Prune history if too big
        if (history.size() > MAX_HISTORY_SIZE) {
            history.removeLast();
        }

        // C. Update "Live" state
        currentConfig.set(newConfig);

        auditLogger.logChange(
                environment.name(),
                oldConfig.getVersion(),
                newConfig.getVersion(),
                "UPDATE"
        );

    }

    public synchronized boolean rollback() {
        if (history.isEmpty()) {
            System.err.println("Cannot rollback: History is empty");
            return false;
        }

        FlagConfig current = currentConfig.get();
        FlagConfig previousConfig = history.pop();

        System.out.println("ROLLBACK TRIGGERED. Reverting from " +
                currentConfig.get().getVersion() + " to " + previousConfig.getVersion());

        // Set it as active
        currentConfig.set(previousConfig);

        auditLogger.logChange(
                environment.name(),
                current.getVersion(),
                previousConfig.getVersion(),
                "ROLLBACK"
        );

        return true;
    }

    // For testing/monitoring
    public int getHistorySize() {
        return history.size();
    }

    public String getCurrentVersion() {
        return currentConfig.get().getVersion();
    }
}