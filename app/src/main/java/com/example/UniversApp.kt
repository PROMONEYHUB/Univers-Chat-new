package com.example

import android.app.Application
import android.util.Log
import coil.ImageLoader
import coil.ImageLoaderFactory
import coil.disk.DiskCache
import coil.memory.MemoryCache
import com.example.notifications.NotificationHelper
import com.google.firebase.FirebaseApp

/**
 * Custom Application class for Univers Chat.
 * Provides resilient initialization for Firebase, notification channels,
 * Coil image caching, and uncaught exception handling to prevent crash-loops.
 */
class UniversApp : Application(), ImageLoaderFactory {

    override fun onCreate() {
        super.onCreate()

        // Install global crash catcher for debug builds
        CrashCatcher.install(this)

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

    override fun newImageLoader(): ImageLoader {
        return ImageLoader.Builder(this)
            .memoryCache {
                MemoryCache.Builder(this)
                    .maxSizePercent(0.20)
                    .build()
            }
            .diskCache {
                DiskCache.Builder()
                    .directory(cacheDir.resolve("image_cache"))
                    .maxSizeBytes(50L * 1024L * 1024L)
                    .build()
            }
            .respectCacheHeaders(false)
            .crossfade(true)
            .build()
    }
}
