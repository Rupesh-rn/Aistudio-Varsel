package com.varsel.expensetracker.ui

import com.varsel.expensetracker.domain.model.Transaction
import com.varsel.expensetracker.domain.model.TransactionType
import com.varsel.expensetracker.ui.transaction.TransactionSearchMatcher
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TransactionSearchMatcherTest {

    @Test
    fun matchesTransactionNotesCaseInsensitive() {
        val tx = Transaction(
            id = 1L,
            amount = 450.0,
            type = TransactionType.EXPENSE,
            description = "PVR Cinemas",
            category = "Entertainment",
            dateTimestamp = 1700000000000L,
            notes = "Movie and tea with friends"
        )

        assertTrue(TransactionSearchMatcher.matches(tx, "tea"))
        assertTrue(TransactionSearchMatcher.matches(tx, "FRIENDS"))
        assertFalse(TransactionSearchMatcher.matches(tx, "parking"))
    }
}
