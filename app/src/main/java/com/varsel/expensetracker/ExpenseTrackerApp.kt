package com.varsel.expensetracker

import android.app.Application
import android.content.Intent
import com.tom_roush.pdfbox.android.PDFBoxResourceLoader
import dagger.hilt.android.HiltAndroidApp

@HiltAndroidApp
class ExpenseTrackerApp : Application() {
    override fun onCreate() {
        super.onCreate()
        
        // Initialize PDFBox-Android resource loader for direct PDF text extraction
        try {
            PDFBoxResourceLoader.init(this)
        } catch (e: Exception) {
            e.printStackTrace()
        }
        
        // CRITICAL: Explicitly load the native SQLCipher library to prevent UnsatisfiedLinkError
        try {
            System.loadLibrary("sqlcipher")
        } catch (e: UnsatisfiedLinkError) {
            e.printStackTrace()
        }

        // Intercepts remaining Java fatal crashes and displays them visually
        val defaultHandler = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, throwable ->
            try {
                val (errorTitle, errorSummary) = classifyStartupError(throwable)
                val intent = Intent(applicationContext, CrashActivity::class.java).apply {
                    putExtra(CrashActivity.EXTRA_ERROR_TITLE, errorTitle)
                    putExtra(CrashActivity.EXTRA_ERROR_MESSAGE, errorSummary)
                    putExtra(CrashActivity.EXTRA_STACK_TRACE, throwable.stackTraceToString())
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
                }
                applicationContext.startActivity(intent)
                System.exit(2)
            } catch (e: Exception) {
                defaultHandler?.uncaughtException(thread, throwable)
            }
        }
    }

    private fun classifyStartupError(throwable: Throwable): Pair<String, String?> {
        var current: Throwable? = throwable
        var depth = 0
        while (current != null && depth < 12) {
            if (current is com.varsel.expensetracker.security.DatabaseKeyException) {
                return "Database Key Locked — Data Preserved" to (
                    current.message
                        ?: "Unable to unlock the existing database encryption key. Your data and key were preserved and NOT erased."
                )
            }
            val msg = current.message.orEmpty()
            if (msg.contains("cannot downgrade", ignoreCase = true) ||
                msg.contains("A migration from", ignoreCase = true) ||
                msg.contains("Migration didn't properly handle", ignoreCase = true)
            ) {
                return "Database Update Blocked — Data Preserved" to (
                    "This app version cannot open your existing database schema safely. " +
                        "To protect your records, the database was NOT erased. Please install the latest compatible release APK."
                )
            }
            current = current.cause
            depth++
        }
        return "App Crashed (Fatal Exception)" to null
    }
}
