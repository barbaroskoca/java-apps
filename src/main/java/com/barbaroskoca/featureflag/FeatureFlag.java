package com.barbaroskoca.featureflag;

import java.time.LocalDateTime;

public class FeatureFlag {
    private String key;
    private String name;
    private String description;
    private boolean enabled;
    private LocalDateTime updatedAt;

    public FeatureFlag(String key, String name, String description, boolean enabled) {
        this.key = key;
        this.name = name;
        this.description = description;
        this.enabled = enabled;
        this.updatedAt = LocalDateTime.now();
    }

    public String getKey() {
        return key;
    }

    public void setKey(String key) {
        this.key = key;
    }

    public String getName() {
        return name;
    }

    public boolean isEnabled() {
        return enabled;
    }

    public void setEnabled(boolean enabled) {
        this.enabled = enabled;
        this.updatedAt = LocalDateTime.now();
    }

    public LocalDateTime getUpdatedAt() {
        return updatedAt;
    }

    @Override
    public String toString() {
        return String.format("Flag[%s]: %s", key, enabled ? "ON" : "OFF");
    }
}
