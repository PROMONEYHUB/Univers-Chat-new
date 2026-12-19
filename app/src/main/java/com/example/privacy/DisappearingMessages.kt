package com.example.privacy

/**
 * Supported per-chat disappearing message durations.
 */
enum class DisappearingOption(
    val durationMs: Long,
    val label: String,
    val shortBadge: String
) {
    OFF(0L, "Off", ""),
    DAY_1(86_400_000L, "24 hours", "24h"),
    DAY_7(604_800_000L, "7 days", "7d"),
    DAY_90(7_776_000_000L, "90 days", "90d");

    companion object {
        fun fromDurationMs(durationMs: Long?): DisappearingOption {
            val safe = durationMs ?: 0L
            return entries.firstOrNull { it.durationMs == safe } ?: OFF
        }

        fun isValidDuration(durationMs: Long?): Boolean {
            if (durationMs == null) return true
            return entries.any { it.durationMs == durationMs }
        }
    }
}

fun computeExpiresAtMillis(nowMs: Long, durationMs: Long?): Long? {
    val safe = durationMs ?: 0L
    if (safe <= 0L) return null
    return nowMs + safe
}

fun isMessageExpired(expiresAtMs: Long?, nowMs: Long): Boolean {
    return expiresAtMs != null && expiresAtMs > 0L && expiresAtMs <= nowMs
}

fun formatDisappearingLabel(durationMs: Long?): String =
    DisappearingOption.fromDurationMs(durationMs).label
