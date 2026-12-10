package com.example

import android.app.Application
import android.util.Log
import com.example.notifications.NotificationHelper
import com.google.firebase.FirebaseApp

/**
 * Custom Application class for Univers Chat.
 * Provides resilient initialization for Firebase, notification channels,
 * and uncaught exception handling to prevent crash-loops.
 */
class UniversApp : Application() {

    override fun onCreate() {
        super.onCreate()

        // Configure robust default uncaught exception handler
        val previousHandler = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, throwable ->
            Log.e("UniversApp", "Uncaught exception on thread ${thread.name}: ${throwable.message}", throwable)
            runCatching {
                val prefs = getSharedPreferences("univers_crash_diag", MODE_PRIVATE)
                prefs.edit()
                    .putString("last_fatal_error", throwable.message ?: throwable.javaClass.simpleName)
                    .putString("last_fatal_stack", Log.getStackTraceString(throwable))
                    .putLong("last_fatal_timestamp", System.currentTimeMillis())
                    .apply()
            }
            previousHandler?.uncaughtException(thread, throwable)
        }

        // Initialize Firebase safely
        runCatching {
            if (FirebaseApp.getApps(this).isEmpty()) {
                FirebaseApp.initializeApp(this)
            }
        }.onFailure { err ->
            Log.e("UniversApp", "FirebaseApp initialization failed", err)
        }

        // Pre-initialize channels safely in background
        runCatching {
            NotificationHelper.ensureChannels(this)
        }.onFailure { err ->
            Log.w("UniversApp", "Channel pre-initialization warning", err)
        }
    }
}
