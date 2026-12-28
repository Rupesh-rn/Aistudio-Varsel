package com.varsel.expensetracker.ui.components.keypad

import com.varsel.expensetracker.util.numeric.NumericKeypadMode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class NumericKeypadControllerTest {

    @Test
    fun dismiss_retainsPlainDecimalNumberWithoutEnter() {
        val controller = NumericKeypadController(enabled = true)
        var committed: String? = null
        controller.open(Any(), NumericKeypadMode.CALCULATOR, maxDecimals = 2, initialValue = "") {
            committed = it
        }

        controller.onDigit("1")
        controller.onDigit("2")
        controller.onDigit("5")
        controller.onDecimal()
        controller.onDigit("5")
        controller.onDigit("0")
        controller.dismiss()

        assertEquals("125.5", committed)
        assertNull(controller.activeSession)
    }

    @Test
    fun dismiss_retainsTrailingDecimalTrimmedToPlainNumber() {
        val controller = NumericKeypadController(enabled = true)
        var committed: String? = null
        controller.open(Any(), NumericKeypadMode.CALCULATOR, maxDecimals = 2, initialValue = "") {
            committed = it
        }

        controller.onDigit("1")
        controller.onDigit("2")
        controller.onDecimal()
        controller.dismiss()

        assertEquals("12", committed)
        assertNull(controller.activeSession)
    }

    @Test
    fun dismiss_retainsClearedEmptyValueWhenFieldOriginallyHadValue() {
        val controller = NumericKeypadController(enabled = true)
        var committed: String? = null
        controller.open(Any(), NumericKeypadMode.CALCULATOR, maxDecimals = 2, initialValue = "500") {
            committed = it
        }

        controller.onClear()
        controller.dismiss()

        assertEquals("", committed)
        assertNull(controller.activeSession)
    }

    @Test
    fun dismiss_doesNotCommitWhenUnchanged() {
        val controller = NumericKeypadController(enabled = true)
        var commitCount = 0
        controller.open(Any(), NumericKeypadMode.CALCULATOR, maxDecimals = 2, initialValue = "100.00") {
            commitCount++
        }

        controller.dismiss()

        assertEquals(0, commitCount)
        assertNull(controller.activeSession)
    }

    @Test
    fun dismiss_discardsExpressionsContainingOperators() {
        val operatorActions = listOf<NumericKeypadController.() -> Unit>(
            { onDigit("1"); onDigit("2"); onDigit("5"); onOperator("+"); onDigit("5"); onDigit("0") },
            { onDigit("1"); onDigit("2"); onDigit("5"); onOperator("+") },
            { onDigit("1"); onDigit("0"); onPercent() },
            { onDigit("5"); onDigit("0"); onOperator("×"); onDigit("2") },
            { onDigit("5"); onDigit("0"); onDigit("0"); onOperator("÷"); onDigit("0") },
        )

        operatorActions.forEach { edit ->
            val controller = NumericKeypadController(enabled = true)
            var commitCount = 0
            controller.open(Any(), NumericKeypadMode.CALCULATOR, maxDecimals = 2, initialValue = "99") {
                commitCount++
            }

            controller.edit()
            controller.dismiss()

            assertEquals("Expected operator expression to be discarded", 0, commitCount)
            assertNull(controller.activeSession)
        }
    }

    @Test
    fun dismiss_retainsResultAfterEqualsEvaluatesExpression() {
        val controller = NumericKeypadController(enabled = true)
        var committed: String? = null
        controller.open(Any(), NumericKeypadMode.CALCULATOR, maxDecimals = 2, initialValue = "") {
            committed = it
        }

        controller.onDigit("1")
        controller.onDigit("0")
        controller.onDigit("0")
        controller.onOperator("+")
        controller.onDigit("5")
        controller.onDigit("0")
        assertTrue(controller.onEquals())

        controller.dismiss()

        assertEquals("150", committed)
        assertNull(controller.activeSession)
    }

    @Test
    fun dismiss_retainsIntegerModeValue() {
        val controller = NumericKeypadController(enabled = true)
        var committed: String? = null
        controller.open(Any(), NumericKeypadMode.INTEGER, maxDecimals = 0, initialValue = "") {
            committed = it
        }

        controller.onDigit("4")
        controller.onDigit("2")
        controller.dismiss()

        assertEquals("42", committed)
        assertNull(controller.activeSession)
    }

    @Test
    fun openSwitchingFields_retainsPlainNumberAndDiscardsOperatorExpression() {
        val controller = NumericKeypadController(enabled = true)
        val firstField = Any()
        val secondField = Any()
        var firstCommitted: String? = null
        var secondCommitted: String? = null

        controller.open(firstField, NumericKeypadMode.CALCULATOR, maxDecimals = 2, initialValue = "") {
            firstCommitted = it
        }
        controller.onDigit("7")
        controller.onDigit("5")

        controller.open(secondField, NumericKeypadMode.CALCULATOR, maxDecimals = 2, initialValue = "10") {
            secondCommitted = it
        }
        assertEquals("75", firstCommitted)

        controller.onOperator("+")
        controller.onDigit("5")
        controller.open(firstField, NumericKeypadMode.CALCULATOR, maxDecimals = 2, initialValue = "75") {
            firstCommitted = it
        }
        assertNull(secondCommitted)
    }
}
