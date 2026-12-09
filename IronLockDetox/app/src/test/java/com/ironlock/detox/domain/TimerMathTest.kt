package com.ironlock.detox.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TimerMathTest {

    @Test
    fun monotonicElapsedAdvancesEvenIfWallClockJumpsForward() {
        val result = TimerMath.computeProgress(
            durationMs = 3_600_000L, // 1 hour
            accumulatedElapsedMs = 0L,
            lastElapsedRealtimeMs = 10_000L,
            lastWallClockMs = 1_700_000_000_000L,
            currentElapsedRealtimeMs = 70_000L, // only 60s actually elapsed
            currentWallClockMs = 1_700_099_999_000L // someone jumped clock forward by ~100k sec
        )

        assertEquals(60_000L, result.newAccumulatedElapsedMs)
        assertEquals(3_540_000L, result.remainingMs)
        assertFalse(result.isExpired)
    }

    @Test
    fun rebootPreservesElapsedAndCreditsValidOfflineTime() {
        val result = TimerMath.computeProgress(
            durationMs = 3_600_000L,
            accumulatedElapsedMs = 600_000L, // 10 min already done
            lastElapsedRealtimeMs = 500_000L,
            lastWallClockMs = 1_000_000L,
            currentElapsedRealtimeMs = 30_000L, // rebooted 30s ago
            currentWallClockMs = 1_330_000L // 300s offline + 30s uptime
        )

        assertEquals(930_000L, result.newAccumulatedElapsedMs)
        assertEquals(2_670_000L, result.remainingMs)
        assertFalse(result.isExpired)
    }

    @Test
    fun backwardWallClockDuringRebootDoesNotSubtractOrCrash() {
        val result = TimerMath.computeProgress(
            durationMs = 3_600_000L,
            accumulatedElapsedMs = 600_000L,
            lastElapsedRealtimeMs = 500_000L,
            lastWallClockMs = 2_000_000L,
            currentElapsedRealtimeMs = 45_000L,
            currentWallClockMs = 1_000_000L // clock jumped backward
        )

        assertEquals(645_000L, result.newAccumulatedElapsedMs)
        assertFalse(result.isExpired)
    }

    @Test
    fun expiresCleanlyWhenDurationReached() {
        val result = TimerMath.computeProgress(
            durationMs = 60_000L,
            accumulatedElapsedMs = 50_000L,
            lastElapsedRealtimeMs = 10_000L,
            lastWallClockMs = 1_000_000L,
            currentElapsedRealtimeMs = 25_000L,
            currentWallClockMs = 1_015_000L
        )

        assertEquals(60_000L, result.newAccumulatedElapsedMs)
        assertEquals(0L, result.remainingMs)
        assertTrue(result.isExpired)
    }

    @Test
    fun formatRemainingShowsDaysHoursMinutesSeconds() {
        assertEquals("00:01:05", TimerMath.formatRemaining(65_000L))
        assertEquals("2d 03:04:05", TimerMath.formatRemaining(((2 * 86400) + (3 * 3600) + (4 * 60) + 5) * 1000L))
    }
}
