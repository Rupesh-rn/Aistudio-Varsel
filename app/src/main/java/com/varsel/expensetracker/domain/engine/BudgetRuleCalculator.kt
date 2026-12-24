package com.varsel.expensetracker.domain.engine

import com.varsel.expensetracker.domain.model.SpendingBucket
import java.time.YearMonth
import kotlin.math.abs
import kotlin.math.max

/**
 * Denominator mode for the 50/30/20 analysis.
 */
enum class InsightsDenominatorMode {
    INCOME,
    OUTFLOW_ONLY
}

/**
 * Overall health classification for the selected period.
 */
enum class InsightsHealthStatus(val label: String) {
    NO_DATA("No Data"),
    BALANCED("Balanced"),
    NEEDS_HEAVY("Needs Heavy"),
    WANTS_HIGH("Wants High"),
    LOW_SAVINGS("Low Savings"),
    OVERSPENT("Overspent"),
    OUTFLOW_SPLIT("Outflow Split")
}

/**
 * A single expense category contribution inside a Needs / Wants / Savings bucket.
 */
data class BucketCategoryContribution(
    val categoryName: String,
    val amount: Double,
    val shareOfDenominatorPct: Double,
    val shareOfBucketPct: Double,
    val isExplicitTag: Boolean,
    val assignedBucket: SpendingBucket?
)

/**
 * Summary metrics for one of the three 50/30/20 buckets.
 */
data class BucketBreakdown(
    val bucket: SpendingBucket,
    val actualAmount: Double,
    val actualPct: Double,
    val targetAmount: Double,
    val targetPct: Double,
    val varianceAmount: Double,
    val variancePct: Double,
    val categories: List<BucketCategoryContribution>,
    val unspentSurplusIncluded: Double = 0.0,
    val taggedOutflowAmount: Double = 0.0
)

/**
 * Monthly snapshot used for the 3M / 6M stacked split trend chart.
 */
data class MonthlySplitTrendPoint(
    val month: YearMonth,
    val income: Double,
    val needsAmount: Double,
    val wantsAmount: Double,
    val savingsAmount: Double,
    val unclassifiedAmount: Double,
    val needsPct: Double,
    val wantsPct: Double,
    val savingsPct: Double,
    val unclassifiedPct: Double,
    val denominatorMode: InsightsDenominatorMode
)

/**
 * Complete computed state for the Reports → Insights (50/30/20) view.
 */
data class InsightsSummary(
    val denominatorMode: InsightsDenominatorMode = InsightsDenominatorMode.INCOME,
    val actualIncome: Double = 0.0,
    val totalNetOutflows: Double = 0.0,
    val needsAmount: Double = 0.0,
    val wantsAmount: Double = 0.0,
    val savingsAmount: Double = 0.0,
    val taggedSavingsAmount: Double = 0.0,
    val unspentSurplusAmount: Double = 0.0,
    val deficitAmount: Double = 0.0,
    val unclassifiedAmount: Double = 0.0,
    val needsPct: Double = 0.0,
    val wantsPct: Double = 0.0,
    val savingsPct: Double = 0.0,
    val unclassifiedPct: Double = 0.0,
    val healthStatus: InsightsHealthStatus = InsightsHealthStatus.NO_DATA,
    val takeawayTitle: String = "",
    val takeawayMessage: String = "",
    val buckets: List<BucketBreakdown> = emptyList(),
    val unclassifiedCategories: List<BucketCategoryContribution> = emptyList(),
    val hasData: Boolean = false
)

/**
 * Input item for pure 50/30/20 calculations (decoupled from Room/Compose).
 */
data class CategoryExpenseInput(
    val categoryName: String,
    val effectiveAmount: Double,
    val explicitBucket: String? = null,
    val keywords: String = ""
)

/**
 * Pure calculator producing accurate, reimbursement-aware 50/30/20 analytics.
 */
object BudgetRuleCalculator {

    fun calculate(
        actualIncome: Double,
        expenseCategories: List<CategoryExpenseInput>
    ): InsightsSummary {
        val positiveCategories = expenseCategories.filter { it.effectiveAmount > 0.005 }
        val totalOutflows = positiveCategories.sumOf { it.effectiveAmount }

        if (actualIncome <= 0.005 && totalOutflows <= 0.005) {
            return InsightsSummary(
                healthStatus = InsightsHealthStatus.NO_DATA,
                hasData = false,
                buckets = emptyList()
            )
        }

        val classifiedNeed = mutableListOf<Pair<CategoryExpenseInput, Boolean>>()
        val classifiedWant = mutableListOf<Pair<CategoryExpenseInput, Boolean>>()
        val classifiedSavings = mutableListOf<Pair<CategoryExpenseInput, Boolean>>()
        val unclassified = mutableListOf<CategoryExpenseInput>()

        positiveCategories.forEach { input ->
            val explicit = SpendingBucket.fromStorage(input.explicitBucket)
            val resolved = explicit ?: SpendingBucket.inferDefault(input.categoryName, input.keywords)
            when (resolved) {
                SpendingBucket.NEED -> classifiedNeed += input to (explicit != null)
                SpendingBucket.WANT -> classifiedWant += input to (explicit != null)
                SpendingBucket.SAVINGS -> classifiedSavings += input to (explicit != null)
                null -> unclassified += input
            }
        }

        val needsTotal = classifiedNeed.sumOf { it.first.effectiveAmount }
        val wantsTotal = classifiedWant.sumOf { it.first.effectiveAmount }
        val taggedSavingsTotal = classifiedSavings.sumOf { it.first.effectiveAmount }
        val unclassifiedTotal = unclassified.sumOf { it.effectiveAmount }

        val mode = if (actualIncome > 0.005) {
            InsightsDenominatorMode.INCOME
        } else {
            InsightsDenominatorMode.OUTFLOW_ONLY
        }

        val denominator = if (mode == InsightsDenominatorMode.INCOME) actualIncome else totalOutflows
        val rawSurplus = if (mode == InsightsDenominatorMode.INCOME) {
            actualIncome - (needsTotal + wantsTotal + taggedSavingsTotal + unclassifiedTotal)
        } else {
            0.0
        }
        val unspentSurplus = if (mode == InsightsDenominatorMode.INCOME) max(0.0, rawSurplus) else 0.0
        val deficit = if (mode == InsightsDenominatorMode.INCOME && rawSurplus < -0.005) abs(rawSurplus) else 0.0
        val savingsTotal = taggedSavingsTotal + unspentSurplus

        fun pctOfDenominator(amount: Double): Double =
            if (denominator > 0.005) (amount / denominator) * 100.0 else 0.0

        val needsPct = pctOfDenominator(needsTotal)
        val wantsPct = pctOfDenominator(wantsTotal)
        val savingsPct = pctOfDenominator(savingsTotal)
        val unclassifiedPct = pctOfDenominator(unclassifiedTotal)

        fun buildContributions(
            items: List<Pair<CategoryExpenseInput, Boolean>>,
            bucketTotal: Double,
            bucket: SpendingBucket
        ): List<BucketCategoryContribution> = items
            .sortedByDescending { it.first.effectiveAmount }
            .map { (input, isExplicit) ->
                BucketCategoryContribution(
                    categoryName = input.categoryName,
                    amount = input.effectiveAmount,
                    shareOfDenominatorPct = pctOfDenominator(input.effectiveAmount),
                    shareOfBucketPct = if (bucketTotal > 0.005) (input.effectiveAmount / bucketTotal) * 100.0 else 0.0,
                    isExplicitTag = isExplicit,
                    assignedBucket = bucket
                )
            }

        val unclassifiedContributions = unclassified
            .sortedByDescending { it.effectiveAmount }
            .map { input ->
                BucketCategoryContribution(
                    categoryName = input.categoryName,
                    amount = input.effectiveAmount,
                    shareOfDenominatorPct = pctOfDenominator(input.effectiveAmount),
                    shareOfBucketPct = if (unclassifiedTotal > 0.005) (input.effectiveAmount / unclassifiedTotal) * 100.0 else 0.0,
                    isExplicitTag = false,
                    assignedBucket = null
                )
            }

        val needTargetAmt = if (mode == InsightsDenominatorMode.INCOME) denominator * 0.50 else 0.0
        val wantTargetAmt = if (mode == InsightsDenominatorMode.INCOME) denominator * 0.30 else 0.0
        val saveTargetAmt = if (mode == InsightsDenominatorMode.INCOME) denominator * 0.20 else 0.0

        val buckets = listOf(
            BucketBreakdown(
                bucket = SpendingBucket.NEED,
                actualAmount = needsTotal,
                actualPct = needsPct,
                targetAmount = needTargetAmt,
                targetPct = if (mode == InsightsDenominatorMode.INCOME) 50.0 else 0.0,
                varianceAmount = needsTotal - needTargetAmt,
                variancePct = needsPct - if (mode == InsightsDenominatorMode.INCOME) 50.0 else 0.0,
                categories = buildContributions(classifiedNeed, needsTotal, SpendingBucket.NEED),
                taggedOutflowAmount = needsTotal
            ),
            BucketBreakdown(
                bucket = SpendingBucket.WANT,
                actualAmount = wantsTotal,
                actualPct = wantsPct,
                targetAmount = wantTargetAmt,
                targetPct = if (mode == InsightsDenominatorMode.INCOME) 30.0 else 0.0,
                varianceAmount = wantsTotal - wantTargetAmt,
                variancePct = wantsPct - if (mode == InsightsDenominatorMode.INCOME) 30.0 else 0.0,
                categories = buildContributions(classifiedWant, wantsTotal, SpendingBucket.WANT),
                taggedOutflowAmount = wantsTotal
            ),
            BucketBreakdown(
                bucket = SpendingBucket.SAVINGS,
                actualAmount = savingsTotal,
                actualPct = savingsPct,
                targetAmount = saveTargetAmt,
                targetPct = if (mode == InsightsDenominatorMode.INCOME) 20.0 else 0.0,
                varianceAmount = savingsTotal - saveTargetAmt,
                variancePct = savingsPct - if (mode == InsightsDenominatorMode.INCOME) 20.0 else 0.0,
                categories = buildContributions(classifiedSavings, savingsTotal, SpendingBucket.SAVINGS),
                unspentSurplusIncluded = unspentSurplus,
                taggedOutflowAmount = taggedSavingsTotal
            )
        )

        val healthStatus = determineHealthStatus(
            mode = mode,
            deficit = deficit,
            needsPct = needsPct,
            wantsPct = wantsPct,
            savingsPct = savingsPct
        )

        val (takeawayTitle, takeawayMessage) = buildTakeaway(
            mode = mode,
            healthStatus = healthStatus,
            needsPct = needsPct,
            wantsPct = wantsPct,
            savingsPct = savingsPct,
            deficit = deficit,
            topNeed = buckets[0].categories.firstOrNull(),
            topWant = buckets[1].categories.firstOrNull(),
            unclassifiedCount = unclassifiedContributions.size
        )

        return InsightsSummary(
            denominatorMode = mode,
            actualIncome = actualIncome,
            totalNetOutflows = totalOutflows,
            needsAmount = needsTotal,
            wantsAmount = wantsTotal,
            savingsAmount = savingsTotal,
            taggedSavingsAmount = taggedSavingsTotal,
            unspentSurplusAmount = unspentSurplus,
            deficitAmount = deficit,
            unclassifiedAmount = unclassifiedTotal,
            needsPct = needsPct,
            wantsPct = wantsPct,
            savingsPct = savingsPct,
            unclassifiedPct = unclassifiedPct,
            healthStatus = healthStatus,
            takeawayTitle = takeawayTitle,
            takeawayMessage = takeawayMessage,
            buckets = buckets,
            unclassifiedCategories = unclassifiedContributions,
            hasData = true
        )
    }

    fun toTrendPoint(
        month: YearMonth,
        summary: InsightsSummary
    ): MonthlySplitTrendPoint = MonthlySplitTrendPoint(
        month = month,
        income = summary.actualIncome,
        needsAmount = summary.needsAmount,
        wantsAmount = summary.wantsAmount,
        savingsAmount = summary.savingsAmount,
        unclassifiedAmount = summary.unclassifiedAmount,
        needsPct = summary.needsPct,
        wantsPct = summary.wantsPct,
        savingsPct = summary.savingsPct,
        unclassifiedPct = summary.unclassifiedPct,
        denominatorMode = summary.denominatorMode
    )

    private fun determineHealthStatus(
        mode: InsightsDenominatorMode,
        deficit: Double,
        needsPct: Double,
        wantsPct: Double,
        savingsPct: Double
    ): InsightsHealthStatus {
        if (mode == InsightsDenominatorMode.OUTFLOW_ONLY) return InsightsHealthStatus.OUTFLOW_SPLIT
        if (deficit > 0.005) return InsightsHealthStatus.OVERSPENT
        return when {
            wantsPct > 35.0 -> InsightsHealthStatus.WANTS_HIGH
            needsPct > 55.0 -> InsightsHealthStatus.NEEDS_HEAVY
            savingsPct < 15.0 -> InsightsHealthStatus.LOW_SAVINGS
            else -> InsightsHealthStatus.BALANCED
        }
    }

    private fun buildTakeaway(
        mode: InsightsDenominatorMode,
        healthStatus: InsightsHealthStatus,
        needsPct: Double,
        wantsPct: Double,
        savingsPct: Double,
        deficit: Double,
        topNeed: BucketCategoryContribution?,
        topWant: BucketCategoryContribution?,
        unclassifiedCount: Int
    ): Pair<String, String> {
        if (mode == InsightsDenominatorMode.OUTFLOW_ONLY) {
            return "Spending split only" to "No income recorded for this period yet, so ratios show Needs vs. Wants as a share of outflows."
        }

        return when (healthStatus) {
            InsightsHealthStatus.OVERSPENT -> {
                val driver = topWant?.let { " Biggest discretionary driver: ${it.categoryName}." }
                    ?: topNeed?.let { " Largest essential: ${it.categoryName}." }
                    ?: ""
                "Spending exceeded income" to "Outflows ran ${formatCompact(deficit)} above income this period.$driver"
            }
            InsightsHealthStatus.WANTS_HIGH -> {
                val over = Math.round(wantsPct - 30.0)
                val driver = topWant?.let { " ${it.categoryName} led discretionary spend." } ?: ""
                "Wants are ${over}% above target" to "Trimming discretionary spend can lift savings toward the 20% mark.$driver"
            }
            InsightsHealthStatus.NEEDS_HEAVY -> {
                val over = Math.round(needsPct - 50.0)
                val driver = topNeed?.let { " ${it.categoryName} is your largest fixed essential." } ?: ""
                "Essentials are ${over}% above target" to "Fixed costs take a larger share of income this period.$driver"
            }
            InsightsHealthStatus.LOW_SAVINGS -> {
                val gap = Math.round(20.0 - savingsPct)
                val extra = if (unclassifiedCount > 0) " Classify $unclassifiedCount unassigned category to refine this." else ""
                "Savings are ${gap}% below goal" to "You're within income, with room to nudge your savings rate closer to 20%.$extra"
            }
            InsightsHealthStatus.BALANCED -> {
                "Right on track" to "Your Needs, Wants, and Savings split is well balanced around the 50/30/20 benchmark."
            }
            InsightsHealthStatus.NO_DATA -> "" to ""
            InsightsHealthStatus.OUTFLOW_SPLIT -> "" to ""
        }
    }

    private fun formatCompact(amount: Double): String {
        val absVal = abs(amount)
        return when {
            absVal >= 100_000.0 -> "₹${trimZero(absVal / 100_000.0)}L"
            absVal >= 1_000.0 -> "₹${trimZero(absVal / 1_000.0)}k"
            else -> "₹${Math.round(absVal)}"
        }
    }

    private fun trimZero(value: Double): String {
        val formatted = String.format(java.util.Locale.ENGLISH, "%.1f", value)
        return if (formatted.endsWith(".0")) formatted.dropLast(2) else formatted
    }
}
