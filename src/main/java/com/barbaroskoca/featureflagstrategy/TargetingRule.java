package com.barbaroskoca.featureflagstrategy;

public interface TargetingRule {
    boolean isMatch(FeatureContext context);
}

class AttributeMatchRule implements TargetingRule {
    private final String attributeKey;
    private final String expectedValue;

    public AttributeMatchRule(String attributeKey, String expectedValue) {
        this.attributeKey = attributeKey;
        this.expectedValue = expectedValue;
    }

    @Override
    public boolean isMatch(FeatureContext context) {
        String value = context.getAttribute(attributeKey);
        return expectedValue.equals(value);
    }
}

class PercentageRolloutRule implements TargetingRule {
    private final int percentage;

    public PercentageRolloutRule(int percentage) {
        this.percentage = percentage;
    }

    @Override
    public boolean isMatch(FeatureContext context) {
        if(context.getUserId() == null) return false;

        // Hashing logic with positive number
        int hash = Math.abs(context.getUserId().hashCode());

        return (hash % 100) < percentage;
    }
}
