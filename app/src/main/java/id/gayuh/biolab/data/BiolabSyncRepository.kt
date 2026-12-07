package id.gayuh.biolab.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.longOrNull
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import java.util.concurrent.TimeUnit
import kotlin.math.roundToInt

data class SyncOutcome(
    val ok: Boolean,
    val syncLabel: String,
    val updatedRows: Int,
    val extraBundle: WebParityExtraBundle? = null
)

/**
 * Sovereign Cloud Repository:
 * 1. Pulls live Garmin snapshot & Web Parity blocks from gayuh-biolab.pages.dev/api/rpc (`getDashboard`).
 * 2. Pulls real-time Purwokerto weather telemetry from Open-Meteo (-7.4244, 109.2302) for animated weather & FP-03 HR drift.
 * 3. Probes Tri-Core Nexus (/v1/vault-admin), Supabase (ap-southeast-1), BioLab Pages & R2 (/api/health),
 *    and Cloudflare Precision Cron Worker (/health) concurrently for the dedicated Monitoring Tab.
 */
class BiolabSyncRepository(
    private val vault: HardwareKeystoreVault,
    private val localStore: BiolabLocalStore
) {
    private val json = Json { ignoreUnknownKeys = true; isLenient = true }
    private val jsonMedia = "application/json; charset=utf-8".toMediaType()

    val httpClient: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(20, TimeUnit.SECONDS)
        .pingInterval(20, TimeUnit.SECONDS)
        .build()

    private fun attachAuthHeaders(builder: Request.Builder, rawBody: String = ""): Request.Builder {
        val token = vault.biolabSyncToken
        if (token.isNotEmpty()) {
            builder.header("X-Biolab-Token", token)
        }
        val hmacSecret = vault.deviceHmacSecret
        if (hmacSecret.isNotEmpty()) {
            val ts = System.currentTimeMillis()
            val sig = vault.signHmacSha256(ts, rawBody)
            builder.header("X-Nexus-Timestamp", ts.toString())
            builder.header("X-Nexus-Signature", sig)
        }
        return builder
    }

    private fun nowWibHHmm(): String {
        val sdf = SimpleDateFormat("HH:mm 'WIB'", Locale("id", "ID"))
        sdf.timeZone = TimeZone.getTimeZone("Asia/Jakarta")
        return sdf.format(Date())
    }

    /**
     * Computes exact next schedule & countdown among the 4 daily WIB Cloudflare Precision Crons:
     * 07:45, 12:30, 18:00, 23:30 WIB.
     */
    fun computeNextWibCronCountdown(): Pair<String, String> {
        val tz = TimeZone.getTimeZone("Asia/Jakarta")
        val now = Calendar.getInstance(tz)
        val slots = listOf(7 to 45, 12 to 30, 18 to 0, 23 to 30)

        for ((h, m) in slots) {
            val target = Calendar.getInstance(tz).apply {
                set(Calendar.HOUR_OF_DAY, h)
                set(Calendar.MINUTE, m)
                set(Calendar.SECOND, 0)
                set(Calendar.MILLISECOND, 0)
            }
            if (target.timeInMillis > now.timeInMillis) {
                val diffMin = ((target.timeInMillis - now.timeInMillis) / 60_000L).coerceAtLeast(1L)
                val hrs = diffMin / 60L
                val mins = diffMin % 60L
                val label = "%02d:%02d WIB".format(h, m)
                val cd = if (hrs > 0) "${hrs}j %02dm lagi".format(mins) else "${mins} mnt lagi"
                return label to cd
            }
        }

        // Next day 07:45 WIB
        val tomorrow = Calendar.getInstance(tz).apply {
            add(Calendar.DAY_OF_YEAR, 1)
            set(Calendar.HOUR_OF_DAY, 7)
            set(Calendar.MINUTE, 45)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val diffMin = ((tomorrow.timeInMillis - now.timeInMillis) / 60_000L).coerceAtLeast(1L)
        return "07:45 WIB" to "${diffMin / 60L}j %02dm lagi".format(diffMin % 60L)
    }

    suspend fun syncGarminSnapshot(currentExtra: WebParityExtraBundle): SyncOutcome = withContext(Dispatchers.IO) {
        val rpcUrl = "${vault.biolabWebUrl}/api/rpc"
        val bodyStr = """{"action":"getDashboard","input":{}}"""
        runCatching {
            val req = attachAuthHeaders(
                Request.Builder().url(rpcUrl).post(bodyStr.toRequestBody(jsonMedia)),
                bodyStr
            ).build()

            httpClient.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) {
                    return@withContext SyncOutcome(
                        ok = false,
                        syncLabel = "Mode Offline SQLite · HTTP ${resp.code}",
                        updatedRows = 0
                    )
                }
                val raw = resp.body?.string().orEmpty()
                val root = json.parseToJsonElement(raw).jsonObject
                val payload = root["result"]?.jsonObject ?: root["data"]?.jsonObject ?: root
                val daysArr = payload["days"] as? JsonArray ?: JsonArray(emptyList())
                var count = 0

                for (elem in daysArr) {
                    val d = elem.jsonObject
                    val date = d["date"]?.jsonPrimitive?.content ?: continue
                    val hrv = d["hrvLastNightAvg"]?.jsonPrimitive?.doubleOrNull
                        ?: d["hrv_ms"]?.jsonPrimitive?.doubleOrNull ?: continue
                    val rhr = d["restingHeartRate"]?.jsonPrimitive?.intOrNull
                        ?: d["rhr_bpm"]?.jsonPrimitive?.intOrNull ?: 53
                    val sleepSec = d["sleepSeconds"]?.jsonPrimitive?.doubleOrNull
                    val sleepHours = if (sleepSec != null && sleepSec > 100) {
                        ((sleepSec / 3600.0) * 10.0).roundToInt() / 10.0
                    } else {
                        d["sleepHours"]?.jsonPrimitive?.doubleOrNull ?: 7.5
                    }
                    val sleepScore = d["sleepScore"]?.jsonPrimitive?.intOrNull ?: 84
                    val deepMin = ((d["sleepDeepSeconds"]?.jsonPrimitive?.intOrNull ?: 6400) / 60)
                    val remMin = ((d["sleepRemSeconds"]?.jsonPrimitive?.intOrNull ?: 6400) / 60)
                    val bbWake = d["bodyBatteryMax"]?.jsonPrimitive?.intOrNull ?: 89
                    val stress = d["stressAvg"]?.jsonPrimitive?.intOrNull ?: 25
                    val respSleep = d["respirasiTidur"]?.jsonPrimitive?.doubleOrNull ?: 13.8
                    val steps = d["steps"]?.jsonPrimitive?.intOrNull ?: 9200
                    val readiness = d["readiness"]?.jsonPrimitive?.intOrNull
                        ?: (55 + ((hrv - 50.0) * 1.4).roundToInt() + ((sleepScore - 75) * 0.6).roundToInt()).coerceIn(50, 98)

                    localStore.upsertDailyRow(
                        DailyBiometricRow(
                            date = date,
                            readiness = readiness,
                            hrvMs = hrv,
                            rhrBpm = rhr,
                            sleepHours = sleepHours,
                            sleepScore = sleepScore,
                            deepSleepMinutes = deepMin,
                            remSleepMinutes = remMin,
                            bodyBatteryWake = bbWake,
                            stressAvg = stress,
                            respirationSleep = respSleep,
                            steps = steps,
                            trimp = d["trimp"]?.jsonPrimitive?.doubleOrNull ?: 62.0
                        )
                    )
                    count++
                }

                val latestDay = daysArr.lastOrNull()?.jsonObject
                val updatedSteps = latestDay?.get("steps")?.jsonPrimitive?.intOrNull ?: currentExtra.stepsAmbient.stepsToday
                val updatedGoal = latestDay?.get("stepGoal")?.jsonPrimitive?.intOrNull ?: currentExtra.stepsAmbient.stepGoal
                val updatedCal = latestDay?.get("caloriesTotal")?.jsonPrimitive?.intOrNull ?: currentExtra.stepsAmbient.caloriesTotal
                val updatedFloors = latestDay?.get("floorsAscended")?.jsonPrimitive?.intOrNull ?: currentExtra.stepsAmbient.floorsAscended

                val updatedBundle = currentExtra.copy(
                    stepsAmbient = currentExtra.stepsAmbient.copy(
                        stepsToday = updatedSteps,
                        stepGoal = updatedGoal,
                        caloriesTotal = updatedCal,
                        floorsAscended = updatedFloors
                    )
                )

                val metaDate = payload["meta"]?.jsonObject?.get("generatedForDate")?.jsonPrimitive?.content
                    ?: "Terbaru"
                SyncOutcome(
                    ok = true,
                    syncLabel = "Garmin Live · $metaDate · ${nowWibHHmm()}",
                    updatedRows = count,
                    extraBundle = updatedBundle
                )
            }
        }.getOrElse {
            SyncOutcome(
                ok = false,
                syncLabel = "SQLite Lokal Aktif · ${nowWibHHmm()}",
                updatedRows = 0
            )
        }
    }

    /**
     * Fetches live Purwokerto (-7.4244, 109.2302) weather from Open-Meteo for the 120fps Android Weather Canvas.
     */
    suspend fun fetchPurwokertoWeather(current: LiveWeatherTelemetry): LiveWeatherTelemetry = withContext(Dispatchers.IO) {
        val url = "https://api.open-meteo.com/v1/forecast?latitude=-7.4244&longitude=109.2302&current=temperature_2m,relative_humidity_2m,apparent_temperature,precipitation,weather_code,wind_speed_10m,is_day&timezone=Asia%2FJakarta"
        runCatching {
            val req = Request.Builder().url(url).get().build()
            httpClient.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return@withContext current
                val root = json.parseToJsonElement(resp.body?.string().orEmpty()).jsonObject
                val cur = root["current"]?.jsonObject ?: return@withContext current
                val temp = cur["temperature_2m"]?.jsonPrimitive?.doubleOrNull ?: current.tempC
                val rh = cur["relative_humidity_2m"]?.jsonPrimitive?.intOrNull ?: current.humidityPct
                val feels = cur["apparent_temperature"]?.jsonPrimitive?.doubleOrNull ?: (temp + 2.4)
                val wind = cur["wind_speed_10m"]?.jsonPrimitive?.doubleOrNull ?: current.windKmh
                val precip = cur["precipitation"]?.jsonPrimitive?.doubleOrNull ?: 0.0
                val code = cur["weather_code"]?.jsonPrimitive?.intOrNull ?: 2
                val isDay = (cur["is_day"]?.jsonPrimitive?.intOrNull ?: 1) == 1

                val condition = when {
                    precip > 0.2 || code in 51..99 -> WeatherCondition.HUJAN_TROPIS
                    !isDay -> WeatherCondition.MALAM_SEJUK
                    temp >= 30.5 -> WeatherCondition.PANAS_TERIK
                    else -> WeatherCondition.CERAH_BERAWAN
                }
                val label = when (condition) {
                    WeatherCondition.HUJAN_TROPIS -> "Hujan Tropis Purwokerto"
                    WeatherCondition.MALAM_SEJUK -> "Malam Sejuk Banyumas"
                    WeatherCondition.PANAS_TERIK -> "Panas Terik Tropis"
                    WeatherCondition.CERAH_BERAWAN -> "Cerah Berawan"
                }
                val drift = AndroidPassiveSensors.computeHeatHrCorrectionBpm(temp, rh)
                current.copy(
                    condition = condition,
                    conditionLabel = label,
                    tempC = (temp * 10.0).roundToInt() / 10.0,
                    feelsLikeHeatIndexC = (feels * 10.0).roundToInt() / 10.0,
                    humidityPct = rh,
                    windKmh = (wind * 10.0).roundToInt() / 10.0,
                    hrDriftCorrectionBpm = drift,
                    efWeatherAdjustedNote = "Koreksi termal FP-03 aktif: kompensasi $drift bpm pada suhu ${"%.1f".format(temp)}°C & RH $rh%",
                    updatedAtWib = nowWibHHmm()
                )
            }
        }.getOrDefault(current)
    }

    /**
     * Concurrent Live Infrastructure Probe for the Dedicated Monitoring Tab:
     * - Tri-Core Nexus (/v1/vault-admin) -> Frontier Models, Provider Token Quotas, Audit Ledger, KV State
     * - Gayuh BioLab Pages (/api/health) -> Cloudflare Pages RTT + R2 Vault Manifest bytes
     * - Cloudflare Precision Cron Worker (/health) -> 4x/day WIB schedule status & dispatch readiness
     * - Supabase Edge (ap-southeast-1) -> Live Postgres/REST gateway RTT
     */
    suspend fun probeEcosystemMonitoring(
        current: EcosystemMonitoringSnapshot,
        wssConnected: Boolean,
        wssRttMs: Long,
        wssRttHistory: List<Long>
    ): EcosystemMonitoringSnapshot = withContext(Dispatchers.IO) {
        coroutineScope {
            val (nextCronWib, nextCronCd) = computeNextWibCronCountdown()

            // 1. Probe Tri-Core Nexus /v1/vault-admin (Supabase Tables + Models + Provider Tokens + KV)
            val nexusJob = async {
                val t0 = System.currentTimeMillis()
                runCatching {
                    val req = attachAuthHeaders(
                        Request.Builder().url("${vault.nexusBaseUrl}/v1/vault-admin").get()
                    ).build()
                    httpClient.newCall(req).execute().use { resp ->
                        val rtt = (System.currentTimeMillis() - t0).coerceAtLeast(1L)
                        val cfRay = resp.header("cf-ray").orEmpty()
                        val colo = cfRay.substringAfterLast("-", "").ifEmpty { "SIN" }
                        val body = resp.body?.string().orEmpty()
                        Triple(resp.isSuccessful, rtt, colo to body)
                    }
                }.getOrElse { Triple(false, 0L, "SIN" to "") }
            }

            // 2. Probe Gayuh BioLab Pages + R2 Vault (/api/health)
            val biolabJob = async {
                val t0 = System.currentTimeMillis()
                runCatching {
                    val req = Request.Builder().url("${vault.biolabWebUrl}/api/health").get().build()
                    httpClient.newCall(req).execute().use { resp ->
                        val rtt = (System.currentTimeMillis() - t0).coerceAtLeast(1L)
                        val body = resp.body?.string().orEmpty()
                        Triple(resp.isSuccessful, rtt, body)
                    }
                }.getOrElse { Triple(false, 0L, "") }
            }

            // 3. Probe Cloudflare Precision Cron Worker (/health)
            val cronJob = async {
                val t0 = System.currentTimeMillis()
                runCatching {
                    val req = Request.Builder().url("${vault.cronWorkerUrl}/health").get().build()
                    httpClient.newCall(req).execute().use { resp ->
                        val rtt = (System.currentTimeMillis() - t0).coerceAtLeast(1L)
                        val body = resp.body?.string().orEmpty()
                        Triple(resp.isSuccessful, rtt, body)
                    }
                }.getOrElse { Triple(false, 0L, "") }
            }

            // 4. Probe Supabase ap-southeast-1 Gateway Latency
            val supaPingJob = async {
                val t0 = System.currentTimeMillis()
                runCatching {
                    val req = Request.Builder().url("${vault.supabaseProjectUrl}/rest/v1/").head().build()
                    httpClient.newCall(req).execute().use { resp ->
                        val rtt = (System.currentTimeMillis() - t0).coerceAtLeast(1L)
                        // 200 or 401 from PostgREST confirms Supabase ap-southeast-1 is online & awake
                        (resp.code in 200..499) to rtt
                    }
                }.getOrElse { false to 0L }
            }

            val (nexusOk, nexusRtt, coloAndVaultBody) = nexusJob.await()
            val (colo, vaultRaw) = coloAndVaultBody
            val (biolabOk, biolabRtt, biolabHealthRaw) = biolabJob.await()
            val (cronOk, cronRtt, cronHealthRaw) = cronJob.await()
            val (supaReachable, supaRtt) = supaPingJob.await()

            var parsedProviders = current.providerQuotas
            var parsedModels = current.frontierModels
            var parsedLedger = current.turnLedger
            var kvSynced = current.cloudflare.kvBiolabSynced
            var kvDate = current.cloudflare.kvLastMetricDate
            var dnaVer = current.supabase.dnaVersion
            var habitsCnt = current.supabase.habitsCount
            var entitiesCnt = current.supabase.entitiesCount
            var bioRecentCnt = current.supabase.biolabRowsRecent

            if (nexusOk && vaultRaw.isNotEmpty()) {
                runCatching {
                    val root = json.parseToJsonElement(vaultRaw).jsonObject
                    val provArr = root["providers"] as? JsonArray
                    if (!provArr.isNullOrEmpty()) {
                        parsedProviders = provArr.map { el ->
                            val o = el.jsonObject
                            ProviderTokenQuota(
                                provider = o["provider"]?.jsonPrimitive?.content ?: "unknown",
                                tier = o["detected_tier"]?.jsonPrimitive?.content ?: "PRO_SCALE",
                                tpmLimit = o["tpm_limit"]?.jsonPrimitive?.intOrNull ?: 500_000,
                                remainingTokens = o["remaining_tokens"]?.jsonPrimitive?.intOrNull ?: 450_000,
                                hasEncryptedKey = o["has_encrypted_key"]?.jsonPrimitive?.booleanOrNull ?: true,
                                active = o["active"]?.jsonPrimitive?.booleanOrNull ?: true,
                                cooldownUntil = o["cooldown_until"]?.jsonPrimitive?.content?.takeIf { it != "null" }
                            )
                        }
                    }

                    val modArr = root["models"] as? JsonArray
                    if (!modArr.isNullOrEmpty()) {
                        parsedModels = modArr.map { el ->
                            val o = el.jsonObject
                            FrontierModelTelemetry(
                                modelId = o["model_id"]?.jsonPrimitive?.content ?: "gemini-2.5-pro",
                                provider = o["provider"]?.jsonPrimitive?.content ?: "gemini",
                                tier = o["min_tier"]?.jsonPrimitive?.content ?: "PRO_SCALE",
                                personalElo = o["personal_elo"]?.jsonPrimitive?.intOrNull ?: 1320,
                                reasoningScore = o["global_reasoning_score"]?.jsonPrimitive?.intOrNull ?: 94,
                                speedScore = o["global_speed_score"]?.jsonPrimitive?.intOrNull ?: 92,
                                sEff = ((o["s_eff"]?.jsonPrimitive?.doubleOrNull ?: 94.0) * 10.0).roundToInt() / 10.0,
                                isActive = o["is_active"]?.jsonPrimitive?.booleanOrNull ?: true,
                                hasEncryptedKey = o["provider_has_key"]?.jsonPrimitive?.booleanOrNull ?: true
                            )
                        }
                    }

                    val ledArr = root["system_audit_ledger"] as? JsonArray
                    if (!ledArr.isNullOrEmpty()) {
                        val remoteEntries = ledArr.take(12).mapIndexed { idx, el ->
                            val o = el.jsonObject
                            val summary = o["summary"]?.jsonPrimitive?.content ?: "Audit event"
                            val lead = o["lead_model"]?.jsonPrimitive?.content?.takeIf { it != "null" && it.isNotBlank() }
                                ?: "gemini-2.5-pro"
                            val critic = o["critic_model"]?.jsonPrimitive?.content?.takeIf { it != "null" && it.isNotBlank() }
                                ?: "claude-sonnet-4"
                            val lat = o["latency_ms"]?.jsonPrimitive?.longOrNull ?: 420L
                            val createdIso = o["created_at"]?.jsonPrimitive?.content.orEmpty()
                            val shortTime = if (createdIso.length >= 16) createdIso.substring(11, 16) + " UTC" else nowWibHHmm()
                            val estPrompt = if (lead.contains("cron")) 0 else 1650
                            val estComp = if (lead.contains("cron")) 0 else 480
                            TurnTokenLedgerEntry(
                                id = o["id"]?.jsonPrimitive?.content ?: "rem_$idx",
                                timestampWib = shortTime,
                                traceId = o["trace_id"]?.jsonPrimitive?.content ?: "trace_$idx",
                                leadModel = lead,
                                criticModel = critic,
                                promptTokens = estPrompt,
                                completionTokens = estComp,
                                totalTokens = estPrompt + estComp,
                                tokensPerSec = if (lat > 0 && estComp > 0) ((estComp * 1000.0 / lat) * 10.0).roundToInt() / 10.0 else 0.0,
                                latencyMs = lat,
                                status = o["event_status"]?.jsonPrimitive?.content ?: "OK",
                                verified = o["resolved"]?.jsonPrimitive?.booleanOrNull ?: true,
                                summary = summary
                            )
                        }
                        // Merge local live session turns at the top + remote audit ledger
                        val localOnly = current.turnLedger.filter { it.id.startsWith("local_") }
                        parsedLedger = (localOnly + remoteEntries).take(16)
                    }

                    val kvObj = root["biolab_kv_state"] as? JsonObject
                    if (kvObj != null) {
                        kvSynced = true
                        kvDate = kvObj["metric_date"]?.jsonPrimitive?.content ?: kvDate
                    }
                    dnaVer = root["core_dna"]?.jsonObject?.get("version")?.jsonPrimitive?.intOrNull ?: dnaVer
                    habitsCnt = (root["habits"] as? JsonArray)?.size ?: habitsCnt
                    entitiesCnt = (root["entities"] as? JsonArray)?.size ?: entitiesCnt
                    bioRecentCnt = (root["biolab_recent"] as? JsonArray)?.size ?: bioRecentCnt
                }
            }

            var manifestPresent = current.cloudflare.r2ManifestPresent
            var manifestBytes = current.cloudflare.r2ManifestBytes
            if (biolabOk && biolabHealthRaw.isNotEmpty()) {
                runCatching {
                    val h = json.parseToJsonElement(biolabHealthRaw).jsonObject
                    manifestPresent = h["manifest_present"]?.jsonPrimitive?.booleanOrNull ?: true
                    manifestBytes = h["manifest_bytes"]?.jsonPrimitive?.longOrNull ?: manifestBytes
                }
            }

            var cronDispatchReady = current.cloudflare.cronDispatchReady
            if (cronOk && cronHealthRaw.isNotEmpty()) {
                runCatching {
                    val c = json.parseToJsonElement(cronHealthRaw).jsonObject
                    cronDispatchReady = c["biolab_dispatch_ready"]?.jsonPrimitive?.booleanOrNull ?: true
                }
            }

            val checkedWib = nowWibHHmm()
            current.copy(
                isProbing = false,
                lastProbeWib = checkedWib,
                total24hPromptTokens = vault.total24hPromptTokens,
                total24hCompletionTokens = vault.total24hCompletionTokens,
                frontierModels = parsedModels,
                providerQuotas = parsedProviders,
                turnLedger = parsedLedger,
                supabase = current.supabase.copy(
                    reachable = supaReachable || nexusOk,
                    rttMs = if (supaRtt > 0) supaRtt else current.supabase.rttMs,
                    dnaVersion = dnaVer,
                    activeModelsCount = parsedModels.count { it.isActive },
                    providersEncryptedCount = parsedProviders.count { it.hasEncryptedKey },
                    habitsCount = habitsCnt,
                    entitiesCount = entitiesCnt,
                    biolabRowsRecent = bioRecentCnt,
                    lastCheckedWib = checkedWib
                ),
                cloudflare = current.cloudflare.copy(
                    edgeColo = "$colo Edge",
                    nexusPagesReachable = nexusOk || wssConnected,
                    nexusRttMs = if (nexusRtt > 0) nexusRtt else current.cloudflare.nexusRttMs,
                    wssConnected = wssConnected,
                    wssRttMs = if (wssRttMs > 0) wssRttMs else current.cloudflare.wssRttMs,
                    wssRttHistory = wssRttHistory.ifEmpty { current.cloudflare.wssRttHistory },
                    kvBiolabSynced = kvSynced,
                    kvLastMetricDate = kvDate,
                    biolabPagesReachable = biolabOk,
                    biolabRttMs = if (biolabRtt > 0) biolabRtt else current.cloudflare.biolabRttMs,
                    r2ManifestPresent = manifestPresent,
                    r2ManifestBytes = manifestBytes,
                    cronWorkerReachable = cronOk,
                    cronRttMs = if (cronRtt > 0) cronRtt else current.cloudflare.cronRttMs,
                    cronDispatchReady = cronDispatchReady,
                    nextCronScheduleWib = nextCronWib,
                    nextCronCountdownText = nextCronCd
                )
            )
        }
    }
}
