package com.varsel.expensetracker.domain

import com.varsel.expensetracker.domain.engine.DismissedInsightRecord
import com.varsel.expensetracker.domain.engine.InsightDismissalEngine
import com.varsel.expensetracker.ui.model.FinancialInsight
import com.varsel.expensetracker.ui.model.InsightType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class InsightDismissalEngineTest {

    @Test
    fun `hides dismissed insight in same month when severity is unchanged or improved`() {
        val insight = FinancialInsight(
            id = InsightDismissalEngine.INSIGHT_ID_BUDGET_SHORTFALL,
            emoji = "🚨",
            title = "Balance may fall short",
            description = "Shortfall test",
            type = InsightType.ATTENTION,
            severityValue = 5000.0
        )
        val dismissed = mapOf(
            InsightDismissalEngine.INSIGHT_ID_BUDGET_SHORTFALL to DismissedInsightRecord("2026-12", 5000.0)
        )
        assertFalse(InsightDismissalEngine.shouldShow(insight, dismissed, "2026-12"))
        assertFalse(
            InsightDismissalEngine.shouldShow(
                insight.copy(severityValue = 5050.0), // below ₹100 worsening threshold
                dismissed,
                "2026-12"
            )
        )
    }

    @Test
    fun `re-surfaces dismissed shortfall insight when worsened beyond threshold`() {
        val insight = FinancialInsight(
            id = InsightDismissalEngine.INSIGHT_ID_BUDGET_SHORTFALL,
            emoji = "🚨",
            title = "Balance may fall short",
            description = "Shortfall worsened",
            type = InsightType.ATTENTION,
            severityValue = 5500.0
        )
        val dismissed = mapOf(
            InsightDismissalEngine.INSIGHT_ID_BUDGET_SHORTFALL to DismissedInsightRecord("2026-12", 5000.0)
        )
        assertTrue(InsightDismissalEngine.shouldShow(insight, dismissed, "2026-12"))
    }

    @Test
    fun `re-surfaces dismissed spending spike insight when percent rises by 5 or more`() {
        val dismissed = mapOf(
            InsightDismissalEngine.INSIGHT_ID_MOM_SPIKE to DismissedInsightRecord("2026-12", 18.0)
        )
        val slightlyHigher = FinancialInsight(
            id = InsightDismissalEngine.INSIGHT_ID_MOM_SPIKE,
            emoji = "📈",
            title = "Spending has increased",
            description = "Spike",
            type = InsightType.ATTENTION,
            severityValue = 21.0
        )
        val meaningfullyHigher = slightlyHigher.copy(severityValue = 24.0)

        assertFalse(InsightDismissalEngine.shouldShow(slightlyHigher, dismissed, "2026-12"))
        assertTrue(InsightDismissalEngine.shouldShow(meaningfullyHigher, dismissed, "2026-12"))
    }

    @Test
    fun `expires dismissed insights next month and prunes during serialization`() {
        val records = mapOf(
            "a" to DismissedInsightRecord("2026-11", 1000.0),
            "b" to DismissedInsightRecord("2026-12", 2000.0)
        )
        val raw = InsightDismissalEngine.serialize(records, "2026-12")
        val parsed = InsightDismissalEngine.deserialize(raw, "2026-12")

        assertEquals(1, parsed.size)
        assertTrue(parsed.containsKey("b"))
        assertTrue(InsightDismissalEngine.deserialize(raw, "2027-01").isEmpty())
    }
}
