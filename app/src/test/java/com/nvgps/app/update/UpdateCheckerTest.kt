package com.nvgps.app.update

import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class UpdateCheckerTest {
    @After
    fun tearDown() {
        UpdateChecker.latestReleaseFetcher = { null }
    }

    @Test
    fun normalizesTagsAndComparesVersions() {
        assertEquals("0.9.2", UpdateChecker.normalizeVersion("v0.9.2"))
        assertEquals("0.9.2", UpdateChecker.normalizeVersion("0.9.2-beta"))
        assertEquals("", UpdateChecker.normalizeVersion("nightly"))
        assertTrue(UpdateChecker.compareVersions("0.10.0", "0.9.2") > 0)
        assertTrue(UpdateChecker.compareVersions("0.9.2", "0.9.2") == 0)
        assertTrue(UpdateChecker.compareVersions("0.9.1", "0.9.2") < 0)
    }

    @Test
    fun reportsAvailableUpToDateAndNoReleases() {
        UpdateChecker.latestReleaseFetcher = {
            UpdateChecker.LatestRelease("v1.0.0", "https://example.com/release")
        }
        val available = UpdateChecker.check("0.9.2")
        assertEquals(
            UpdateCheckResult.Available("v1.0.0", "https://example.com/release"),
            available,
        )

        UpdateChecker.latestReleaseFetcher = {
            UpdateChecker.LatestRelease("0.9.2", "https://example.com/release")
        }
        assertEquals(UpdateCheckResult.UpToDate("0.9.2"), UpdateChecker.check("0.9.2"))

        UpdateChecker.latestReleaseFetcher = { null }
        assertEquals(UpdateCheckResult.NoReleases, UpdateChecker.check("0.9.2"))

        UpdateChecker.latestReleaseFetcher = { throw java.io.IOException("sin red") }
        assertEquals(UpdateCheckResult.Error, UpdateChecker.check("0.9.2"))
    }
}
