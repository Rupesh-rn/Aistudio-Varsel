package com.varsel.expensetracker.ui.components.keypad

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Stable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.varsel.expensetracker.util.numeric.ExpressionEvalResult
import com.varsel.expensetracker.util.numeric.MathExpressionEvaluator
import com.varsel.expensetracker.util.numeric.NumericInputEditor
import com.varsel.expensetracker.util.numeric.NumericKeypadMode

/**
 * Snapshot of the currently active custom numeric keypad session.
 */
@Stable
data class NumericKeypadSession(
    val fieldId: Any,
    val mode: NumericKeypadMode,
    val maxDecimals: Int,
    val originalValue: String,
    val currentExpression: String,
    val onCommit: (String) -> Unit
) {
    val hasOperator: Boolean
        get() = mode == NumericKeypadMode.CALCULATOR &&
            MathExpressionEvaluator.hasExpressionOperator(currentExpression)

    val previewResult: ExpressionEvalResult
        get() = when {
            mode == NumericKeypadMode.INTEGER -> ExpressionEvalResult.Empty
            !hasOperator -> ExpressionEvalResult.Empty
            else -> MathExpressionEvaluator.evaluateForPreview(currentExpression, maxDecimals)
        }
}

/**
 * App-wide coordinator for the custom numeric calculator keypad tray.
 *
 * Keeps the active inline expression inside [activeSession] while the keypad is open
 * so fields with strict numeric ViewModel filters (`isDigit() || it == '.'`) still
 * display full formulas like `500 + 18%` seamlessly, then commits the clean evaluated
 * numeric result on `=` or Enter.
 */
@Stable
class NumericKeypadController(enabled: Boolean) {

    var isEnabled by mutableStateOf(enabled)
        internal set

    var activeSession by mutableStateOf<NumericKeypadSession?>(null)
        private set

    fun open(
        fieldId: Any,
        mode: NumericKeypadMode,
        maxDecimals: Int,
        initialValue: String,
        onCommit: (String) -> Unit
    ) {
        if (!isEnabled) return
        val existing = activeSession
        if (existing != null && existing.fieldId == fieldId) {
            return
        }
        if (existing != null && existing.fieldId != fieldId) {
            if (!existing.hasOperator) {
                commitPlainIfChanged(existing)
            }
        }
        activeSession = NumericKeypadSession(
            fieldId = fieldId,
            mode = mode,
            maxDecimals = maxDecimals,
            originalValue = initialValue,
            currentExpression = initialValue.replace(",", ""),
            onCommit = onCommit
        )
    }

    fun onDigit(digits: String) {
        val session = activeSession ?: return
        val next = NumericInputEditor.appendDigits(session.currentExpression, digits, session.mode)
        activeSession = session.copy(currentExpression = next)
    }

    fun onDecimal() {
        val session = activeSession ?: return
        if (session.mode != NumericKeypadMode.CALCULATOR) return
        val next = NumericInputEditor.appendDecimal(session.currentExpression)
        activeSession = session.copy(currentExpression = next)
    }

    fun onOperator(op: String) {
        val session = activeSession ?: return
        if (session.mode != NumericKeypadMode.CALCULATOR) return
        val next = NumericInputEditor.appendOperator(session.currentExpression, op)
        activeSession = session.copy(currentExpression = next)
    }

    fun onPercent() {
        val session = activeSession ?: return
        if (session.mode != NumericKeypadMode.CALCULATOR) return
        val next = NumericInputEditor.appendPercent(session.currentExpression)
        activeSession = session.copy(currentExpression = next)
    }

    fun onBackspace() {
        val session = activeSession ?: return
        val next = NumericInputEditor.backspace(session.currentExpression)
        activeSession = session.copy(currentExpression = next)
    }

    fun onClear() {
        val session = activeSession ?: return
        activeSession = session.copy(currentExpression = NumericInputEditor.clear())
    }

    /**
     * Evaluates the expression in place and keeps the keypad open for follow-up math.
     * Returns true if evaluation succeeded.
     */
    fun onEquals(): Boolean {
        val session = activeSession ?: return false
        return when (val result = MathExpressionEvaluator.evaluateForCommit(session.currentExpression, session.maxDecimals)) {
            is ExpressionEvalResult.Empty -> {
                activeSession = session.copy(currentExpression = "")
                true
            }
            is ExpressionEvalResult.PlainNumber -> {
                activeSession = session.copy(currentExpression = result.formatted)
                true
            }
            is ExpressionEvalResult.Calculated -> {
                activeSession = session.copy(currentExpression = result.formatted)
                true
            }
            is ExpressionEvalResult.Error -> false
        }
    }

    /**
     * Evaluates any pending expression, commits the final value to the field, and closes the tray.
     * Returns true if the commit succeeded (false when blocked by an error like divide by zero).
     */
    fun onEnter(): Boolean {
        val session = activeSession ?: return false
        return commitSession(session, close = true)
    }

    /**
     * Dismisses the keypad tray without requiring an explicit Enter tap.
     *
     * Retains plain numeric input (no arithmetic operator or `%`) so users who forget
     * to hit Enter keep their number. If the pending input contains an operator requiring
     * calculation, it is discarded and the field keeps its pre-edit value.
     */
    fun dismiss() {
        val session = activeSession ?: return
        if (!session.hasOperator) {
            commitPlainIfChanged(session)
        }
        activeSession = null
    }

    /**
     * Dismisses the tray safely without overwriting the field's pre-edit value.
     */
    fun dismissAndCancel() {
        activeSession = null
    }

    fun dismissIfMatches(fieldId: Any) {
        if (activeSession?.fieldId == fieldId) {
            activeSession = null
        }
    }

    private fun commitPlainIfChanged(session: NumericKeypadSession) {
        val normalizedOriginal = session.originalValue.replace(",", "")
        if (session.currentExpression == normalizedOriginal) return
        if (session.mode == NumericKeypadMode.INTEGER) {
            val clean = session.currentExpression.filter { it.isDigit() }
            session.onCommit(clean)
            return
        }
        when (val result = MathExpressionEvaluator.evaluateForCommit(session.currentExpression, session.maxDecimals)) {
            is ExpressionEvalResult.Empty -> session.onCommit("")
            is ExpressionEvalResult.PlainNumber -> session.onCommit(result.formatted)
            is ExpressionEvalResult.Calculated,
            is ExpressionEvalResult.Error -> Unit
        }
    }

    private fun commitSession(session: NumericKeypadSession, close: Boolean): Boolean {
        if (session.mode == NumericKeypadMode.INTEGER) {
            val clean = session.currentExpression.filter { it.isDigit() }
            session.onCommit(clean)
            if (close) activeSession = null
            return true
        }
        return when (val result = MathExpressionEvaluator.evaluateForCommit(session.currentExpression, session.maxDecimals)) {
            is ExpressionEvalResult.Empty -> {
                session.onCommit("")
                if (close) activeSession = null
                true
            }
            is ExpressionEvalResult.PlainNumber -> {
                session.onCommit(result.formatted)
                if (close) activeSession = null
                true
            }
            is ExpressionEvalResult.Calculated -> {
                session.onCommit(result.formatted)
                if (close) activeSession = null
                true
            }
            is ExpressionEvalResult.Error -> false
        }
    }
}

val LocalNumericKeypadController = compositionLocalOf<NumericKeypadController?> { null }

/**
 * Provides [NumericKeypadController] down the Compose hierarchy (including into
 * `ModalBottomSheet`s and `AlertDialog`s) and renders the floating slide-up keypad
 * tray above whichever screen or sheet is currently active.
 */
@Composable
fun NumericKeypadHost(
    enabled: Boolean,
    content: @Composable () -> Unit
) {
    val controller = remember { NumericKeypadController(enabled = enabled) }
    controller.isEnabled = enabled

    if (!enabled && controller.activeSession != null) {
        controller.dismissAndCancel()
    }

    CompositionLocalProvider(LocalNumericKeypadController provides controller) {
        content()
        NumericKeypadTrayDialog(controller = controller)
    }
}
