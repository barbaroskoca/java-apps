package com.barbaroskoca.featureflag;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

public class FeatureFlagWithRule {
    private String key;
    private boolean enabledGlobally;
    private List<TargetingRule> rules;

    public FeatureFlagWithRule(String key, boolean defaultState) {
        this.key = key;
        this.enabledGlobally = defaultState;
        this.rules = new ArrayList<>();
    }

    public void addRule(TargetingRule rule) {
        this.rules.add(rule);
    }

    public boolean evaluate(Map<String, Object> userContext) {
        for (TargetingRule rule: rules) {
            if (rule.matches(userContext)) {
                return true;
            }
        }
        return enabledGlobally;
    }

}
