package com.pulsedeck.app.data

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.PrimaryKey
import com.pulsedeck.core.timer.DistanceSource
import com.pulsedeck.core.timer.Exercise
import com.pulsedeck.core.timer.Goal
import com.pulsedeck.core.timer.IntervalConfig

/** Flat row for a saved workout. The goal is stored as a type tag plus nullable columns. */
@kotlinx.serialization.Serializable
@Entity(tableName = "workouts")
data class WorkoutEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val prepareSec: Int,
    val warmupSec: Int,
    val workSec: Int,
    val restSec: Int,
    val rounds: Int,
    val sets: Int,
    val setRestSec: Int,
    val cooldownSec: Int,
    val goalType: String,
    val goalMeters: Double?,
    val workSpeedKmh: Double?,
    val restSpeedKmh: Double?,
    val warmupSpeedKmh: Double?,
    val cooldownSpeedKmh: Double?,
    val updatedAt: Long,
    /** Added in DB v3. Defaults must match MIGRATION_2_3 exactly or Room's schema check fails. */
    @ColumnInfo(defaultValue = "''") val restLabel: String = "",
    /** Moves as JSON, see [MoveJson]. */
    @ColumnInfo(defaultValue = "'[]'") val exercises: String = "[]",
)

/** JSON shape for a stored move. Kept separate from the core model so the core stays dependency-free. */
@kotlinx.serialization.Serializable
private data class MoveJson(val name: String, val workSec: Int? = null)

private val movesJson = kotlinx.serialization.json.Json { ignoreUnknownKeys = true }

internal fun encodeMoves(moves: List<Exercise>): String =
    movesJson.encodeToString(moves.map { MoveJson(it.name, it.workSec) })

internal fun decodeMoves(json: String): List<Exercise> =
    runCatching { movesJson.decodeFromString<List<MoveJson>>(json) }.getOrDefault(emptyList())
        .mapNotNull { m -> runCatching { Exercise(m.name, m.workSec) }.getOrNull() }

object GoalType {
    const val ROUNDS = "rounds"
    const val GPS = "gps"
    const val TREADMILL = "treadmill"
}

data class SavedWorkout(val id: Long, val config: IntervalConfig)

fun WorkoutEntity.toSaved(): SavedWorkout {
    val goal = when (goalType) {
        GoalType.GPS -> Goal.Distance(requireNotNull(goalMeters), DistanceSource.Gps)
        GoalType.TREADMILL -> Goal.Distance(
            requireNotNull(goalMeters),
            DistanceSource.Treadmill(
                workSpeedKmh = requireNotNull(workSpeedKmh),
                restSpeedKmh = requireNotNull(restSpeedKmh),
                warmupSpeedKmh = warmupSpeedKmh ?: restSpeedKmh,
                cooldownSpeedKmh = cooldownSpeedKmh ?: restSpeedKmh,
            ),
        )
        else -> Goal.Rounds
    }
    return SavedWorkout(
        id = id,
        config = IntervalConfig(
            name = name,
            prepareSec = prepareSec,
            warmupSec = warmupSec,
            workSec = workSec,
            restSec = restSec,
            rounds = rounds,
            sets = sets,
            setRestSec = setRestSec,
            cooldownSec = cooldownSec,
            goal = goal,
            restLabel = restLabel,
            exercises = decodeMoves(exercises),
        ),
    )
}

fun IntervalConfig.toEntity(id: Long = 0, now: Long = System.currentTimeMillis()): WorkoutEntity {
    val distance = goal as? Goal.Distance
    val treadmill = distance?.source as? DistanceSource.Treadmill
    return WorkoutEntity(
        id = id,
        name = name,
        prepareSec = prepareSec,
        warmupSec = warmupSec,
        workSec = workSec,
        restSec = restSec,
        rounds = rounds,
        sets = sets,
        setRestSec = setRestSec,
        cooldownSec = cooldownSec,
        goalType = when {
            treadmill != null -> GoalType.TREADMILL
            distance != null -> GoalType.GPS
            else -> GoalType.ROUNDS
        },
        goalMeters = distance?.meters,
        workSpeedKmh = treadmill?.workSpeedKmh,
        restSpeedKmh = treadmill?.restSpeedKmh,
        warmupSpeedKmh = treadmill?.warmupSpeedKmh,
        cooldownSpeedKmh = treadmill?.cooldownSpeedKmh,
        updatedAt = now,
        restLabel = restLabel,
        exercises = encodeMoves(exercises),
    )
}
