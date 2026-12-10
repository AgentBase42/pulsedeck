package com.pulsedeck.app

import com.pulsedeck.app.data.Presets
import com.pulsedeck.app.data.Streaks
import com.pulsedeck.app.data.toEntity
import com.pulsedeck.app.data.toSaved
import com.pulsedeck.core.timer.PlanBuilder
import java.time.LocalDate
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class StreaksAndMovesTest {
    private val thursday = LocalDate.of(2026, 12, 10)

    @Test
    fun `in-progress week does not break the streak`() {
        val days = listOf(
            thursday, // this week: 1 of 3
            thursday.minusWeeks(1), thursday.minusWeeks(1).minusDays(1), thursday.minusWeeks(1).minusDays(2),
            thursday.minusWeeks(2), thursday.minusWeeks(2).plusDays(1), thursday.minusWeeks(2).plusDays(2),
            thursday.minusWeeks(4), // gap at week 3 stops the count
        )
        val p = Streaks.weekly(days, goal = 3, today = thursday)
        assertEquals(1, p.doneThisWeek)
        assertEquals(2, p.weekStreak)
    }

    @Test
    fun `met week counts toward the streak`() {
        val p = Streaks.weekly(listOf(thursday, thursday.minusDays(1)), goal = 2, today = thursday)
        assertTrue(p.goalMet)
        assertEquals(1, p.weekStreak)
    }

    @Test
    fun `every preset builds and survives the database`() {
        Presets.all.forEach { preset ->
            PlanBuilder.build(preset.config)
            assertEquals(preset.config, preset.config.toEntity(0, now = 1).toSaved().config, preset.id)
        }
        assertEquals(Presets.all.size, Presets.all.map { it.id }.toSet().size)
    }
}

class CsvTest {
    @Test
    fun `csv quotes commas and quotes and defuses formulas`() {
        assertEquals("Leg day", com.pulsedeck.app.data.BackupManager.csv("Leg day"))
        assertEquals("\"Squats, lunges\"", com.pulsedeck.app.data.BackupManager.csv("Squats, lunges"))
        assertEquals("\"He said \"\"go\"\"\"", com.pulsedeck.app.data.BackupManager.csv("He said \"go\""))
        assertEquals("'=SUM(A1)", com.pulsedeck.app.data.BackupManager.csv("=SUM(A1)"))
    }
}
