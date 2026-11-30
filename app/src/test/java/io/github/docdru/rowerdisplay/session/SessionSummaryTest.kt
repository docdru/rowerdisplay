package io.github.docdru.rowerdisplay.session

import io.github.docdru.rowerdisplay.ble.RowerData
import io.github.docdru.rowerdisplay.ble.SimulatedRower
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SessionSummaryTest {
    @Test
    fun averagesComeFromTheWholeSession() {
        val tracker = SessionTracker(Goal.Time(1200))
        for (s in 0..600) tracker.update(SimulatedRower.dataAt(s), s * 1000L, s * 1000L)
        val state = tracker.state
        val summary = SessionSummary.of(state)

        assertEquals(600, summary.rowingS)
        assertEquals(state.distanceM, summary.distanceM)
        assertEquals(600 * 500.0 / state.distanceM, summary.averagePaceS!!, 1e-9)
        assertTrue(summary.averagePowerW!! > 100)
        assertTrue(summary.averageStrokeRateSpm!! in 20.0..30.0)
        assertEquals(false, summary.goalReached)
        assertEquals(1000L, summary.startedAtWallMs)
        assertEquals(600_000L, summary.endedAtWallMs)
        assertEquals(5, summary.resistanceMostUsed)
        assertEquals(5..5, summary.resistanceRange)
    }

    @Test
    fun onlyFinishedBreaksCountAndEndIsTheLastStroke() {
        val state = SessionState(
            goal = Goal.Time(1200),
            wallClockMs = 500_000L,
            startedAtWallMs = 0L,
            breaks = listOf(Break(100_000L, 160_000L), Break(400_000L, null)),
        )
        val summary = SessionSummary.of(state)
        assertEquals(60, summary.breakS)
        assertEquals(400_000L, summary.endedAtWallMs)
    }

    @Test
    fun mostUsedResistanceAndRange() {
        val state = SessionState(
            goal = Goal.Time(1200),
            resistanceLevel = 7,
            resistanceSeconds = mapOf(7 to 100, 9 to 500, 8 to 20),
        )
        val summary = SessionSummary.of(state)
        assertEquals(9, summary.resistanceMostUsed)
        assertEquals(7..9, summary.resistanceRange)
    }

    @Test
    fun noRowingGivesNoAverages() {
        val state = SessionTracker(Goal.Time(600)).update(RowerData(totalDistanceM = 0), 0L, 0L)
        val summary = SessionSummary.of(state)
        assertNull(summary.averagePaceS)
        assertNull(summary.averagePowerW)
        assertNull(summary.startedAtWallMs)
        assertNull(summary.resistanceRange)
    }

    @Test
    fun inTargetFraction() {
        val history = listOf(120.0, 126.0, 130.0, 140.0).mapIndexed { i, pace ->
            HistoryPoint(i, i * 4, mapOf(Metric.Pace to pace))
        }
        val band = TargetBand(125.0, 135.0)
        assertEquals(0.5, SessionSummary.inTargetFraction(history, Metric.Pace, band)!!, 1e-9)
        assertNull(SessionSummary.inTargetFraction(history, Metric.Power, band))
    }
}
