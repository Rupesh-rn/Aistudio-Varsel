package com.varsel.expensetracker.domain.engine

import com.varsel.expensetracker.ui.model.FinancialInsight
import org.json.JSONObject

data class DismissedInsightRecord(
    val monthKey: String,
    val severityValue: Double? = null
)

object InsightDismissalEngine {
    const val INSIGHT_ID_BUDGET_SHORTFALL = "budget_balance_shortfall"
    const val INSIGHT_ID_TOP_CATEGORY = "top_spending_category"
    const val INSIGHT_ID_MOM_DROP = "mom_spending_drop"
    const val INSIGHT_ID_MOM_SPIKE = "mom_spending_spike"
    const val INSIGHT_ID_MONTHLY_SURPLUS = "monthly_surplus"
    const val INSIGHT_ID_MONTHLY_DEFICIT = "monthly_deficit"
    const val INSIGHT_ID_QUICK_START = "quick_start"

    private const val AMOUNT_WORSEN_THRESHOLD = 100.0
    private const val PERCENT_WORSEN_THRESHOLD = 5.0

    fun shouldShow(
        insight: FinancialInsight,
        dismissed: Map<String, DismissedInsightRecord>,
        currentMonthKey: String
    ): Boolean {
        val record = dismissed[insight.id] ?: return true
        // Dismissals automatically expire at the start of a new month.
        if (record.monthKey != currentMonthKey) return true

        val currentSeverity = insight.severityValue
        val previousSeverity = record.severityValue

        if (currentSeverity != null && previousSeverity != null) {
            return when (insight.id) {
                INSIGHT_ID_BUDGET_SHORTFALL,
                INSIGHT_ID_MONTHLY_DEFICIT -> currentSeverity >= previousSeverity + AMOUNT_WORSEN_THRESHOLD
                INSIGHT_ID_MOM_SPIKE -> currentSeverity >= previousSeverity + PERCENT_WORSEN_THRESHOLD
                else -> false
            }
        }
        return false
    }

    fun filterVisible(
        insights: List<FinancialInsight>,
        dismissed: Map<String, DismissedInsightRecord>,
        currentMonthKey: String
    ): List<FinancialInsight> {
        return insights.filter { shouldShow(it, dismissed, currentMonthKey) }
    }

    fun serialize(
        records: Map<String, DismissedInsightRecord>,
        currentMonthKey: String
    ): String {
        val root = JSONObject()
        for ((id, record) in records) {
            if (record.monthKey != currentMonthKey) continue
            val entry = JSONObject().apply {
                put("monthKey", record.monthKey)
                if (record.severityValue != null && record.severityValue.isFinite()) {
                    put("severityValue", record.severityValue)
                }
            }
            root.put(id, entry)
        }
        return root.toString()
    }

    fun deserialize(
        raw: String?,
        currentMonthKey: String
    ): Map<String, DismissedInsightRecord> {
        if (raw.isNullOrBlank()) return emptyMap()
        return runCatching {
            val root = JSONObject(raw)
            val result = mutableMapOf<String, DismissedInsightRecord>()
            val keys = root.keys()
            while (keys.hasNext()) {
                val id = keys.next()
                val obj = root.optJSONObject(id) ?: continue
                val monthKey = obj.optString("monthKey", "")
                if (monthKey != currentMonthKey) continue
                val severity = if (obj.has("severityValue") && !obj.isNull("severityValue")) {
                    obj.optDouble("severityValue").takeIf { it.isFinite() }
                } else null
                result[id] = DismissedInsightRecord(monthKey = monthKey, severityValue = severity)
            }
            result
        }.getOrDefault(emptyMap())
    }
}
