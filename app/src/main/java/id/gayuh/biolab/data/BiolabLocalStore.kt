package id.gayuh.biolab.data

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper

/**
 * Offline-First Native C++ SQLite WAL Store on POCO F6.
 * Stores years of Garmin Forerunner 965 daily rows, workouts, journal events, N=1 compliance, and Lab MCU panels.
 */
class BiolabLocalStore(context: Context) :
    SQLiteOpenHelper(context, "biolab_sovereign_wal.db", null, 3) {

    init {
        setWriteAheadLoggingEnabled(true)
    }

    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS daily_metrics (
                date TEXT PRIMARY KEY,
                readiness INTEGER NOT NULL,
                hrv_ms REAL NOT NULL,
                rhr_bpm INTEGER NOT NULL,
                sleep_hours REAL NOT NULL,
                sleep_score INTEGER NOT NULL,
                deep_min INTEGER NOT NULL,
                rem_min INTEGER NOT NULL,
                bb_wake INTEGER NOT NULL,
                stress_avg INTEGER NOT NULL,
                resp_sleep REAL NOT NULL,
                steps INTEGER NOT NULL,
                trimp REAL NOT NULL,
                screen_off_wib TEXT,
                excluded INTEGER NOT NULL DEFAULT 0
            )
            """.trimIndent()
        )

        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS journal_events (
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                date TEXT NOT NULL,
                category TEXT NOT NULL,
                note TEXT NOT NULL,
                exclude_baseline INTEGER NOT NULL DEFAULT 0,
                auto_detected INTEGER NOT NULL DEFAULT 0
            )
            """.trimIndent()
        )

        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS lab_markers (
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                date TEXT NOT NULL,
                parameter TEXT NOT NULL,
                value_text TEXT NOT NULL,
                ref_range TEXT NOT NULL,
                norm_pct INTEGER NOT NULL,
                tone TEXT NOT NULL
            )
            """.trimIndent()
        )

        seedInitialSovereignDataset(db)
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        onCreate(db)
    }

    private fun seedInitialSovereignDataset(db: SQLiteDatabase) {
        val sampleDays = listOf(
            DailyBiometricRow("2026-11-24", 80, 57.0, 55, 6.9, 79, 92, 95, 82, 27, 14.1, 8120, 40.0, "22:50"),
            DailyBiometricRow("2026-11-25", 82, 59.0, 54, 7.3, 82, 98, 102, 85, 26, 14.0, 9340, 68.0, "22:38"),
            DailyBiometricRow("2026-11-26", 81, 58.0, 54, 7.1, 80, 94, 98, 84, 26, 13.9, 8650, 25.0, "22:44"),
            DailyBiometricRow("2026-11-27", 84, 61.0, 53, 7.5, 84, 104, 106, 88, 25, 13.8, 10420, 82.0, "22:30"),
            DailyBiometricRow("2026-11-28", 83, 60.0, 54, 7.2, 81, 96, 100, 86, 26, 13.9, 8910, 44.0, "22:41"),
            DailyBiometricRow("2026-11-29", 77, 56.0, 55, 6.6, 75, 84, 88, 79, 29, 14.3, 11200, 90.0, "23:18"),
            DailyBiometricRow("2026-11-30", 83, 60.0, 54, 7.4, 83, 101, 104, 87, 25, 13.9, 7240, 20.0, "22:29"),
            DailyBiometricRow("2026-12-01", 84, 61.0, 53, 7.5, 84, 103, 105, 88, 25, 13.8, 8890, 62.0, "22:32"),
            DailyBiometricRow("2026-12-02", 85, 62.0, 53, 7.6, 84, 105, 108, 89, 24, 13.8, 9760, 75.0, "22:28", true),
            DailyBiometricRow("2026-12-03", 82, 60.0, 54, 7.1, 81, 99, 101, 85, 26, 14.0, 8410, 90.0, "22:40"),
            DailyBiometricRow("2026-12-04", 86, 63.0, 53, 7.5, 85, 108, 108, 90, 24, 13.7, 10180, 46.0, "22:26"),
            DailyBiometricRow("2026-12-05", 85, 61.0, 53, 7.3, 83, 104, 104, 88, 25, 13.8, 9120, 82.0, "22:45"),
            DailyBiometricRow("2026-12-06", 87, 63.0, 53, 7.6, 85, 109, 109, 90, 24, 13.8, 10450, 38.0, "22:31"),
            DailyBiometricRow("2026-12-07", 88, 64.0, 53, 7.7, 85, 110, 110, 91, 24, 13.8, 9640, 74.0, "22:34")
        )
        for (d in sampleDays) {
            insertDayInternal(db, d)
        }

        insertJournalInternal(db, "2026-12-07", "Sensor Layar Android", "Layar POCO F6 terkunci pukul 22.34 WIB -> Latensi tidur 11 mnt", false, true)
        insertJournalInternal(db, "2026-12-07", "Kafein sore", "Stop kopi pukul 13.45 WIB (Uji Mandiri N=1 Hari 5/7)", false, false)
        insertJournalInternal(db, "2026-12-05", "Tenis malam", "Sesi tenis 75 menit selesai 20.45 WIB + elektrolit penuh", false, false)

        insertLabInternal(db, "2026-12-01", "HbA1c Metabolik", "5,1 %", "Rujukan 4,0–5,6 % · Sebelumnya 5,2 % (-0,1)", 62, SemanticTone.RECOVERY)
        insertLabInternal(db, "2026-12-01", "Kolesterol HDL", "58 mg/dL", "Rujukan > 40 mg/dL · Sebelumnya 55 (+3)", 74, SemanticTone.RECOVERY)
        insertLabInternal(db, "2026-12-01", "hs-CRP Inflamasi", "0,6 mg/L", "Rujukan < 1,0 mg/L (Inflamasi Minim)", 38, SemanticTone.RECOVERY)
        insertLabInternal(db, "2026-12-01", "Vitamin D 25-OH", "34 ng/mL", "Rujukan 30–100 ng/mL (Target Atlet 55)", 44, SemanticTone.CONTEXT)
    }

    private fun insertDayInternal(db: SQLiteDatabase, d: DailyBiometricRow) {
        val cv = ContentValues().apply {
            put("date", d.date)
            put("readiness", d.readiness)
            put("hrv_ms", d.hrvMs)
            put("rhr_bpm", d.rhrBpm)
            put("sleep_hours", d.sleepHours)
            put("sleep_score", d.sleepScore)
            put("deep_min", d.deepSleepMinutes)
            put("rem_min", d.remSleepMinutes)
            put("bb_wake", d.bodyBatteryWake)
            put("stress_avg", d.stressAvg)
            put("resp_sleep", d.respirationSleep)
            put("steps", d.steps)
            put("trimp", d.trimp)
            put("screen_off_wib", d.screenOffWib)
            put("excluded", if (d.excludedFromBaseline) 1 else 0)
        }
        db.insertWithOnConflict("daily_metrics", null, cv, SQLiteDatabase.CONFLICT_REPLACE)
    }

    private fun insertJournalInternal(
        db: SQLiteDatabase,
        date: String,
        category: String,
        note: String,
        exclude: Boolean,
        auto: Boolean
    ) {
        val cv = ContentValues().apply {
            put("date", date)
            put("category", category)
            put("note", note)
            put("exclude_baseline", if (exclude) 1 else 0)
            put("auto_detected", if (auto) 1 else 0)
        }
        db.insert("journal_events", null, cv)
    }

    private fun insertLabInternal(
        db: SQLiteDatabase,
        date: String,
        param: String,
        valTxt: String,
        ref: String,
        pct: Int,
        tone: SemanticTone
    ) {
        val cv = ContentValues().apply {
            put("date", date)
            put("parameter", param)
            put("value_text", valTxt)
            put("ref_range", ref)
            put("norm_pct", pct)
            put("tone", tone.name)
        }
        db.insert("lab_markers", null, cv)
    }

    fun upsertDailyRow(row: DailyBiometricRow) {
        insertDayInternal(writableDatabase, row)
    }

    fun getAllDailyRows(): List<DailyBiometricRow> {
        val out = mutableListOf<DailyBiometricRow>()
        readableDatabase.rawQuery("SELECT * FROM daily_metrics ORDER BY date ASC", null).use { c ->
            while (c.moveToNext()) {
                out.add(
                    DailyBiometricRow(
                        date = c.getString(0),
                        readiness = c.getInt(1),
                        hrvMs = c.getDouble(2),
                        rhrBpm = c.getInt(3),
                        sleepHours = c.getDouble(4),
                        sleepScore = c.getInt(5),
                        deepSleepMinutes = c.getInt(6),
                        remSleepMinutes = c.getInt(7),
                        bodyBatteryWake = c.getInt(8),
                        stressAvg = c.getInt(9),
                        respirationSleep = c.getDouble(10),
                        steps = c.getInt(11),
                        trimp = c.getDouble(12),
                        screenOffWib = c.getString(13),
                        excludedFromBaseline = c.getInt(14) == 1
                    )
                )
            }
        }
        return out
    }

    fun addJournalEvent(date: String, category: String, note: String, exclude: Boolean, auto: Boolean) {
        insertJournalInternal(writableDatabase, date, category, note, exclude, auto)
    }

    fun getJournalEvents(): List<JournalEventRecord> {
        val out = mutableListOf<JournalEventRecord>()
        readableDatabase.rawQuery("SELECT id, date, category, note, exclude_baseline, auto_detected FROM journal_events ORDER BY id DESC LIMIT 40", null).use { c ->
            while (c.moveToNext()) {
                out.add(
                    JournalEventRecord(
                        id = c.getLong(0),
                        date = c.getString(1),
                        category = c.getString(2),
                        note = c.getString(3),
                        excludeFromBaseline = c.getInt(4) == 1,
                        autoDetected = c.getInt(5) == 1
                    )
                )
            }
        }
        return out
    }

    fun addLabMarker(date: String, param: String, valueText: String, refRange: String, pct: Int, tone: SemanticTone) {
        insertLabInternal(writableDatabase, date, param, valueText, refRange, pct, tone)
    }

    fun getLabMarkers(): List<LabMarkerRecord> {
        val out = mutableListOf<LabMarkerRecord>()
        readableDatabase.rawQuery("SELECT id, date, parameter, value_text, ref_range, norm_pct, tone FROM lab_markers ORDER BY id DESC", null).use { c ->
            while (c.moveToNext()) {
                val toneEnum = runCatching { SemanticTone.valueOf(c.getString(6)) }.getOrDefault(SemanticTone.RECOVERY)
                out.add(
                    LabMarkerRecord(
                        id = c.getLong(0),
                        date = c.getString(1),
                        parameter = c.getString(2),
                        valueText = c.getString(3),
                        referenceRange = c.getString(4),
                        normalizedPct = c.getInt(5),
                        tone = toneEnum
                    )
                )
            }
        }
        return out
    }

    fun getCuratedSportSessions(): List<SportSessionRecord> {
        return listOf(
            SportSessionRecord(
                id = "run_today",
                date = "Sen, 7 Des 2026",
                startWib = "06.15 WIB",
                category = "lari",
                badge = "Lari Aerobik",
                title = "Lari Pagi Basis Aerobik GOR Satria",
                durationMinutes = 35.7,
                distanceKm = 6.42,
                pacePerKm = "5:34 /km",
                baselinePacePerKm = "5:40 /km",
                avgHr = 142,
                maxHr = 158,
                hrDrop2Min = 31,
                avgCadenceSpm = 176,
                avgPowerW = 238,
                gctMs = 242,
                strideMeters = 1.04,
                verticalOscCm = 7.9,
                verticalRatioPct = 7.6,
                elevationGainM = 42,
                aerobicTe = 3.2,
                anaerobicTe = 0.4,
                efficiencyFactor = 1.49,
                decouplingPct = 1.8,
                trimp = 74.0,
                srpeRating = 4,
                weatherTempC = 25.4,
                verdictBadge = "EF +2,4% vs Baseline",
                verdictTone = SemanticTone.RECOVERY,
                insightExecution = "Pace 6 dtk/km lebih cepat pada HR 142 bpm dibanding baseline 28H; decoupling aerobik 1,8%.",
                insightRecovery = "HR turun 31 bpm dalam 2 menit pertama selesai lari; RHR malam tetap tenang 53 bpm.",
                nextRecommendation = "Siap untuk sesi tenis moderat atau lari tempo 40 menit dalam 24–36 jam ke depan.",
                zones = listOf(
                    SportZoneSlice("Z1", 12, SemanticTone.SLEEP),
                    SportZoneSlice("Z2 Aerobik", 64, SemanticTone.RECOVERY),
                    SportZoneSlice("Z3 Tempo", 20, SemanticTone.SPORT),
                    SportZoneSlice("Z4", 4, SemanticTone.CONTEXT)
                ),
                gpsTrackNormalized = listOf(
                    0.12f to 0.72f, 0.24f to 0.34f, 0.52f to 0.18f, 0.82f to 0.28f,
                    0.88f to 0.62f, 0.64f to 0.84f, 0.30f to 0.82f, 0.14f to 0.70f
                ),
                splits = listOf(
                    SportSplitLap("Km 1", "5:42 /km", 136, 228),
                    SportSplitLap("Km 2", "5:36 /km", 140, 236),
                    SportSplitLap("Km 3", "5:33 /km", 142, 240),
                    SportSplitLap("Km 4", "5:31 /km", 144, 242),
                    SportSplitLap("Km 5", "5:32 /km", 145, 241),
                    SportSplitLap("Km 6,4", "5:29 /km", 146, 244)
                )
            ),
            SportSessionRecord(
                id = "tennis_sat",
                date = "Sab, 5 Des 2026",
                startWib = "19.30 WIB",
                category = "tenis",
                badge = "Tenis Raket",
                title = "Sesi Tenis Malam Lapangan Keras",
                durationMinutes = 75.0,
                distanceKm = null,
                pacePerKm = null,
                baselinePacePerKm = null,
                avgHr = 138,
                maxHr = 169,
                hrDrop2Min = 29,
                avgCadenceSpm = null,
                avgPowerW = null,
                gctMs = null,
                strideMeters = null,
                aerobicTe = 3.4,
                anaerobicTe = 2.1,
                efficiencyFactor = null,
                decouplingPct = null,
                trimp = 82.0,
                srpeRating = 6,
                weatherTempC = 26.8,
                verdictBadge = "Pulih Malam 100%",
                verdictTone = SemanticTone.RECOVERY,
                insightExecution = "Interval ledakan singkat (15% Z4–Z5) melatih VO2max & kelincahan tanpa monoton.",
                insightRecovery = "Selesai pukul 20.45 + elektrolit menjaga HRV H+1 di 63 ms & H+2 memantul ke 64 ms.",
                nextRecommendation = "Batas emas tenis malammu: selesai sebelum 21.00 WIB agar tidur dalam tidak terpotong.",
                zones = listOf(
                    SportZoneSlice("Z1", 18, SemanticTone.SLEEP),
                    SportZoneSlice("Z2", 38, SemanticTone.RECOVERY),
                    SportZoneSlice("Z3", 29, SemanticTone.SPORT),
                    SportZoneSlice("Z4–Z5", 15, SemanticTone.ALERT)
                )
            ),
            SportSessionRecord(
                id = "run_thu",
                date = "Kam, 3 Des 2026",
                startWib = "16.40 WIB",
                category = "lari",
                badge = "Lari Tempo",
                title = "Lari Sore Tempo Purwokerto",
                durationMinutes = 42.1,
                distanceKm = 8.10,
                pacePerKm = "5:12 /km",
                baselinePacePerKm = "5:18 /km",
                avgHr = 151,
                maxHr = 171,
                hrDrop2Min = 33,
                avgCadenceSpm = 179,
                avgPowerW = 256,
                gctMs = 236,
                strideMeters = 1.07,
                verticalOscCm = 7.6,
                verticalRatioPct = 7.1,
                elevationGainM = 64,
                aerobicTe = 3.8,
                anaerobicTe = 1.1,
                efficiencyFactor = 1.51,
                decouplingPct = 1.9,
                trimp = 90.0,
                srpeRating = 6,
                weatherTempC = 28.2,
                verdictBadge = "Decoupling 1,9% Solid",
                verdictTone = SemanticTone.SPORT,
                insightExecution = "44% durasi terkunci di Zona 3 Tempo pada 256 W dengan GCT efisien 236 ms.",
                insightRecovery = "HRV H+1 tetap di dalam baseline (60 ms) lalu naik ke 63 ms pada H+2.",
                nextRecommendation = "1 sesi tempo ~90 TRIMP per pekan ideal untuk mendongkrak CTL 42 harimu.",
                zones = listOf(
                    SportZoneSlice("Z1", 8, SemanticTone.SLEEP),
                    SportZoneSlice("Z2", 34, SemanticTone.RECOVERY),
                    SportZoneSlice("Z3 Tempo", 44, SemanticTone.SPORT),
                    SportZoneSlice("Z4 Ambang", 14, SemanticTone.CONTEXT)
                ),
                gpsTrackNormalized = listOf(
                    0.08f to 0.80f, 0.22f to 0.50f, 0.44f to 0.22f, 0.72f to 0.16f,
                    0.90f to 0.44f, 0.76f to 0.78f, 0.42f to 0.86f, 0.10f to 0.80f
                ),
                splits = listOf(
                    SportSplitLap("Km 1–2", "5:20 /km", 145, 246),
                    SportSplitLap("Km 3–5", "5:08 /km", 153, 261),
                    SportSplitLap("Km 6–8,1", "5:10 /km", 155, 259)
                )
            )
        )
    }
}
