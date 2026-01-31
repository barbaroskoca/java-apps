package com.barbaroskoca.featureflagstrategy;

import com.barbaroskoca.inmemorycache.core.InMemoryCache;

public class FeatureFlagService {
    private final InMemoryCache<String, FeatureFlag> cache = new InMemoryCache<>();

    public void createFlag(FeatureFlag flag) {
        cache.put(flag.getKey(), flag);
    }

    public boolean isOn(String flagKey, FeatureContext context) {
        FeatureFlag flag = cache.get(flagKey);

        if (flag == null) {
            return false;
        }

        return flag.isEnabled(context);
    }
}
