package com.pulsedeck.core.wire

import com.pulsedeck.core.timer.DistanceSource
import com.pulsedeck.core.timer.Exercise
import com.pulsedeck.core.timer.Goal
import com.pulsedeck.core.timer.IntervalConfig
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/** Data Layer paths. */
object WirePaths {
    /** Phone -> watch: the saved workouts list, as a DataItem. */
    const val WORKOUTS = "/pulsedeck/workouts"
    /** Watch -> phone: one finished workout, as a message. */
    const val LOG = "/pulsedeck/log"
}

@Serializable
data class WireMove(val name: String, val workSec: Int? = null)

@Serializable
data class WireWorkout(
    val name: String,
    val prepareSec: Int,
    val warmupSec: Int,
    val workSec: Int,
    val restSec: Int,
    val rounds: Int,
    val sets: Int,
    val setRestSec: Int,
    val cooldownSec: Int,
    /** "rounds" or "treadmill". GPS workouts stay on the phone, which has the GPS. */
    val goal: String = "rounds",
    val goalMeters: Double? = null,
    val runKmh: Double? = null,
    val walkKmh: Double? = null,
    val warmupKmh: Double? = null,
    val cooldownKmh: Double? = null,
    val restLabel: String = "",
    val moves: List<WireMove> = emptyList(),
)

@Serializable
data class WireLogEntry(
    val name: String,
    /** Matches the phone's LogKind names. */
    val kind: String,
    val finishedAt: Long,
    val durationMs: Long,
    val rounds: Int,
    val distanceMeters: Double? = null,
)

object Wire {
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = false }

    fun encodeWorkouts(list: List<WireWorkout>): String = json.encodeToString(list)
    fun decodeWorkouts(text: String): List<WireWorkout> = runCatching { json.decodeFromString<List<WireWorkout>>(text) }.getOrDefault(emptyList())
    fun encodeLog(entry: WireLogEntry): String = json.encodeToString(entry)
    fun decodeLog(text: String): WireLogEntry? = runCatching { json.decodeFromString<WireLogEntry>(text) }.getOrNull()

    /** Null for GPS workouts, which the watch can't run on its own. */
    fun fromConfig(c: IntervalConfig): WireWorkout? {
        val distance = c.goal as? Goal.Distance
        val treadmill = distance?.source as? DistanceSource.Treadmill
        if (distance != null && treadmill == null) return null
        return WireWorkout(
            name = c.name, prepareSec = c.prepareSec, warmupSec = c.warmupSec, workSec = c.workSec, restSec = c.restSec,
            rounds = c.rounds, sets = c.sets, setRestSec = c.setRestSec, cooldownSec = c.cooldownSec,
            goal = if (treadmill != null) "treadmill" else "rounds",
            goalMeters = distance?.meters,
            runKmh = treadmill?.workSpeedKmh, walkKmh = treadmill?.restSpeedKmh,
            warmupKmh = treadmill?.warmupSpeedKmh, cooldownKmh = treadmill?.cooldownSpeedKmh,
            restLabel = c.restLabel,
            moves = c.exercises.map { WireMove(it.name, it.workSec) },
        )
    }

    fun toConfig(w: WireWorkout): IntervalConfig? = runCatching {
        IntervalConfig(
            name = w.name, prepareSec = w.prepareSec, warmupSec = w.warmupSec, workSec = w.workSec, restSec = w.restSec,
            rounds = w.rounds, sets = w.sets, setRestSec = w.setRestSec, cooldownSec = w.cooldownSec,
            goal = if (w.goal == "treadmill" && w.goalMeters != null && w.runKmh != null && w.walkKmh != null) {
                Goal.Distance(
                    w.goalMeters,
                    DistanceSource.Treadmill(w.runKmh, w.walkKmh, w.warmupKmh ?: w.walkKmh, w.cooldownKmh ?: w.walkKmh),
                )
            } else {
                Goal.Rounds
            },
            restLabel = w.restLabel,
            exercises = w.moves.map { Exercise(it.name, it.workSec) },
        )
    }.getOrNull()
}
