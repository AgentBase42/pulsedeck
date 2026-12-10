package com.pulsedeck.app.data

import androidx.room.Entity
import androidx.room.PrimaryKey
import com.pulsedeck.core.timer.DistanceSource
import com.pulsedeck.core.timer.Goal
import com.pulsedeck.core.timer.IntervalConfig

/** Flat row for a saved workout. The goal is stored as a type tag plus nullable columns. */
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
)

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
    )
}
