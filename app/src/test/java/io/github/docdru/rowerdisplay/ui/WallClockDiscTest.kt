package io.github.docdru.rowerdisplay.ui

import io.github.docdru.rowerdisplay.session.Break
import io.github.docdru.rowerdisplay.ui.components.ArcKind
import io.github.docdru.rowerdisplay.ui.components.DiscArc
import io.github.docdru.rowerdisplay.ui.components.HOUR_MS
import io.github.docdru.rowerdisplay.ui.components.discArcs
import io.github.docdru.rowerdisplay.ui.components.minuteFraction
import java.time.Instant
import java.time.ZoneOffset
import org.junit.Assert.assertEquals
import org.junit.Test

class WallClockDiscTest {
    private val start = Instant.parse("2026-11-30T14:33:00Z").toEpochMilli()

    private fun at(minutes: Int) = start + minutes * 60_000L

    @Test
    fun minuteFractionFollowsTheLocalClock() {
        assertEquals(33f / 60f, minuteFraction(start, ZoneOffset.UTC), 1e-6f)
        // At +05:30 14:33 UTC is 20:03 local.
        assertEquals(3f / 60f, minuteFraction(start, ZoneOffset.ofHoursMinutes(5, 30)), 1e-6f)
    }

    @Test
    fun beforeTheFirstStrokeTheWholeGoalLiesAhead() {
        val arcs = discArcs(at(0), startedAtWallMs = null, breaks = emptyList(), remainingS = 1200)
        assertEquals(listOf(DiscArc(at(0), at(20), ArcKind.Remaining)), arcs)
    }

    @Test
    fun aBreakStaysEmptyAndPushesTheEndLater() {
        // Rowed 14:33–14:40 and 14:42–14:48, seven minutes left: ends 14:55.
        val arcs = discArcs(
            nowWallMs = at(15),
            startedAtWallMs = at(0),
            breaks = listOf(Break(at(7), at(9))),
            remainingS = 7 * 60,
        )
        assertEquals(
            listOf(
                DiscArc(at(0), at(7), ArcKind.Rowed),
                DiscArc(at(9), at(15), ArcKind.Rowed),
                DiscArc(at(15), at(22), ArcKind.Remaining),
            ),
            arcs,
        )
    }

    @Test
    fun anOngoingBreakEndsNow() {
        val arcs = discArcs(at(10), at(0), listOf(Break(at(7), null)), remainingS = 13 * 60)
        assertEquals(
            listOf(
                DiscArc(at(0), at(7), ArcKind.Rowed),
                DiscArc(at(10), at(23), ArcKind.Remaining),
            ),
            arcs,
        )
    }

    @Test
    fun timeOverIsTheLastRowedStretch() {
        // 20-minute goal, two minutes over, with a break inside the time over.
        val arcs = discArcs(at(23), at(0), listOf(Break(at(21), at(22))), remainingS = -120)
        assertEquals(
            listOf(
                DiscArc(at(0), at(20), ArcKind.Rowed),
                DiscArc(at(20), at(21), ArcKind.Over),
                DiscArc(at(22), at(23), ArcKind.Over),
            ),
            arcs,
        )
    }

    @Test
    fun onlyTheNextHourFits() {
        val arcs = discArcs(at(30), at(0), emptyList(), remainingS = 90 * 60)
        // The remaining hour covers the whole disc, so the rowed past is not shown.
        assertEquals(listOf(DiscArc(at(30), at(30) + HOUR_MS, ArcKind.Remaining)), arcs)
    }

    @Test
    fun thePastIsCutWhereTheRemainingPartWouldOverlapIt() {
        val arcs = discArcs(at(50), at(0), emptyList(), remainingS = 20 * 60)
        assertEquals(
            listOf(
                DiscArc(at(10), at(50), ArcKind.Rowed),
                DiscArc(at(50), at(70), ArcKind.Remaining),
            ),
            arcs,
        )
    }
}
