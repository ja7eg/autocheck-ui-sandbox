package com.handleprobe.clicker

import org.junit.Assert.assertTrue
import org.junit.Test

class StringsLocalizationTest {

    @Test
    fun allThreeLanguagesHaveNonEmptyCoreLabels() {
        for (lang in AppLanguage.entries) {
            val s = AppStrings.forLanguage(lang)
            assertTrue(s.appName.isNotBlank())
            assertTrue(s.tabDashboard.isNotBlank())
            assertTrue(s.tabGenerator.isNotBlank())
            assertTrue(s.tabResults.isNotBlank())
            assertTrue(s.tabHistory.isNotBlank())
            assertTrue(s.tabSettings.isNotBlank())
            assertTrue(s.clearHistory.isNotBlank())
            assertTrue(s.clearResults.isNotBlank())
        }
    }
}
