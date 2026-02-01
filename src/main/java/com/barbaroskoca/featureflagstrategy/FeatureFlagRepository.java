package com.barbaroskoca.featureflagstrategy;

import java.util.List;

// DB interface
public interface FeatureFlagRepository {
    List<FeatureFlag> fetchAllFlags(Environment env);
    FlagConfig fetchConfig(Environment env, String currentVersion);
}
