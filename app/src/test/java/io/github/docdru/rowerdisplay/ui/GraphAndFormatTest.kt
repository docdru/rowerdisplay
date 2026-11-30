package io.github.docdru.rowerdisplay.ui

import io.github.docdru.rowerdisplay.session.Goal
import io.github.docdru.rowerdisplay.session.SessionState
import io.github.docdru.rowerdisplay.session.TargetBand
import io.github.docdru.rowerdisplay.ui.components.GraphRange
import io.github.docdru.rowerdisplay.ui.components.graphRange
import io.github.docdru.rowerdisplay.ui.components.narrowDigitGroups
import java.time.Instant
import java.time.ZoneOffset
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class GraphAndFormatTest {
    @Test
    fun fixedRangeIgnoresOutliers() {
        val range = graphRange(listOf(120f, 130f, 190f), TargetBand(125.0, 135.0), margin = 10.0)
        assertEquals(GraphRange(115f, 145f), range)
    }

    @Test
    fun withoutMarginTheRangeFollowsTheData() {
        val range = graphRange(listOf(100f, 200f), TargetBand(125.0, 135.0), margin = null)!!
        assertEquals(88f, range.low, 1e-4f)
        assertEquals(212f, range.high, 1e-4f)
        assertNull(graphRange(emptyList(), null, null))
    }

    @Test
    fun onlySpacesBetweenDigitsAreNarrowed() {
        val text = narrowDigitGroups("+1 720 m")
        assertEquals("+1 720 m", text.text)
        assertEquals(1, text.spanStyles.size)
        assertEquals(2, text.spanStyles.single().start)
        assertEquals(3, text.spanStyles.single().end)
    }

    @Test
    fun timeOfDay() {
        val wall = Instant.parse("2026-11-30T14:03:00Z").toEpochMilli()
        assertEquals("14:03", formatTimeOfDay(wall, ZoneOffset.UTC))
        assertEquals("2:03", formatTimeOfDay(wall, ZoneOffset.UTC, is24Hour = false))
        val midnight = Instant.parse("2026-11-30T00:05:00Z").toEpochMilli()
        assertEquals("12:05", formatTimeOfDay(midnight, ZoneOffset.UTC, is24Hour = false))
    }

    @Test
    fun timeSpanBeforeAndAfterTheStart() {
        val now = Instant.parse("2026-11-30T14:48:00Z").toEpochMilli()
        val notStarted = SessionState(goal = Goal.Time(1200), wallClockMs = now)
        assertEquals("ends 15:08", timeSpanText(notStarted, ZoneOffset.UTC, true))
        val started = notStarted.copy(
            elapsedS = 780,
            startedAtWallMs = Instant.parse("2026-11-30T14:33:00Z").toEpochMilli(),
        )
        assertEquals("14:33 → 14:55", timeSpanText(started, ZoneOffset.UTC, true))
    }
}
