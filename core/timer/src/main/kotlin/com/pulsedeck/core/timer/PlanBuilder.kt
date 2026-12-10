package com.pulsedeck.core.timer

import kotlin.math.ceil

/** Expands an [IntervalConfig] into the concrete list of segments the engine runs. */
object PlanBuilder {

    fun build(config: IntervalConfig): WorkoutPlan = when (val goal = config.goal) {
        Goal.Rounds -> WorkoutPlan(config, roundsSegments(config))
        is Goal.Distance -> when (val source = goal.source) {
            is DistanceSource.Treadmill -> DistanceGoalPlanner.plan(config, goal.meters, source).plan
            // GPS distance is unknown up front: start with one round, the engine adds more until the goal is met.
            DistanceSource.Gps -> WorkoutPlan(
                config,
                buildList {
                    addLeadIn(config)
                    addAll(round(config, round = 1, includeRest = true))
                    addCooldown(config)
                },
            )
        }
    }

    private fun roundsSegments(config: IntervalConfig): List<Segment> = buildList {
        addLeadIn(config)
        for (set in 1..config.sets) {
            for (round in 1..config.rounds) {
                val move = config.exerciseFor(round)
                add(Segment(PhaseType.WORK, (move?.workSec ?: config.workSec).ms, round = round, set = set, label = move?.name?.takeIf { it.isNotBlank() }))
                val lastRoundOfSet = round == config.rounds
                val lastSet = set == config.sets
                when {
                    !lastRoundOfSet && config.restSec > 0 ->
                        add(Segment(PhaseType.REST, config.restSec.ms, round = round, set = set, label = config.restLabelOrNull))
                    // Between sets a dedicated set rest replaces the normal rest when one is configured.
                    lastRoundOfSet && !lastSet && config.setRestSec > 0 ->
                        add(Segment(PhaseType.SET_REST, config.setRestSec.ms, set = set))
                    lastRoundOfSet && !lastSet && config.restSec > 0 ->
                        add(Segment(PhaseType.REST, config.restSec.ms, round = round, set = set, label = config.restLabelOrNull))
                }
            }
        }
        addCooldown(config)
    }

    internal fun round(config: IntervalConfig, round: Int, includeRest: Boolean): List<Segment> = buildList {
        add(Segment(PhaseType.WORK, config.workSec.ms, round = round, set = 1))
        if (includeRest && config.restSec > 0) add(Segment(PhaseType.REST, config.restSec.ms, round = round, set = 1))
    }

    internal fun MutableList<Segment>.addLeadIn(config: IntervalConfig) {
        if (config.prepareSec > 0) add(Segment(PhaseType.PREPARE, config.prepareSec.ms))
        if (config.warmupSec > 0) add(Segment(PhaseType.WARMUP, config.warmupSec.ms))
    }

    internal fun MutableList<Segment>.addCooldown(config: IntervalConfig) {
        if (config.cooldownSec > 0) add(Segment(PhaseType.COOLDOWN, config.cooldownSec.ms))
    }

    private val IntervalConfig.restLabelOrNull: String? get() = restLabel.takeIf { it.isNotBlank() }

    private val Int.ms: Long get() = this * 1_000L
}

/**
 * Works out how many run/walk intervals reach a distance on a treadmill, trimming the last one so the
 * workout ends exactly on the goal. Warm-up counts toward the distance; cool-down comes after it.
 */
object DistanceGoalPlanner {

    data class Result(
        val plan: WorkoutPlan,
        /** Rounds where both work and rest run in full. */
        val fullRounds: Int,
        /** The shortened final segment, or null when the goal lands exactly on a segment boundary. */
        val trimmedSegment: Segment?,
        /** Distance covered by the end of the main block, in meters. Equals the goal up to rounding. */
        val goalDistanceMeters: Double,
    )

    /** Hard stop so a typo like 0.1 km/h can't build a million-segment plan. */
    const val MAX_ROUNDS = 500

    fun plan(config: IntervalConfig, goalMeters: Double, source: DistanceSource.Treadmill): Result {
        require(goalMeters > 0) { "Distance goal must be positive" }
        val segments = mutableListOf<Segment>()
        if (config.prepareSec > 0) segments += Segment(PhaseType.PREPARE, config.prepareSec * 1_000L)

        var covered = 0.0
        var trimmed: Segment? = null
        var fullRounds = 0

        // Returns true once the goal is reached; adds the (possibly trimmed) segment either way.
        fun addTowardGoal(segment: Segment): Boolean {
            val speed = metersPerMs(source.speedFor(segment.type))
            val segmentDistance = speed * segment.durationMs
            val remaining = goalMeters - covered
            if (speed > 0 && segmentDistance >= remaining - EPSILON_METERS) {
                val neededMs = ceil(remaining / speed).toLong().coerceIn(1L, segment.durationMs)
                val final = if (neededMs < segment.durationMs) segment.copy(durationMs = neededMs, trimmed = true) else segment
                if (final.trimmed) trimmed = final
                segments += final
                covered = goalMeters
                return true
            }
            segments += segment
            covered += segmentDistance
            return false
        }

        var done = config.warmupSec > 0 && addTowardGoal(Segment(PhaseType.WARMUP, config.warmupSec * 1_000L))
        var round = 0
        while (!done) {
            round++
            check(round <= MAX_ROUNDS) { "Goal needs more than $MAX_ROUNDS rounds. Check the speeds." }
            done = addTowardGoal(Segment(PhaseType.WORK, config.workSec * 1_000L, round = round, set = 1))
            if (done) break
            if (config.restSec > 0) {
                done = addTowardGoal(Segment(PhaseType.REST, config.restSec * 1_000L, round = round, set = 1))
                if (done && trimmed != null) break
            }
            fullRounds = round
        }

        if (config.cooldownSec > 0) segments += Segment(PhaseType.COOLDOWN, config.cooldownSec * 1_000L)
        return Result(WorkoutPlan(config, segments), fullRounds, trimmed, covered)
    }

    fun metersPerMs(speedKmh: Double): Double = speedKmh / 3_600.0

    private const val EPSILON_METERS = 1e-6
}
