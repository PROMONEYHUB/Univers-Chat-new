package com.example.diagnostics

import android.util.Log
import android.view.View
import android.view.Window
import androidx.metrics.performance.JankStats
import androidx.metrics.performance.PerformanceMetricsState

class DebugJankMonitor private constructor(
    private val jankStats: JankStats
) {
    fun setTrackingEnabled(enabled: Boolean) {
        jankStats.isTrackingEnabled = enabled
    }

    companion object {
        fun attach(window: Window): DebugJankMonitor? {
            return runCatching {
                val stats = JankStats.createAndTrack(window) { frameData ->
                    if (frameData.frameDurationUiNanos > 32_000_000L) {
                        val ms = frameData.frameDurationUiNanos / 1_000_000L
                        val screen = frameData.states.firstOrNull { it.key == "screen" }?.value ?: "Unknown"
                        Log.w("JankStats", "JANK: $screen $ms ms")
                    }
                }
                DebugJankMonitor(stats)
            }.getOrNull()
        }

        fun setScreenState(view: View, screenName: String) {
            runCatching {
                PerformanceMetricsState.getHolderForHierarchy(view).state?.putState("screen", screenName)
            }
        }
    }
}
