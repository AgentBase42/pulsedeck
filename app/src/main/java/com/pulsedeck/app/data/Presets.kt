package com.pulsedeck.app.data

import com.pulsedeck.core.timer.DistanceSource
import com.pulsedeck.core.timer.Exercise
import com.pulsedeck.core.timer.Goal
import com.pulsedeck.core.timer.IntervalConfig

/** A ready-made workout shown on the home screen. [id] is stable so it can travel in a nav route. */
data class Preset(val id: String, val tag: String, val config: IntervalConfig)

object Presets {
    val all: List<Preset> = listOf(
        Preset(
            "hiit-30-30", "HIIT",
            IntervalConfig(name = "30/30 HIIT", warmupSec = 180, workSec = 30, restSec = 30, rounds = 10, cooldownSec = 180),
        ),
        Preset(
            "full-body", "Circuit",
            IntervalConfig(
                name = "Full-body circuit", warmupSec = 120, workSec = 40, restSec = 20, rounds = 15, cooldownSec = 120,
                exercises = listOf(Exercise("Squats"), Exercise("Push-ups"), Exercise("Lunges"), Exercise("Plank"), Exercise("Burpees")),
            ),
        ),
        Preset(
            "core", "Circuit",
            IntervalConfig(
                name = "Core blast", workSec = 30, restSec = 15, rounds = 10,
                exercises = listOf(
                    Exercise("Crunches"), Exercise("Plank", 45), Exercise("Russian twists"),
                    Exercise("Leg raises"), Exercise("Mountain climbers"),
                ),
            ),
        ),
        Preset(
            "emom-10", "EMOM",
            IntervalConfig(name = "EMOM 10", workSec = 60, restSec = 0, rounds = 10, exercises = listOf(Exercise("Every minute"))),
        ),
        Preset(
            "boxing", "Rounds",
            IntervalConfig(
                name = "Boxing rounds", warmupSec = 180, workSec = 180, restSec = 60, rounds = 6, cooldownSec = 120,
                restLabel = "Corner", exercises = listOf(Exercise("Fight")),
            ),
        ),
        Preset(
            "run-walk-starter", "Running",
            IntervalConfig(
                name = "Run/walk starter", warmupSec = 300, workSec = 60, restSec = 90, rounds = 8, cooldownSec = 300,
                restLabel = "Walk", exercises = listOf(Exercise("Run")),
            ),
        ),
        Preset(
            "sprints", "Running",
            IntervalConfig(
                name = "Sprint repeats", warmupSec = 300, workSec = 20, restSec = 100, rounds = 8, cooldownSec = 300,
                restLabel = "Walk back", exercises = listOf(Exercise("Sprint")),
            ),
        ),
        Preset(
            "treadmill-35k", "Treadmill",
            IntervalConfig(
                name = "Run/walk 3.5K", warmupSec = 300, workSec = 180, restSec = 60, cooldownSec = 300,
                goal = Goal.Distance(3_500.0, DistanceSource.Treadmill(workSpeedKmh = 9.5, restSpeedKmh = 5.0)),
            ),
        ),
        Preset(
            "stretch", "Recovery",
            IntervalConfig(
                name = "Cool-down stretch", prepareSec = 5, workSec = 45, restSec = 10, rounds = 6, restLabel = "Switch",
                exercises = listOf(
                    Exercise("Hamstrings"), Exercise("Quads"), Exercise("Hips"),
                    Exercise("Chest"), Exercise("Shoulders"), Exercise("Lower back"),
                ),
            ),
        ),
    )

    fun byId(id: String): Preset? = all.firstOrNull { it.id == id }
}
