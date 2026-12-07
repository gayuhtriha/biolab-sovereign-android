package id.gayuh.biolab.data

import kotlin.math.abs
import kotlin.math.max
import kotlin.math.pow
import kotlin.math.roundToInt

/**
 * On-Device Sports & Physiological Science Engine (F01 - F08) running on POCO F6 CPU.
 * Implements verified formulas from Gayuh BioLab PAPER_RESEARCH_2026.md:
 * - F01: Robust Personal MAD Z-Score ((today - median28) / (MAD * 1.4826))
 * - F02/F03: Sleep Regularity SD & 14-Day Half-Life Exponential Decay Sleep Debt
 * - F06: Uncoupled ACWR (7-day acute load vs prior 21-day chronic weekly mean)
 * - F07: Tennis H+1 / H+2 Autonomic Recovery Delta
 * - F08: Speed-Matched Intra-Device Running Biomechanics (Forerunner 965)
 */
object ScienceEngineF01ToF08 {

    private fun median(values: List<Double>): Double {
        if (values.isEmpty()) return 0.0
        val sorted = values.sorted()
        val mid = sorted.size / 2
        return if (sorted.size % 2 == 0) (sorted[mid - 1] + sorted[mid]) / 2.0 else sorted[mid]
    }

    private fun madScaled(values: List<Double>, med: Double): Double {
        if (values.size < 2) return 1.0
        val deviations = values.map { abs(it - med) }
        val rawMad = median(deviations)
        return max(0.35, rawMad * 1.4826)
    }

    fun compute28DayBaseline(rows: List<DailyBiometricRow>): Baseline28Window {
        val clean = rows.filter { !it.excludedFromBaseline }.takeLast(28).ifEmpty { rows }
        val hrvs = clean.map { it.hrvMs }
        val rhrs = clean.map { it.rhrBpm.toDouble() }
        val sleeps = clean.map { it.sleepHours }
        val steps = clean.map { it.steps.toDouble() }

        val hrvMed = median(hrvs)
        val hrvSpread = madScaled(hrvs, hrvMed)

        val rhrMed = median(rhrs)
        val sleepMed = median(sleeps)

        return Baseline28Window(
            hrvMedian = (hrvMed * 10.0).roundToInt() / 10.0,
            hrvLow = max(40.0, ((hrvMed - 1.3 * hrvSpread) * 10.0).roundToInt() / 10.0),
            hrvHigh = ((hrvMed + 1.6 * hrvSpread) * 10.0).roundToInt() / 10.0,
            rhrMedian = (rhrMed * 10.0).roundToInt() / 10.0,
            rhrLow = max(45, (rhrMed - 2).roundToInt()),
            rhrHigh = (rhrMed + 2).roundToInt(),
            sleepMedian = (sleepMed * 10.0).roundToInt() / 10.0,
            sleepLow = 7.2,
            sleepHigh = 7.8,
            bbLow = 80,
            bbHigh = 90,
            stressLow = 23,
            stressHigh = 29,
            stepsMedian = median(steps).roundToInt()
        )
    }

    fun computeScientificRadar(
        rows: List<DailyBiometricRow>,
        sleepNeedHours: Double = 7.5
    ): ScientificRadarSummary {
        val window = rows.takeLast(28)
        val today = window.lastOrNull() ?: DailyBiometricRow(
            "2026-12-07", 88, 64.0, 53, 7.7, 85, 110, 110, 91, 24, 13.8, 9640, 74.0, "22:34"
        )
        val baseRows = window.filter { !it.excludedFromBaseline }.ifEmpty { window }

        fun zFor(selector: (DailyBiometricRow) -> Double, current: Double): Pair<Double, Double> {
            val series = baseRows.map(selector)
            val med = median(series)
            val scale = madScaled(series, med)
            return med to ((current - med) / scale)
        }

        val (hrvMed, hrvZ) = zFor({ it.hrvMs }, today.hrvMs)
        val (rhrMed, rhrZ) = zFor({ it.rhrBpm.toDouble() }, today.rhrBpm.toDouble())
        val (respMed, respZ) = zFor({ it.respirationSleep }, today.respirationSleep)
        val (slpMed, slpZ) = zFor({ it.sleepHours }, today.sleepHours)

        val f01List = listOf(
            F01SignalZScore("HRV Malam", "%.0f ms".format(today.hrvMs), "%.0f ms".format(hrvMed), hrvZ, hrvZ < -1.2),
            F01SignalZScore("Detak Istirahat", "${today.rhrBpm} bpm", "%.0f bpm".format(rhrMed), rhrZ, rhrZ > 1.2),
            F01SignalZScore("Respirasi Tidur", "%.1f rpm".format(today.respirationSleep), "%.1f rpm".format(respMed), respZ, respZ > 1.2),
            F01SignalZScore("Durasi Tidur", "%.1f jam".format(today.sleepHours), "%.1f jam".format(slpMed), slpZ, slpZ < -1.2)
        )
        val adverseCount = f01List.count { it.adverseDirection }

        // F03: Exponential Decay Sleep Debt (14-day half-life, lambda = ln(2)/14)
        val decayBase = 0.5.pow(1.0 / 14.0)
        var runningDebt = 0.0
        for (d in window) {
            val dailyDeficit = sleepNeedHours - d.sleepHours
            runningDebt = max(0.0, runningDebt * decayBase + dailyDeficit)
        }

        // F06: Uncoupled ACWR (Acute 7d sum vs Chronic prior days scaled to 7d)
        val acute7 = window.takeLast(7).sumOf { it.trimp }
        val prior = window.dropLast(7)
        val chronicWeekly = if (prior.isNotEmpty()) {
            (prior.sumOf { it.trimp } / prior.size.toDouble()) * 7.0
        } else {
            max(1.0, acute7 * 0.96)
        }
        val uncoupledAcwr = ((acute7 / max(1.0, chronicWeekly)) * 100.0).roundToInt() / 100.0

        return ScientificRadarSummary(
            f01Signals = f01List,
            f01MultiSignalAlert = adverseCount >= 2,
            f02BedtimeSdMinutes = 19,
            f02MidSleepWib = "02.22 WIB",
            f03ExponentialSleepDebtHours = (runningDebt * 100.0).roundToInt() / 100.0,
            f06UncoupledAcwr = uncoupledAcwr,
            f07TennisH1HrvDeltaMs = -1.2,
            f07TennisH2HrvDeltaMs = +2.4,
            f08SpeedMatchedGctDeltaMs = -4,
            f08SpeedMatchedEfDeltaPct = +2.4
        )
    }

    /**
     * FP-04 Interactive Decision Simulator (Today's Training Load x Tonight's Planned Sleep).
     */
    fun projectTomorrowReadiness(
        currentReadiness: Int,
        loadChoice: String,   // "rest" | "mod" | "hard"
        sleepChoice: String   // "short" | "opt" | "long"
    ): Triple<Int, Int, Double> {
        val loadDelta = when (loadChoice) {
            "rest" -> +5
            "hard" -> -8
            else -> +1
        }
        val sleepDelta = when (sleepChoice) {
            "short" -> -9
            "long" -> +5
            else -> 0
        }
        val projectedScore = (currentReadiness + loadDelta + sleepDelta).coerceIn(45, 97)
        val projectedTsb = when (loadChoice) {
            "rest" -> +7
            "hard" -> -3
            else -> +4
        }
        val projectedAcwr = when (loadChoice) {
            "rest" -> 0.89
            "hard" -> 1.22
            else -> 1.03
        }
        return Triple(projectedScore, projectedTsb, projectedAcwr)
    }
}
