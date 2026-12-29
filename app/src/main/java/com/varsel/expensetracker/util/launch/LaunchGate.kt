package com.varsel.expensetracker.util.launch

enum class ChangeType(val label: String) {
    NEW("New"),
    IMPROVED("Improved"),
    FIXED("Fixed")
}

data class ChangelogItem(
    val type: ChangeType,
    val text: String
)

data class ChangelogRelease(
    val versionCode: Int,
    val versionName: String,
    val headline: String,
    val items: List<ChangelogItem>
)

object FastlaneChangelogParser {
    private val bulletPrefixRegex = Regex("""^[•\-*·–—]\s+""")
    private val explicitTagRegex = Regex("""^\[(new|improved|fixed)]\s+(.+)$""", RegexOption.IGNORE_CASE)
    private val leadingWordRegex = Regex("""^([A-Za-z]+)\b""")

    private val newKeywords = setOf(
        "add", "added", "new", "introduce", "introduced", "launch", "launched", "support", "supports"
    )
    private val fixedKeywords = setOf(
        "fix", "fixed", "resolve", "resolved", "prevent", "prevented", "correct", "corrected", "patch", "patched", "bug"
    )

    fun versionNameFromCode(versionCode: Int): String {
        val major = versionCode / 10000
        val minor = (versionCode / 100) % 100
        val patch = versionCode % 100
        return "$major.$minor.$patch"
    }

    fun parseRelease(versionCode: Int, rawText: String): ChangelogRelease? {
        val items = rawText
            .lineSequence()
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .map { line -> line.replaceFirst(bulletPrefixRegex, "").trim() }
            .filter { it.isNotEmpty() }
            .map { parseItem(it) }
            .toList()

        if (items.isEmpty()) return null

        return ChangelogRelease(
            versionCode = versionCode,
            versionName = versionNameFromCode(versionCode),
            headline = "Highlights in this update",
            items = items
        )
    }

    fun parseAll(entries: Map<Int, String>): List<ChangelogRelease> {
        return entries
            .mapNotNull { (versionCode, rawText) -> parseRelease(versionCode, rawText) }
            .sortedByDescending { it.versionCode }
    }

    private fun parseItem(line: String): ChangelogItem {
        val tagMatch = explicitTagRegex.matchEntire(line)
        if (tagMatch != null) {
            val type = when (tagMatch.groupValues[1].lowercase()) {
                "new" -> ChangeType.NEW
                "fixed" -> ChangeType.FIXED
                else -> ChangeType.IMPROVED
            }
            return ChangelogItem(type = type, text = tagMatch.groupValues[2].trim())
        }

        val firstWord = leadingWordRegex.find(line)?.groupValues?.get(1)?.lowercase().orEmpty()
        val type = when {
            firstWord in newKeywords -> ChangeType.NEW
            firstWord in fixedKeywords -> ChangeType.FIXED
            else -> ChangeType.IMPROVED
        }
        return ChangelogItem(type = type, text = line)
    }
}

object ChangelogCatalog {
    val allReleases: List<ChangelogRelease> by lazy {
        FastlaneChangelogParser.parseAll(GeneratedFastlaneChangelogs.entries)
    }

    fun unreadReleases(
        lastSeenVersionCode: Int,
        currentVersionCode: Int,
        releases: List<ChangelogRelease> = allReleases
    ): List<ChangelogRelease> {
        val sorted = releases.sortedByDescending { it.versionCode }
        val unread = sorted.filter {
            it.versionCode > lastSeenVersionCode && it.versionCode <= currentVersionCode
        }
        return if (unread.isNotEmpty()) unread else sorted.take(1)
    }
}

sealed interface LaunchGateDecision {
    data object ShowWelcome : LaunchGateDecision
    data class ShowChangelog(
        val releases: List<ChangelogRelease>,
        val isUpgradeFromLegacy: Boolean
    ) : LaunchGateDecision
    data object None : LaunchGateDecision
}

object LaunchGateEvaluator {
    fun evaluate(
        hasCompletedWelcome: Boolean,
        lastSeenVersionCode: Int,
        currentVersionCode: Int,
        hasExistingUserData: Boolean,
        releases: List<ChangelogRelease> = ChangelogCatalog.allReleases
    ): LaunchGateDecision {
        return when {
            !hasCompletedWelcome && lastSeenVersionCode == 0 -> {
                if (hasExistingUserData) {
                    val unread = ChangelogCatalog.unreadReleases(
                        lastSeenVersionCode = 0,
                        currentVersionCode = currentVersionCode,
                        releases = releases
                    )
                    if (unread.isNotEmpty()) {
                        LaunchGateDecision.ShowChangelog(
                            releases = unread,
                            isUpgradeFromLegacy = true
                        )
                    } else {
                        LaunchGateDecision.None
                    }
                } else {
                    LaunchGateDecision.ShowWelcome
                }
            }

            currentVersionCode > lastSeenVersionCode -> {
                val unread = ChangelogCatalog.unreadReleases(
                    lastSeenVersionCode = lastSeenVersionCode,
                    currentVersionCode = currentVersionCode,
                    releases = releases
                )
                if (unread.isNotEmpty()) {
                    LaunchGateDecision.ShowChangelog(
                        releases = unread,
                        isUpgradeFromLegacy = false
                    )
                } else {
                    LaunchGateDecision.None
                }
            }

            else -> LaunchGateDecision.None
        }
    }
}
