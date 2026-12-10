package com.pulsedeck.app.session

import com.pulsedeck.core.timer.Goal
import com.pulsedeck.core.timer.IntervalConfig
import com.pulsedeck.core.timer.PhaseType
import com.pulsedeck.core.timer.Segment

/** Distance workouts are run/walk; everything else is work/rest. */
fun phaseLabel(type: PhaseType, config: IntervalConfig): String {
    val distance = config.goal is Goal.Distance
    return when (type) {
        PhaseType.PREPARE -> "Get ready"
        PhaseType.WARMUP -> "Warm-up"
        PhaseType.WORK -> if (distance) "Run" else "Work"
        PhaseType.REST -> if (distance) "Walk" else "Rest"
        PhaseType.SET_REST -> "Set rest"
        PhaseType.COOLDOWN -> "Cool-down"
    }
}

/** The segment's own name (a move like "Burpees" or a custom rest name) when it has one. */
fun phaseLabel(segment: Segment, config: IntervalConfig): String =
    segment.label?.takeIf { it.isNotBlank() } ?: phaseLabel(segment.type, config)
