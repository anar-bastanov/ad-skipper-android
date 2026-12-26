package com.anarbastanov.adskipper

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class VersionTest {

    @Test
    fun `reads versions and tags`() {
        assertEquals(Version(1, 2, 3), Version.parse("1.2.3"))
        assertEquals(Version(1, 2, 3), Version.parse("v1.2.3"))
        assertEquals("1.2.3", Version(1, 2, 3).toString())
    }

    @Test
    fun `rejects anything else`() {
        val invalid = listOf("", "v1", "1.2", "1.2.3.4", "v1.2.3-beta", "latest", "1.2.99999999999")

        for (text in invalid) assertNull(text, Version.parse(text))
    }

    @Test
    fun `compares by number, not by text`() {
        assertTrue(Version(2, 10, 0) > Version(2, 9, 9))
        assertTrue(Version(10, 0, 0) > Version(9, 9, 9))
        assertTrue(Version(2, 1, 1) > Version(2, 1, 0))
    }

    @Test
    fun `tells new features from fixes`() {
        val installed = Version(2, 1, 3)

        assertTrue(Version(2, 2, 0).hasNewFeaturesSince(installed))
        assertTrue(Version(3, 0, 0).hasNewFeaturesSince(installed))
        assertFalse(Version(2, 1, 4).hasNewFeaturesSince(installed))
        assertFalse(Version(2, 0, 9).hasNewFeaturesSince(installed))
        assertFalse(Version(1, 9, 0).hasNewFeaturesSince(installed))
    }
}
