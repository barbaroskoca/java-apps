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

    public MultiEnvFlagService(FeatureFlagRepository repository, Environment environment) {
        this.repository = repository;
        this.environment = environment;

        // Initialize with default/empty
        this.currentConfig = new AtomicReference<>(
                new FlagConfig("0", Collections.emptyList())
        );

        loadConfig();
    }

    // --- READ PATH (High Concurrency) ---
    public boolean isOn(String flagKey, FeatureContext context) {
        return currentConfig.get().getFlags().stream()
                .filter(f -> f.getKey().equals(flagKey))
                .findFirst()
                .map(f -> f.isEnabled(context))
                .orElse(false);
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
        System.out.println("Config updated. History size: " + history.size());
    }

    public synchronized boolean rollback() {
        if (history.isEmpty()) {
            System.err.println("Cannot rollback: History is empty");
            return false;
        }

        // Pop the previous config
        FlagConfig previousConfig = history.pop();

        System.out.println("ROLLBACK TRIGGERED. Reverting from " +
                currentConfig.get().getVersion() + " to " + previousConfig.getVersion());

        // Set it as active
        currentConfig.set(previousConfig);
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