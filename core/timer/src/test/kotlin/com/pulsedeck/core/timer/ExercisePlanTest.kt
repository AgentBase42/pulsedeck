package com.pulsedeck.core.timer

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class ExercisePlanTest {

    private fun work(plan: WorkoutPlan) = plan.segments.filter { it.type == PhaseType.WORK }

    @Test
    fun `one exercise labels every round`() {
        val plan = PlanBuilder.build(IntervalConfig(prepareSec = 0, rounds = 3, exercises = listOf(Exercise("Burpees"))))
        assertEquals(listOf("Burpees", "Burpees", "Burpees"), work(plan).map { it.label })
    }

    @Test
    fun `circuit cycles moves with their own times`() {
        val config = IntervalConfig(
            prepareSec = 0, workSec = 30, restSec = 15, rounds = 4,
            restLabel = "Breathe",
            exercises = listOf(Exercise("Squats", 45), Exercise("Push-ups")),
        )
        val plan = PlanBuilder.build(config)
        assertEquals(listOf("Squats", "Push-ups", "Squats", "Push-ups"), work(plan).map { it.label })
        assertEquals(listOf(45_000L, 30_000L, 45_000L, 30_000L), work(plan).map { it.durationMs })
        assertEquals("Breathe", plan.segments.first { it.type == PhaseType.REST }.label)
        assertEquals(4 * 0L + 45_000 * 2 + 30_000 * 2 + 15_000 * 3, plan.totalDurationMs)
    }

    @Test
    fun `plain workouts keep default labels`() {
        val plan = PlanBuilder.build(IntervalConfig.TABATA)
        assertNull(plan.segments.first { it.type == PhaseType.WORK }.label)
        assertNull(plan.segments.first { it.type == PhaseType.REST }.label)
    }
}
