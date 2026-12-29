package com.varsel.expensetracker.util.launch

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LaunchGateTest {

    private val sampleReleases = listOf(
        ChangelogRelease(
            versionCode = 10105,
            versionName = "1.1.5",
            headline = "Previous release",
            items = listOf(ChangelogItem(ChangeType.FIXED, "Minor bug fix"))
        ),
        ChangelogRelease(
            versionCode = 10106,
            versionName = "1.1.6",
            headline = "Current release",
            items = listOf(ChangelogItem(ChangeType.NEW, "Calculator keypad"))
        ),
        ChangelogRelease(
            versionCode = 10108,
            versionName = "1.1.8",
            headline = "Future release",
            items = listOf(ChangelogItem(ChangeType.IMPROVED, "Faster charts"))
        )
    )

    @Test
    fun freshInstallShowsWelcome() {
        val decision = LaunchGateEvaluator.evaluate(
            hasCompletedWelcome = false,
            lastSeenVersionCode = 0,
            currentVersionCode = 10106,
            hasExistingUserData = false,
            releases = sampleReleases
        )

        assertEquals(LaunchGateDecision.ShowWelcome, decision)
    }

    @Test
    fun existingUserUpgradeSkipsWelcomeAndShowsChangelog() {
        val decision = LaunchGateEvaluator.evaluate(
            hasCompletedWelcome = false,
            lastSeenVersionCode = 0,
            currentVersionCode = 10106,
            hasExistingUserData = true,
            releases = sampleReleases
        )

        assertTrue(decision is LaunchGateDecision.ShowChangelog)
        val changelog = decision as LaunchGateDecision.ShowChangelog
        assertTrue(changelog.isUpgradeFromLegacy)
        assertEquals(listOf(10106, 10105), changelog.releases.map { it.versionCode })
    }

    @Test
    fun subsequentVersionBumpShowsOnlyUnreadReleasesInDescendingOrder() {
        val decision = LaunchGateEvaluator.evaluate(
            hasCompletedWelcome = true,
            lastSeenVersionCode = 10105,
            currentVersionCode = 10108,
            hasExistingUserData = true,
            releases = sampleReleases
        )

        assertTrue(decision is LaunchGateDecision.ShowChangelog)
        val changelog = decision as LaunchGateDecision.ShowChangelog
        assertFalse(changelog.isUpgradeFromLegacy)
        assertEquals(listOf(10108, 10106), changelog.releases.map { it.versionCode })
    }

    @Test
    fun versionBumpWithoutMatchingCatalogEntryFallsBackToLatestRelease() {
        val decision = LaunchGateEvaluator.evaluate(
            hasCompletedWelcome = true,
            lastSeenVersionCode = 10108,
            currentVersionCode = 10109,
            hasExistingUserData = true,
            releases = sampleReleases
        )

        assertTrue(decision is LaunchGateDecision.ShowChangelog)
        val changelog = decision as LaunchGateDecision.ShowChangelog
        assertFalse(changelog.isUpgradeFromLegacy)
        assertEquals(listOf(10108), changelog.releases.map { it.versionCode })
    }

    @Test
    fun sameVersionNormalLaunchShowsNothing() {
        val decision = LaunchGateEvaluator.evaluate(
            hasCompletedWelcome = true,
            lastSeenVersionCode = 10106,
            currentVersionCode = 10106,
            hasExistingUserData = true,
            releases = sampleReleases
        )

        assertEquals(LaunchGateDecision.None, decision)
    }

    @Test
    fun downgradeLaunchShowsNothing() {
        val decision = LaunchGateEvaluator.evaluate(
            hasCompletedWelcome = true,
            lastSeenVersionCode = 10200,
            currentVersionCode = 10106,
            hasExistingUserData = true,
            releases = sampleReleases
        )

        assertEquals(LaunchGateDecision.None, decision)
    }

    @Test
    fun emptyCatalogReturnsNoneOnUpgrade() {
        val decision = LaunchGateEvaluator.evaluate(
            hasCompletedWelcome = true,
            lastSeenVersionCode = 10105,
            currentVersionCode = 10106,
            hasExistingUserData = true,
            releases = emptyList()
        )

        assertEquals(LaunchGateDecision.None, decision)
    }

    @Test
    fun defaultCatalogLoadsFastlaneReleases() {
        assertTrue(ChangelogCatalog.allReleases.any { it.versionCode == 10106 && it.versionName == "1.1.6" })
        assertTrue(ChangelogCatalog.allReleases.any { it.versionCode == 10107 && it.versionName == "1.1.7" })
        assertTrue(ChangelogCatalog.allReleases.any { it.versionCode == 10108 && it.versionName == "1.1.8" })
    }

    @Test
    fun fastlaneParserHandlesBulletsTagsAndClassification() {
        val release = FastlaneChangelogParser.parseRelease(
            versionCode = 10108,
            rawText = """
                • Added payee rules tab
                - Fixed backup restore crash
                * [New] Custom theme picker
                [Fixed] Minor layout glitch
                Improved chart scrolling
                
            """.trimIndent()
        )!!

        assertEquals(10108, release.versionCode)
        assertEquals("1.1.8", release.versionName)
        assertEquals(
            listOf(
                ChangelogItem(ChangeType.NEW, "Added payee rules tab"),
                ChangelogItem(ChangeType.FIXED, "Fixed backup restore crash"),
                ChangelogItem(ChangeType.NEW, "Custom theme picker"),
                ChangelogItem(ChangeType.FIXED, "Minor layout glitch"),
                ChangelogItem(ChangeType.IMPROVED, "Improved chart scrolling")
            ),
            release.items
        )
    }

    @Test
    fun upgradeFrom10107To10108ShowsOnly10108() {
        val decision = LaunchGateEvaluator.evaluate(
            hasCompletedWelcome = true,
            lastSeenVersionCode = 10107,
            currentVersionCode = 10108,
            hasExistingUserData = true
        )

        assertTrue(decision is LaunchGateDecision.ShowChangelog)
        val changelog = decision as LaunchGateDecision.ShowChangelog
        assertEquals(listOf(10108), changelog.releases.map { it.versionCode })
        assertEquals("1.1.8", changelog.releases.first().versionName)
    }
}
