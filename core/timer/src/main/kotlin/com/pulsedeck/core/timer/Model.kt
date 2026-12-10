package com.pulsedeck.core.timer

/** The kind of block a segment represents. Drives colour, cues and which speed applies on a treadmill. */
enum class PhaseType { PREPARE, WARMUP, WORK, REST, SET_REST, COOLDOWN }

/** One timed block in a workout. */
data class Segment(
    val type: PhaseType,
    val durationMs: Long,
    /** 1-based round number for WORK/REST, 0 otherwise. */
    val round: Int = 0,
    /** 1-based set number for WORK/REST/SET_REST, 0 otherwise. */
    val set: Int = 0,
    /** True when this segment was shortened so a distance goal lands exactly. */
    val trimmed: Boolean = false,
    /** User's name for this block, such as "Burpees". Null means use the default phase name. */
    val label: String? = null,
) {
    init {
        require(durationMs > 0) { "Segment duration must be positive, was $durationMs" }
    }
}

/** How distance is measured for a distance goal. */
sealed interface DistanceSource {
    /** Live distance from the phone's location. Rounds are added until the goal is reached. */
    data object Gps : DistanceSource

    /**
     * Distance derived from the speeds the user runs and walks at on a treadmill.
     * The full plan is known up front, so the last interval is trimmed to land on the goal.
     */
    data class Treadmill(
        val workSpeedKmh: Double,
        val restSpeedKmh: Double,
        /** Speed for the start phase. Defaults to the walking speed. */
        val warmupSpeedKmh: Double = restSpeedKmh,
        /** Speed for the finish phase. Defaults to the walking speed. */
        val cooldownSpeedKmh: Double = restSpeedKmh,
    ) : DistanceSource {
        init {
            require(workSpeedKmh > 0) { "Work speed must be positive" }
            require(restSpeedKmh >= 0 && warmupSpeedKmh >= 0 && cooldownSpeedKmh >= 0) { "Speeds can't be negative" }
        }

        fun speedFor(type: PhaseType): Double = when (type) {
            PhaseType.PREPARE -> 0.0
            PhaseType.WORK -> workSpeedKmh
            PhaseType.WARMUP -> warmupSpeedKmh
            PhaseType.COOLDOWN -> cooldownSpeedKmh
            PhaseType.REST, PhaseType.SET_REST -> restSpeedKmh
        }
    }
}

/** What ends the main block of the workout. */
sealed interface Goal {
    /** A fixed number of rounds and sets. */
    data object Rounds : Goal

    /** Keep going until this distance is covered. */
    data class Distance(val meters: Double, val source: DistanceSource) : Goal {
        init {
            require(meters > 0) { "Distance goal must be positive" }
        }
    }
}

/**
 * A named move in a workout. Rounds cycle through the list, so one entry labels every round and a
 * longer list makes a circuit. [workSec] overrides the workout's work time for this move.
 */
data class Exercise(val name: String, val workSec: Int? = null) {
    init {
        require(workSec == null || workSec > 0) { "Exercise time must be positive" }
    }
}

/** A user-editable workout definition. Durations are in seconds to match what people type. */
data class IntervalConfig(
    val name: String = "Workout",
    val prepareSec: Int = 10,
    val warmupSec: Int = 0,
    val workSec: Int = 20,
    val restSec: Int = 10,
    val rounds: Int = 8,
    val sets: Int = 1,
    val setRestSec: Int = 0,
    val cooldownSec: Int = 0,
    val goal: Goal = Goal.Rounds,
    /** Custom name for rest blocks, such as "Breathe". Blank keeps the default. */
    val restLabel: String = "",
    /** Moves for rounds-based workouts; empty means plain work/rest. Ignored for distance goals. */
    val exercises: List<Exercise> = emptyList(),
) {
    /** The move for a 1-based round, cycling through [exercises]. */
    fun exerciseFor(round: Int): Exercise? =
        if (exercises.isEmpty() || round < 1) null else exercises[(round - 1) % exercises.size]

    init {
        require(workSec > 0) { "Work must be at least 1 second" }
        require(restSec >= 0 && prepareSec >= 0 && warmupSec >= 0 && setRestSec >= 0 && cooldownSec >= 0) {
            "Durations can't be negative"
        }
        require(rounds >= 1) { "Need at least 1 round" }
        require(sets >= 1) { "Need at least 1 set" }
    }

    companion object {
        /** Classic Tabata: 20s work, 10s rest, 8 rounds. */
        val TABATA = IntervalConfig(name = "Quick Tabata", workSec = 20, restSec = 10, rounds = 8)
    }
}

/** The expanded, ready-to-run workout. */
data class WorkoutPlan(
    val config: IntervalConfig,
    val segments: List<Segment>,
) {
    val totalDurationMs: Long get() = segments.sumOf { it.durationMs }
    val roundCount: Int get() = segments.maxOfOrNull { it.round } ?: 0
}
