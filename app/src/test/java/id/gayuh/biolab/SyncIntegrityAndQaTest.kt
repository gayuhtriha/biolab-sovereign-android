package id.gayuh.biolab

import id.gayuh.biolab.data.AndroidPassiveSensors
import id.gayuh.biolab.data.DailyBiometricRow
import id.gayuh.biolab.data.PRODUCTION_NEXUS_URL
import id.gayuh.biolab.data.mergeDailyBiometricJson
import id.gayuh.biolab.data.normalizeProductionNexusUrl
import id.gayuh.biolab.network.extractDeepAccordionMarkdown
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant
import java.util.TimeZone
import java.util.concurrent.Callable
import java.util.concurrent.Executors

class SyncIntegrityAndQaTest {

    private val json = Json { ignoreUnknownKeys = true }

    private fun obj(raw: String): JsonObject = json.parseToJsonElement(raw) as JsonObject

    @Test
    fun partialHrvNullKeepsRowAndPreservesExistingHrv() {
        val existing = DailyBiometricRow(
            date = "2026-12-19",
            readiness = 50,
            hrvMs = 74.0,
            rhrBpm = 54,
            sleepHours = 5.5,
            sleepScore = 62,
            deepSleepMinutes = 82,
            remSleepMinutes = 94,
            bodyBatteryWake = 78,
            stressAvg = 26,
            respirationSleep = 14.2,
            steps = 3000,
            trimp = 48.5
        )
        val payload = obj(
            """
            {
              "metric_date": "2026-12-19",
              "hrv_overnight_ms": null,
              "readiness_index": 64,
              "rhr_bpm": 52,
              "recovery_sleep_score": 71,
              "summary": {
                "sleep_hours": 6.8,
                "steps": 6200
              }
            }
            """.trimIndent()
        )
        val merged = mergeDailyBiometricJson(payload, existing)
        assertNotNull("Row wajib tetap disimpan meski hrv_overnight_ms null", merged)
        assertEquals(74.0, merged!!.hrvMs, 0.001)
        assertEquals(64, merged.readiness)
        assertEquals(52, merged.rhrBpm)
        assertEquals(71, merged.sleepScore)
        assertEquals(6.8, merged.sleepHours, 0.001)
        assertEquals(6200, merged.steps)
        // Anti-overwrite: field remote absent wajib mempertahankan nilai lokal riil
        assertEquals(82, merged.deepSleepMinutes)
        assertEquals(94, merged.remSleepMinutes)
        assertEquals(78, merged.bodyBatteryWake)
        assertEquals(26, merged.stressAvg)
        assertEquals(14.2, merged.respirationSleep, 0.001)
        assertEquals(48.5, merged.trimp, 0.001)
    }

    @Test
    fun missingOrBlankMetricDateReturnsNull() {
        assertNull(mergeDailyBiometricJson(obj("""{"hrv_overnight_ms": 70}"""), null))
        assertNull(mergeDailyBiometricJson(obj("""{"metric_date": "   ", "hrv_overnight_ms": 70}"""), null))
    }

    @Test
    fun explicitRemoteTrimpZeroUpdatesWithoutOverwritingMissingFields() {
        val existing = DailyBiometricRow(
            date = "2026-12-19",
            readiness = 50,
            hrvMs = 70.0,
            rhrBpm = 54,
            sleepHours = 6.0,
            sleepScore = 65,
            deepSleepMinutes = 80,
            remSleepMinutes = 90,
            bodyBatteryWake = 72,
            stressAvg = 22,
            respirationSleep = 14.0,
            steps = 4000,
            trimp = 65.0
        )
        val payload = obj(
            """
            {
              "metric_date": "2026-12-19",
              "summary": {
                "trimp": 0.0,
                "body_battery_wake": 84
              }
            }
            """.trimIndent()
        )
        val merged = mergeDailyBiometricJson(payload, existing)!!
        assertEquals(0.0, merged.trimp, 0.001)
        assertEquals(84, merged.bodyBatteryWake)
        assertEquals(80, merged.deepSleepMinutes)
        assertEquals(22, merged.stressAvg)
    }

    @Test
    fun newRowWithoutOptionalFieldsDoesNotFabricateSleepStagesOrBodyBattery() {
        val payload = obj(
            """
            {
              "metric_date": "2026-12-20",
              "readiness_index": 77,
              "hrv_overnight_ms": null,
              "rhr_bpm": 53,
              "summary": { "sleep_hours": 7.0, "steps": 5100 }
            }
            """.trimIndent()
        )
        val merged = mergeDailyBiometricJson(payload, null)!!
        assertEquals(0.0, merged.hrvMs, 0.001)
        assertEquals(0, merged.deepSleepMinutes)
        assertEquals(0, merged.remSleepMinutes)
        assertEquals(0, merged.bodyBatteryWake)
    }

    @Test
    fun passiveSensorsFormatTimeWibIgnoresDefaultUtcAndIsThreadSafe() {
        val prevTz = TimeZone.getDefault()
        try {
            TimeZone.setDefault(TimeZone.getTimeZone("UTC"))
            val tsMs = Instant.parse("2026-12-19T16:30:00Z").toEpochMilli() // 23:30 WIB
            val pool = Executors.newFixedThreadPool(8)
            try {
                val results = pool.invokeAll((1..32).map {
                    Callable { AndroidPassiveSensors.formatTimeWib(tsMs) }
                }).map { it.get() }
                assertTrue(results.all { it == "23:30" })
            } finally {
                pool.shutdownNow()
            }
        } finally {
            TimeZone.setDefault(prevTz)
        }
    }

    @Test
    fun extractDeepAccordionMarkdownPrefersTypeOverPositionAndFallsBackToIndex0() {
        val atIndex1 = obj(
            """
            {
              "deep_layers": [
                {"type": "METRIC_BENTO", "markdown": "bento"},
                {"type": "DEEP_ACCORDION", "markdown": "### Poin Eksekutif Lanjutan\nIsi lengkap Kritikus."}
              ]
            }
            """.trimIndent()
        )
        assertEquals(
            "### Poin Eksekutif Lanjutan\nIsi lengkap Kritikus.",
            extractDeepAccordionMarkdown(atIndex1)
        )

        val fallbackIndex0 = obj(
            """
            {
              "deep_layers": [
                {"type": "OTHER", "markdown": "fallback markdown"},
                {"type": "METRIC_BENTO", "markdown": "ignored"}
              ]
            }
            """.trimIndent()
        )
        assertEquals("fallback markdown", extractDeepAccordionMarkdown(fallbackIndex0))
    }

    @Test
    fun normalizeProductionNexusUrlMigratesPreviewSubdomainsAndPreservesCanonicalHost() {
        assertEquals(
            PRODUCTION_NEXUS_URL,
            normalizeProductionNexusUrl("https://fix-audit-tb2.tricore-nexus.pages.dev/")
        )
        assertEquals(
            PRODUCTION_NEXUS_URL,
            normalizeProductionNexusUrl("https://9a9bc4d3.tricore-nexus.pages.dev")
        )
        assertEquals(
            PRODUCTION_NEXUS_URL,
            normalizeProductionNexusUrl("   ")
        )
        assertEquals(
            PRODUCTION_NEXUS_URL,
            normalizeProductionNexusUrl("https://tricore-nexus.pages.dev/")
        )
    }
}
