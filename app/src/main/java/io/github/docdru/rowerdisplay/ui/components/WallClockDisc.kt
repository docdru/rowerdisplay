package io.github.docdru.rowerdisplay.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import io.github.docdru.rowerdisplay.session.Break
import io.github.docdru.rowerdisplay.ui.theme.LocalRowerColors
import java.time.Instant
import java.time.ZoneId
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlinx.coroutines.delay

/** The disc shows one hour of the real clock, like the minute hand's dial. */
const val HOUR_MS = 3_600_000L

/** Where on the minute dial [wallMs] falls: 0 at the full hour, 0.5 at half past. */
internal fun minuteFraction(wallMs: Long, zone: ZoneId): Float {
    val time = Instant.ofEpochMilli(wallMs).atZone(zone)
    val seconds = time.minute * 60 + time.second + time.nano / 1e9
    return (seconds / 3600.0).toFloat()
}

internal enum class ArcKind { Rowed, Remaining, Over }

/** One coloured stretch of the disc, in wall-clock time. */
internal data class DiscArc(val startWallMs: Long, val endWallMs: Long, val kind: ArcKind)

/**
 * The stretches the wall-clock disc colours. Rowed time since [startedAtWallMs] minus the
 * [breaks] is faint; the last stretch past the goal (negative [remainingS]) is in the
 * goal-passed colour; the time still to row runs from now on. Only the next hour fits on
 * the disc, so the remaining time is capped at an hour and the past is cut where the
 * remaining part would overlap it.
 */
internal fun discArcs(
    nowWallMs: Long,
    startedAtWallMs: Long?,
    breaks: List<Break>,
    remainingS: Int,
): List<DiscArc> {
    val remainingMs = min(remainingS.coerceAtLeast(0) * 1000L, HOUR_MS)
    val windowStart = nowWallMs - HOUR_MS + remainingMs

    val rowed = ArrayList<Pair<Long, Long>>()
    if (startedAtWallMs != null) {
        var cursor: Long = startedAtWallMs
        for (b in breaks.sortedBy { it.startWallMs }) {
            val breakStart = min(b.startWallMs, nowWallMs)
            if (breakStart > cursor) rowed += cursor to breakStart
            cursor = max(cursor, b.end(nowWallMs))
        }
        if (cursor < nowWallMs) rowed += cursor to nowWallMs
    }

    val arcs = ArrayList<DiscArc>()
    var overMs = if (remainingS < 0) -remainingS * 1000L else 0L
    for ((start, end) in rowed.asReversed()) {
        val overPart = min(overMs, end - start)
        if (overPart > 0) arcs += DiscArc(end - overPart, end, ArcKind.Over)
        if (end - overPart > start) arcs += DiscArc(start, end - overPart, ArcKind.Rowed)
        overMs -= overPart
    }
    val past = arcs.mapNotNull { arc ->
        if (arc.endWallMs <= windowStart) {
            null
        } else {
            arc.copy(startWallMs = max(arc.startWallMs, windowStart))
        }
    }.sortedBy { it.startWallMs }
    return if (remainingMs > 0) {
        past + DiscArc(nowWallMs, nowWallMs + remainingMs, ArcKind.Remaining)
    } else {
        past
    }
}

/** The wall-clock time, updated once a second while shown. */
@Composable
fun rememberWallClockMs(): Long {
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(1_000L - now % 1_000L)
            now = System.currentTimeMillis()
        }
    }
    return now
}

/**
 * Time goal: a minute dial aligned with the real clock. Rowed time is faint, breaks stay
 * empty, and the time still to row is a solid wedge from the hand (now) to the expected
 * end, so the end moves later during a break. Past the goal the time over is drawn in
 * the goal-passed colour. A bright tick marks the start.
 */
@Composable
fun WallClockDisc(
    nowWallMs: Long,
    startedAtWallMs: Long?,
    breaks: List<Break>,
    remainingS: Int,
    modifier: Modifier = Modifier,
    zone: ZoneId = ZoneId.systemDefault(),
) {
    val colors = LocalRowerColors.current
    val measurer = rememberTextMeasurer()
    val arcs = remember(nowWallMs, startedAtWallMs, breaks, remainingS) {
        discArcs(nowWallMs, startedAtWallMs, breaks, remainingS)
    }
    val description =
        if (remainingS >= 0) "$remainingS seconds left" else "${-remainingS} seconds over"
    Canvas(modifier = modifier.semantics { contentDescription = description }) {
        val radius = size.minDimension / 2
        val discRadius = radius * 0.88f
        val topLeft = center - Offset(discRadius, discRadius)
        val discSize = Size(discRadius * 2, discRadius * 2)

        fun direction(wallMs: Long): Offset {
            val angle = minuteFraction(wallMs, zone) * 2 * PI
            return Offset(sin(angle).toFloat(), -cos(angle).toFloat())
        }

        drawCircle(colors.surface, discRadius, center)
        arcs.forEach { arc ->
            val color = when (arc.kind) {
                ArcKind.Rowed -> colors.goal.copy(alpha = 0.28f)
                ArcKind.Remaining -> colors.goal
                ArcKind.Over -> colors.goalPassed
            }
            drawArc(
                color = color,
                startAngle = minuteFraction(arc.startWallMs, zone) * 360f - 90f,
                sweepAngle = (arc.endWallMs - arc.startWallMs).toFloat() / HOUR_MS * 360f,
                useCenter = true,
                topLeft = topLeft,
                size = discSize,
            )
        }

        for (i in 0 until 12) {
            val angle = i * PI / 6
            val dir = Offset(sin(angle).toFloat(), -cos(angle).toFloat())
            drawLine(
                color = colors.tick,
                start = center + dir * (radius * 0.93f),
                end = center + dir * radius,
                strokeWidth = radius * 0.035f,
            )
        }

        val labelStyle = TextStyle(color = colors.textMuted, fontSize = (radius * 0.14f).toSp())
        listOf("00", "15", "30", "45").forEachIndexed { i, text ->
            val angle = i * PI / 2
            val dir = Offset(sin(angle).toFloat(), -cos(angle).toFloat())
            val layout = measurer.measure(text, labelStyle)
            val at = center + dir * (discRadius * 0.78f)
            drawText(
                layout,
                topLeft = at - Offset(layout.size.width / 2f, layout.size.height / 2f),
            )
        }

        if (startedAtWallMs != null && nowWallMs - startedAtWallMs < HOUR_MS) {
            val dir = direction(startedAtWallMs)
            drawLine(
                color = colors.text,
                start = center + dir * (discRadius * 0.84f),
                end = center + dir * radius,
                strokeWidth = radius * 0.04f,
                cap = StrokeCap.Round,
            )
        }

        drawLine(
            color = colors.text,
            start = center,
            end = center + direction(nowWallMs) * (radius * 0.97f),
            strokeWidth = radius * 0.045f,
            cap = StrokeCap.Round,
        )
        drawCircle(colors.background, discRadius * 0.06f, center)
    }
}
