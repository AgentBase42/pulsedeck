package com.pulsedeck.core.timer

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class TimerEngineTest {

    private fun engine(config: IntervalConfig) = TimerEngine(PlanBuilder.build(config))

    @Test
    fun `tabata plan has 8 work and 7 rest segments`() {
        val plan = PlanBuilder.build(IntervalConfig.TABATA.copy(prepareSec = 0))
        assertEquals(8, plan.segments.count { it.type == PhaseType.WORK })
        assertEquals(7, plan.segments.count { it.type == PhaseType.REST })
        assertEquals(230_000L, plan.totalDurationMs)
    }

    @Test
    fun `sets insert set rest between sets only`() {
        val plan = PlanBuilder.build(IntervalConfig(prepareSec = 0, workSec = 45, restSec = 15, rounds = 2, sets = 3, setRestSec = 60))
        assertEquals(
            listOf("WORK", "REST", "WORK", "SET_REST", "WORK", "REST", "WORK", "SET_REST", "WORK", "REST", "WORK"),
            plan.segments.map { it.type.name },
        )
    }

    @Test
    fun `runs through segments and finishes`() {
        val e = engine(IntervalConfig(prepareSec = 0, workSec = 20, restSec = 10, rounds = 2))
        val started = e.start(0)
        assertEquals(PhaseType.WORK, (started.single() as TimerEvent.SegmentStarted).segment.type)

        val atRest = e.tick(20_000)
        assertEquals(PhaseType.REST, atRest.filterIsInstance<TimerEvent.SegmentStarted>().single().segment.type)

        val done = e.tick(50_000)
        assertTrue(TimerEvent.Finished in done)
        assertEquals(TimerStatus.FINISHED, e.status)
        assertEquals(50_000L, e.snapshot(60_000).elapsedMs)
    }

    @Test
    fun `countdown fires once each for 3 2 1`() {
        val e = engine(IntervalConfig(prepareSec = 0, workSec = 10, restSec = 5, rounds = 1))
        e.start(0)
        val counts = (0L..9_900L step 100).flatMap { e.tick(it) }.filterIsInstance<TimerEvent.Countdown>()
        assertEquals(listOf(3, 2, 1), counts.map { it.secondsLeft })
    }

    @Test
    fun `pause stops the clock`() {
        val e = engine(IntervalConfig(prepareSec = 0, workSec = 20, restSec = 10, rounds = 1))
        e.start(0)
        e.tick(6_000)
        e.pause(6_000)
        e.tick(60_000)
        e.resume(60_000)
        val snap = e.snapshot(61_000)
        // 6 s before the pause plus 1 s after resuming; the 54 s paused don't count.
        assertEquals(7_000L, snap.elapsedMs)
        assertEquals(13_000L, snap.segmentRemainingMs)
    }

    @Test
    fun `skip moves to the next segment`() {
        val e = engine(IntervalConfig(prepareSec = 5, workSec = 20, restSec = 10, rounds = 1))
        e.start(0)
        val events = e.skip(1_000)
        assertEquals(PhaseType.WORK, events.filterIsInstance<TimerEvent.SegmentStarted>().single().segment.type)
        assertEquals(20_000L, e.snapshot(1_000).segmentRemainingMs)
    }

    @Test
    fun `one late tick catches up after the device sleeps`() {
        val e = engine(IntervalConfig.TABATA.copy(prepareSec = 0))
        e.start(0)
        e.tick(95_000) // 3 rounds (90 s) plus 5 s into round 4's work
        val snap = e.snapshot(95_000)
        assertEquals(PhaseType.WORK, snap.segment!!.type)
        assertEquals(4, snap.segment!!.round)
        assertEquals(15_000L, snap.segmentRemainingMs)
    }

    @Test
    fun `treadmill distance accumulates from speeds`() {
        val config = IntervalConfig(
            prepareSec = 0, workSec = 180, restSec = 60, rounds = 1,
            goal = Goal.Distance(3_500.0, DistanceSource.Treadmill(9.5, 5.0)),
        )
        val e = engine(config)
        e.start(0)
        e.tick(4 * 60_000L) // one full round
        assertEquals(558.33, e.snapshot(4 * 60_000L).distanceMeters!!, 0.01)

        e.tick(24 * 60_000L + 56_843)
        assertEquals(TimerStatus.FINISHED, e.status)
        assertEquals(3_500.0, e.snapshot(30 * 60_000L).distanceMeters!!, 0.01)
    }

    @Test
    fun `gps goal adds rounds until the distance is covered then cools down`() {
        val config = IntervalConfig(
            prepareSec = 0, workSec = 60, restSec = 30, rounds = 1, cooldownSec = 120,
            goal = Goal.Distance(1_000.0, DistanceSource.Gps),
        )
        val e = engine(config)
        e.start(0)
        // 3 m/s running, 1 m/s walking: a round covers 210 m.
        var meters = 0.0
        var t = 0L
        val events = mutableListOf<TimerEvent>()
        while (e.status == TimerStatus.RUNNING && e.snapshot(t).segment?.type != PhaseType.COOLDOWN) {
            t += 1_000
            meters += if (e.snapshot(t - 1_000).segment?.type == PhaseType.WORK) 3.0 else 1.0
            events += e.tick(t, meters)
        }
        assertTrue(TimerEvent.GoalReached in events)
        assertTrue(events.filterIsInstance<TimerEvent.RoundAdded>().size >= 4)
        assertTrue(meters >= 1_000.0)
        assertEquals(PhaseType.COOLDOWN, e.snapshot(t).segment!!.type)
        // 4 rounds = 840 m, then 160 m of running in round 5 (53.3 s).
        assertEquals(5, e.snapshot(t).segments.maxOf { it.round })
    }

    @Test
    fun `gps projection estimates total rounds from measured pace`() {
        val config = IntervalConfig(prepareSec = 0, workSec = 60, restSec = 30, rounds = 1, goal = Goal.Distance(2_100.0, DistanceSource.Gps))
        val e = engine(config)
        e.start(0)
        var meters = 0.0
        for (s in 1..90) {
            meters += if (s <= 60) 3.0 else 1.0
            e.tick(s * 1_000L, meters)
        }
        // 210 m per round: 2100 m needs 10 rounds.
        assertEquals(10, e.snapshot(90_000).projectedRounds)
    }

    @Test
    fun `format helpers`() {
        assertEquals("1:05", Format.countdown(64_100))
        assertEquals("0:01", Format.countdown(1))
        assertEquals("1:02:05", Format.duration(3_725_000))
    }
}
