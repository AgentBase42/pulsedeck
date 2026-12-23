package com.pulsedeck.app.data

import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.TextStyle
import java.time.temporal.TemporalAdjusters
import java.util.Locale

enum class LogPeriod { WEEK, MONTH, YEAR }

/** A calendar window [start, endExclusive) shown on the Log page, in the user's time zone. */
data class LogWindow(val period: LogPeriod, val start: LocalDate, val endExclusive: LocalDate) {

    fun startMillis(zone: ZoneId): Long = start.atStartOfDay(zone).toInstant().toEpochMilli()
    fun endMillis(zone: ZoneId): Long = endExclusive.atStartOfDay(zone).toInstant().toEpochMilli()

    fun shift(steps: Long): LogWindow = of(
        period,
        when (period) {
            LogPeriod.WEEK -> start.plusWeeks(steps)
            LogPeriod.MONTH -> start.plusMonths(steps)
            LogPeriod.YEAR -> start.plusYears(steps)
        },
    )

    fun contains(date: LocalDate): Boolean = !date.isBefore(start) && date.isBefore(endExclusive)

    fun title(today: LocalDate, locale: Locale = Locale.getDefault()): String = when (period) {
        LogPeriod.WEEK -> when {
            contains(today) -> "This week"
            contains(today.minusWeeks(1)) -> "Last week"
            else -> {
                val last = endExclusive.minusDays(1)
                val from = "${start.month.getDisplayName(TextStyle.SHORT, locale)} ${start.dayOfMonth}"
                val to = if (last.month == start.month) "${last.dayOfMonth}" else "${last.month.getDisplayName(TextStyle.SHORT, locale)} ${last.dayOfMonth}"
                "$from-$to" + if (start.year != today.year) ", ${start.year}" else ""
            }
        }
        LogPeriod.MONTH -> start.month.getDisplayName(TextStyle.FULL, locale) + if (start.year != today.year) " ${start.year}" else ""
        LogPeriod.YEAR -> start.year.toString()
    }

    companion object {
        /** The window of [period] that contains [date]. Weeks start on Monday. */
        fun of(period: LogPeriod, date: LocalDate): LogWindow = when (period) {
            LogPeriod.WEEK -> {
                val monday = date.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
                LogWindow(period, monday, monday.plusWeeks(1))
            }
            LogPeriod.MONTH -> {
                val first = date.withDayOfMonth(1)
                LogWindow(period, first, first.plusMonths(1))
            }
            LogPeriod.YEAR -> {
                val first = date.withDayOfYear(1)
                LogWindow(period, first, first.plusYears(1))
            }
        }
    }
}

/** [label] is the short axis label and can be blank; [name] says the day or month in full, for screen readers. */
data class LogBucket(val label: String, val minutes: Double, val name: String = label)

data class LogSummary(
    val workouts: Int,
    val totalMs: Long,
    val distanceMeters: Double,
    val calories: Int,
    /** Average perceived effort of entries that have one, or null when none do. */
    val avgEffort: Double?,
    /** Training minutes per day (week, month) or per month (year), for the chart. */
    val buckets: List<LogBucket>,
)

object LogStats {

    fun summarize(entries: List<WorkoutLogEntity>, window: LogWindow, zone: ZoneId, locale: Locale = Locale.getDefault()): LogSummary {
        val dated = entries.map { it to Instant.ofEpochMilli(it.finishedAt).atZone(zone).toLocalDate() }
            .filter { (_, date) -> window.contains(date) }
        val efforts = dated.mapNotNull { it.first.effort }
        return LogSummary(
            workouts = dated.size,
            totalMs = dated.sumOf { it.first.durationMs },
            distanceMeters = dated.sumOf { it.first.distanceMeters ?: 0.0 },
            calories = dated.sumOf { it.first.calories ?: 0 },
            avgEffort = if (efforts.isEmpty()) null else efforts.average(),
            buckets = buckets(dated, window, locale),
        )
    }

    private fun buckets(dated: List<Pair<WorkoutLogEntity, LocalDate>>, window: LogWindow, locale: Locale): List<LogBucket> {
        fun minutes(match: (LocalDate) -> Boolean) = dated.filter { match(it.second) }.sumOf { it.first.durationMs } / 60_000.0
        return when (window.period) {
            LogPeriod.WEEK -> (0L until 7L).map { i ->
                val day = window.start.plusDays(i)
                LogBucket(day.dayOfWeek.getDisplayName(TextStyle.NARROW, locale), minutes { it == day }, day.dayOfWeek.getDisplayName(TextStyle.FULL, locale))
            }
            LogPeriod.MONTH -> (0 until window.start.lengthOfMonth()).map { i ->
                val day = window.start.plusDays(i.toLong())
                // Label every 7th day so the axis stays readable.
                LogBucket(
                    label = if (i % 7 == 0) day.dayOfMonth.toString() else "",
                    minutes = minutes { it == day },
                    name = "${day.month.getDisplayName(TextStyle.FULL, locale)} ${day.dayOfMonth}",
                )
            }
            LogPeriod.YEAR -> (1..12).map { m ->
                val month = window.start.withMonth(m)
                LogBucket(month.month.getDisplayName(TextStyle.NARROW, locale), minutes { it.monthValue == m }, month.month.getDisplayName(TextStyle.FULL, locale))
            }
        }
    }
}
