package com.barbaroskoca.featureflagstrategy;

import java.util.concurrent.atomic.AtomicReference;
import java.util.Map;
import java.util.HashMap;
import java.util.List;
import java.util.Collections;
import java.util.stream.Collectors;

public class MultiEnvFlagService {

    private final FeatureFlagRepository repository;
    private final Environment environment; // DEV, STAGING, or PROD

    // We store the Version alongside the Map
    private final AtomicReference<FlagConfig> currentConfig;

    public MultiEnvFlagService(FeatureFlagRepository repository, Environment environment) {
        this.repository = repository;
        this.environment = environment;

        // Start with empty config, version "0"
        this.currentConfig = new AtomicReference<>(
                new FlagConfig("0", Collections.emptyList())
        );

        // Initial Load (Synchronous)
        loadConfig();
    }

    public void loadConfig() {
        // 1. Get current version so we can send it to the DB
        String currentVersion = currentConfig.get().getVersion();

        // 2. Ask DB: "Give me PROD flags, but only if newer than currentVersion"
        FlagConfig newConfig = repository.fetchConfig(environment, currentVersion);

        // 3. Version Check: If null, the DB is telling us "Nothing changed"
        if (newConfig == null) {
            return;
        }

        // 4. Update Cache (Only if version changed)
        System.out.println("Updating Cache for " + environment + " to version " + newConfig.getVersion());
        currentConfig.set(newConfig);
    }

    public boolean isOn(String flagKey, FeatureContext context) {
        // Extract the map from the current config object
        // Note: In a real app, you might cache the Map separately to avoid converting list->map every read.
        // For interview simplicity, we stream it here or assume FlagConfig holds a Map.

        List<FeatureFlag> flags = currentConfig.get().getFlags();

        // Find the flag (Linear search is fine for small lists, otherwise use Map)
        return flags.stream()
                .filter(f -> f.getKey().equals(flagKey))
                .findFirst()
                .map(f -> f.isEnabled(context))
                .orElse(false);
    }
}
