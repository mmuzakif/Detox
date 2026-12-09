package com.ironlock.detox.domain

/**
 * Pure monotonic + reboot-aware countdown calculator.
 * Immune to forward/backward system clock tampering while the device stays booted,
 * and handles device reboots safely.
 */
object TimerMath {

    data class ProgressResult(
        val newAccumulatedElapsedMs: Long,
        val newLastElapsedRealtimeMs: Long,
        val newLastWallClockMs: Long,
        val remainingMs: Long,
        val isExpired: Boolean
    )

    fun computeProgress(
        durationMs: Long,
        accumulatedElapsedMs: Long,
        lastElapsedRealtimeMs: Long,
        lastWallClockMs: Long,
        currentElapsedRealtimeMs: Long,
        currentWallClockMs: Long
    ): ProgressResult {
        val deltaMs = if (currentElapsedRealtimeMs >= lastElapsedRealtimeMs && lastElapsedRealtimeMs >= 0L) {
            // Normal monotonic progression since last tick (cannot be spoofed via system clock)
            currentElapsedRealtimeMs - lastElapsedRealtimeMs
        } else {
            // Device rebooted (elapsedRealtime reset to 0).
            // Time spent booted since reboot is guaranteed real elapsed time.
            val sinceRebootMs = currentElapsedRealtimeMs.coerceAtLeast(0L)
            val wallBootTimeMs = currentWallClockMs - sinceRebootMs
            val offlineGapMs = if (lastWallClockMs > 0L && wallBootTimeMs > lastWallClockMs) {
                wallBootTimeMs - lastWallClockMs
            } else {
                0L
            }
            offlineGapMs + sinceRebootMs
        }

        val safeDeltaMs = deltaMs.coerceAtLeast(0L)
        val updatedAccumulated = (accumulatedElapsedMs + safeDeltaMs).coerceAtMost(durationMs.coerceAtLeast(0L))
        val remaining = (durationMs - updatedAccumulated).coerceAtLeast(0L)

        return ProgressResult(
            newAccumulatedElapsedMs = updatedAccumulated,
            newLastElapsedRealtimeMs = currentElapsedRealtimeMs,
            newLastWallClockMs = currentWallClockMs,
            remainingMs = remaining,
            isExpired = remaining <= 0L
        )
    }

    fun formatRemaining(remainingMs: Long): String {
        val totalSeconds = (remainingMs.coerceAtLeast(0L) + 999L) / 1000L
        val days = totalSeconds / 86_400L
        val hours = (totalSeconds % 86_400L) / 3_600L
        val minutes = (totalSeconds % 3_600L) / 60L
        val seconds = totalSeconds % 60L
        return buildString {
            if (days > 0) append("${days}d ")
            append(String.format("%02d:%02d:%02d", hours, minutes, seconds))
        }
    }
}
