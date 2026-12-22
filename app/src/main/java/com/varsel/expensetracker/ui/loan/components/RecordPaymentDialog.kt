package com.varsel.expensetracker.ui.loan.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AddCard
import androidx.compose.material.icons.outlined.CalendarToday
import androidx.compose.material.icons.outlined.Clear
import androidx.compose.material.icons.outlined.CurrencyRupee
import androidx.compose.material.icons.outlined.Link
import androidx.compose.material.icons.outlined.ReceiptLong
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.varsel.expensetracker.domain.engine.LoanCandidateTransaction
import com.varsel.expensetracker.domain.model.loan.LoanPayment
import com.varsel.expensetracker.domain.model.loan.LoanPaymentType
import com.varsel.expensetracker.domain.model.loan.LoanRepaymentType
import com.varsel.expensetracker.domain.model.loan.LoanSummary
import com.varsel.expensetracker.domain.model.loan.LoanType
import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.*
import kotlin.math.max
import kotlin.math.min
import kotlin.math.round

enum class PaymentLinkMode(val label: String) {
    LINK_EXISTING("Link"),
    CREATE_NEW("Create"),
    LOAN_ONLY("Loan Only")
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RecordPaymentDialog(
    loanSummary: LoanSummary,
    candidateTransactions: List<LoanCandidateTransaction> = emptyList(),
    onDismiss: () -> Unit,
    onConfirm: (payment: LoanPayment, createBankTx: Boolean, accountId: String?, accountLast4: String?) -> Unit
) {
    val loan = loanSummary.loan
    val isBulletGold = loan.loanType == LoanType.GOLD_LOAN && loan.repaymentType == LoanRepaymentType.BULLET_YEARLY
    var paymentType by remember { mutableStateOf(if (isBulletGold) LoanPaymentType.CLOSURE else LoanPaymentType.REGULAR_EMI) }

    val defaultPaymentAmount = if (loanSummary.currentOutstandingBalance > 0) {
        if (isBulletGold) {
            loanSummary.currentOutstandingBalance + loanSummary.totalRemainingInterest
        } else {
            min(loan.emiAmount, loanSummary.currentOutstandingBalance)
        }
    } else 0.0

    var amountString by remember {
        mutableStateOf(if (defaultPaymentAmount > 0) defaultPaymentAmount.toLong().toString() else "")
    }

    val monthlyRate = loan.annualInterestRate / (12.0 * 100.0)
    val defaultInterest = if (isBulletGold) {
        min(loanSummary.totalRemainingInterest, defaultPaymentAmount)
    } else {
        round(loanSummary.currentOutstandingBalance * monthlyRate * 100.0) / 100.0
    }
    val defaultPrincipal = max(0.0, (amountString.toDoubleOrNull() ?: 0.0) - defaultInterest)

    var principalString by remember {
        mutableStateOf(if (defaultPrincipal > 0) defaultPrincipal.toLong().toString() else "0")
    }
    var interestString by remember {
        mutableStateOf(if (defaultInterest > 0) defaultInterest.toLong().toString() else "0")
    }

    var selectedDateTimestamp by remember { mutableStateOf(System.currentTimeMillis()) }
    var showDatePicker by remember { mutableStateOf(false) }
    var notes by remember { mutableStateOf("") }

    val hasRecommendedCandidates = remember(candidateTransactions) {
        candidateTransactions.any { it.confidence != null }
    }
    var linkMode by remember {
        mutableStateOf(
            when {
                hasRecommendedCandidates -> PaymentLinkMode.LINK_EXISTING
                loan.linkedBankAccountId != null -> PaymentLinkMode.CREATE_NEW
                else -> PaymentLinkMode.LOAN_ONLY
            }
        )
    }
    var selectedCandidateId by remember { mutableStateOf<Long?>(null) }
    var candidateSearchQuery by remember { mutableStateOf("") }

    val currencyFormatter = remember {
        NumberFormat.getCurrencyInstance(Locale("en", "IN")).apply { maximumFractionDigits = 2 }
    }
    val dateFormat = remember { SimpleDateFormat("dd MMM yyyy", Locale.getDefault()) }

    fun updateSplits(total: Double, type: LoanPaymentType) {
        when (type) {
            LoanPaymentType.REGULAR_EMI -> {
                val interest = min(total, round(loanSummary.currentOutstandingBalance * monthlyRate * 100.0) / 100.0)
                val principal = max(0.0, total - interest)
                interestString = interest.toLong().toString()
                principalString = principal.toLong().toString()
            }
            LoanPaymentType.PRE_PAYMENT -> {
                principalString = total.toLong().toString()
                interestString = "0"
            }
            LoanPaymentType.CLOSURE -> {
                val interest = if (isBulletGold) {
                    min(total, loanSummary.totalRemainingInterest)
                } else {
                    min(total, round(loanSummary.currentOutstandingBalance * monthlyRate * 100.0) / 100.0)
                }
                val principal = max(0.0, total - interest)
                interestString = interest.toLong().toString()
                principalString = principal.toLong().toString()
            }
        }
    }

    val filteredCandidates = remember(candidateTransactions, candidateSearchQuery) {
        val q = candidateSearchQuery.trim()
        val list = if (q.isEmpty()) {
            candidateTransactions
        } else {
            candidateTransactions.filter { item ->
                val tx = item.transaction
                tx.description.contains(q, ignoreCase = true) ||
                    (tx.rawDescription?.contains(q, ignoreCase = true) == true) ||
                    (tx.accountLast4?.contains(q, ignoreCase = true) == true) ||
                    tx.amount.toString().contains(q)
            }
        }
        list.take(6)
    }

    val datePickerState = rememberDatePickerState(
        initialSelectedDateMillis = selectedDateTimestamp
    )

    if (showDatePicker) {
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(onClick = {
                    datePickerState.selectedDateMillis?.let {
                        selectedDateTimestamp = it
                    }
                    showDatePicker = false
                }) {
                    Text("OK")
                }
            },
            dismissButton = {
                TextButton(onClick = { showDatePicker = false }) {
                    Text("Cancel")
                }
            }
        ) {
            DatePicker(state = datePickerState)
        }
    }

    val parsedAmount = amountString.toDoubleOrNull() ?: 0.0
    val isConfirmEnabled = parsedAmount > 0.0 && (
        linkMode != PaymentLinkMode.LINK_EXISTING || selectedCandidateId != null
        )

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = "Record Loan Payment",
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = "Loan: ${loan.name}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.SemiBold
                )

                // 3-Way Bank Transaction Link Mode Toggle
                Text(
                    text = "Bank Transaction",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    PaymentLinkMode.entries.forEach { mode ->
                        val isSelected = linkMode == mode
                        Surface(
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .clickable { linkMode = mode }
                                .testTag("payment_link_mode_${mode.name.lowercase()}"),
                            shape = RoundedCornerShape(10.dp),
                            color = if (isSelected) {
                                MaterialTheme.colorScheme.primaryContainer
                            } else {
                                MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f)
                            },
                            border = BorderStroke(
                                width = if (isSelected) 1.5.dp else 1.dp,
                                color = if (isSelected) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
                                }
                            )
                        ) {
                            Column(
                                modifier = Modifier.padding(horizontal = 4.dp, vertical = 6.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.Center
                            ) {
                                val icon = when (mode) {
                                    PaymentLinkMode.LINK_EXISTING -> Icons.Outlined.Link
                                    PaymentLinkMode.CREATE_NEW -> Icons.Outlined.AddCard
                                    PaymentLinkMode.LOAN_ONLY -> Icons.Outlined.ReceiptLong
                                }
                                Icon(
                                    imageVector = icon,
                                    contentDescription = mode.label,
                                    modifier = Modifier.size(16.dp),
                                    tint = if (isSelected) {
                                        MaterialTheme.colorScheme.primary
                                    } else {
                                        MaterialTheme.colorScheme.onSurfaceVariant
                                    }
                                )
                                Text(
                                    text = mode.label,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                    color = if (isSelected) {
                                        MaterialTheme.colorScheme.onPrimaryContainer
                                    } else {
                                        MaterialTheme.colorScheme.onSurfaceVariant
                                    },
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }

                // Mode-specific helper or picker
                AnimatedVisibility(visible = linkMode == PaymentLinkMode.LINK_EXISTING) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = candidateSearchQuery,
                            onValueChange = { candidateSearchQuery = it },
                            placeholder = { Text("Search unlinked debits...") },
                            leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null, modifier = Modifier.size(18.dp)) },
                            trailingIcon = {
                                if (candidateSearchQuery.isNotEmpty()) {
                                    IconButton(onClick = { candidateSearchQuery = "" }) {
                                        Icon(Icons.Outlined.Clear, contentDescription = "Clear search", modifier = Modifier.size(18.dp))
                                    }
                                }
                            },
                            singleLine = true,
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.fillMaxWidth()
                        )

                        if (filteredCandidates.isEmpty()) {
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = "No matching unlinked bank debits found. Switch to Loan Only if waiting for your end-of-month statement.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(10.dp)
                                )
                            }
                        } else {
                            filteredCandidates.forEach { candidate ->
                                val tx = candidate.transaction
                                LoanCandidateRow(
                                    candidate = candidate,
                                    selected = selectedCandidateId == tx.id,
                                    currencyFormatter = currencyFormatter,
                                    dateFormatter = dateFormat,
                                    onClick = {
                                        selectedCandidateId = tx.id
                                        selectedDateTimestamp = tx.dateTimestamp
                                        amountString = if (tx.amount % 1.0 == 0.0) {
                                            tx.amount.toLong().toString()
                                        } else {
                                            tx.amount.toString()
                                        }
                                        updateSplits(tx.amount, paymentType)
                                    }
                                )
                            }
                        }
                    }
                }

                AnimatedVisibility(visible = linkMode == PaymentLinkMode.CREATE_NEW) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = if (loan.bankAccountLast4 != null) {
                                "Adds a new expense in •••• ${loan.bankAccountLast4} and links it to this payment."
                            } else {
                                "Adds a new expense to the account ledger and links it to this payment."
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(10.dp)
                        )
                    }
                }

                AnimatedVisibility(visible = linkMode == PaymentLinkMode.LOAN_ONLY) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "Records only the loan repayment. You can link it to a bank debit later or on your end-of-month statement import.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(10.dp)
                        )
                    }
                }

                // Payment Type Selector
                Text(
                    text = "Payment Type",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    if (isBulletGold) {
                        FilterChip(
                            selected = paymentType == LoanPaymentType.CLOSURE,
                            onClick = {
                                paymentType = LoanPaymentType.CLOSURE
                                amountString = if (defaultPaymentAmount > 0) defaultPaymentAmount.toLong().toString() else ""
                                updateSplits(amountString.toDoubleOrNull() ?: 0.0, LoanPaymentType.CLOSURE)
                            },
                            label = { Text("Full Settlement", style = MaterialTheme.typography.bodySmall) },
                            modifier = Modifier.weight(1f)
                        )
                        FilterChip(
                            selected = paymentType == LoanPaymentType.PRE_PAYMENT,
                            onClick = {
                                paymentType = LoanPaymentType.PRE_PAYMENT
                                updateSplits(amountString.toDoubleOrNull() ?: 0.0, LoanPaymentType.PRE_PAYMENT)
                            },
                            label = { Text("Part Payment", style = MaterialTheme.typography.bodySmall) },
                            modifier = Modifier.weight(1f)
                        )
                    } else {
                        FilterChip(
                            selected = paymentType == LoanPaymentType.REGULAR_EMI,
                            onClick = {
                                paymentType = LoanPaymentType.REGULAR_EMI
                                if (selectedCandidateId == null) {
                                    amountString = if (defaultPaymentAmount > 0) defaultPaymentAmount.toLong().toString() else ""
                                }
                                updateSplits(amountString.toDoubleOrNull() ?: 0.0, LoanPaymentType.REGULAR_EMI)
                            },
                            label = { Text("Regular EMI", style = MaterialTheme.typography.bodySmall) },
                            modifier = Modifier.weight(1f)
                        )
                        FilterChip(
                            selected = paymentType == LoanPaymentType.PRE_PAYMENT,
                            onClick = {
                                paymentType = LoanPaymentType.PRE_PAYMENT
                                updateSplits(amountString.toDoubleOrNull() ?: 0.0, LoanPaymentType.PRE_PAYMENT)
                            },
                            label = { Text("Pre-payment", style = MaterialTheme.typography.bodySmall) },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                // Total Amount
                OutlinedTextField(
                    value = amountString,
                    onValueChange = {
                        amountString = it
                        val total = it.toDoubleOrNull() ?: 0.0
                        updateSplits(total, paymentType)
                    },
                    label = { Text("Payment Amount (₹)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    leadingIcon = { Icon(Icons.Outlined.CurrencyRupee, contentDescription = null) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                // Split Display
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = principalString,
                        onValueChange = { principalString = it },
                        label = { Text("Principal (₹)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = interestString,
                        onValueChange = { interestString = it },
                        label = { Text("Interest (₹)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }

                // Payment Date
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { showDatePicker = true }
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column {
                            Text("Payment Date", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text(dateFormat.format(Date(selectedDateTimestamp)), style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                        }
                        Icon(Icons.Outlined.CalendarToday, contentDescription = "Pick date", tint = MaterialTheme.colorScheme.primary)
                    }
                }

                // Notes
                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    label = { Text("Notes / Reference (Optional)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val amount = amountString.toDoubleOrNull() ?: 0.0
                    if (amount > 0.0) {
                        val principal = principalString.toDoubleOrNull() ?: amount
                        val interest = interestString.toDoubleOrNull() ?: 0.0

                        val payment = LoanPayment(
                            loanId = loan.id,
                            paymentDateTimestamp = selectedDateTimestamp,
                            amount = amount,
                            principalComponent = principal,
                            interestComponent = interest,
                            paymentType = paymentType,
                            linkedTransactionId = if (linkMode == PaymentLinkMode.LINK_EXISTING) selectedCandidateId else null,
                            notes = notes.trim().ifEmpty { null }
                        )
                        onConfirm(
                            payment,
                            linkMode == PaymentLinkMode.CREATE_NEW,
                            loan.linkedBankAccountId,
                            loan.bankAccountLast4
                        )
                    }
                },
                enabled = isConfirmEnabled,
                modifier = Modifier.testTag("record_payment_confirm_button")
            ) {
                Text(
                    if (linkMode == PaymentLinkMode.LINK_EXISTING) "Record & Link" else "Record Payment"
                )
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}
