package com.kelsuita.tally.util;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class ShizukuManagerTest {

    @Test
    public void matchesOwnAccessibilityServiceExactly() {
        assertTrue(ShizukuManager.matchesAccessibilityService(
                "com.kelsuita.tally",
                "com.kelsuita.tally/com.google.android.accessibility.selecttospeak.SelectToSpeakService"
        ));
    }

    @Test
    public void rejectsLegacyPackageService() {
        assertFalse(ShizukuManager.matchesAccessibilityService(
                "com.kelsuita.tally",
                "com.example.budgetapp/com.google.android.accessibility.selecttospeak.SelectToSpeakService"
        ));
    }

    @Test
    public void rejectsOtherServiceInSamePackage() {
        assertFalse(ShizukuManager.matchesAccessibilityService(
                "com.kelsuita.tally",
                "com.kelsuita.tally/com.kelsuita.tally.OtherAccessibilityService"
        ));
        assertFalse(ShizukuManager.matchesAccessibilityService(
                "com.kelsuita.tally",
                "com.kelsuita.tally/com.example.budgetapp.SelectToSpeakService"
        ));
    }

    @Test
    public void rejectsMalformedIds() {
        assertFalse(ShizukuManager.matchesAccessibilityService("com.kelsuita.tally", null));
        assertFalse(ShizukuManager.matchesAccessibilityService("com.kelsuita.tally", ""));
        assertFalse(ShizukuManager.matchesAccessibilityService("com.kelsuita.tally", "SelectToSpeakService"));
        assertFalse(ShizukuManager.matchesAccessibilityService(null, "com.kelsuita.tally/com.google.android.accessibility.selecttospeak.SelectToSpeakService"));
    }
}
