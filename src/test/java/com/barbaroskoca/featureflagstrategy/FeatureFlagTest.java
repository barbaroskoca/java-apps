package com.barbaroskoca.featureflagstrategy;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

public class FeatureFlagTest {
    FeatureFlagService service;
    @BeforeEach
    void onLoad() {
        service = new FeatureFlagService();
    }

    @Test
    void testBetaUsersForAUOnly() {
        FeatureFlag flag = new FeatureFlag("are_you_ok", true);
        flag.addRule(new AttributeMatchRule("region", "AU"));
        service.createFlag(flag);

        FeatureContext userA = new FeatureContext("userA")
                .addAttribute("region", "AU");

        assertTrue(flag.isEnabled(userA), "Should be enabled for AU users");

        FeatureContext userB = new FeatureContext("userB")
                .addAttribute("region", "GB");

        assertFalse(flag.isEnabled(userB) , "Should be disabled for GB users");
    }

    @Test
    void testPercentageRolloutRule() {
        TargetingRule allInRule = new PercentageRolloutRule(100);
        FeatureContext userA = new FeatureContext("userA");
        assertTrue(allInRule.isMatch(userA), "100% rollout should include everyone");

        TargetingRule noInRule = new PercentageRolloutRule(0);
        assertFalse(noInRule.isMatch(userA), "0% rollout should exclude everyone");

        TargetingRule normalRule = new PercentageRolloutRule(50);
        FeatureContext nullIdUser = new FeatureContext(null);
        assertFalse(normalRule.isMatch(nullIdUser), "Null UserID should return false (safety check)");
    }
}
