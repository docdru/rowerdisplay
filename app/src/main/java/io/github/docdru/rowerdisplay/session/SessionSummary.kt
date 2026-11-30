package io.github.docdru.rowerdisplay.session

/** The numbers on the summary screen, worked out once from the ended session. */
data class SessionSummary(
    val rowingS: Int,
    val distanceM: Int,
    /** Seconds per 500 m over the whole session: rowing time divided by distance. */
    val averagePaceS: Double?,
    val averagePowerW: Double?,
    val averageStrokeRateSpm: Double?,
    val strokes: Double?,
    val calories: Double?,
    /** Sum of the finished breaks; the pause before End is not a break. */
    val breakS: Int,
    val startedAtWallMs: Long?,
    /** The last stroke, or the latest update if rowing never paused. */
    val endedAtWallMs: Long,
    val goalReached: Boolean,
    /** The level rowed at for the longest time, and the lowest and highest level used. */
    val resistanceMostUsed: Int?,
    val resistanceRange: IntRange?,
) {
    /** The average of a momentary [metric], for the dashed line in the graph. */
    fun average(metric: Metric): Double? = when (metric) {
        Metric.Pace -> averagePaceS
        Metric.Power -> averagePowerW
        Metric.StrokeRate -> averageStrokeRateSpm
        else -> null
    }

    companion object {
        fun of(state: SessionState): SessionSummary {
            val finished = state.breaks.filter { it.endWallMs != null }
            val ongoing = state.breaks.lastOrNull()?.takeIf { it.endWallMs == null }
            val levels = state.resistanceSeconds
            return SessionSummary(
                rowingS = state.elapsedS,
                distanceM = state.distanceM,
                averagePaceS = if (state.distanceM > 0) {
                    state.elapsedS * 500.0 / state.distanceM
                } else {
                    null
                },
                averagePowerW = averageOf(state.history, Metric.Power),
                averageStrokeRateSpm = averageOf(state.history, Metric.StrokeRate),
                strokes = state.values[Metric.Strokes],
                calories = state.values[Metric.Calories],
                breakS = (finished.sumOf { it.end(state.wallClockMs) - it.startWallMs } / 1000)
                    .toInt(),
                startedAtWallMs = state.startedAtWallMs,
                endedAtWallMs = ongoing?.startWallMs ?: state.wallClockMs,
                goalReached = state.goalReached,
                resistanceMostUsed = levels.maxByOrNull { it.value }?.key
                    ?: state.resistanceLevel,
                resistanceRange = if (levels.isEmpty()) {
                    null
                } else {
                    levels.keys.min()..levels.keys.max()
                },
            )
        }

        /** Mean of a metric over the history: one point per rowing second. */
        fun averageOf(history: List<HistoryPoint>, metric: Metric): Double? {
            val values = history.mapNotNull { it.values[metric] }
            return if (values.isEmpty()) null else values.average()
        }

        /** Share (0..1) of the rowing seconds in which [metric] was inside [band]. */
        fun inTargetFraction(
            history: List<HistoryPoint>,
            metric: Metric,
            band: TargetBand,
        ): Double? {
            val values = history.mapNotNull { it.values[metric] }
            if (values.isEmpty()) return null
            return values.count { it >= band.low && it <= band.high }.toDouble() / values.size
        }
    }
}
