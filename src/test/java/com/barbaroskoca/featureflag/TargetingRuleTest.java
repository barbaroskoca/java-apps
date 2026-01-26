package com.barbaroskoca.featureflag;

import org.junit.jupiter.api.Test;

import java.util.HashMap;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

public class TargetingRuleTest {
    @Test
    void testTargetingRules() {
        Map<String, Object> userAttributes = new HashMap<>();
        userAttributes.put("Fall Detection", "active");
        userAttributes.put("Heart Rate Monitoring", "passive");

        TargetingRule rule1 = new TargetingRule(
                "Fall Detection",
                Operator.EQUALS,
                "active"
        );

        assertTrue(rule1.matches(userAttributes));

        TargetingRule rule2 = new TargetingRule(
                "Triple Tap",
                Operator.EQUALS,
                "active"
        );

        assertFalse(rule2.matches(userAttributes));
    }
}
