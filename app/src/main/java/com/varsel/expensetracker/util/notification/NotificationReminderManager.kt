package com.varsel.expensetracker.util.notification

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import com.varsel.expensetracker.data.local.dao.StatementSnapshotDao
import com.varsel.expensetracker.data.preference.NotificationPreferencesRepository
import com.varsel.expensetracker.domain.model.loan.LoanStatus
import com.varsel.expensetracker.domain.repository.LoanRepository
import com.varsel.expensetracker.util.SafeLog
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.temporal.ChronoUnit
import java.util.Calendar
import java.util.Locale
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class NotificationReminderManager @Inject constructor(
    @ApplicationContext private val context: Context,
    private val notificationPreferencesRepository: NotificationPreferencesRepository,
    private val loanRepository: LoanRepository,
    private val statementSnapshotDao: StatementSnapshotDao
) {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    fun checkAndTriggerReminders(onComplete: (() -> Unit)? = null) {
        scope.launch {
            try {
                val config = notificationPreferencesRepository.notificationConfig.first()

                // Check 1: Monthly Statement Upload Reminder
                if (config.statementReminderEnabled) {
                    checkStatementReminder(config.lastStatementReminderMonth)
                }

                // Check 2: Loan EMI Due Date Reminder
                if (config.emiReminderEnabled) {
                    checkEmiReminders(
                        reminderDaysBefore = config.emiReminderDaysBefore,
                        notifiedKeys = config.notifiedEmiKeys
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                SafeLog.e("NotificationReminder", "Failed to check reminders", e)
            } finally {
                onComplete?.invoke()
            }
        }
    }

    data class MultiBankStatus(
        val totalTrackedAccounts: Int,
        val hasAnyUploadedThisMonth: Boolean,
        val pendingBankNames: List<String>
    )

    suspend fun getMultiBankStatementStatus(): MultiBankStatus {
        val startOfMonthTimestamp = Calendar.getInstance().apply {
            set(Calendar.DAY_OF_MONTH, 1)
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis

        val snapshots = statementSnapshotDao.getAllSnapshots()
        return evaluateMultiBankStatus(snapshots, startOfMonthTimestamp)
    }

    private suspend fun checkStatementReminder(lastNotifiedMonth: String) {
        val calendar = Calendar.getInstance()
        val dayOfMonth = calendar.get(Calendar.DAY_OF_MONTH)
        val currentYearMonth = String.format(
            Locale.US,
            "%04d-%02d",
            calendar.get(Calendar.YEAR),
            calendar.get(Calendar.MONTH) + 1
        )

        // Notify during the start of the month (Days 1 to 7) if not already notified this month
        if (dayOfMonth in 1..7 && lastNotifiedMonth != currentYearMonth) {
            val status = getMultiBankStatementStatus()

            when {
                // If user has no tracked accounts yet OR none of the bank statements have been uploaded this month:
                // Give generic reminder ("If none of the bank statement uploaded, give generic")
                status.totalTrackedAccounts == 0 || !status.hasAnyUploadedThisMonth -> {
                    NotificationHelper.showStatementUploadNotification(
                        context = context,
                        pendingBanks = emptyList(),
                        isTest = false
                    )
                    notificationPreferencesRepository.recordStatementReminderNotified(currentYearMonth)
                }
                // If at least one statement has been uploaded, but one or more are still pending:
                // List the specific pending banks ("if any one or more pending, list those specific bank in remainder")
                status.pendingBankNames.isNotEmpty() -> {
                    NotificationHelper.showStatementUploadNotification(
                        context = context,
                        pendingBanks = status.pendingBankNames,
                        isTest = false
                    )
                    notificationPreferencesRepository.recordStatementReminderNotified(currentYearMonth)
                }
                // All known bank statements have already been uploaded for this month!
                else -> {
                    // All up to date, record notified so we don't bother the user with reminders
                    notificationPreferencesRepository.recordStatementReminderNotified(currentYearMonth)
                }
            }
        }
    }

    private suspend fun checkEmiReminders(
        reminderDaysBefore: Int,
        notifiedKeys: Set<String>
    ) {
        val loanSummaries = loanRepository.getAllLoansSummary().first()
        val activeLoans = loanSummaries.filter { it.loan.status == LoanStatus.ACTIVE }

        val zone = ZoneId.systemDefault()
        val today = LocalDate.now(zone)

        for (summary in activeLoans) {
            val dueTimestamp = summary.nextEmiDueDateTimestamp ?: continue
            val dueDate = Instant.ofEpochMilli(dueTimestamp).atZone(zone).toLocalDate()
            val daysRemaining = ChronoUnit.DAYS.between(today, dueDate).toInt()

            if (daysRemaining in 0..reminderDaysBefore) {
                val cycleKey = "loan_${summary.loan.id}_$dueTimestamp"
                if (!notifiedKeys.contains(cycleKey)) {
                    NotificationHelper.showEmiDueNotification(
                        context = context,
                        loanId = summary.loan.id,
                        loanName = summary.loan.name,
                        emiAmount = summary.nextEmiAmount,
                        dueDateTimestamp = dueTimestamp,
                        daysRemaining = daysRemaining,
                        isTest = false
                    )
                    notificationPreferencesRepository.recordEmiReminderNotified(cycleKey)
                }
            }
        }
    }

    fun scheduleDailyAlarm() {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        val intent = Intent(context, NotificationAlarmReceiver::class.java).apply {
            action = ACTION_CHECK_NOTIFICATIONS
        }

        val pendingIntent = PendingIntent.getBroadcast(
            context,
            ALARM_REQUEST_CODE,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        // Schedule at 9:00 AM every morning
        val alarmCalendar = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, 9)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
            // If 9 AM has already passed today, schedule for tomorrow
            if (timeInMillis <= System.currentTimeMillis()) {
                add(Calendar.DAY_OF_YEAR, 1)
            }
        }

        alarmManager.setInexactRepeating(
            AlarmManager.RTC_WAKEUP,
            alarmCalendar.timeInMillis,
            AlarmManager.INTERVAL_DAY,
            pendingIntent
        )
    }

    suspend fun triggerTestStatementNotification(forcePendingSample: Boolean = false) {
        val status = getMultiBankStatementStatus()
        val pending = when {
            forcePendingSample -> listOf("HDFC Bank (••4321)", "State Bank of India (••7890)")
            status.hasAnyUploadedThisMonth && status.pendingBankNames.isNotEmpty() -> status.pendingBankNames
            status.totalTrackedAccounts > 1 && status.pendingBankNames.isNotEmpty() -> status.pendingBankNames
            else -> emptyList()
        }
        NotificationHelper.showStatementUploadNotification(
            context = context,
            pendingBanks = pending,
            isTest = true
        )
    }

    suspend fun triggerTestEmiNotification() {
        val loanSummaries = loanRepository.getAllLoansSummary().first()
        val firstActive = loanSummaries.firstOrNull { it.loan.status == LoanStatus.ACTIVE }

        val dueTimestamp = firstActive?.nextEmiDueDateTimestamp
        if (firstActive != null && dueTimestamp != null) {
            NotificationHelper.showEmiDueNotification(
                context = context,
                loanId = firstActive.loan.id,
                loanName = firstActive.loan.name,
                emiAmount = firstActive.nextEmiAmount,
                dueDateTimestamp = dueTimestamp,
                daysRemaining = 2,
                isTest = true
            )
        } else {
            // Provide representative sample loan notification for testing
            val sampleDueTimestamp = System.currentTimeMillis() + (2 * 24 * 60 * 60 * 1000L)
            NotificationHelper.showEmiDueNotification(
                context = context,
                loanId = 999L,
                loanName = "Home Loan (HDFC)",
                emiAmount = 24500.0,
                dueDateTimestamp = sampleDueTimestamp,
                daysRemaining = 2,
                isTest = true
            )
        }
    }

    companion object {
        const val ACTION_CHECK_NOTIFICATIONS = "com.varsel.expensetracker.ACTION_CHECK_NOTIFICATIONS"
        const val ALARM_REQUEST_CODE = 4001

        fun evaluateMultiBankStatus(
            snapshots: List<com.varsel.expensetracker.data.local.entity.StatementSnapshotEntity>,
            startOfMonthTimestamp: Long
        ): MultiBankStatus {
            if (snapshots.isEmpty()) {
                return MultiBankStatus(
                    totalTrackedAccounts = 0,
                    hasAnyUploadedThisMonth = false,
                    pendingBankNames = emptyList()
                )
            }

            // Group snapshots to find each distinct historical bank account
            val accounts = snapshots
                .filter { !it.bankName.isNullOrBlank() || !it.accountLast4.isNullOrBlank() }
                .groupBy { it.accountId ?: "${it.bankName}_${it.accountLast4}" }
                .map { (key, list) ->
                    val latest = list.maxByOrNull { it.importedAt } ?: list.first()
                    val bank = latest.bankName?.takeIf { it.isNotBlank() && it != "Bank Statement" } ?: "Bank"
                    val last4 = latest.accountLast4
                    val isUploadedThisMonth = list.any { it.importedAt >= startOfMonthTimestamp }
                    val displayName = if (!last4.isNullOrBlank()) "$bank (••$last4)" else bank
                    Triple(key, displayName, isUploadedThisMonth)
                }

            val hasAnyUploaded = accounts.any { it.third }
            val pendingList = accounts.filter { !it.third }.map { it.second }

            return MultiBankStatus(
                totalTrackedAccounts = accounts.size,
                hasAnyUploadedThisMonth = hasAnyUploaded,
                pendingBankNames = pendingList
            )
        }
    }
}
