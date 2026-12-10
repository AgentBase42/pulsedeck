package com.pulsedeck.app.session

import com.pulsedeck.core.timer.Goal
import com.pulsedeck.core.timer.IntervalConfig
import com.pulsedeck.core.timer.PhaseType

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
