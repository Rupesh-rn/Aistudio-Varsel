package com.varsel.expensetracker.ui.loan.detail

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.varsel.expensetracker.domain.engine.LoanAmortizationEngine
import com.varsel.expensetracker.domain.engine.LoanCandidateTransaction
import com.varsel.expensetracker.domain.engine.LoanPaymentMatcherEngine
import com.varsel.expensetracker.domain.model.Transaction
import com.varsel.expensetracker.domain.model.loan.LoanPayment
import com.varsel.expensetracker.domain.model.loan.PrepaymentReductionType
import com.varsel.expensetracker.domain.repository.LoanRepository
import com.varsel.expensetracker.domain.repository.TransactionRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class LoanDetailViewModel @Inject constructor(
    private val loanRepository: LoanRepository,
    private val transactionRepository: TransactionRepository,
    private val loanPaymentMatcherEngine: LoanPaymentMatcherEngine,
    val amortizationEngine: LoanAmortizationEngine,
    savedStateHandle: SavedStateHandle
) : ViewModel() {

    private val loanId: Long = when (val raw = savedStateHandle.get<Any>("loanId")) {
        is Long -> raw
        is String -> raw.toLongOrNull() ?: 0L
        is Number -> raw.toLong()
        else -> 0L
    }

    private val _uiState = MutableStateFlow(LoanDetailUiState())
    val uiState: StateFlow<LoanDetailUiState> = _uiState.asStateFlow()

    private var cachedTransactions: List<Transaction> = emptyList()
    private var cachedAllLinkedTxIds: Set<Long> = emptySet()

    init {
        if (loanId > 0L) {
            loadLoanDetails(loanId)
        }
    }

    fun setLoanId(id: Long) {
        if (id > 0L) {
            loadLoanDetails(id)
        }
    }

    private fun loadLoanDetails(id: Long) {
        viewModelScope.launch {
            combine(
                loanRepository.getLoanSummary(id),
                loanRepository.getPaymentsForLoan(id),
                transactionRepository.getAllTransactions(),
                loanRepository.getAllLoansSummary()
            ) { summary, payments, transactions, allLoanSummaries ->
                Quadruple(summary, payments, transactions, allLoanSummaries)
            }.collect { (summary, payments, transactions, _) ->
                val allPayments = loanRepository.getAllPaymentsSync()
                val alreadyLinkedTxIds = allPayments.mapNotNull { it.linkedTransactionId }.toSet()
                cachedTransactions = transactions
                cachedAllLinkedTxIds = alreadyLinkedTxIds

                val linkedById = transactions
                    .filter { it.id in payments.mapNotNull { p -> p.linkedTransactionId }.toSet() }
                    .associateBy { it.id }

                val candidates = if (summary != null) {
                    loanPaymentMatcherEngine.rankCandidateTransactions(
                        loan = summary.loan,
                        transactions = transactions,
                        alreadyLinkedTxIds = alreadyLinkedTxIds
                    )
                } else {
                    emptyList()
                }

                val schedule = loanRepository.getAmortizationSchedule(id)
                _uiState.value = _uiState.value.copy(
                    loanSummary = summary,
                    payments = payments,
                    amortizationSchedule = schedule,
                    candidateTransactions = candidates,
                    linkedTransactionsById = linkedById,
                    isLoading = false
                )
            }
        }
    }

    fun getCandidatesForPayment(payment: LoanPayment): List<LoanCandidateTransaction> {
        val loan = _uiState.value.loanSummary?.loan ?: return emptyList()
        val excludingIds = if (payment.linkedTransactionId != null) {
            cachedAllLinkedTxIds - payment.linkedTransactionId
        } else {
            cachedAllLinkedTxIds
        }
        return loanPaymentMatcherEngine.rankCandidateTransactions(
            loan = loan,
            transactions = cachedTransactions,
            alreadyLinkedTxIds = excludingIds,
            targetAmount = payment.amount,
            targetDateTimestamp = payment.paymentDateTimestamp
        )
    }

    fun selectTab(tab: LoanDetailTab) {
        _uiState.value = _uiState.value.copy(selectedTab = tab)
    }

    fun clearStatusMessage() {
        _uiState.value = _uiState.value.copy(statusMessage = null)
    }

    fun recordPayment(
        payment: LoanPayment,
        createBankTransaction: Boolean,
        bankAccountId: String?,
        bankAccountLast4: String?,
        onSuccess: () -> Unit
    ) {
        viewModelScope.launch {
            val previousKeywords = _uiState.value.loanSummary?.loan?.matchKeywords
            loanRepository.insertPayment(
                payment = payment,
                createBankTransaction = createBankTransaction,
                bankAccountId = bankAccountId,
                bankAccountLast4 = bankAccountLast4
            )
            val currentId = _uiState.value.loanSummary?.loan?.id ?: loanId
            val updatedSchedule = loanRepository.getAmortizationSchedule(currentId)
            val updatedLoan = loanRepository.getLoanByIdSync(currentId)
            val message = when {
                payment.linkedTransactionId != null && !createBankTransaction -> {
                    val prevSet = loanPaymentMatcherEngine.parseKeywords(previousKeywords).toSet()
                    val newSet = loanPaymentMatcherEngine.parseKeywords(updatedLoan?.matchKeywords).toSet()
                    val learned = (newSet - prevSet).toList()
                    if (learned.isNotEmpty()) {
                        "Payment linked • Learned keyword: ${learned.joinToString(", ")}"
                    } else {
                        "Payment linked to bank transaction"
                    }
                }
                createBankTransaction -> "Payment recorded and expense added to ledger"
                else -> "Payment recorded (loan only)"
            }
            _uiState.value = _uiState.value.copy(
                amortizationSchedule = updatedSchedule,
                statusMessage = message
            )
            onSuccess()
        }
    }

    fun linkPaymentToTransaction(paymentId: Long, transactionId: Long) {
        viewModelScope.launch {
            val learned = loanRepository.linkTransactionToPayment(
                paymentId = paymentId,
                transactionId = transactionId,
                learnKeywords = true
            )
            val message = if (learned.isNotEmpty()) {
                "Linked • Learned keyword: ${learned.joinToString(", ")}"
            } else {
                "Transaction linked to payment"
            }
            _uiState.value = _uiState.value.copy(statusMessage = message)
        }
    }

    fun unlinkPaymentTransaction(paymentId: Long) {
        viewModelScope.launch {
            loanRepository.unlinkTransactionFromPayment(paymentId)
            _uiState.value = _uiState.value.copy(statusMessage = "Transaction unlinked from payment")
        }
    }

    fun deletePayment(paymentId: Long) {
        viewModelScope.launch {
            loanRepository.deletePayment(paymentId)
            val currentId = _uiState.value.loanSummary?.loan?.id ?: loanId
            val updatedSchedule = loanRepository.getAmortizationSchedule(currentId)
            _uiState.value = _uiState.value.copy(amortizationSchedule = updatedSchedule)
        }
    }

    fun deleteLoan(onDeleted: () -> Unit) {
        val currentId = _uiState.value.loanSummary?.loan?.id ?: loanId
        viewModelScope.launch {
            loanRepository.deleteLoan(currentId)
            onDeleted()
        }
    }

    fun runPrepaymentSimulation(
        extraLumpSum: Double,
        extraMonthly: Double,
        reductionType: PrepaymentReductionType
    ) {
        val currentId = _uiState.value.loanSummary?.loan?.id ?: loanId
        viewModelScope.launch {
            val result = loanRepository.simulatePrepayment(
                loanId = currentId,
                extraLumpSum = extraLumpSum,
                extraMonthly = extraMonthly,
                reductionType = reductionType
            )
            _uiState.value = _uiState.value.copy(simulationResult = result)
        }
    }

    fun updateFloatingRate(
        newAnnualRate: Double,
        newBenchmarkRate: Double?,
        newSpreadRate: Double?,
        recalculateEmi: Boolean,
        onSuccess: () -> Unit
    ) {
        val currentId = _uiState.value.loanSummary?.loan?.id ?: loanId
        viewModelScope.launch {
            loanRepository.updateFloatingRate(
                loanId = currentId,
                newAnnualRate = newAnnualRate,
                newBenchmarkRate = newBenchmarkRate,
                newSpreadRate = newSpreadRate,
                recalculateEmi = recalculateEmi
            )
            val updatedSchedule = loanRepository.getAmortizationSchedule(currentId)
            _uiState.value = _uiState.value.copy(amortizationSchedule = updatedSchedule)
            onSuccess()
        }
    }

    private data class Quadruple<A, B, C, D>(
        val first: A,
        val second: B,
        val third: C,
        val fourth: D
    )
}
