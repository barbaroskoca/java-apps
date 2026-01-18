package com.barbaroskoca.featureflag;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

public class FeatureFlagTest {
    @Test
    void testInitialisation() {
        FeatureFlag feature = new FeatureFlag(
                "UUID-1",
                "Fall Detection",
                "Manage Fall Detection feature state",
                false
        );

        assertEquals("UUID-1", feature.getKey());
        assertEquals("Fall Detection", feature.getName());
        assertFalse(feature.isEnabled());
    }
}
