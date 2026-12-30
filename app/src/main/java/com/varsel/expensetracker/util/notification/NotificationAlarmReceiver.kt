package com.varsel.expensetracker.util.notification

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.varsel.expensetracker.util.SafeLog
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject

@AndroidEntryPoint
class NotificationAlarmReceiver : BroadcastReceiver() {

    @Inject
    lateinit var reminderManager: NotificationReminderManager

    override fun onReceive(context: Context, intent: Intent) {
        when (intent.action) {
            Intent.ACTION_BOOT_COMPLETED -> {
                val pendingResult = goAsync()
                try {
                    reminderManager.scheduleDailyAlarm()
                    reminderManager.checkAndTriggerReminders {
                        pendingResult.finish()
                    }
                } catch (e: Exception) {
                    SafeLog.e("NotificationAlarmReceiver", "Failed to handle boot reminders", e)
                    pendingResult.finish()
                }
            }
            NotificationReminderManager.ACTION_CHECK_NOTIFICATIONS -> {
                val pendingResult = goAsync()
                try {
                    reminderManager.checkAndTriggerReminders {
                        pendingResult.finish()
                    }
                } catch (e: Exception) {
                    SafeLog.e("NotificationAlarmReceiver", "Failed to handle scheduled reminders", e)
                    pendingResult.finish()
                }
            }
        }
    }
}
