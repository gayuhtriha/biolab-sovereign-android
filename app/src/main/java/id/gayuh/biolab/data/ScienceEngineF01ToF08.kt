package id.gayuh.biolab.data

import kotlin.math.abs
import kotlin.math.ln
import kotlin.math.max
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sqrt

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

    private fun stdDev(values: List<Double>): Double {
        if (values.size < 2) return 0.0
        val mean = values.average()
        val variance = values.sumOf { (it - mean) * (it - mean) } / values.size.toDouble()
        return sqrt(variance)
    }

    fun compute28DayBaseline(rows: List<DailyBiometricRow>): Baseline28Window {
        val clean = rows.filter { !it.excludedFromBaseline }.takeLast(28).ifEmpty { rows }
        val hrvs = clean.map { it.hrvMs }.filter { it > 10.0 }.ifEmpty { listOf(61.0) }
        val rhrs = clean.map { it.rhrBpm.toDouble() }.filter { it > 30.0 }.ifEmpty { listOf(53.0) }
        val sleeps = clean.filter { !it.offWristSleep && it.sleepHours >= 1.5 }.map { it.sleepHours }.ifEmpty { listOf(7.4) }
        val steps = clean.map { it.steps.toDouble() }.filter { it > 0.0 }.ifEmpty { listOf(9000.0) }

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

    /**
     * Computes Autonomic, Sleep Architecture, & PMC Metrics:
     * - Honors exact server blocks (`bebanLatihan`, `pitaHrv`, `hrMalam`, `kerataanMinggu`) when present!
     * - Excludes off-wrist sleep nights (`offWristSleep = true`) so taking off the watch NEVER distorts sleep stages!
     */
    fun computeAdvancedPhysiology(
        rows: List<DailyBiometricRow>,
        sessions: List<SportSessionRecord>,
        overrides: ServerPhysiologyOverrides = ServerPhysiologyOverrides()
    ): AdvancedPhysiologyMetrics {
        if (rows.isEmpty()) return AdvancedPhysiologyMetrics()

        val today = rows.last()
        val validHrv7 = rows.takeLast(7).map { it.hrvMs }.filter { it > 10.0 }.ifEmpty { listOf(today.hrvMs) }
        val meanHrv7 = validHrv7.average().coerceAtLeast(1.0)
        val sdHrv7 = stdDev(validHrv7)
        val computedCv = ((sdHrv7 / meanHrv7) * 1000.0).roundToInt() / 10.0
        val cvPct = overrides.hrvCvPct ?: computedCv
        val lnVal = overrides.lnRmssd ?: ((ln(today.hrvMs.coerceAtLeast(10.0)) * 100.0).roundToInt() / 100.0)

        val autoStatus = when {
            cvPct < 2.2 && today.hrvMs > meanHrv7 + 4 -> "Waspada Kejenuhan Parasimpatik"
            cvPct > 8.5 -> "Fluktuasi Simpatik Tinggi"
            today.hrvMs >= meanHrv7 - 1.5 -> "Parasimpatik Prima & Stabil"
            else -> "Pemulihan Aktif Berjalan"
        }

        // Use most recent night where the watch was actually worn to sleep!
        val latestWornSleepRow = rows.lastOrNull { !it.offWristSleep && it.sleepHours >= 1.5 } ?: today
        val lastNightWasOffWrist = today.offWristSleep || today.sleepHours < 1.5

        val totalSleepMin = (latestWornSleepRow.sleepHours * 60.0).roundToInt().coerceAtLeast(60)
        val rawDeep = latestWornSleepRow.deepSleepMinutes.coerceIn(0, (totalSleepMin * 0.60).roundToInt())
        val rawRem = latestWornSleepRow.remSleepMinutes.coerceIn(0, (totalSleepMin * 0.60).roundToInt())
        val deepMin = if (rawDeep + rawRem > totalSleepMin - 20) (totalSleepMin * 0.22).roundToInt() else rawDeep
        val remMin = if (rawDeep + rawRem > totalSleepMin - 20) (totalSleepMin * 0.23).roundToInt() else rawRem
        val lightMin = (totalSleepMin - deepMin - remMin).coerceAtLeast(15)
        val deepPct = ((deepMin * 100.0) / totalSleepMin).roundToInt()
        val remPct = ((remMin * 100.0) / totalSleepMin).roundToInt()
        val lightPct = (100 - deepPct - remPct).coerceAtLeast(5)

        // Exponentially weighted PMC (CTL 42d & ATL 7d), overridden by exact BioLab server `bebanLatihan` when available!
        var ctl = rows.first().trimp
        var atl = rows.first().trimp
        val kCtl = 1.0 / 42.0
        val kAtl = 1.0 / 7.0
        for (r in rows) {
            ctl += (r.trimp - ctl) * kCtl
            atl += (r.trimp - atl) * kAtl
        }
        val ctlInt = overrides.ctl ?: ctl.roundToInt()
        val atlInt = overrides.atl ?: atl.roundToInt()
        val tsbInt = overrides.tsb ?: (ctlInt - atlInt)

        val trimp7 = rows.takeLast(7).map { it.trimp }
        val rawSd7 = stdDev(trimp7)
        val computedMonotony = if (trimp7.sum() < 5.0) {
            0.0
        } else if (rawSd7 < 1.0) {
            1.35
        } else {
            ((trimp7.average() / rawSd7.coerceAtLeast(10.0)) * 100.0).roundToInt() / 100.0
        }.coerceIn(0.0, 3.5)
        val monotony = overrides.monotony ?: computedMonotony
        val weeklyStrain = (trimp7.sum() * monotony.coerceAtLeast(0.6)).roundToInt()

        val latestRunEf = sessions.firstOrNull { it.efficiencyFactor != null }?.efficiencyFactor ?: 1.49
        val estVo2 = (((15.3 * (188.0 / today.rhrBpm.coerceAtLeast(44))) * 0.86 + latestRunEf * 3.8) * 10.0).roundToInt() / 10.0
        val nadirHr = overrides.nadirHrBpm ?: (latestWornSleepRow.rhrBpm - 5).coerceAtLeast(42)

        return AdvancedPhysiologyMetrics(
            lnRmssd = lnVal,
            hrvCv7dPct = cvPct,
            autonomicStatus = autoStatus,
            nadirSleepHrBpm = nadirHr,
            deepSleepMinutes = deepMin,
            remSleepMinutes = remMin,
            lightSleepMinutes = lightMin,
            deepSleepPct = deepPct,
            remSleepPct = remPct,
            lightSleepPct = lightPct,
            sleepReferenceDate = latestWornSleepRow.date,
            lastNightOffWrist = lastNightWasOffWrist,
            respirationSleepBrpm = latestWornSleepRow.respirationSleep,
            ctlFitness42d = ctlInt,
            atlFatigue7d = atlInt,
            tsbForm = tsbInt,
            monotony7d = monotony,
            weeklyStrainTrimp = weeklyStrain,
            estimatedVo2Max = estVo2,
            aerobicEfficiencyFactor = latestRunEf
        )
    }

    fun computeScientificRadar(
        rows: List<DailyBiometricRow>,
        sleepNeedHours: Double = 7.5,
        overrides: ServerPhysiologyOverrides = ServerPhysiologyOverrides()
    ): ScientificRadarSummary {
        val window = rows.takeLast(28)
        val today = window.lastOrNull() ?: DailyBiometricRow(
            "2026-12-07", 88, 64.0, 53, 7.7, 85, 110, 110, 91, 24, 13.8, 9640, 74.0, "22:34"
        )
        val baseRows = window.filter { !it.excludedFromBaseline }.ifEmpty { window }

        fun zFor(selector: (DailyBiometricRow) -> Double?, current: Double): Pair<Double, Double> {
            val series = baseRows.mapNotNull(selector)
            if (series.isEmpty()) return current to 0.0
            val med = median(series)
            val scale = madScaled(series, med)
            return med to ((current - med) / scale)
        }

        val latestValidSleep = window.lastOrNull { !it.offWristSleep && it.sleepHours >= 1.5 } ?: today
        val (hrvMed, hrvZ) = zFor({ it.hrvMs.takeIf { v -> v > 10.0 } }, today.hrvMs)
        val (rhrMed, rhrZ) = zFor({ it.rhrBpm.toDouble().takeIf { v -> v > 30.0 } }, today.rhrBpm.toDouble())
        val (respMed, respZ) = zFor({ it.respirationSleep.takeIf { v -> v > 6.0 } }, latestValidSleep.respirationSleep)
        val (slpMed, slpZ) = zFor({ if (!it.offWristSleep && it.sleepHours >= 1.5) it.sleepHours else null }, latestValidSleep.sleepHours)

        val f01List = listOf(
            F01SignalZScore("HRV Malam", "${Fmt.dec0(today.hrvMs)} ms", "${Fmt.dec0(hrvMed)} ms", hrvZ, hrvZ < -1.2),
            F01SignalZScore("Detak Istirahat", "${today.rhrBpm} bpm", "${Fmt.dec0(rhrMed)} bpm", rhrZ, rhrZ > 1.2),
            F01SignalZScore("Respirasi Tidur", "${Fmt.dec1(latestValidSleep.respirationSleep)} rpm", "${Fmt.dec1(respMed)} rpm", respZ, respZ > 1.2),
            F01SignalZScore("Durasi Tidur", "${Fmt.dec1(latestValidSleep.sleepHours)} jam", "${Fmt.dec1(slpMed)} jam", slpZ, slpZ < -1.2)
        )
        val adverseCount = f01List.count { it.adverseDirection }

        // Exponential Sleep Debt: ONLY accumulate on nights where the watch was worn (`!offWristSleep`),
        // decaying naturally on off-wrist nights instead of adding +7.5h fake debt!
        val decayBase = 0.5.pow(1.0 / 14.0)
        var runningDebt = 0.0
        for (d in window) {
            if (d.offWristSleep || d.sleepHours < 1.0) {
                runningDebt *= decayBase
            } else {
                val dailyDeficit = sleepNeedHours - d.sleepHours
                runningDebt = max(0.0, runningDebt * decayBase + dailyDeficit)
            }
        }
        val finalDebt = overrides.sleepDebtHours ?: ((runningDebt * 100.0).roundToInt() / 100.0).coerceAtMost(14.0)

        val acute7 = window.takeLast(7).sumOf { it.trimp }
        val prior = window.dropLast(7)
        val chronicWeekly = if (prior.isNotEmpty()) {
            (prior.sumOf { it.trimp } / prior.size.toDouble()) * 7.0
        } else {
            max(1.0, acute7 * 0.96)
        }
        val computedAcwr = if (acute7 < 5.0 && chronicWeekly < 5.0) 1.0 else ((acute7 / max(10.0, chronicWeekly)) * 100.0).roundToInt() / 100.0
        val uncoupledAcwr = overrides.acwr ?: computedAcwr

        return ScientificRadarSummary(
            f01Signals = f01List,
            f01MultiSignalAlert = adverseCount >= 2,
            f02BedtimeSdMinutes = 19,
            f02MidSleepWib = "02.22 WIB",
            f03ExponentialSleepDebtHours = finalDebt,
            f06UncoupledAcwr = uncoupledAcwr,
            f07TennisH1HrvDeltaMs = -1.2,
            f07TennisH2HrvDeltaMs = +2.4,
            f08SpeedMatchedGctDeltaMs = -4,
            f08SpeedMatchedEfDeltaPct = +2.4
        )
    }

    fun projectTomorrowReadiness(
        currentReadiness: Int,
        loadChoice: String,
        sleepChoice: String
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
