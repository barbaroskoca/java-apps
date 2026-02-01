package com.barbaroskoca.featureflagstrategy;

import java.util.List;

public class FlagConfig {
    private final String version;
    private final List<FeatureFlag> flags;

    public FlagConfig(String version, List<FeatureFlag> flags) {
        this.version = version;
        this.flags = flags;
    }

    public String getVersion() { return version; }
    public List<FeatureFlag> getFlags() { return flags; }
}
