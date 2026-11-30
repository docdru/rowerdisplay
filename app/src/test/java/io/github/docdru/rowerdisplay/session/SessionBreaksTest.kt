package io.github.docdru.rowerdisplay.session

import io.github.docdru.rowerdisplay.ble.RowerData
import io.github.docdru.rowerdisplay.ble.SimulatedRower
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** Wall-clock start, breaks, goal time and resistance, as the wall-clock disc needs them. */
class SessionBreaksTest {
    private val wallStart = 1_000_000_000L

    private fun wall(second: Int) = wallStart + second * 1000L

    /** Rows [rowFor] seconds, stands still [pauseFor] seconds, then rows [rowAgain] more. */
    private fun rowPauseRow(rowFor: Int, pauseFor: Int, rowAgain: Int): SessionTracker {
        val tracker = SessionTracker(Goal.Time(1200))
        for (s in 0..rowFor) tracker.update(SimulatedRower.dataAt(s), s * 1000L, wall(s))
        val stopped = SimulatedRower.dataAt(rowFor).copy(instantaneousPaceS = 0)
        for (s in rowFor + 1..rowFor + pauseFor) tracker.update(stopped, s * 1000L, wall(s))
        for (k in rowFor + 1..rowFor + rowAgain) {
            val s = k + pauseFor
            tracker.update(SimulatedRower.dataAt(k), s * 1000L, wall(s))
        }
        return tracker
    }

    @Test
    fun startIsTheFirstStrokeNotTheFirstUpdate() {
        val tracker = SessionTracker(Goal.Time(600))
        tracker.update(RowerData(totalDistanceM = 0), 0L, wall(0))
        tracker.update(RowerData(totalDistanceM = 0), 5_000L, wall(5))
        assertNull(tracker.state.startedAtWallMs)
        tracker.update(RowerData(totalDistanceM = 3), 6_000L, wall(6))
        assertEquals(wall(6), tracker.state.startedAtWallMs)
    }

    @Test
    fun aBreakRunsFromTheLastStrokeToTheNextOne() {
        val state = rowPauseRow(rowFor = 60, pauseFor = 120, rowAgain = 30).state
        assertEquals(listOf(Break(wall(60), wall(181))), state.breaks)
        assertEquals(90, state.elapsedS)
    }

    @Test
    fun anOngoingBreakHasNoEndYet() {
        val state = rowPauseRow(rowFor = 60, pauseFor = 30, rowAgain = 0).state
        assertEquals(listOf(Break(wall(60), null)), state.breaks)
    }

    @Test
    fun shortPausesAreNotBreaks() {
        val pausing = rowPauseRow(rowFor = 60, pauseFor = 8, rowAgain = 0).state
        assertEquals(emptyList<Break>(), pausing.breaks)
        val resumed = rowPauseRow(rowFor = 60, pauseFor = 8, rowAgain = 20).state
        assertEquals(emptyList<Break>(), resumed.breaks)
    }

    @Test
    fun goalTimeIsRecordedOnce() {
        val tracker = SessionTracker(Goal.Time(30))
        for (s in 0..60) tracker.update(SimulatedRower.dataAt(s), s * 1000L, wall(s))
        assertEquals(wall(30), tracker.state.goalReachedAtWallMs)
    }

    @Test
    fun resistanceIsCountedPerRowingSecond() {
        val tracker = SessionTracker(Goal.Time(600))
        for (s in 0..10) {
            val level = if (s <= 4) 7 else 9
            tracker.update(
                RowerData(totalDistanceM = s * 4, resistanceLevel = level),
                s * 1000L,
                wall(s),
            )
        }
        val state = tracker.state
        assertEquals(9, state.resistanceLevel)
        assertEquals(mapOf(7 to 4, 9 to 6), state.resistanceSeconds)
    }

    @Test
    fun resistanceIsKnownBeforeRowing() {
        val state = SessionTracker(Goal.Time(600))
            .update(RowerData(totalDistanceM = 0, resistanceLevel = 3), 0L, wall(0))
        assertEquals(3, state.resistanceLevel)
        assertEquals(emptyMap<Int, Int>(), state.resistanceSeconds)
    }
}
