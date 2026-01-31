package com.barbaroskoca.featureflagstrategy;

import java.util.List;

// DB interface
public interface FeatureFlagRepository {
    List<FeatureFlag> fetchAllFlags();
}
