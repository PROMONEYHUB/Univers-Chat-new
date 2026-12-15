package com.example.diagnostics

import android.view.View
import android.view.Window

class DebugJankMonitor private constructor() {
    fun setTrackingEnabled(enabled: Boolean) = Unit

    companion object {
        fun attach(window: Window): DebugJankMonitor? = null

        fun setScreenState(view: View, screenName: String) = Unit
    }
}
