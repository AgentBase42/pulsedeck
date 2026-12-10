package com.pulsedeck.core.timer

import kotlin.math.ceil
import kotlin.math.max

enum class TimerStatus { IDLE, RUNNING, PAUSED, FINISHED }

/** Things the UI or service should react to (sounds, haptics, speech, notification updates). */
sealed interface TimerEvent {
    data class SegmentStarted(val index: Int, val segment: Segment, val next: Segment?) : TimerEvent
    /** Fired at 3, 2 and 1 seconds before a segment ends. */
    data class Countdown(val secondsLeft: Int, val segment: Segment) : TimerEvent
    data class RoundAdded(val round: Int) : TimerEvent
    data object GoalReached : TimerEvent
    data object Finished : TimerEvent
}

data class TimerSnapshot(
    val status: TimerStatus,
    val segmentIndex: Int,
    val segment: Segment?,
    val next: Segment?,
    val segmentElapsedMs: Long,
    val segmentRemainingMs: Long,
    val elapsedMs: Long,
    /** Planned total. For a GPS goal this grows as rounds are added. */
    val plannedTotalMs: Long,
    val distanceMeters: Double?,
    val goalMeters: Double?,
    /** Best estimate of how many rounds the workout will have in total. */
    val projectedRounds: Int,
    val segments: List<Segment>,
) {
    val segmentProgress: Float
        get() = segment?.let { (segmentElapsedMs.toFloat() / it.durationMs).coerceIn(0f, 1f) } ?: 0f

    val goalProgress: Float?
        get() = if (distanceMeters != null && goalMeters != null) (distanceMeters / goalMeters).toFloat().coerceIn(0f, 1f) else null
}

/**
 * A pure, clock-agnostic interval timer. Callers pass the current monotonic time on every call, which
 * keeps it testable and lets the service recover correctly after the device sleeps: one late tick
 * advances through every segment that elapsed in the meantime.
 *
 * Not thread-safe: drive it from a single coroutine.
 */
class TimerEngine(plan: WorkoutPlan) {

    private val config = plan.config
    private val segments = plan.segments.toMutableList()
    private val goal = config.goal as? Goal.Distance
    private val treadmill = goal?.source as? DistanceSource.Treadmill
    private val gpsGoal = goal != null && goal.source == DistanceSource.Gps

    var status: TimerStatus = TimerStatus.IDLE
        private set

    private var index = 0
    private var activeBeforePauseMs = 0L
    private var resumedAtMs = 0L
    private var segmentStartActiveMs = 0L
    private var lastCountdownSecond = Int.MAX_VALUE

    // Distance bookkeeping.
    private var completedTreadmillMeters = 0.0
    private var gpsMeters = 0.0
    private var lastGpsMeters: Double? = null
    private var lastSampleActiveMs = 0L
    private val metersByType = mutableMapOf<PhaseType, Double>()
    private val msByType = mutableMapOf<PhaseType, Long>()
    private var goalReached = false

    fun start(nowMs: Long): List<TimerEvent> {
        check(status == TimerStatus.IDLE) { "Already started" }
        if (segments.isEmpty()) {
            status = TimerStatus.FINISHED
            return listOf(TimerEvent.Finished)
        }
        status = TimerStatus.RUNNING
        resumedAtMs = nowMs
        return listOf(startedEvent())
    }

    fun pause(nowMs: Long) {
        if (status != TimerStatus.RUNNING) return
        activeBeforePauseMs = activeMs(nowMs)
        status = TimerStatus.PAUSED
    }

    fun resume(nowMs: Long) {
        if (status != TimerStatus.PAUSED) return
        resumedAtMs = nowMs
        status = TimerStatus.RUNNING
    }

    /** Ends the current segment now and moves to the next. */
    fun skip(nowMs: Long): List<TimerEvent> {
        if (status != TimerStatus.RUNNING && status != TimerStatus.PAUSED) return emptyList()
        val active = activeMs(nowMs)
        return advance(active)
    }

    /**
     * Advances the clock. [gpsDistanceMeters] is the cumulative distance from the location tracker and is
     * only used for a GPS distance goal.
     */
    fun tick(nowMs: Long, gpsDistanceMeters: Double? = null): List<TimerEvent> {
        if (status != TimerStatus.RUNNING) return emptyList()
        val events = mutableListOf<TimerEvent>()
        val active = activeMs(nowMs)

        if (gpsGoal && gpsDistanceMeters != null) recordGps(gpsDistanceMeters, active)

        // Catch up through every segment that ended since the last tick.
        while (status == TimerStatus.RUNNING) {
            val segment = segments[index]
            val elapsed = active - segmentStartActiveMs
            if (elapsed < segment.durationMs) break
            events += advance(segmentStartActiveMs + segment.durationMs)
        }
        if (status != TimerStatus.RUNNING) return events

        if (gpsGoal && !goalReached && gpsMeters >= goal!!.meters && segments[index].type.isMainBlock) {
            goalReached = true
            events += TimerEvent.GoalReached
            events += jumpToCooldown(active)
            if (status != TimerStatus.RUNNING) return events
        }

        val remainingMs = segments[index].durationMs - (active - segmentStartActiveMs)
        val secondsLeft = ceil(remainingMs / 1_000.0).toInt()
        if (secondsLeft in 1..3 && secondsLeft < lastCountdownSecond) {
            lastCountdownSecond = secondsLeft
            events += TimerEvent.Countdown(secondsLeft, segments[index])
        }
        return events
    }

    fun snapshot(nowMs: Long): TimerSnapshot {
        val active = if (status == TimerStatus.IDLE) 0L else activeMs(nowMs)
        val segment = segments.getOrNull(index)?.takeIf { status != TimerStatus.FINISHED }
        val segElapsed = if (segment == null) 0L else (active - segmentStartActiveMs).coerceIn(0L, segment.durationMs)
        return TimerSnapshot(
            status = status,
            segmentIndex = index,
            segment = segment,
            next = if (segment == null) null else segments.getOrNull(index + 1),
            segmentElapsedMs = segElapsed,
            segmentRemainingMs = if (segment == null) 0L else segment.durationMs - segElapsed,
            elapsedMs = active,
            plannedTotalMs = max(segments.sumOf { it.durationMs }, active),
            distanceMeters = currentDistance(active),
            goalMeters = goal?.meters,
            projectedRounds = projectedRounds(),
            segments = segments.toList(),
        )
    }

    // --- internals ---

    private fun activeMs(nowMs: Long): Long =
        if (status == TimerStatus.RUNNING) activeBeforePauseMs + (nowMs - resumedAtMs) else activeBeforePauseMs

    private fun startedEvent() = TimerEvent.SegmentStarted(index, segments[index], segments.getOrNull(index + 1))

    /** Moves to the next segment as if the current one ended at [endActiveMs]. */
    private fun advance(endActiveMs: Long): List<TimerEvent> {
        val events = mutableListOf<TimerEvent>()
        val finished = segments[index]
        val usedMs = (endActiveMs - segmentStartActiveMs).coerceIn(0L, finished.durationMs)
        treadmill?.let { completedTreadmillMeters += DistanceGoalPlanner.metersPerMs(it.speedFor(finished.type)) * usedMs }

        // GPS goal not reached yet and we're leaving the last round: keep going with another round.
        if (gpsGoal && !goalReached && finished.type.isMainBlock && segments.getOrNull(index + 1)?.type?.isMainBlock != true) {
            val nextRound = (segments.maxOfOrNull { it.round } ?: 0) + 1
            segments.addAll(index + 1, PlanBuilder.round(config, nextRound, includeRest = true))
            events += TimerEvent.RoundAdded(nextRound)
        }

        index++
        segmentStartActiveMs = endActiveMs
        lastCountdownSecond = Int.MAX_VALUE
        if (index >= segments.size) {
            index = segments.size - 1
            status = TimerStatus.FINISHED
            activeBeforePauseMs = endActiveMs
            events += TimerEvent.Finished
        } else {
            events += startedEvent()
        }
        return events
    }

    private fun jumpToCooldown(active: Long): List<TimerEvent> {
        // Drop the rest of the main block so the plan reflects what actually happened.
        val current = segments[index]
        val usedMs = (active - segmentStartActiveMs).coerceAtLeast(1L)
        segments[index] = current.copy(durationMs = usedMs.coerceAtMost(current.durationMs), trimmed = true)
        while (index + 1 < segments.size && segments[index + 1].type.isMainBlock) segments.removeAt(index + 1)
        return advance(active)
    }

    private fun recordGps(cumulative: Double, active: Long) {
        val previous = lastGpsMeters
        lastGpsMeters = cumulative
        gpsMeters = max(gpsMeters, cumulative)
        if (previous != null) {
            val type = segments[index].type
            metersByType[type] = (metersByType[type] ?: 0.0) + max(0.0, cumulative - previous)
            msByType[type] = (msByType[type] ?: 0L) + (active - lastSampleActiveMs)
        }
        lastSampleActiveMs = active
    }

    private fun currentDistance(active: Long): Double? = when {
        treadmill != null -> {
            val segment = segments.getOrNull(index)
            val inProgress = if (segment == null || status == TimerStatus.FINISHED) 0.0
            else DistanceGoalPlanner.metersPerMs(treadmill.speedFor(segment.type)) *
                (active - segmentStartActiveMs).coerceIn(0L, segment.durationMs)
            completedTreadmillMeters + inProgress
        }
        gpsGoal -> gpsMeters
        else -> null
    }

    private fun projectedRounds(): Int {
        val planned = segments.maxOfOrNull { it.round } ?: 0
        if (!gpsGoal || goalReached) return planned
        val workSpeed = speed(PhaseType.WORK) ?: return planned
        val restSpeed = speed(PhaseType.REST) ?: 0.0
        val roundMeters = workSpeed * config.workSec * 1_000L + restSpeed * config.restSec * 1_000L
        if (roundMeters <= 0) return planned
        val currentRound = segments.getOrNull(index)?.round?.takeIf { it > 0 } ?: 0
        val remaining = goal!!.meters - gpsMeters
        // Rounds already done plus what the remaining distance needs at the pace measured so far.
        return max(currentRound, (currentRound - 1).coerceAtLeast(0) + ceil(remaining / roundMeters - 1e-9).toInt().coerceAtLeast(1))
    }

    private fun speed(type: PhaseType): Double? {
        val ms = msByType[type] ?: return null
        if (ms <= 0) return null
        return (metersByType[type] ?: 0.0) / ms
    }

    private val PhaseType.isMainBlock: Boolean
        get() = this == PhaseType.WARMUP || this == PhaseType.WORK || this == PhaseType.REST
}
