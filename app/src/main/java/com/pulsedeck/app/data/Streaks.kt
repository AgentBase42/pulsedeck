package com.pulsedeck.app.data

import java.time.DayOfWeek
import java.time.LocalDate
import java.time.temporal.TemporalAdjusters

data class WeeklyProgress(
    val doneThisWeek: Int,
    val goal: Int,
    /** Weeks in a row that hit the goal. This week counts once it's met, and never breaks the streak while in progress. */
    val weekStreak: Int,
) {
    val goalMet: Boolean get() = goal > 0 && doneThisWeek >= goal
}

object Streaks {
    fun weekly(workoutDays: List<LocalDate>, goal: Int, today: LocalDate): WeeklyProgress {
        val perWeek = workoutDays.groupingBy { it.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY)) }.eachCount()
        val thisWeek = today.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
        val done = perWeek[thisWeek] ?: 0
        if (goal <= 0) return WeeklyProgress(done, goal, 0)
        var streak = if (done >= goal) 1 else 0
        var week = thisWeek.minusWeeks(1)
        while ((perWeek[week] ?: 0) >= goal) {
            streak++
            week = week.minusWeeks(1)
        }
        return WeeklyProgress(done, goal, streak)
    }
}
