package com.barbaroskoca.featureflagstrategy;

import java.util.ArrayList;
import java.util.List;

public class FeatureFlag {
    private final String key;
    private boolean enabledGlobally;
    private final List<TargetingRule> rules;

    public FeatureFlag(String key, boolean enabledGlobally) {
        this.key = key;
        this.enabledGlobally = enabledGlobally;
        this.rules = new ArrayList<>();
    }

    public String getKey() {
        return this.key;
    }

    public void addRule(TargetingRule rule) {
        this.rules.add(rule);
    }

    public boolean isEnabled(FeatureContext context) {
        if(!enabledGlobally) return false;

        if(rules.isEmpty()) return true;

        for (TargetingRule rule: rules) {
            // true when any rule matches
            if(rule.isMatch(context)) {
                return true;
            }
        }

        // none matched
        return false;
    }

}
