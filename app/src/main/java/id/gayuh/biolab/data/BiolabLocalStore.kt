package id.gayuh.biolab.data

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper

/**
 * 100% Zero-Dummy Native SQLite WAL Store (DB v6):
 * - Adds persistent `srpe_rating` + `gps_json` + `exec_note` + `rec_note` columns to `sport_sessions_live`
 *   so subjective sRPE ratings (`1..10`), GPS routes, and post-sport analysis survive app restarts and re-syncs!
 */
class BiolabLocalStore(context: Context) :
    SQLiteOpenHelper(context, "biolab_sovereign_wal.db", null, 6) {

    init {
        setWriteAheadLoggingEnabled(true)
        ensureV6Columns()
        purgeAllLegacyDummyRows()
    }

    override fun onCreate(db: SQLiteDatabase) {
        createTables(db)
    }

    private fun createTables(db: SQLiteDatabase) {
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
                excluded INTEGER NOT NULL DEFAULT 0,
                is_sample INTEGER NOT NULL DEFAULT 0,
                off_wrist_sleep INTEGER NOT NULL DEFAULT 0
            )
            """.trimIndent()
        )

        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS sport_sessions_live (
                id TEXT PRIMARY KEY,
                sort_ts TEXT NOT NULL,
                date_label TEXT NOT NULL,
                start_wib TEXT NOT NULL,
                category TEXT NOT NULL,
                badge TEXT NOT NULL,
                title TEXT NOT NULL,
                duration_min REAL NOT NULL,
                distance_km REAL,
                pace_str TEXT,
                avg_hr INTEGER NOT NULL,
                max_hr INTEGER NOT NULL,
                avg_cadence INTEGER,
                avg_power INTEGER,
                elev_m INTEGER,
                calories INTEGER,
                aerobic_te REAL,
                anaerobic_te REAL,
                trimp REAL NOT NULL,
                z1 INTEGER NOT NULL,
                z2 INTEGER NOT NULL,
                z3 INTEGER NOT NULL,
                z4 INTEGER NOT NULL,
                z5 INTEGER NOT NULL,
                srpe_rating INTEGER,
                gps_json TEXT,
                exec_note TEXT,
                rec_note TEXT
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
                auto_detected INTEGER NOT NULL DEFAULT 0,
                is_cloud INTEGER NOT NULL DEFAULT 0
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
                tone TEXT NOT NULL,
                is_cloud INTEGER NOT NULL DEFAULT 0
            )
            """.trimIndent()
        )
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        createTables(db)
        runCatching { db.execSQL("ALTER TABLE daily_metrics ADD COLUMN is_sample INTEGER NOT NULL DEFAULT 0") }
        runCatching { db.execSQL("ALTER TABLE daily_metrics ADD COLUMN off_wrist_sleep INTEGER NOT NULL DEFAULT 0") }
        runCatching { db.execSQL("ALTER TABLE journal_events ADD COLUMN is_cloud INTEGER NOT NULL DEFAULT 0") }
        runCatching { db.execSQL("ALTER TABLE lab_markers ADD COLUMN is_cloud INTEGER NOT NULL DEFAULT 0") }
        runCatching { db.execSQL("ALTER TABLE sport_sessions_live ADD COLUMN srpe_rating INTEGER") }
        runCatching { db.execSQL("ALTER TABLE sport_sessions_live ADD COLUMN gps_json TEXT") }
        runCatching { db.execSQL("ALTER TABLE sport_sessions_live ADD COLUMN exec_note TEXT") }
        runCatching { db.execSQL("ALTER TABLE sport_sessions_live ADD COLUMN rec_note TEXT") }
        purgeDummyRowsInternal(db)
    }

    private fun ensureV6Columns() {
        runCatching {
            val db = writableDatabase
            runCatching { db.execSQL("ALTER TABLE sport_sessions_live ADD COLUMN srpe_rating INTEGER") }
            runCatching { db.execSQL("ALTER TABLE sport_sessions_live ADD COLUMN gps_json TEXT") }
            runCatching { db.execSQL("ALTER TABLE sport_sessions_live ADD COLUMN exec_note TEXT") }
            runCatching { db.execSQL("ALTER TABLE sport_sessions_live ADD COLUMN rec_note TEXT") }
        }
    }

    fun purgeAllLegacyDummyRows() {
        runCatching {
            purgeDummyRowsInternal(writableDatabase)
        }
    }

    private fun purgeDummyRowsInternal(db: SQLiteDatabase) {
        runCatching {
            db.execSQL("DELETE FROM daily_metrics WHERE is_sample = 1")
            db.execSQL(
                """
                DELETE FROM lab_markers
                WHERE date = '2026-12-01'
                  AND parameter IN ('HbA1c Metabolik', 'Kolesterol HDL', 'hs-CRP Inflamasi', 'Vitamin D 25-OH')
                """.trimIndent()
            )
            db.execSQL(
                """
                DELETE FROM journal_events
                WHERE category = 'Sensor Layar Android'
                   OR note LIKE '%Uji Mandiri N=1 Hari%'
                   OR note LIKE '%Latensi tidur 11 mnt%'
                   OR note LIKE '%Stop kopi pukul 13.45 WIB%'
                """.trimIndent()
            )
        }
    }

    fun purgeSampleDaysBeforeLiveSync() {
        purgeAllLegacyDummyRows()
    }

    fun getSavedSrpeMap(): Map<String, Int> {
        val map = mutableMapOf<String, Int>()
        runCatching {
            readableDatabase.rawQuery(
                "SELECT id, srpe_rating FROM sport_sessions_live WHERE srpe_rating IS NOT NULL",
                null
            ).use { c ->
                while (c.moveToNext()) {
                    map[c.getString(0)] = c.getInt(1)
                }
            }
        }
        return map
    }

    fun updateSportSessionSrpe(sessionId: String, rpe: Int) {
        runCatching {
            val cv = ContentValues().apply { put("srpe_rating", rpe.coerceIn(1, 10)) }
            writableDatabase.update("sport_sessions_live", cv, "id = ?", arrayOf(sessionId))
        }
    }

    private fun insertDayInternal(db: SQLiteDatabase, d: DailyBiometricRow, isSample: Boolean = false) {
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
            put("is_sample", if (isSample) 1 else 0)
            put("off_wrist_sleep", if (d.offWristSleep) 1 else 0)
        }
        db.insertWithOnConflict("daily_metrics", null, cv, SQLiteDatabase.CONFLICT_REPLACE)
    }

    private fun insertJournalInternal(
        db: SQLiteDatabase,
        date: String,
        category: String,
        note: String,
        exclude: Boolean,
        auto: Boolean,
        isCloud: Boolean = false
    ) {
        val cv = ContentValues().apply {
            put("date", date)
            put("category", category)
            put("note", note)
            put("exclude_baseline", if (exclude) 1 else 0)
            put("auto_detected", if (auto) 1 else 0)
            put("is_cloud", if (isCloud) 1 else 0)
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
        tone: SemanticTone,
        isCloud: Boolean = false
    ) {
        val cv = ContentValues().apply {
            put("date", date)
            put("parameter", param)
            put("value_text", valTxt)
            put("ref_range", ref)
            put("norm_pct", pct)
            put("tone", tone.name)
            put("is_cloud", if (isCloud) 1 else 0)
        }
        db.insert("lab_markers", null, cv)
    }

    private fun getDailyRowInternal(db: SQLiteDatabase, date: String): DailyBiometricRow? {
        return db.rawQuery(
            "SELECT date, readiness, hrv_ms, rhr_bpm, sleep_hours, sleep_score, deep_min, rem_min, bb_wake, stress_avg, resp_sleep, steps, trimp, screen_off_wib, excluded, off_wrist_sleep FROM daily_metrics WHERE date = ? LIMIT 1",
            arrayOf(date)
        ).use { c ->
            if (!c.moveToFirst()) null
            else DailyBiometricRow(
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
                excludedFromBaseline = c.getInt(14) == 1,
                offWristSleep = c.getInt(15) == 1
            )
        }
    }

    fun upsertDailyRow(row: DailyBiometricRow, isSample: Boolean = false) {
        insertDayInternal(writableDatabase, row, isSample)
    }

    fun upsertDailyRowMerged(
        date: String,
        isSample: Boolean = false,
        merge: (existing: DailyBiometricRow?) -> DailyBiometricRow?
    ): Boolean {
        val db = writableDatabase
        db.beginTransaction()
        return try {
            val existing = getDailyRowInternal(db, date)
            val merged = merge(existing)
            if (merged != null) {
                insertDayInternal(db, merged, isSample)
                db.setTransactionSuccessful()
                true
            } else {
                false
            }
        } finally {
            db.endTransaction()
        }
    }

    fun replaceCloudJournalEvents(cloudEvents: List<JournalEventRecord>) {
        runCatching {
            val db = writableDatabase
            db.execSQL("DELETE FROM journal_events WHERE is_cloud = 1")
            for (ev in cloudEvents) {
                insertJournalInternal(db, ev.date, ev.category, ev.note, ev.excludeFromBaseline, ev.autoDetected, isCloud = true)
            }
        }
    }

    fun replaceCloudLabMarkers(cloudLabs: List<LabMarkerRecord>) {
        runCatching {
            val db = writableDatabase
            db.execSQL("DELETE FROM lab_markers WHERE is_cloud = 1")
            for (m in cloudLabs) {
                insertLabInternal(db, m.date, m.parameter, m.valueText, m.referenceRange, m.normalizedPct, m.tone, isCloud = true)
            }
        }
    }

    fun deleteJournalEvent(id: Long) {
        runCatching {
            writableDatabase.delete("journal_events", "id = ?", arrayOf(id.toString()))
        }
    }

    fun deleteLabMarker(id: Long) {
        runCatching {
            writableDatabase.delete("lab_markers", "id = ?", arrayOf(id.toString()))
        }
    }

    private fun encodeGpsTrack(pts: List<Pair<Float, Float>>): String? {
        if (pts.size < 2) return null
        return pts.take(120).joinToString(";") { "${(it.first * 1000f).toInt()},${(it.second * 1000f).toInt()}" }
    }

    private fun decodeGpsTrack(raw: String?): List<Pair<Float, Float>> {
        if (raw.isNullOrBlank()) return emptyList()
        return raw.split(";").mapNotNull { tok ->
            val parts = tok.split(",")
            if (parts.size == 2) {
                val x = parts[0].toIntOrNull() ?: return@mapNotNull null
                val y = parts[1].toIntOrNull() ?: return@mapNotNull null
                (x / 1000f).coerceIn(0f, 1f) to (y / 1000f).coerceIn(0f, 1f)
            } else null
        }
    }

    fun upsertLiveSportSession(s: SportSessionRecord, sortTimestamp: String) {
        val z1 = s.zones.getOrNull(0)?.percent ?: 0
        val z2 = s.zones.getOrNull(1)?.percent ?: 0
        val z3 = s.zones.getOrNull(2)?.percent ?: 0
        val z4 = s.zones.getOrNull(3)?.percent ?: 0
        val z5 = s.zones.getOrNull(4)?.percent ?: 0
        val cv = ContentValues().apply {
            put("id", s.id)
            put("sort_ts", sortTimestamp)
            put("date_label", s.date)
            put("start_wib", s.startWib)
            put("category", s.category)
            put("badge", s.badge)
            put("title", s.title)
            put("duration_min", s.durationMinutes)
            if (s.distanceKm != null) put("distance_km", s.distanceKm) else putNull("distance_km")
            if (s.pacePerKm != null) put("pace_str", s.pacePerKm) else putNull("pace_str")
            put("avg_hr", s.avgHr)
            put("max_hr", s.maxHr)
            if (s.avgCadenceSpm != null) put("avg_cadence", s.avgCadenceSpm) else putNull("avg_cadence")
            if (s.avgPowerW != null) put("avg_power", s.avgPowerW) else putNull("avg_power")
            if (s.elevationGainM != null) put("elev_m", s.elevationGainM) else putNull("elev_m")
            if (s.caloriesKcal != null) put("calories", s.caloriesKcal) else putNull("calories")
            if (s.aerobicTe != null) put("aerobic_te", s.aerobicTe) else putNull("aerobic_te")
            if (s.anaerobicTe != null) put("anaerobic_te", s.anaerobicTe) else putNull("anaerobic_te")
            put("trimp", s.trimp)
            put("z1", z1)
            put("z2", z2)
            put("z3", z3)
            put("z4", z4)
            put("z5", z5)
            if (s.srpeRating != null) put("srpe_rating", s.srpeRating) else putNull("srpe_rating")
            val gpsStr = encodeGpsTrack(s.gpsTrackNormalized)
            if (gpsStr != null) put("gps_json", gpsStr) else putNull("gps_json")
            put("exec_note", s.insightExecution)
            put("rec_note", s.insightRecovery)
        }
        writableDatabase.insertWithOnConflict("sport_sessions_live", null, cv, SQLiteDatabase.CONFLICT_REPLACE)
    }

    fun getLiveOrFallbackSportSessions(): List<SportSessionRecord> {
        val live = mutableListOf<SportSessionRecord>()
        runCatching {
            readableDatabase.rawQuery(
                "SELECT id, date_label, start_wib, category, badge, title, duration_min, distance_km, pace_str, avg_hr, max_hr, avg_cadence, avg_power, elev_m, calories, aerobic_te, anaerobic_te, trimp, z1, z2, z3, z4, z5, srpe_rating, gps_json, exec_note, rec_note FROM sport_sessions_live ORDER BY sort_ts DESC LIMIT 40",
                null
            ).use { c ->
                while (c.moveToNext()) {
                    val dist = if (c.isNull(7)) null else c.getDouble(7)
                    val pace = if (c.isNull(8)) null else c.getString(8)
                    val avgHr = c.getInt(9)
                    val maxHr = c.getInt(10)
                    val cad = if (c.isNull(11)) null else c.getInt(11)
                    val pow = if (c.isNull(12)) null else c.getInt(12)
                    val elev = if (c.isNull(13)) null else c.getInt(13)
                    val cal = if (c.isNull(14)) null else c.getInt(14)
                    val aerTe = if (c.isNull(15)) null else c.getDouble(15)
                    val anaTe = if (c.isNull(16)) null else c.getDouble(16)
                    val trimp = c.getDouble(17)
                    val z1 = c.getInt(18)
                    val z2 = c.getInt(19)
                    val z3 = c.getInt(20)
                    val z4 = c.getInt(21)
                    val z5 = c.getInt(22)
                    val srpe = if (c.isNull(23)) null else c.getInt(23)
                    val gps = if (c.isNull(24)) emptyList() else decodeGpsTrack(c.getString(24))
                    val execNote = if (c.isNull(25)) null else c.getString(25)
                    val recNote = if (c.isNull(26)) null else c.getString(26)
                    val ef = if (pow != null && avgHr > 80) {
                        ((pow.toDouble() / avgHr.toDouble()) * 100.0).toInt() / 100.0
                    } else null

                    live.add(
                        SportSessionRecord(
                            id = c.getString(0),
                            date = c.getString(1),
                            startWib = c.getString(2),
                            category = c.getString(3),
                            badge = c.getString(4),
                            title = c.getString(5),
                            durationMinutes = c.getDouble(6),
                            distanceKm = dist,
                            pacePerKm = pace,
                            baselinePacePerKm = null,
                            avgHr = avgHr,
                            maxHr = maxHr,
                            hrDrop2Min = 0,
                            avgCadenceSpm = cad,
                            avgPowerW = pow,
                            gctMs = null,
                            strideMeters = null,
                            elevationGainM = elev,
                            caloriesKcal = cal,
                            aerobicTe = aerTe,
                            anaerobicTe = anaTe,
                            efficiencyFactor = ef,
                            decouplingPct = null,
                            trimp = trimp,
                            srpeRating = srpe,
                            weatherTempC = null,
                            verdictBadge = when {
                                srpe != null && aerTe != null -> "TE ${Fmt.dec1(aerTe)} · RPE $srpe"
                                aerTe != null -> "TE ${Fmt.dec1(aerTe)}"
                                srpe != null -> "RPE $srpe/10"
                                else -> "Garmin Asli"
                            },
                            verdictTone = SemanticTone.RECOVERY,
                            insightExecution = execNote?.takeIf { it.isNotBlank() } ?: "Data sesi asli Garmin Forerunner 965 ($avgHr / $maxHr bpm).",
                            insightRecovery = recNote?.takeIf { it.isNotBlank() } ?: "Distribusi zona detak: Z2 $z2% · Z3 $z3% · Z4-Z5 ${z4 + z5}%.",
                            nextRecommendation = "Ketuk untuk melihat rincian metrik sesi, rute GPS & beban sRPE.",
                            zones = listOf(
                                SportZoneSlice("Z1", z1, SemanticTone.SLEEP),
                                SportZoneSlice("Z2", z2, SemanticTone.RECOVERY),
                                SportZoneSlice("Z3", z3, SemanticTone.SPORT),
                                SportZoneSlice("Z4", z4, SemanticTone.CONTEXT),
                                SportZoneSlice("Z5", z5, SemanticTone.ALERT)
                            ),
                            gpsTrackNormalized = gps
                        )
                    )
                }
            }
        }
        return live
    }

    fun getAllDailyRows(): List<DailyBiometricRow> {
        val out = mutableListOf<DailyBiometricRow>()
        runCatching {
            readableDatabase.rawQuery(
                "SELECT date, readiness, hrv_ms, rhr_bpm, sleep_hours, sleep_score, deep_min, rem_min, bb_wake, stress_avg, resp_sleep, steps, trimp, screen_off_wib, excluded, off_wrist_sleep FROM daily_metrics WHERE is_sample = 0 ORDER BY date ASC",
                null
            ).use { c ->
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
                            excludedFromBaseline = c.getInt(14) == 1,
                            offWristSleep = c.getInt(15) == 1
                        )
                    )
                }
            }
        }
        return out
    }

    fun addJournalEvent(date: String, category: String, note: String, exclude: Boolean, auto: Boolean) {
        insertJournalInternal(writableDatabase, date, category, note, exclude, auto, isCloud = false)
    }

    fun getJournalEvents(): List<JournalEventRecord> {
        val out = mutableListOf<JournalEventRecord>()
        runCatching {
            readableDatabase.rawQuery(
                "SELECT id, date, category, note, exclude_baseline, auto_detected FROM journal_events ORDER BY date DESC, id DESC LIMIT 50",
                null
            ).use { c ->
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
        }
        return out
    }

    fun addLabMarker(date: String, param: String, valueText: String, refRange: String, pct: Int, tone: SemanticTone) {
        insertLabInternal(writableDatabase, date, param, valueText, refRange, pct, tone, isCloud = false)
    }

    fun getLabMarkers(): List<LabMarkerRecord> {
        val out = mutableListOf<LabMarkerRecord>()
        runCatching {
            readableDatabase.rawQuery(
                "SELECT id, date, parameter, value_text, ref_range, norm_pct, tone FROM lab_markers ORDER BY date DESC, id DESC",
                null
            ).use { c ->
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
        }
        return out
    }
}
