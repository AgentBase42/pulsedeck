package com.pulsedeck.core.timer

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNull
import kotlin.test.assertTrue

class DistanceGoalPlannerTest {

    private val treadmill = DistanceSource.Treadmill(workSpeedKmh = 9.5, restSpeedKmh = 5.0)
    private val runWalk = IntervalConfig(prepareSec = 0, workSec = 180, restSec = 60, rounds = 1)

    @Test
    fun `3 min run 1 min walk to 3_5K trims the final run`() {
        val result = DistanceGoalPlanner.plan(runWalk, 3_500.0, treadmill)

        // One round = 475 m run + 83.3 m walk = 558.3 m. Six rounds = 3350 m, 150 m left = 56.8 s of running.
        assertEquals(6, result.fullRounds)
        val last = result.trimmedSegment!!
        assertEquals(PhaseType.WORK, last.type)
        assertEquals(7, last.round)
        assertEquals(56_843L, last.durationMs)
        assertEquals("6 rounds + 0:57 final run", Format.planSummary(result))
        assertEquals("24:57", Format.duration(result.plan.totalDurationMs))
        assertEquals(3_500.0, result.goalDistanceMeters, 0.001)
    }

    @Test
    fun `segments alternate work and rest and end on the trimmed segment`() {
        val segments = DistanceGoalPlanner.plan(runWalk, 3_500.0, treadmill).plan.segments
        assertEquals(13, segments.size)
        segments.dropLast(1).forEachIndexed { i, s ->
            assertEquals(if (i % 2 == 0) PhaseType.WORK else PhaseType.REST, s.type)
        }
        assertTrue(segments.last().trimmed)
    }

    @Test
    fun `a shorter goal subtracts rounds`() {
        val result = DistanceGoalPlanner.plan(runWalk, 1_000.0, treadmill)
        // 558.3 m after round 1, 441.7 m left is less than a full 475 m run.
        assertEquals(1, result.fullRounds)
        assertEquals(PhaseType.WORK, result.trimmedSegment!!.type)
    }

    @Test
    fun `goal landing inside a walk trims the walk`() {
        // 475 m run, then 25 m more is 18 s of walking.
        val result = DistanceGoalPlanner.plan(runWalk, 500.0, treadmill)
        assertEquals(0, result.fullRounds)
        assertEquals(PhaseType.REST, result.trimmedSegment!!.type)
        assertEquals(18_000.0, result.trimmedSegment!!.durationMs.toDouble(), 1.0)
    }

    @Test
    fun `goal exactly on a round boundary needs no trimming`() {
        // 12 km/h run for 180 s = 600 m, 6 km/h walk for 60 s = 100 m.
        val even = DistanceSource.Treadmill(12.0, 6.0)
        val result = DistanceGoalPlanner.plan(runWalk, 1_400.0, even)
        assertEquals(2, result.fullRounds)
        assertNull(result.trimmedSegment)
    }

    @Test
    fun `warm-up counts toward the goal and cool-down comes after`() {
        val config = runWalk.copy(warmupSec = 300, cooldownSec = 300, prepareSec = 10)
        val result = DistanceGoalPlanner.plan(config, 3_500.0, treadmill)
        val types = result.plan.segments.map { it.type }
        assertEquals(PhaseType.PREPARE, types.first())
        assertEquals(PhaseType.WARMUP, types[1])
        assertEquals(PhaseType.COOLDOWN, types.last())
        // 416.7 m of warm-up walking means fewer rounds than without it.
        assertEquals(5, result.fullRounds)
    }

    @Test
    fun `a faster warm-up covers more of the goal`() {
        val config = runWalk.copy(warmupSec = 300)
        // 5 min at 7.2 km/h = 600 m, leaving 2900 m: 5 rounds (2791.7 m) plus 108.3 m of running.
        val result = DistanceGoalPlanner.plan(config, 3_500.0, treadmill.copy(warmupSpeedKmh = 7.2))
        assertEquals(5, result.fullRounds)
        assertEquals(41_053L, result.trimmedSegment!!.durationMs)
    }

    @Test
    fun `zero walking speed still reaches the goal through running`() {
        // 500 m per run, nothing while walking: 900 m is one full round plus 400 m of round 2's run.
        val result = DistanceGoalPlanner.plan(runWalk, 900.0, DistanceSource.Treadmill(10.0, 0.0))
        assertEquals(PhaseType.WORK, result.trimmedSegment!!.type)
        assertEquals(2, result.trimmedSegment!!.round)
        assertEquals(1, result.fullRounds)
    }

    @Test
    fun `absurd goals fail instead of building a huge plan`() {
        assertFailsWith<IllegalStateException> {
            DistanceGoalPlanner.plan(runWalk, 1_000_000.0, DistanceSource.Treadmill(0.5, 0.0))
        }
    }
}
