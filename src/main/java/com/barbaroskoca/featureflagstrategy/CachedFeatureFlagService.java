package com.barbaroskoca.featureflagstrategy;

import com.barbaroskoca.inmemorycache.core.InMemoryCache;
import com.barbaroskoca.jobscheduler_advance.JobSchedulerAdvance;

import java.util.List;

public class CachedFeatureFlagService {
    private final InMemoryCache<String, FeatureFlag> cache = new InMemoryCache<>();

    private final FeatureFlagRepository repository;
    private final JobSchedulerAdvance scheduler = new JobSchedulerAdvance();

    private final Environment environment;

    public CachedFeatureFlagService(FeatureFlagRepository repository, Environment environment, long period, long initialDelay) {
        this.repository = repository;
        this.environment = environment;
        refreshCache();
        scheduler.scheduleAtFixedRate(this::refreshCache, period, initialDelay);
    }

    private void refreshCache() {
        try {
            System.out.println("Polling for updates.. " + System.currentTimeMillis());

            List<FeatureFlag> newFlags = repository.fetchAllFlags(environment);

            for (FeatureFlag flag : newFlags) {
                 cache.put(flag.getKey(), flag);
            }

        } catch (Exception e) {
            System.out.println("Failed to refresh:" + e.getMessage());
        }
    }

    public boolean isOn(String flagKey, FeatureContext context) {
        FeatureFlag flag = cache.get(flagKey);

        if (flag == null) {
            return false;
        }

        return flag.isEnabled(context);
    }

    public void shutdown() {
        this.scheduler.shutdown();
    }
}
