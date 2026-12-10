package com.pulsedeck.core.wire

import com.pulsedeck.core.timer.DistanceSource
import com.pulsedeck.core.timer.Exercise
import com.pulsedeck.core.timer.Goal
import com.pulsedeck.core.timer.IntervalConfig
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class WireTest {
    @Test
    fun `circuit round trips through json`() {
        val config = IntervalConfig(name = "Core", workSec = 30, restSec = 15, rounds = 10, restLabel = "Breathe",
            exercises = listOf(Exercise("Plank", 45), Exercise("Crunches")))
        val back = Wire.decodeWorkouts(Wire.encodeWorkouts(listOf(Wire.fromConfig(config)!!))).single()
        assertEquals(config, Wire.toConfig(back))
    }

    @Test
    fun `treadmill round trips and gps is skipped`() {
        val treadmill = IntervalConfig(goal = Goal.Distance(3_500.0, DistanceSource.Treadmill(9.5, 5.0)))
        assertEquals(treadmill, Wire.toConfig(Wire.fromConfig(treadmill)!!))
        assertNull(Wire.fromConfig(IntervalConfig(goal = Goal.Distance(5_000.0, DistanceSource.Gps))))
    }

    @Test
    fun `bad input decodes to nothing`() {
        assertEquals(emptyList(), Wire.decodeWorkouts("not json"))
        assertNull(Wire.decodeLog("{}"))
    }
}
