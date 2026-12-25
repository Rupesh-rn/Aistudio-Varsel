package com.varsel.expensetracker.category

/**
 * Strict matcher for finding similar past transactions without raw substring false positives.
 *
 * A candidate matches when:
 * 1. Trimmed case-insensitive descriptions are identical, OR
 * 2. Canonical normalized descriptions are identical, OR
 * 3. Every meaningful normalized token from the source description appears as a
 *    whole word in the candidate's normalized description.
 */
object SimilarTransactionMatcher {

    private val noiseWords = setOf(
        "upi", "pos", "inb", "neft", "rtgs", "ach", "imps",
        "trf", "dr", "cr", "xx", "xxx", "the", "and", "for",
        "to", "of", "at", "in", "by"
    )

    private val whitespaceRegex = Regex("\\s+")

    fun matches(
        sourceDescription: String,
        candidateDescription: String,
        normalizer: DescriptionNormalizer = DescriptionNormalizer()
    ): Boolean {
        val cleanSource = sourceDescription.trim().lowercase()
        val cleanCandidate = candidateDescription.trim().lowercase()
        if (cleanSource.isBlank() || cleanCandidate.isBlank()) return false

        // 1. Exact trimmed description match
        if (cleanCandidate == cleanSource) return true

        val normSource = normalizer.normalize(sourceDescription)
        val normCandidate = normalizer.normalize(candidateDescription)
        if (normSource.isBlank() || normCandidate.isBlank()) return false

        // 2. Exact canonical normalized match
        if (normCandidate == normSource) return true

        // 3. All meaningful whole words from source must appear as whole words in candidate
        val sourceTokens = normSource.split(whitespaceRegex)
            .filter { it.length >= 2 && !noiseWords.contains(it) }
            .distinct()
        if (sourceTokens.isEmpty()) return false

        val candidateWords = normCandidate.split(whitespaceRegex)
            .filter { it.isNotBlank() }
            .toSet()

        return sourceTokens.all { it in candidateWords }
    }
}
