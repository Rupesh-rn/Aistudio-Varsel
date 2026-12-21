package com.varsel.expensetracker.ui.import_statement

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.varsel.expensetracker.domain.engine.LoanMatchConfidence
import com.varsel.expensetracker.domain.engine.LoanTransactionMatch
import com.varsel.expensetracker.domain.model.Transaction

class SelectableTransaction(

    val transaction: Transaction,

    selected: Boolean = true,

    val isDuplicate: Boolean = false,

    val matchedRecurringItem: com.varsel.expensetracker.domain.engine.RecurringMatchResult? = null,

    val matchedLoan: LoanTransactionMatch? = null,

    linkLoanMatch: Boolean = matchedLoan?.confidence == LoanMatchConfidence.HIGH

) {

    var selected by mutableStateOf(selected)

    var linkLoanMatch by mutableStateOf(linkLoanMatch)

}
