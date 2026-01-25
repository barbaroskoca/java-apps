package com.barbaroskoca.featureflag;

import org.junit.jupiter.api.Test;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertTrue;

public class FeatureFlagWithRuleTest {
    @Test
    void testUserFlag() {
        FeatureFlagWithRule flag = new  FeatureFlagWithRule("fall-detection", false);
        flag.addRule(new TargetingRule("country", Operator.EQUALS, "AU"));

        Map<String, Object> userContext = Map.of(
                "user", "barbaros",
                "country", "AU"
        );

        assertTrue(flag.evaluate(userContext));
    }
}
