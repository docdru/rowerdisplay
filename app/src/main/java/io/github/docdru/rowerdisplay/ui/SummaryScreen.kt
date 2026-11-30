package io.github.docdru.rowerdisplay.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.material3.Button
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.docdru.rowerdisplay.session.GraphMargin
import io.github.docdru.rowerdisplay.session.Metric
import io.github.docdru.rowerdisplay.session.SessionState
import io.github.docdru.rowerdisplay.session.SessionSummary
import io.github.docdru.rowerdisplay.session.TargetBand
import io.github.docdru.rowerdisplay.ui.components.AutoSizeText
import io.github.docdru.rowerdisplay.ui.components.SessionGraph
import io.github.docdru.rowerdisplay.ui.components.goalLabel
import io.github.docdru.rowerdisplay.ui.theme.LocalRowerColors
import java.time.ZoneId
import kotlin.math.roundToInt

/** Everything the summary screen shows. */
data class SummaryUiState(
    val session: SessionState,
    val targets: Map<Metric, TargetBand>,
    val margins: Map<Metric, Double> = GraphMargin.defaults,
    /** The graph starts with the value that was in the middle slot. */
    val graphMetric: Metric = Metric.Pace,
    val zone: ZoneId = ZoneId.systemDefault(),
    val is24Hour: Boolean = true,
)

/** "Resistance 9", or "Resistance 9 (7–9)" when the level changed during the session. */
internal fun resistanceText(summary: SessionSummary): String? {
    val level = summary.resistanceMostUsed ?: return null
    val range = summary.resistanceRange
    return if (range == null || range.first == range.last) {
        "Resistance $level"
    } else {
        "Resistance $level (${range.first}–${range.last})"
    }
}

/** "Mon 30 Nov · 14:33–14:55 · goal 20:00 reached · 2:00 breaks". */
internal fun summaryLine(
    summary: SessionSummary,
    session: SessionState,
    zone: ZoneId,
    is24Hour: Boolean,
): String {
    val start = summary.startedAtWallMs ?: return "No rowing recorded"
    val parts = mutableListOf(
        formatDay(start, zone),
        formatTimeOfDay(start, zone, is24Hour) + "–" +
            formatTimeOfDay(summary.endedAtWallMs, zone, is24Hour),
        "goal ${goalLabel(session.goal)} " + if (summary.goalReached) "reached" else "not reached",
    )
    if (summary.breakS > 0) parts += "${formatClock(summary.breakS)} breaks"
    return parts.joinToString(" · ")
}

/**
 * Shown after End is confirmed: the session's numbers, static, and its graph. Tapping
 * pace, power or stroke rate shows that value in the graph. "Continue rowing" goes back
 * to the session; "Done" ends it for good. Nothing is saved yet (M7).
 */
@Composable
fun SummaryScreen(
    state: SummaryUiState,
    onContinue: () -> Unit,
    onDone: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = LocalRowerColors.current
    val session = state.session
    val summary = remember(session) { SessionSummary.of(session) }
    var graphMetric by rememberSaveable { mutableStateOf(state.graphMetric) }
    val band = state.targets[graphMetric]
    val inTarget = band?.let { SessionSummary.inTargetFraction(session.history, graphMetric, it) }

    BoxWithConstraints(modifier = modifier.fillMaxSize().background(colors.background)) {
        val dims = Dimensions.forHeight(maxHeight)
        Column(modifier = Modifier.fillMaxSize()) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(2f)
                    .padding(horizontal = dims.padding, vertical = dims.padding / 2),
                verticalArrangement = Arrangement.spacedBy(dims.gap / 3),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(modifier = Modifier.weight(1f)) {
                        Row(verticalAlignment = Alignment.Bottom) {
                            BasicText(
                                text = "Session finished",
                                maxLines = 1,
                                style = TextStyle(
                                    color = colors.text,
                                    fontSize = dims.labelSize * 1.4f,
                                    fontWeight = FontWeight.SemiBold,
                                ),
                            )
                            resistanceText(summary)?.let {
                                BasicText(
                                    text = "   $it",
                                    maxLines = 1,
                                    style = TextStyle(
                                        color = colors.text,
                                        fontSize = dims.labelSize,
                                        fontFeatureSettings = "tnum",
                                    ),
                                )
                            }
                        }
                        BasicText(
                            text = summaryLine(summary, session, state.zone, state.is24Hour),
                            maxLines = 1,
                            style = TextStyle(
                                color = colors.textMuted,
                                fontSize = dims.labelSize,
                                fontFeatureSettings = "tnum",
                            ),
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedButton(onClick = onContinue) {
                            Text("Continue rowing", fontSize = dims.labelSize)
                        }
                        Button(onClick = onDone) {
                            Text("Done", fontSize = dims.labelSize)
                        }
                    }
                }

                val tiles = listOf(
                    Tile("Rowing time", formatClock(summary.rowingS)),
                    Tile("Distance m", formatMetres(summary.distanceM)),
                    Tile("Avg pace /500 m", Metric.Pace.format(summary.averagePaceS), Metric.Pace),
                    Tile("Avg power W", Metric.Power.format(summary.averagePowerW), Metric.Power),
                    Tile(
                        "Avg rate spm",
                        Metric.StrokeRate.format(summary.averageStrokeRateSpm),
                        Metric.StrokeRate,
                    ),
                    Tile("Strokes", Metric.Strokes.format(summary.strokes)),
                    Tile("Calories kcal", Metric.Calories.format(summary.calories)),
                    Tile(
                        "${graphMetric.label} in target %",
                        inTarget?.let { (it * 100).roundToInt().toString() } ?: "–",
                    ),
                )
                tiles.chunked(4).forEach { row ->
                    Row(
                        modifier = Modifier.fillMaxWidth().weight(1f),
                        horizontalArrangement = Arrangement.spacedBy(dims.gap / 3),
                    ) {
                        row.forEach { tile ->
                            StatTile(
                                tile = tile,
                                selected = tile.graphMetric == graphMetric,
                                onClick = tile.graphMetric?.let { m -> { graphMetric = m } },
                                dims = dims,
                                modifier = Modifier.weight(1f).fillMaxHeight(),
                            )
                        }
                    }
                }
            }
            SessionGraph(
                state = session,
                metric = graphMetric,
                target = band,
                margin = state.margins[graphMetric],
                average = summary.average(graphMetric),
                showNow = false,
                labelSize = dims.labelSize,
                padding = dims.padding,
                modifier = Modifier.fillMaxWidth().weight(1f),
            )
        }
    }
}

/** One number on the summary; [graphMetric] makes it a switch for the graph. */
private data class Tile(val label: String, val value: String, val graphMetric: Metric? = null)

@Composable
private fun StatTile(
    tile: Tile,
    selected: Boolean,
    onClick: (() -> Unit)?,
    dims: Dimensions,
    modifier: Modifier = Modifier,
) {
    val colors = LocalRowerColors.current
    val shape = RoundedCornerShape(12.dp)
    Column(
        modifier = modifier
            .background(colors.surface, shape)
            .then(if (selected) Modifier.border(2.dp, colors.target, shape) else Modifier)
            .then(
                if (onClick != null) {
                    Modifier.clickable(role = Role.Button, onClick = onClick)
                } else {
                    Modifier
                },
            )
            .padding(horizontal = 12.dp, vertical = 8.dp),
    ) {
        BasicText(
            text = tile.label.uppercase(),
            maxLines = 1,
            style = TextStyle(
                color = colors.textMuted,
                fontSize = dims.labelSize * 0.9f,
                fontWeight = FontWeight.SemiBold,
                letterSpacing = (dims.labelSize.value * 0.06f).sp,
            ),
        )
        Box(modifier = Modifier.fillMaxWidth().weight(1f)) {
            AutoSizeText(
                text = tile.value,
                style = TextStyle(
                    color = colors.text,
                    fontWeight = FontWeight.SemiBold,
                    fontFeatureSettings = "tnum",
                ),
                maxFontSize = dims.labelSize * 2.8f,
                modifier = Modifier.fillMaxSize(),
            )
        }
    }
}
