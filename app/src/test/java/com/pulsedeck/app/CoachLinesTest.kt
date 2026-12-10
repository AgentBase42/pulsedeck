package com.pulsedeck.app

import com.pulsedeck.app.session.CoachLines
import com.pulsedeck.app.session.CoachStyle
import com.pulsedeck.app.session.CueMoment
import com.pulsedeck.app.session.cueMoment
import com.pulsedeck.core.timer.IntervalConfig
import com.pulsedeck.core.timer.PhaseType
import com.pulsedeck.core.timer.Segment
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class CoachLinesTest {
    @Test
    fun `plain style says only the phase name`() {
        assertEquals("Work", CoachLines.phase(CoachStyle.PLAIN, CueMoment.WORK, "Work", 30_000))
        assertEquals("Workout complete", CoachLines.moment(CoachStyle.PLAIN, CueMoment.FINISH, "Workout complete"))
    }

    @Test
    fun `short phases get no tail`() {
        assertEquals("Rest", CoachLines.phase(CoachStyle.HYPE, CueMoment.REST, "Rest", 5_000))
    }

    @Test
    fun `styled line starts with the phase name`() {
        val line = CoachLines.phase(CoachStyle.DRILL, CueMoment.WORK, "Burpees", 20_000, Random(1))
        assertTrue(line.startsWith("Burpees. "), line)
    }

    @Test
    fun `every style has a line for every moment`() {
        for (style in CoachStyle.entries.filter { it != CoachStyle.PLAIN }) {
            for (moment in CueMoment.entries) {
                assertTrue(CoachLines.lines(style, moment).isNotEmpty(), "$style $moment")
            }
        }
    }

    @Test
    fun `last work block is detected for fixed rounds`() {
        val config = IntervalConfig(rounds = 4, sets = 2)
        assertEquals(CueMoment.LAST_WORK, cueMoment(Segment(PhaseType.WORK, 20_000, round = 4, set = 2), config))
        assertEquals(CueMoment.WORK, cueMoment(Segment(PhaseType.WORK, 20_000, round = 4, set = 1), config))
        assertEquals(CueMoment.REST, cueMoment(Segment(PhaseType.REST, 10_000, round = 4, set = 2), config))
    }
}
