package com.pulsedeck.core.timer

import kotlin.math.ceil
import kotlin.math.roundToLong

enum class DistanceUnit(val meters: Double, val label: String) {
    KILOMETERS(1_000.0, "km"),
    MILES(1_609.344, "mi"),
}

object Format {
    /**
     * Countdown clock, rounded up so "0:01" shows until the very end and "0:00" never shows mid-segment.
     * 65_000 -> "1:05", 3_725_000 -> "1:02:05".
     */
    fun countdown(ms: Long): String = clock(ceil(ms.coerceAtLeast(0) / 1_000.0).toLong())

    /** Elapsed or planned time, rounded to the nearest second. */
    fun duration(ms: Long): String = clock((ms.coerceAtLeast(0) / 1_000.0).roundToLong())

    fun clock(totalSeconds: Long): String {
        val h = totalSeconds / 3_600
        val m = (totalSeconds % 3_600) / 60
        val s = totalSeconds % 60
        return if (h > 0) "%d:%02d:%02d".format(h, m, s) else "%d:%02d".format(m, s)
    }

    fun distance(meters: Double, unit: DistanceUnit): String = "%.2f %s".format(meters / unit.meters, unit.label)

    /** A short plan summary such as "6 rounds + 0:57 final run". */
    fun planSummary(result: DistanceGoalPlanner.Result): String {
        val rounds = "${result.fullRounds} ${if (result.fullRounds == 1) "round" else "rounds"}"
        val trimmed = result.trimmedSegment ?: return rounds
        val what = if (trimmed.type == PhaseType.WORK) "final run" else "final walk"
        return "$rounds + ${duration(trimmed.durationMs)} $what"
    }
}
