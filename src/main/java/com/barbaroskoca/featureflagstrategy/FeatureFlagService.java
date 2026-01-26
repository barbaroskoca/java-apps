package com.barbaroskoca.featureflagstrategy;

import java.util.HashMap;
import java.util.Map;

public class FeatureFlagService {
    private final Map<String, FeatureFlag> flags = new HashMap<>();

    public void createFlag(FeatureFlag flag) {
        flags.put(flag.getKey(), flag);
    }

    public boolean isOn(String flagKey, FeatureContext context) {
        FeatureFlag flag = flags.get(flagKey);

        if (flag == null) {
            return false;
        }

        return flag.isEnabled(context);
    }
}
