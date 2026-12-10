package com.pulsedeck.app

import com.pulsedeck.app.data.LogPeriod
import com.pulsedeck.app.data.LogStats
import com.pulsedeck.app.data.LogWindow
import com.pulsedeck.app.data.WorkoutLogEntity
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import java.util.Locale
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class LogStatsTest {
    private val zone = ZoneId.of("America/New_York")

    private fun entry(at: LocalDateTime, minutes: Long, meters: Double? = null, kcal: Int? = null, effort: Int? = null) =
        WorkoutLogEntity(
            name = "Test", kind = "WORKOUT", finishedAt = at.atZone(zone).toInstant().toEpochMilli(),
            durationMs = minutes * 60_000, distanceMeters = meters, calories = kcal, effort = effort,
        )

    @Test
    fun `week starts on monday and shifts by whole weeks`() {
        val w = LogWindow.of(LogPeriod.WEEK, LocalDate.of(2026, 12, 10)) // Thursday
        assertEquals(LocalDate.of(2026, 12, 7), w.start)
        assertEquals(LocalDate.of(2026, 12, 14), w.endExclusive)
        assertEquals(LocalDate.of(2026, 11, 30), w.shift(-1).start)
    }

    @Test
    fun `month and year windows cover the calendar period`() {
        val m = LogWindow.of(LogPeriod.MONTH, LocalDate.of(2026, 2, 17))
        assertEquals(LocalDate.of(2026, 2, 1), m.start)
        assertEquals(LocalDate.of(2026, 3, 1), m.endExclusive)
        val y = LogWindow.of(LogPeriod.YEAR, LocalDate.of(2026, 7, 4))
        assertEquals(LocalDate.of(2026, 1, 1), y.start)
        assertEquals(LocalDate.of(2027, 1, 1), y.endExclusive)
    }

    @Test
    fun `summary totals only entries inside the window`() {
        val w = LogWindow.of(LogPeriod.WEEK, LocalDate.of(2026, 12, 10))
        val entries = listOf(
            entry(LocalDateTime.of(2026, 12, 7, 7, 0), 20, kcal = 200, effort = 6),
            entry(LocalDateTime.of(2026, 12, 9, 18, 30), 30, meters = 3_500.0, effort = 8),
            entry(LocalDateTime.of(2026, 12, 6, 23, 59), 45), // Sunday before: outside
        )
        val s = LogStats.summarize(entries, w, zone, Locale.US)
        assertEquals(2, s.workouts)
        assertEquals(50 * 60_000L, s.totalMs)
        assertEquals(3_500.0, s.distanceMeters)
        assertEquals(200, s.calories)
        assertEquals(7.0, s.avgEffort)
        assertEquals(7, s.buckets.size)
        assertEquals(20.0, s.buckets[0].minutes)
        assertEquals(30.0, s.buckets[2].minutes)
        assertEquals("M", s.buckets[0].label)
    }

    @Test
    fun `year buckets by month and empty effort is null`() {
        val w = LogWindow.of(LogPeriod.YEAR, LocalDate.of(2026, 12, 10))
        val s = LogStats.summarize(listOf(entry(LocalDateTime.of(2026, 3, 2, 8, 0), 15)), w, zone, Locale.US)
        assertEquals(12, s.buckets.size)
        assertEquals(15.0, s.buckets[2].minutes)
        assertNull(s.avgEffort)
    }

    @Test
    fun `titles read naturally`() {
        val today = LocalDate.of(2026, 12, 10)
        assertEquals("This week", LogWindow.of(LogPeriod.WEEK, today).title(today, Locale.US))
        assertEquals("Last week", LogWindow.of(LogPeriod.WEEK, today).shift(-1).title(today, Locale.US))
        assertEquals("Nov 23 – 29", LogWindow.of(LogPeriod.WEEK, today).shift(-2).title(today, Locale.US))
        assertEquals("December", LogWindow.of(LogPeriod.MONTH, today).title(today, Locale.US))
        assertEquals("December 2025", LogWindow.of(LogPeriod.MONTH, today).shift(-12).title(today, Locale.US))
    }
}
