package com.barbaroskoca.featureflagstrategy;

import java.util.HashMap;
import java.util.Map;

public class FeatureContext {
    private String userId;
    private Map<String, String> attributes;

    public FeatureContext(String userId) {
        this.userId = userId;
        this.attributes = new HashMap<>();
    }

    public FeatureContext addAttribute(String key, String value) {
        this.attributes.put(key, value);
        return this; // Enabling creating a builder method aka Fluent API
    }

    public String getUserId() {
        return this.userId;
    }

    public String getAttribute(String key) {
        return this.attributes.get(key);
    }
}
