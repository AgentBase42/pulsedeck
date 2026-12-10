package com.pulsedeck.app.ui

import com.pulsedeck.core.timer.DistanceGoalPlanner
import com.pulsedeck.core.timer.DistanceSource
import com.pulsedeck.core.timer.DistanceUnit
import com.pulsedeck.core.timer.Format
import com.pulsedeck.core.timer.Goal
import com.pulsedeck.core.timer.IntervalConfig
import com.pulsedeck.core.timer.PlanBuilder
import com.pulsedeck.core.timer.Segment

/** What a workout card shows: a one-line summary, a strip and a headline figure. */
data class WorkoutPreview(
    val summary: String,
    val headline: String,
    val segments: List<Segment>,
    /** Present for distance goals: "6 rounds + 0:57 final run". */
    val planLine: String?,
    val totalMs: Long,
    val isEstimate: Boolean,
    /** Full rounds (distance goals) or rounds per set times sets. */
    val rounds: Int,
    /** Length of the shortened last interval, if any. */
    val finalMs: Long? = null,
)

/**
 * Builds the preview. A GPS goal can't be planned exactly before the run, so it is estimated with the
 * user's usual speeds and flagged as an estimate.
 */
fun preview(config: IntervalConfig, unit: DistanceUnit, estimateRunKmh: Double, estimateWalkKmh: Double): WorkoutPreview {
    val split = "${Format.duration(config.workSec * 1_000L)} / ${Format.duration(config.restSec * 1_000L)}"
    return when (val goal = config.goal) {
        Goal.Rounds -> {
            val plan = PlanBuilder.build(config)
            val shape = if (config.sets > 1) "${config.sets} sets of ${config.rounds}" else "${config.rounds} rounds"
            WorkoutPreview(
                summary = "$split · $shape",
                headline = Format.duration(plan.totalDurationMs),
                segments = plan.segments,
                planLine = null,
                totalMs = plan.totalDurationMs,
                isEstimate = false,
                rounds = config.rounds * config.sets,
            )
        }
        is Goal.Distance -> {
            val source = goal.source
            val speeds = source as? DistanceSource.Treadmill ?: DistanceSource.Treadmill(estimateRunKmh, estimateWalkKmh)
            val result = runCatching { DistanceGoalPlanner.plan(config, goal.meters, speeds) }.getOrNull()
            val mode = if (source is DistanceSource.Treadmill) "Treadmill" else "Outdoor GPS"
            val total = result?.plan?.totalDurationMs ?: 0L
            WorkoutPreview(
                summary = "$mode · $split" + if (result != null) " · ${if (source is DistanceSource.Gps) "about " else ""}${Format.duration(total)}" else "",
                headline = Format.distance(goal.meters, unit),
                segments = result?.plan?.segments.orEmpty(),
                planLine = result?.let { Format.planSummary(it) },
                totalMs = total,
                isEstimate = source is DistanceSource.Gps,
                rounds = result?.fullRounds ?: 0,
                finalMs = result?.trimmedSegment?.durationMs,
            )
        }
    }
}
