package com.example

import android.app.Application
import android.os.StrictMode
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

        // Enable StrictMode in debug builds after bootstrap to catch disk/network I/O on Main thread
        if (BuildConfig.DEBUG) {
            StrictMode.setThreadPolicy(
                StrictMode.ThreadPolicy.Builder()
                    .detectDiskReads()
                    .detectDiskWrites()
                    .detectNetwork()
                    .penaltyLog()
                    .build()
            )
            StrictMode.setVmPolicy(
                StrictMode.VmPolicy.Builder()
                    .detectLeakedClosableObjects()
                    .detectActivityLeaks()
                    .penaltyLog()
                    .build()
            )
        }
    }

    override fun newImageLoader(): ImageLoader {
        return ImageLoader.Builder(this)
            .components {
                if (android.os.Build.VERSION.SDK_INT >= 28) {
                    add(coil.decode.ImageDecoderDecoder.Factory())
                } else {
                    add(coil.decode.GifDecoder.Factory())
                }
            }
            .memoryCache {
                MemoryCache.Builder(this)
                    .maxSizePercent(0.15)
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
