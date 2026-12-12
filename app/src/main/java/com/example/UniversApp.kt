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

        // Initialize FirebaseApp if not already initialized
        if (FirebaseApp.getApps(this).isEmpty()) {
            val app = try {
                FirebaseApp.initializeApp(this)
            } catch (e: Exception) {
                Log.w("FirebaseInit", "FirebaseApp.initializeApp(this) threw exception, falling back: ${e.message}")
                null
            } ?: FirebaseBootstrap.ensureInitialized(this)

            Log.i("FirebaseInit", "FirebaseApp initialized successfully: ${app.name}")
        } else {
            Log.i("FirebaseInit", "FirebaseApp already initialized: ${FirebaseApp.getInstance().name}")
        }

        // Pre-initialize channels safely in background
        runCatching {
            NotificationHelper.ensureChannels(this)
        }.onFailure { err ->
            Log.w("UniversApp", "Channel pre-initialization warning", err)
        }
    }
}
