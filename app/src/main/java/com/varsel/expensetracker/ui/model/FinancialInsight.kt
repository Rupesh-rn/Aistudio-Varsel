package com.varsel.expensetracker.ui.model

enum class InsightType {
    POSITIVE,
    ATTENTION,
    NEUTRAL
}

enum class InsightActionTarget {
    ANALYTICS,
    TRANSACTIONS,
    BUDGETS,
    IMPORT,
    RECURRING
}

data class FinancialInsight(
    val emoji: String,
    val title: String,
    val description: String,
    val type: InsightType = InsightType.NEUTRAL,
    val metricHighlight: String? = null,
    val actionLabel: String? = null,
    val id: String = title,
    val severityValue: Double? = null,
    val actionTarget: InsightActionTarget = when (type) {
        InsightType.ATTENTION -> InsightActionTarget.TRANSACTIONS
        InsightType.POSITIVE -> InsightActionTarget.ANALYTICS
        InsightType.NEUTRAL -> InsightActionTarget.ANALYTICS
    }
)
