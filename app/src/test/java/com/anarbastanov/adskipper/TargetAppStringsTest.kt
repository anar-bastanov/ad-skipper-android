package com.anarbastanov.adskipper

import java.util.Locale
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class TargetAppStringsTest {

    @Test
    fun `parses language split names and ignores ABI or density splits`() {
        assertEquals(Locale.forLanguageTag("ru"), TargetAppStrings.parseSplitLocale("config.ru"))
        assertEquals(
            Locale.forLanguageTag("pt-BR"),
            TargetAppStrings.parseSplitLocale("config.pt_br"),
        )
        assertEquals(
            Locale.forLanguageTag("es-419"),
            TargetAppStrings.parseSplitLocale("config.es_419"),
        )
        assertNull(TargetAppStrings.parseSplitLocale("config.arm64_v8a"))
        assertNull(TargetAppStrings.parseSplitLocale("config.xxhdpi"))
        assertNull(TargetAppStrings.parseSplitLocale("config.x86"))
        assertNull(TargetAppStrings.parseSplitLocale("base"))
    }

    @Test
    fun `filters excluded labels case-insensitively from dismiss labels`() {
        val labels = AdCard.Labels(
            dismiss = setOf("Dismiss", "Закрыть", "My Ad Center"),
            excluded = setOf("my ad center"),
        )

        assertTrue("Dismiss" in labels.safeDismissLabels)
        assertTrue("Закрыть" in labels.safeDismissLabels)
        assertFalse("My Ad Center" in labels.safeDismissLabels)
    }
}
