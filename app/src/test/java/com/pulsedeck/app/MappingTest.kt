package com.pulsedeck.app

import com.pulsedeck.app.data.GoalType
import com.pulsedeck.app.data.toEntity
import com.pulsedeck.app.data.toSaved
import com.pulsedeck.app.ui.builder.Draft
import com.pulsedeck.app.ui.builder.GoalKind
import com.pulsedeck.app.ui.builder.SourceKind
import com.pulsedeck.app.ui.builder.stepSeconds
import com.pulsedeck.core.timer.DistanceSource
import com.pulsedeck.core.timer.Goal
import com.pulsedeck.core.timer.IntervalConfig
import kotlin.test.Test
import kotlin.test.assertEquals

class MappingTest {

    @Test
    fun `treadmill workout survives a round trip through the database row`() {
        val config = IntervalConfig(
            name = "Run/walk to 3.5K", workSec = 180, restSec = 60, rounds = 1,
            goal = Goal.Distance(3_500.0, DistanceSource.Treadmill(9.5, 5.0)),
        )
        val row = config.toEntity(id = 7, now = 0)
        assertEquals(GoalType.TREADMILL, row.goalType)
        assertEquals(config, row.toSaved().config)
    }

    @Test
    fun `gps and rounds workouts round trip`() {
        listOf(
            IntervalConfig(goal = Goal.Distance(5_000.0, DistanceSource.Gps)),
            IntervalConfig.TABATA.copy(sets = 3, setRestSec = 60),
        ).forEach { assertEquals(it, it.toEntity(now = 0).toSaved().config) }
    }

    @Test
    fun `builder draft converts both ways`() {
        val draft = Draft(name = "Hills", goalKind = GoalKind.DISTANCE, source = SourceKind.GPS, goalMeters = 5_000.0)
        val back = Draft.from(draft.toConfig())
        assertEquals("Hills", back.name)
        assertEquals(GoalKind.DISTANCE, back.goalKind)
        assertEquals(SourceKind.GPS, back.source)
        assertEquals(5_000.0, back.goalMeters)
    }

    @Test
    fun `duration steps get coarser as values grow`() {
        assertEquals(25, stepSeconds(20, +1))
        assertEquals(195, stepSeconds(180, +1))
        assertEquals(330, stepSeconds(300, +1))
        assertEquals(300, stepSeconds(330, -1))
        assertEquals(55, stepSeconds(60, -1))
        assertEquals(0, stepSeconds(0, -1))
    }
}
