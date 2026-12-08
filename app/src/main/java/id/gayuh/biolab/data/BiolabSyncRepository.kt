package id.gayuh.biolab.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.intOrNull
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
import java.util.UUID
import java.util.concurrent.TimeUnit
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

data class SyncOutcome(
    val ok: Boolean,
    val originMode: DataOriginMode,
    val latestSyncId: Int,
    val latestDataDate: String,
    val pipelineRunningRemote: Boolean,
    val statusHeadline: String,
    val errorDetail: String? = null,
    val updatedRows: Int = 0,
    val extraBundle: WebParityExtraBundle? = null,
    val pdfState: PdfDownloadCenterState? = null
)

data class KeyVerificationReport(
    val provider: String,
    val keyValid: Boolean,
    val quotaActive: Boolean,
    val storedInCloudVault: Boolean,
    val latencyMs: Long,
    val summary: String
)

class BiolabSyncRepository(
    private val vault: HardwareKeystoreVault,
    private val localStore: BiolabLocalStore
) {
    companion object {
        @Volatile
        var latestRawDashboardJson: String = ""

        private val HABIT_META_RE = Regex(
            "^(\\[PINNED]\\s*)?(?:\\[topik:([^\\]]+)]\\s*)?(?:\\[v(\\d+)]\\s*)?(.*)$",
            RegexOption.IGNORE_CASE
        )
    }

    private val json = Json { ignoreUnknownKeys = true; isLenient = true }
    private val jsonMedia = "application/json; charset=utf-8".toMediaType()

    val httpClient: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(12, TimeUnit.SECONDS)
        .readTimeout(32, TimeUnit.SECONDS)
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

    fun nowWibHHmm(): String {
        val sdf = SimpleDateFormat("HH:mm 'WIB'", Locale("id", "ID"))
        sdf.timeZone = TimeZone.getTimeZone("Asia/Jakarta")
        return sdf.format(Date())
    }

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
                val mins = (diffMin % 60L).toInt()
                val label = "${Fmt.twoDigits(h)}:${Fmt.twoDigits(m)} WIB"
                val cd = if (hrs > 0) "${hrs}j ${Fmt.twoDigits(mins)}m lagi" else "$mins mnt lagi"
                return label to cd
            }
        }

        val tomorrow = Calendar.getInstance(tz).apply {
            add(Calendar.DAY_OF_YEAR, 1)
            set(Calendar.HOUR_OF_DAY, 7)
            set(Calendar.MINUTE, 45)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val diffMin = ((tomorrow.timeInMillis - now.timeInMillis) / 60_000L).coerceAtLeast(1L)
        val mins = (diffMin % 60L).toInt()
        return "07:45 WIB" to "${diffMin / 60L}j ${Fmt.twoDigits(mins)}m lagi"
    }

    private fun callBiolabAction(actionName: String, argsObj: JsonObject = buildJsonObject {}): Pair<Int, String> {
        val bodyObj = buildJsonObject {
            put("action", JsonPrimitive(actionName))
            put("args", argsObj)
        }
        val rawBody = bodyObj.toString()
        val req = attachAuthHeaders(
            Request.Builder()
                .url("${vault.biolabWebUrl}/actions")
                .post(rawBody.toRequestBody(jsonMedia)),
            rawBody
        ).build()

        httpClient.newCall(req).execute().use { resp ->
            return resp.code to resp.body?.string().orEmpty()
        }
    }

    suspend fun uploadFileBytesToR2(bytes: ByteArray, fileName: String, mimeType: String): String? = withContext(Dispatchers.IO) {
        if (!vault.hasAuthCredentials() || bytes.isEmpty()) return@withContext null
        runCatching {
            val preBody = buildJsonObject {
                put("fileName", JsonPrimitive(fileName))
                put("mimeType", JsonPrimitive(mimeType))
                put("sizeBytes", JsonPrimitive(bytes.size))
            }.toString()
            val req = attachAuthHeaders(
                Request.Builder()
                    .url("${vault.nexusBaseUrl}/v1/presign-upload")
                    .post(preBody.toRequestBody(jsonMedia)),
                preBody
            ).build()
            val preJson = httpClient.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return@use null
                json.parseToJsonElement(resp.body?.string().orEmpty()).jsonObject
            } ?: return@withContext null

            val r2Key = preJson["r2Key"]?.jsonPrimitive?.content.orEmpty()
            val uploadUrl = preJson["uploadUrl"]?.jsonPrimitive?.content.orEmpty()
            val fallbackUrl = preJson["fallbackProxyUploadUrl"]?.jsonPrimitive?.content.orEmpty()
            if (r2Key.isBlank()) return@withContext null

            val media = mimeType.ifBlank { "application/octet-stream" }.toMediaType()
            if (uploadUrl.isNotBlank()) {
                val putOk = runCatching {
                    val putReq = Request.Builder().url(uploadUrl).put(bytes.toRequestBody(media)).build()
                    httpClient.newCall(putReq).execute().use { it.isSuccessful }
                }.getOrDefault(false)
                if (putOk) return@withContext r2Key
            }
            if (fallbackUrl.isNotBlank()) {
                val proxyOk = runCatching {
                    val putReq = attachAuthHeaders(
                        Request.Builder().url(fallbackUrl).put(bytes.toRequestBody(media))
                    ).build()
                    httpClient.newCall(putReq).execute().use { it.isSuccessful }
                }.getOrDefault(false)
                if (proxyOk) return@withContext r2Key
            }
            null
        }.getOrNull()
    }

    /**
     * Guardrail-compliant AI Lab MCU Draft Extractor (`FITUR-04`):
     * - Extracts candidate biomarker lines ONLY into editable preview cards (`LabMcuExtractedDraft`).
     * - NEVER writes unconfirmed lab numbers directly into `healthRecords`!
     */
    suspend fun extractLabMcuDraftsViaAi(
        dateIso: String,
        fileName: String,
        r2Key: String?,
        rawTextSnippet: String
    ): Pair<List<LabMcuExtractedDraft>, String> = withContext(Dispatchers.IO) {
        if (!vault.hasAuthCredentials()) {
            return@withContext emptyList<LabMcuExtractedDraft>() to "Isi token Cloud di Setelan untuk mengekstrak draf hasil Lab MCU."
        }
        val contextHint = buildString {
            if (!r2Key.isNullOrBlank()) append("R2_OBJECT_KEY=$r2Key\n")
            if (fileName.isNotBlank()) append("Berkas: $fileName\n")
            if (rawTextSnippet.isNotBlank()) append("Isi teks:\n${rawTextSnippet.take(6000)}")
        }
        val prompt = """
            Ekstrak daftar biomarker/parameter hasil pemeriksaan laboratorium (MCU) yang benar-benar tertulis pada dokumen/teks berikut.
            ATURAN KERAS:
            1. JANGAN PERNAH mengarang atau menebak angka biomarker apa pun yang tidak tertulis eksplisit!
            2. Kembalikan HANYA baris berformat pipa: PARAMETER | NILAI_DAN_SATUAN | RENTANG_RUJUKAN
            3. Jika tidak ada angka hasil lab yang terbaca jelas, kembalikan tepat satu kata: TIDAK_ADA_ANGKA_LAB
            $contextHint
        """.trimIndent()

        val body = buildJsonObject {
            put("prompt", JsonPrimitive(prompt))
            put("question", JsonPrimitive(prompt))
            put("preferred_model", JsonPrimitive("gpt-6-luna"))
            put("surface", JsonPrimitive("incognito_zero_pii"))
            put("unhinged", JsonPrimitive(false))
            if (!r2Key.isNullOrBlank()) put("extra_context", JsonPrimitive("R2_OBJECT_KEY=$r2Key"))
        }.toString()

        runCatching {
            val req = attachAuthHeaders(
                Request.Builder()
                    .url("${vault.nexusBaseUrl}/v1/biolab-chat")
                    .post(body.toRequestBody(jsonMedia)),
                body
            ).build()
            httpClient.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) {
                    return@use emptyList<LabMcuExtractedDraft>() to "Server ekstraksi mengembalikan HTTP ${resp.code}."
                }
                val ans = json.parseToJsonElement(resp.body?.string().orEmpty()).jsonObject["answer"]
                    ?.jsonPrimitive?.content.orEmpty()
                if (ans.contains("TIDAK_ADA_ANGKA_LAB", ignoreCase = true) || ans.isBlank()) {
                    val r2Info = if (!r2Key.isNullOrBlank()) " Berkas sudah tersimpan aman di Cloud R2 ($r2Key)." else ""
                    return@use emptyList<LabMcuExtractedDraft>() to "Belum ditemukan baris angka biomarker otomatis.$r2Info Kamu bisa mengisi draf manual di bawah."
                }
                val drafts = ans.lines().mapNotNull { line ->
                    val clean = line.trim().removePrefix("-").removePrefix("•").trim()
                    val parts = clean.split("|").map { it.trim() }
                    if (parts.size >= 2 && parts[0].length in 2..60 && parts[1].any { it.isDigit() }) {
                        LabMcuExtractedDraft(
                            id = UUID.randomUUID().toString().take(8),
                            date = dateIso,
                            parameter = parts[0].replace("**", ""),
                            valueText = parts[1].replace("**", ""),
                            referenceRange = parts.getOrNull(2)?.replace("**", "")?.ifBlank { "Hasil Lab MCU" } ?: "Hasil Lab MCU"
                        )
                    } else null
                }
                if (drafts.isEmpty()) {
                    emptyList<LabMcuExtractedDraft>() to "Berkas diterima. Periksa atau tambahkan parameter MCU secara manual."
                } else {
                    drafts to "${drafts.size} draf biomarker siap ditinjau — periksa & ketuk Konfirmasi Simpan untuk mencatat ke BioLab."
                }
            }
        }.getOrElse { e ->
            emptyList<LabMcuExtractedDraft>() to "Kendala jaringan ekstraksi: ${e.message}"
        }
    }

    suspend fun submitMorningPerceptionToCloud(date: String, rating1To5: Int): Boolean = withContext(Dispatchers.IO) {
        if (vault.biolabSyncToken.isEmpty()) return@withContext false
        runCatching {
            val args = buildJsonObject {
                put("tanggal", JsonPrimitive(date))
                put("tipe", JsonPrimitive("perasaan_pagi"))
                put("label", JsonPrimitive("Perasaan pagi $rating1To5/5"))
                put("nilaiAngka", JsonPrimitive(rating1To5.coerceIn(1, 5)))
                put("catatan", JsonPrimitive("Skor persepsi pagi $rating1To5/5 (detektor silent overreaching)"))
                put("dikecualikan", JsonPrimitive(false))
            }
            val (code, _) = callBiolabAction("markLifeEventRequest", args)
            code in 200..299
        }.getOrDefault(false)
    }

    /**
     * Global Vector Memory CRUD (`FITUR-04` — 100% parity with Nexus Synapse v1.1.0 & TriCore Nexus v1.5.0)
     */
    suspend fun fetchGlobalVaultSnapshot(): GlobalVaultSnapshotState = withContext(Dispatchers.IO) {
        if (!vault.hasAuthCredentials()) {
            return@withContext GlobalVaultSnapshotState(
                isLoading = false,
                summaryLine = "Isi DEVICE_HMAC_SECRET atau BIOLAB_SYNC_TOKEN di Setelan untuk membuka Brankas Memori Global."
            )
        }
        runCatching {
            val req = attachAuthHeaders(
                Request.Builder().url("${vault.nexusBaseUrl}/v1/vault-admin").get()
            ).build()
            httpClient.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) {
                    return@use GlobalVaultSnapshotState(
                        isLoading = false,
                        summaryLine = "HTTP ${resp.code}: pastikan DEVICE_HMAC_SECRET aktif di Setelan."
                    )
                }
                val root = json.parseToJsonElement(resp.body?.string().orEmpty()).jsonObject
                val habitsArr = root["habits"] as? JsonArray ?: JsonArray(emptyList())
                val vectorsArr = root["vault_items"] as? JsonArray ?: JsonArray(emptyList())

                val habits = habitsArr.mapNotNull { el ->
                    val ho = el as? JsonObject ?: return@mapNotNull null
                    val rawStmt = ho["rule_statement"]?.jsonPrimitive?.content.orEmpty()
                    if (rawStmt.isBlank()) return@mapNotNull null
                    val m = HABIT_META_RE.matchEntire(rawStmt.trim())
                    val pinned = m?.groupValues?.getOrNull(1)?.isNotBlank() == true || rawStmt.contains("[PINNED]", true)
                    val topic = m?.groupValues?.getOrNull(2).orEmpty()
                    val ver = m?.groupValues?.getOrNull(3)?.toIntOrNull() ?: 1
                    val clean = m?.groupValues?.getOrNull(4)?.trim().takeUnless { it.isNullOrBlank() } ?: rawStmt
                    GlobalVaultHabitItem(
                        id = ho["id"]?.jsonPrimitive?.content ?: return@mapNotNull null,
                        domainScope = ho["domain_scope"]?.jsonPrimitive?.content ?: "GLOBAL",
                        rawStatement = rawStmt,
                        cleanFact = clean,
                        topicKey = topic,
                        version = ver,
                        pinned = pinned,
                        confidence = ho["confidence"]?.jsonPrimitive?.doubleOrNull ?: 0.95
                    )
                }

                val vectors = vectorsArr.mapNotNull { el ->
                    val vo = el as? JsonObject ?: return@mapNotNull null
                    val sum = vo["distilled_summary"]?.jsonPrimitive?.content.orEmpty()
                    if (sum.isBlank()) return@mapNotNull null
                    GlobalVaultVectorItem(
                        id = vo["id"]?.jsonPrimitive?.content ?: return@mapNotNull null,
                        category = vo["category"]?.jsonPrimitive?.content ?: "BIOLAB",
                        title = vo["title"]?.jsonPrimitive?.content ?: "Memori Vektor",
                        summary = sum
                    )
                }

                GlobalVaultSnapshotState(
                    isLoading = false,
                    summaryLine = "${habits.size} Memori Kanon Ber-versi · ${vectors.size} Vektor Semantik 1024-d Aktif (Sinkron Lintas Aplikasi)",
                    habits = habits,
                    vectors = vectors
                )
            }
        }.getOrElse { e ->
            GlobalVaultSnapshotState(isLoading = false, summaryLine = "Gagal memuat brankas memori: ${e.message}")
        }
    }

    suspend fun addOrPinGlobalHabit(domainScope: String, statement: String, pinned: Boolean = true): Boolean =
        withContext(Dispatchers.IO) {
            if (!vault.hasAuthCredentials() || statement.isBlank()) return@withContext false
            val body = buildJsonObject {
                put("action", JsonPrimitive("ADD_HABIT"))
                put("domain_scope", JsonPrimitive(domainScope))
                put("rule_statement", JsonPrimitive(if (pinned) "[PINNED] ${statement.trim()}" else statement.trim()))
            }.toString()
            runCatching {
                val req = attachAuthHeaders(
                    Request.Builder().url("${vault.nexusBaseUrl}/v1/vault-admin").post(body.toRequestBody(jsonMedia)),
                    body
                ).build()
                httpClient.newCall(req).execute().use { it.isSuccessful }
            }.getOrDefault(false)
        }

    suspend fun togglePinGlobalHabit(id: String, pinned: Boolean): Boolean = withContext(Dispatchers.IO) {
        val body = buildJsonObject {
            put("action", JsonPrimitive("TOGGLE_PIN_HABIT"))
            put("id", JsonPrimitive(id))
            put("pinned", JsonPrimitive(pinned))
        }.toString()
        runCatching {
            val req = attachAuthHeaders(
                Request.Builder().url("${vault.nexusBaseUrl}/v1/vault-admin").post(body.toRequestBody(jsonMedia)),
                body
            ).build()
            httpClient.newCall(req).execute().use { it.isSuccessful }
        }.getOrDefault(false)
    }

    suspend fun archiveGlobalHabit(id: String): Boolean = withContext(Dispatchers.IO) {
        val body = buildJsonObject {
            put("action", JsonPrimitive("EDIT_HABIT"))
            put("id", JsonPrimitive(id))
            put("active", JsonPrimitive(false))
        }.toString()
        runCatching {
            val req = attachAuthHeaders(
                Request.Builder().url("${vault.nexusBaseUrl}/v1/vault-admin").post(body.toRequestBody(jsonMedia)),
                body
            ).build()
            httpClient.newCall(req).execute().use { it.isSuccessful }
        }.getOrDefault(false)
    }

    suspend fun archiveGlobalVector(id: String): Boolean = withContext(Dispatchers.IO) {
        val body = buildJsonObject {
            put("action", JsonPrimitive("EDIT_VAULT_ITEM"))
            put("id", JsonPrimitive(id))
            put("is_active", JsonPrimitive(false))
        }.toString()
        runCatching {
            val req = attachAuthHeaders(
                Request.Builder().url("${vault.nexusBaseUrl}/v1/vault-admin").post(body.toRequestBody(jsonMedia)),
                body
            ).build()
            httpClient.newCall(req).execute().use { it.isSuccessful }
        }.getOrDefault(false)
    }

    suspend fun consolidateGlobalVault(): String = withContext(Dispatchers.IO) {
        val body = buildJsonObject {
            put("action", JsonPrimitive("CONSOLIDATE_MEMORY_VAULT"))
        }.toString()
        runCatching {
            val req = attachAuthHeaders(
                Request.Builder().url("${vault.nexusBaseUrl}/v1/vault-admin").post(body.toRequestBody(jsonMedia)),
                body
            ).build()
            httpClient.newCall(req).execute().use { resp ->
                val o = json.parseToJsonElement(resp.body?.string().orEmpty()).jsonObject
                val dh = o["deduplicated_habits"]?.jsonPrimitive?.intOrNull ?: 0
                val dv = o["deduplicated_vectors"]?.jsonPrimitive?.intOrNull ?: 0
                val rem = o["remaining_active_habits"]?.jsonPrimitive?.intOrNull ?: 0
                "Konsolidasi selesai: $dh duplikat kanon & $dv vektor dibersihkan ($rem memori aktif)."
            }
        }.getOrElse { "Gagal konsolidasi: ${it.message}" }
    }

    suspend fun fetchPdfCatalog(current: PdfDownloadCenterState): PdfDownloadCenterState = withContext(Dispatchers.IO) {
        if (vault.biolabSyncToken.isEmpty()) return@withContext current
        runCatching {
            val (code, raw) = callBiolabAction("getLaporanPdfUnduhan")
            if (code !in 200..299 || raw.isBlank()) return@withContext current
            val root = json.parseToJsonElement(raw).jsonObject
            val payload = root["result"]?.jsonObject ?: root["data"]?.jsonObject ?: root
            val lastPub = payload["tanggalTeks"]?.jsonPrimitive?.content?.takeIf { it != "—" && it.isNotBlank() }
            val berkasArr = payload["berkas"] as? JsonArray ?: return@withContext current.copy(lastPublishedText = lastPub)

            val defaults = listOf(
                "mingguan" to "Laporan 7 Hari",
                "bulanan" to "Laporan Sebulan",
                "dokter" to "Ringkasan Dokter"
            )
            val updatedReports = defaults.map { (id, label) ->
                val found = berkasArr.firstOrNull {
                    it.jsonObject["id"]?.jsonPrimitive?.content == id
                }?.jsonObject
                PdfReportMeta(
                    id = id,
                    label = label,
                    periodText = found?.get("periodeTeks")?.jsonPrimitive?.content,
                    fileName = found?.get("namaBerkas")?.jsonPrimitive?.content ?: "Gayuh-BioLab-$id.pdf",
                    downloadUrl = found?.get("urlUnduh")?.jsonPrimitive?.content?.takeIf { it.isNotBlank() && it != "null" }
                )
            }
            current.copy(lastPublishedText = lastPub, reports = updatedReports)
        }.getOrDefault(current)
    }

    suspend fun downloadOfficialPdfBytes(reportId: String, currentCatalog: PdfDownloadCenterState): Pair<ByteArray?, String> =
        withContext(Dispatchers.IO) {
            if (vault.biolabSyncToken.isEmpty()) {
                return@withContext null to "Gayuh-BioLab-$reportId.pdf"
            }
            val freshCatalog = fetchPdfCatalog(currentCatalog)
            val meta = freshCatalog.reports.firstOrNull { it.id == reportId }
            val fileName = meta?.fileName ?: "Gayuh-BioLab-$reportId.pdf"
            val rawUrl = meta?.downloadUrl ?: return@withContext null to fileName

            NativePdfExporter.decodeDataUriPdfIfPresent(rawUrl)?.let { decoded ->
                if (decoded.size > 100) return@withContext decoded to fileName
            }

            val resolvedUrl = when {
                rawUrl.startsWith("http://") || rawUrl.startsWith("https://") -> rawUrl
                rawUrl.startsWith("/") -> "${vault.biolabWebUrl.trimEnd('/')}$rawUrl"
                else -> "${vault.biolabWebUrl.trimEnd('/')}/$rawUrl"
            }

            runCatching {
                val reqBuilder = Request.Builder().url(resolvedUrl).get()
                if (resolvedUrl.startsWith(vault.biolabWebUrl)) {
                    reqBuilder.header("X-Biolab-Token", vault.biolabSyncToken)
                }
                httpClient.newCall(reqBuilder.build()).execute().use { resp ->
                    if (!resp.isSuccessful) return@use null to fileName
                    val bytes = resp.body?.bytes()
                    if (bytes != null && bytes.size > 100 && bytes[0] == '%'.code.toByte() && bytes[1] == 'P'.code.toByte()) {
                        bytes to fileName
                    } else {
                        null to fileName
                    }
                }
            }.getOrDefault(null to fileName)
        }

    suspend fun pushLifeEventToCloud(date: String, category: String, note: String, excludeBaseline: Boolean) =
        withContext(Dispatchers.IO) {
            if (vault.biolabSyncToken.isEmpty()) return@withContext
            runCatching {
                val args = buildJsonObject {
                    put("tanggal", JsonPrimitive(date))
                    put("tipe", JsonPrimitive("catatan_bebas"))
                    put("label", JsonPrimitive(category))
                    put("catatan", JsonPrimitive(note))
                    put("dikecualikan", JsonPrimitive(excludeBaseline))
                }
                callBiolabAction("markLifeEventRequest", args)
            }
        }

    suspend fun pushHealthRecordToCloud(date: String, parameter: String, valueText: String, refRange: String) =
        withContext(Dispatchers.IO) {
            if (vault.biolabSyncToken.isEmpty()) return@withContext
            runCatching {
                val args = buildJsonObject {
                    put("type", JsonPrimitive("tambah"))
                    put(
                        "records",
                        buildJsonArray {
                            add(
                                buildJsonObject {
                                    put("tanggal", JsonPrimitive(date))
                                    put("kategori", JsonPrimitive("Hasil Lab"))
                                    put("parameter", JsonPrimitive(parameter))
                                    put("nilaiTeks", JsonPrimitive(valueText))
                                    put("rujukanTeks", JsonPrimitive(refRange))
                                }
                            )
                        }
                    )
                }
                callBiolabAction("markHealthRecordRequest", args)
            }
        }

    private fun fetchRealN1Status(): ActiveN1TrialState {
        if (vault.biolabSyncToken.isEmpty()) return ActiveN1TrialState()
        return runCatching {
            val (code, raw) = callBiolabAction("n1StatusUji")
            if (code !in 200..299 || raw.isBlank()) return@runCatching ActiveN1TrialState()
            val root = json.parseToJsonElement(raw).jsonObject
            val payload = root["result"]?.jsonObject ?: root["data"]?.jsonObject ?: root
            val activeObj = (payload["aktif"] as? JsonObject) ?: (payload["trial"] as? JsonObject)
            if (activeObj == null) {
                ActiveN1TrialState(
                    isActive = false,
                    statusText = "Tidak ada uji mandiri yang sedang berjalan saat ini."
                )
            } else {
                val id = activeObj["id"]?.jsonPrimitive?.content ?: activeObj["trialId"]?.jsonPrimitive?.content
                val title = activeObj["judul"]?.jsonPrimitive?.content
                    ?: activeObj["nama"]?.jsonPrimitive?.content
                    ?: "Uji Mandiri Aktif"
                val done = activeObj["hariTercatat"]?.jsonPrimitive?.intOrNull
                    ?: activeObj["patuhCount"]?.jsonPrimitive?.intOrNull ?: 0
                val target = activeObj["targetHari"]?.jsonPrimitive?.intOrNull
                    ?: activeObj["durasiHari"]?.jsonPrimitive?.intOrNull ?: 7
                ActiveN1TrialState(
                    isActive = true,
                    trialId = id,
                    title = title,
                    completedDays = done,
                    targetDays = target.coerceAtLeast(1),
                    statusText = "Hari $done dari $target tercatat di BioLab Cloud"
                )
            }
        }.getOrDefault(ActiveN1TrialState())
    }

    suspend fun triggerRemoteGarminRefresh(): Pair<Boolean, String> = withContext(Dispatchers.IO) {
        if (vault.biolabSyncToken.isEmpty()) {
            return@withContext false to "Isi BIOLAB_SYNC_TOKEN di Setelan terlebih dahulu untuk memicu penarikan Garmin"
        }
        runCatching {
            val (code, raw) = callBiolabAction("refreshFromGarmin")
            if (code in 200..299) {
                val obj = runCatching { json.parseToJsonElement(raw).jsonObject }.getOrNull()
                val taskId = obj?.get("taskId")?.jsonPrimitive?.content
                true to if (!taskId.isNullOrBlank()) {
                    "Pipeline Garmin dimulai (Task $taskId) — data baru otomatis terbit dalam ~1-2 menit"
                } else {
                    "Permintaan sinkron Garmin diterima oleh server BioLab"
                }
            } else if (code == 401) {
                false to "BIOLAB_SYNC_TOKEN ditolak (HTTP 401) — periksa token di Setelan"
            } else {
                false to "Server BioLab mengembalikan HTTP $code saat memicu sinkron Garmin"
            }
        }.getOrElse { e ->
            false to "Gagal menghubungi BioLab: ${e.message ?: "Periksa internet"}"
        }
    }

    suspend fun verifyAndPushProviderApiKey(
        provider: String,
        apiKey: String,
        tier: String = "PRO_SCALE"
    ): KeyVerificationReport = withContext(Dispatchers.IO) {
        val cleanKey = apiKey.trim()
        if (cleanKey.isEmpty()) {
            return@withContext KeyVerificationReport(provider, false, false, false, 0L, "API Key ${provider.uppercase()} masih kosong.")
        }

        val t0 = System.currentTimeMillis()
        val (valid, quotaOk, providerDiag) = when (provider.lowercase()) {
            "gemini" -> testLiveGeminiKey(cleanKey)
            "openai" -> testLiveOpenAiKey(cleanKey)
            "claude" -> testLiveClaudeKey(cleanKey)
            else -> Triple(false, false, "Provider tidak dikenal")
        }
        val testLat = (System.currentTimeMillis() - t0).coerceAtLeast(1L)

        if (!valid) {
            return@withContext KeyVerificationReport(
                provider = provider,
                keyValid = false,
                quotaActive = false,
                storedInCloudVault = false,
                latencyMs = testLat,
                summary = "Verifikasi ${provider.uppercase()} gagal ($testLat ms): $providerDiag — penyimpanan dibatalkan."
            )
        }

        vault.setLocalProviderKey(provider, cleanKey)
        val detectedTier = if (quotaOk) tier else "FREE"
        val (savedCloud, cloudMsg) = pushProviderApiKeyToCloudVault(provider, cleanKey, detectedTier)

        val headline = buildString {
            if (quotaOk) {
                append("${provider.uppercase()} valid & kuota aktif ($testLat ms)")
            } else {
                append("${provider.uppercase()} key sah tapi kuota terbatas ($testLat ms: $providerDiag)")
            }
            append(" · ")
            append(if (savedCloud) "Terenkripsi di Cloud Vault" else cloudMsg)
        }

        KeyVerificationReport(provider, true, quotaOk, savedCloud, testLat, headline)
    }

    private fun testLiveGeminiKey(key: String): Triple<Boolean, Boolean, String> {
        return runCatching {
            val payload = buildJsonObject {
                put("contents", buildJsonArray {
                    add(buildJsonObject {
                        put("parts", buildJsonArray { add(buildJsonObject { put("text", JsonPrimitive("ping")) }) })
                    })
                })
                put("generationConfig", buildJsonObject { put("maxOutputTokens", JsonPrimitive(6)) })
            }.toString()

            val req = Request.Builder()
                .url("https://generativelanguage.googleapis.com/v1beta/models/gemini-3.5-flash-lite:generateContent")
                .header("x-goog-api-key", key)
                .post(payload.toRequestBody(jsonMedia))
                .build()

            httpClient.newCall(req).execute().use { resp ->
                val raw = resp.body?.string().orEmpty()
                when {
                    resp.isSuccessful -> Triple(true, true, "gemini-3.5-flash-lite Tier-0 aktif")
                    resp.code == 429 -> Triple(true, false, "Rate limit / kuota gratis penuh (HTTP 429)")
                    resp.code == 400 || resp.code == 403 -> {
                        if (raw.contains("API_KEY_INVALID", true) || raw.contains("invalid", true)) {
                            Triple(false, false, "API key Google AI Studio tidak valid")
                        } else checkGeminiModelsList(key)
                    }
                    else -> checkGeminiModelsList(key)
                }
            }
        }.getOrElse { e -> Triple(false, false, "Gagal koneksi ke Google AI: ${e.message}") }
    }

    private fun checkGeminiModelsList(key: String): Triple<Boolean, Boolean, String> {
        val req = Request.Builder()
            .url("https://generativelanguage.googleapis.com/v1beta/models")
            .header("x-goog-api-key", key)
            .get()
            .build()
        httpClient.newCall(req).execute().use { r ->
            return if (r.isSuccessful) Triple(true, true, "Daftar model Gemini 3.5 terverifikasi")
            else Triple(false, false, "Ditolak Google AI (HTTP ${r.code})")
        }
    }

    private fun testLiveOpenAiKey(key: String): Triple<Boolean, Boolean, String> {
        return runCatching {
            val payload = buildJsonObject {
                put("model", JsonPrimitive("gpt-6-luna"))
                put("messages", buildJsonArray {
                    add(buildJsonObject {
                        put("role", JsonPrimitive("user"))
                        put("content", JsonPrimitive("ping"))
                    })
                })
                put("reasoning_effort", JsonPrimitive("none"))
                put("max_completion_tokens", JsonPrimitive(8))
            }.toString()

            val req = Request.Builder()
                .url("https://api.openai.com/v1/chat/completions")
                .header("Authorization", "Bearer $key")
                .post(payload.toRequestBody(jsonMedia))
                .build()

            httpClient.newCall(req).execute().use { resp ->
                val raw = resp.body?.string().orEmpty()
                when {
                    resp.isSuccessful -> Triple(true, true, "Inference gpt-6-luna aktif")
                    resp.code == 401 -> Triple(false, false, "Secret key OpenAI tidak sah / dicabut (401)")
                    resp.code == 429 -> {
                        val noQuota = raw.contains("insufficient_quota", true) || raw.contains("billing", true)
                        if (noQuota) Triple(true, false, "Saldo kredit Billing OpenAI habis")
                        else Triple(true, true, "Key aktif (batas RPM sesaat)")
                    }
                    resp.code == 404 || resp.code == 400 -> {
                        val mReq = Request.Builder()
                            .url("https://api.openai.com/v1/models")
                            .header("Authorization", "Bearer $key")
                            .get()
                            .build()
                        httpClient.newCall(mReq).execute().use { mr ->
                            if (mr.isSuccessful) Triple(true, true, "Katalog model OpenAI terverifikasi")
                            else Triple(false, false, "HTTP ${mr.code} dari OpenAI")
                        }
                    }
                    else -> Triple(false, false, "HTTP ${resp.code} dari OpenAI")
                }
            }
        }.getOrElse { e -> Triple(false, false, "Gagal koneksi ke OpenAI: ${e.message}") }
    }

    private fun testLiveClaudeKey(key: String): Triple<Boolean, Boolean, String> {
        return runCatching {
            val payload = buildJsonObject {
                put("model", JsonPrimitive("claude-haiku-5-5"))
                put("max_tokens", JsonPrimitive(12))
                put("output_config", buildJsonObject {
                    put("effort", JsonPrimitive("low"))
                })
                put("messages", buildJsonArray {
                    add(buildJsonObject {
                        put("role", JsonPrimitive("user"))
                        put("content", JsonPrimitive("ping"))
                    })
                })
            }.toString()

            val req = Request.Builder()
                .url("https://api.anthropic.com/v1/messages")
                .header("x-api-key", key)
                .header("anthropic-version", "2023-06-01")
                .post(payload.toRequestBody(jsonMedia))
                .build()

            httpClient.newCall(req).execute().use { resp ->
                val raw = resp.body?.string().orEmpty()
                when {
                    resp.isSuccessful -> Triple(true, true, "Inference claude-haiku-5-5 aktif")
                    resp.code == 401 || resp.code == 403 -> Triple(false, false, "API key Anthropic tidak sah (HTTP ${resp.code})")
                    resp.code == 400 && raw.contains("credit balance is too low", true) ->
                        Triple(true, false, "Saldo kredit Billing Anthropic habis")
                    resp.code == 404 || resp.code == 400 -> {
                        val mReq = Request.Builder()
                            .url("https://api.anthropic.com/v1/models")
                            .header("x-api-key", key)
                            .header("anthropic-version", "2023-06-01")
                            .get()
                            .build()
                        httpClient.newCall(mReq).execute().use { mr ->
                            if (mr.isSuccessful) Triple(true, true, "Katalog model Claude 5.5 terverifikasi")
                            else Triple(false, false, "HTTP ${mr.code} dari Anthropic")
                        }
                    }
                    resp.code == 429 -> Triple(true, true, "Key sah (rate limit sesaat)")
                    else -> Triple(false, false, "HTTP ${resp.code} dari Anthropic")
                }
            }
        }.getOrElse { e -> Triple(false, false, "Gagal koneksi ke Anthropic: ${e.message}") }
    }

    suspend fun repairCloudFrontierModels(currentModels: List<FrontierModelTelemetry>): Pair<Boolean, String> = withContext(Dispatchers.IO) {
        if (!vault.hasAuthCredentials()) {
            return@withContext false to "Isi DEVICE_HMAC_SECRET terlebih dahulu di Setelan."
        }
        var actionsSent = 0
        val phantomIds = currentModels
            .map { it.modelId }
            .filter { AiTextCleaner.isRetiredOrLockedModel(it) }
            .ifEmpty {
                listOf(
                    "gemini-2.5-flash",
                    "gemini-2.5-pro",
                    "claude-opus-5-5",
                    "claude-fable-5-2",
                    "gpt-6.2-astra"
                )
            }

        val realPreferredIds = listOf(
            "claude-haiku-5-5",
            "gpt-6-luna",
            "gemini-3.5-flash-lite",
            "claude-sonnet-5-5",
            "gpt-6.2-sol"
        )

        runCatching {
            for (badId in phantomIds) {
                for (actName in listOf("TOGGLE_MODEL", "UPSERT_MODEL")) {
                    val body = buildJsonObject {
                        put("action", JsonPrimitive(actName))
                        put("model_id", JsonPrimitive(badId))
                        put("provider", JsonPrimitive("gemini"))
                        put("is_active", JsonPrimitive(false))
                        put("active", JsonPrimitive(false))
                    }.toString()
                    val req = attachAuthHeaders(
                        Request.Builder().url("${vault.nexusBaseUrl}/v1/vault-admin").post(body.toRequestBody(jsonMedia)),
                        body
                    ).build()
                    runCatching { httpClient.newCall(req).execute().close() }
                }
                repeat(3) {
                    val fbBody = buildJsonObject {
                        put("model_id", JsonPrimitive(badId))
                        put("feedback_outcome", JsonPrimitive(0.0))
                    }.toString()
                    val req = attachAuthHeaders(
                        Request.Builder().url("${vault.nexusBaseUrl}/v1/execute-action").post(fbBody.toRequestBody(jsonMedia)),
                        fbBody
                    ).build()
                    runCatching {
                        httpClient.newCall(req).execute().use { r -> if (r.isSuccessful) actionsSent++ }
                    }
                }
            }

            for (goodId in realPreferredIds) {
                val boostCount = if (goodId == vault.preferredModelId) 4 else 2
                repeat(boostCount) {
                    val fbBody = buildJsonObject {
                        put("model_id", JsonPrimitive(goodId))
                        put("feedback_outcome", JsonPrimitive(1.0))
                    }.toString()
                    val req = attachAuthHeaders(
                        Request.Builder().url("${vault.nexusBaseUrl}/v1/execute-action").post(fbBody.toRequestBody(jsonMedia)),
                        fbBody
                    ).build()
                    runCatching {
                        httpClient.newCall(req).execute().use { r -> if (r.isSuccessful) actionsSent++ }
                    }
                }
            }
        }

        if (actionsSent > 0) {
            true to "Routing model v1.5.0 dioptimalkan: ID legacy dinonaktifkan & ${AiTextCleaner.friendlyModelName(vault.preferredModelId)} diprioritaskan."
        } else {
            false to "Permintaan optimasi dikirim — pastikan DEVICE_HMAC_SECRET aktif."
        }
    }

    private fun convertUtcIsoToWibShort(isoUtc: String): String {
        return runCatching {
            if (isoUtc.length >= 16 && isoUtc[10] == 'T') {
                val hh = isoUtc.substring(11, 13).toInt()
                val mm = isoUtc.substring(14, 16).toInt()
                val wibH = (hh + 7) % 24
                "${Fmt.twoDigits(wibH)}:${Fmt.twoDigits(mm)} WIB"
            } else nowWibHHmm()
        }.getOrElse { nowWibHHmm() }
    }

    suspend fun runFullEndToEndCloudVerification(): String = withContext(Dispatchers.IO) {
        val lines = mutableListOf<String>()

        if (vault.biolabSyncToken.isEmpty()) {
            lines.add("• BioLab (/actions): BIOLAB_SYNC_TOKEN belum diisi")
        } else {
            val t0 = System.currentTimeMillis()
            val res = runCatching { callBiolabAction("getSyncStatus") }.getOrNull()
            val dt = System.currentTimeMillis() - t0
            if (res != null && res.first in 200..299) {
                lines.add("• BioLab (/actions): Terhubung ($dt ms)")
            } else {
                lines.add("• BioLab (/actions): Ditolak HTTP ${res?.first ?: "ERR"}")
            }
        }

        if (!vault.hasAuthCredentials()) {
            lines.add("• Cloud Vault Nexus v1.5.0: Butuh DEVICE_HMAC_SECRET atau BIOLAB_SYNC_TOKEN")
        } else {
            val t0 = System.currentTimeMillis()
            val vRes = runCatching {
                val req = attachAuthHeaders(Request.Builder().url("${vault.nexusBaseUrl}/v1/vault-admin").get()).build()
                httpClient.newCall(req).execute().use { r -> r.code to r.body?.string().orEmpty() }
            }.getOrNull()
            val dt = System.currentTimeMillis() - t0
            if (vRes != null && vRes.first in 200..299) {
                val obj = runCatching { json.parseToJsonElement(vRes.second).jsonObject }.getOrNull()
                val habitsCnt = (obj?.get("habits") as? JsonArray)?.size ?: 0
                val vecCnt = (obj?.get("vault_items") as? JsonArray)?.size ?: 0
                lines.add("• Global Vector Vault v1.5.0: Terbuka ($dt ms) [$habitsCnt kanon, $vecCnt vektor 1024-d]")
            } else {
                lines.add("• Global Vector Vault v1.5.0: HTTP ${vRes?.first ?: "ERR"}")
            }
        }

        lines.joinToString("\n")
    }

    suspend fun pushProviderApiKeyToCloudVault(
        provider: String,
        apiKey: String,
        tier: String = "PRO_SCALE"
    ): Pair<Boolean, String> = withContext(Dispatchers.IO) {
        val cleanKey = apiKey.trim()
        if (cleanKey.isEmpty()) return@withContext false to "API Key tidak boleh kosong"
        val bodyObj = buildJsonObject {
            put("action", JsonPrimitive("SET_PROVIDER_KEY"))
            put("provider", JsonPrimitive(provider))
            put("api_key", JsonPrimitive(cleanKey))
            put("detected_tier", JsonPrimitive(tier))
        }
        val rawBody = bodyObj.toString()
        runCatching {
            val req = attachAuthHeaders(
                Request.Builder()
                    .url("${vault.nexusBaseUrl}/v1/vault-admin")
                    .post(rawBody.toRequestBody(jsonMedia)),
                rawBody
            ).build()
            httpClient.newCall(req).execute().use { resp ->
                if (resp.isSuccessful) {
                    true to "Key ${provider.uppercase()} terenkripsi AES-256-GCM di Supabase provider_vault"
                } else {
                    false to "Cloud Vault menolak HTTP ${resp.code}"
                }
            }
        }.getOrElse { e ->
            false to "Gangguan jaringan ke Cloud Vault: ${e.message ?: "Cek koneksi"}"
        }
    }

    suspend fun syncGarminSnapshot(
        currentExtra: WebParityExtraBundle,
        currentPdfState: PdfDownloadCenterState,
        onStepProgress: (Int, String) -> Unit = { _, _ -> }
    ): SyncOutcome = withContext(Dispatchers.IO) {
        localStore.purgeAllLegacyDummyRows()
        val currentOrigin = if (vault.hasEverSyncedLiveGarmin) {
            DataOriginMode.SQLITE_CACHED_REAL
        } else {
            DataOriginMode.UNCONFIGURED_PREVIEW
        }

        if (!vault.hasAuthCredentials()) {
            return@withContext SyncOutcome(
                ok = false,
                originMode = currentOrigin,
                latestSyncId = vault.lastKnownSyncId,
                latestDataDate = vault.lastSyncedDataDate.ifBlank { "Belum tersinkron" },
                pipelineRunningRemote = false,
                statusHeadline = if (vault.hasEverSyncedLiveGarmin) {
                    "Cache SQLite Asli · ${vault.lastSyncedDataDate}"
                } else {
                    "Belum tersinkron · Ketuk Setelan untuk isi BIOLAB_SYNC_TOKEN"
                },
                errorDetail = "Masukkan BIOLAB_SYNC_TOKEN di Setelan -> API Keys & Token untuk menarik data Garmin FR965 aslimu."
            )
        }

        var remoteRunning = false
        var liveSyncId = vault.lastKnownSyncId

        if (vault.biolabSyncToken.isNotEmpty()) {
            onStepProgress(1, "1/4 Memeriksa status pipeline Garmin di Cloudflare R2...")
            runCatching {
                val (stCode, stRaw) = callBiolabAction("getSyncStatus")
                if (stCode in 200..299 && stRaw.isNotBlank()) {
                    val stObj = json.parseToJsonElement(stRaw).jsonObject
                    val stStr = stObj["status"]?.jsonPrimitive?.content.orEmpty()
                    remoteRunning = stStr == "berjalan"
                    liveSyncId = stObj["syncId"]?.jsonPrimitive?.intOrNull ?: liveSyncId
                    if (stStr == "sukses" && liveSyncId > vault.lastKnownSyncId && vault.lastKnownSyncId > 0) {
                        runCatching { callBiolabAction("muatHasilSinkron") }
                    }
                }
            }

            onStepProgress(2, "2/4 Menarik metrik harian, modul ilmiah, peta detak & PDF (/actions)...")
            val dashResult = runCatching { callBiolabAction("getDashboard") }.getOrNull()
            if (dashResult != null) {
                val (code, raw) = dashResult
                if (code == 401) {
                    return@withContext SyncOutcome(
                        ok = false,
                        originMode = currentOrigin,
                        latestSyncId = liveSyncId,
                        latestDataDate = vault.lastSyncedDataDate.ifBlank { "Token Ditolak" },
                        pipelineRunningRemote = false,
                        statusHeadline = "Token BioLab Ditolak (401)",
                        errorDetail = "BIOLAB_SYNC_TOKEN ditolak (HTTP 401) oleh gayuh-biolab.pages.dev/actions."
                    )
                }
                if (code in 200..299 && raw.isNotBlank()) {
                    latestRawDashboardJson = raw
                    val n1Real = fetchRealN1Status()
                    val pdfCatalog = fetchPdfCatalog(currentPdfState)
                    return@withContext parseRealBiolabDashboardJson(raw, currentExtra, n1Real, pdfCatalog, remoteRunning, liveSyncId)
                }
            }
        }

        if (vault.deviceHmacSecret.isNotEmpty()) {
            onStepProgress(2, "2/4 Menarik snapshot BioLab dari Tri-Core Nexus KV...")
            runCatching {
                val req = attachAuthHeaders(
                    Request.Builder().url("${vault.nexusBaseUrl}/v1/vault-admin").get()
                ).build()
                httpClient.newCall(req).execute().use { resp ->
                    if (resp.isSuccessful) {
                        val root = json.parseToJsonElement(resp.body?.string().orEmpty()).jsonObject
                        val recentArr = root["biolab_recent"] as? JsonArray
                        val kvState = root["biolab_kv_state"] as? JsonObject
                        var count = 0
                        recentArr?.forEach { el ->
                            val o = el.jsonObject
                            val dt = o["metric_date"]?.jsonPrimitive?.content ?: return@forEach
                            val hrv = o["hrv_overnight_ms"]?.jsonPrimitive?.doubleOrNull ?: return@forEach
                            val rhr = o["rhr_bpm"]?.jsonPrimitive?.intOrNull ?: 0
                            val slpScore = o["recovery_sleep_score"]?.jsonPrimitive?.intOrNull ?: 0
                            val rdy = o["readiness_index"]?.jsonPrimitive?.intOrNull ?: 0
                            val sm = o["summary"] as? JsonObject
                            val slpH = sm?.get("sleep_hours")?.jsonPrimitive?.doubleOrNull ?: 0.0
                            val offWrist = slpH < 1.0
                            val steps = sm?.get("steps")?.jsonPrimitive?.intOrNull ?: 0
                            localStore.upsertDailyRow(
                                DailyBiometricRow(
                                    date = dt,
                                    readiness = rdy,
                                    hrvMs = hrv,
                                    rhrBpm = rhr,
                                    sleepHours = slpH,
                                    sleepScore = slpScore,
                                    deepSleepMinutes = if (offWrist) 0 else (slpH * 13.0).roundToInt(),
                                    remSleepMinutes = if (offWrist) 0 else (slpH * 13.0).roundToInt(),
                                    bodyBatteryWake = rdy.coerceIn(0, 100),
                                    stressAvg = 0,
                                    respirationSleep = 0.0,
                                    steps = steps,
                                    trimp = 0.0,
                                    offWristSleep = offWrist
                                ),
                                isSample = false
                            )
                            count++
                        }
                        val latestDate = kvState?.get("metric_date")?.jsonPrimitive?.content
                            ?: recentArr?.firstOrNull()?.jsonObject?.get("metric_date")?.jsonPrimitive?.content
                            ?: nowWibHHmm()
                        if (count > 0) {
                            vault.hasEverSyncedLiveGarmin = true
                            vault.lastSyncedDataDate = latestDate
                            vault.lastSyncTimestampWib = nowWibHHmm()
                            return@withContext SyncOutcome(
                                ok = true,
                                originMode = DataOriginMode.LIVE_CLOUD_GARMIN,
                                latestSyncId = liveSyncId,
                                latestDataDate = latestDate,
                                pipelineRunningRemote = false,
                                statusHeadline = "Live Nexus KV · Data $latestDate · ${vault.lastSyncTimestampWib}",
                                updatedRows = count,
                                extraBundle = currentExtra
                            )
                        }
                    }
                }
            }
        }

        SyncOutcome(
            ok = false,
            originMode = currentOrigin,
            latestSyncId = liveSyncId,
            latestDataDate = vault.lastSyncedDataDate.ifBlank { "Belum ada" },
            pipelineRunningRemote = remoteRunning,
            statusHeadline = if (vault.hasEverSyncedLiveGarmin) {
                "Offline Cache Garmin · ${vault.lastSyncedDataDate}"
            } else {
                "Gagal terhubung ke Cloud BioLab"
            },
            errorDetail = "Tidak dapat menarik snapshot dari server. Pastikan koneksi internet aktif dan BIOLAB_SYNC_TOKEN benar."
        )
    }

    private fun parseNormalizedGpsPoints(routeObj: JsonObject?): List<Pair<Float, Float>> {
        if (routeObj == null) return emptyList()
        val ptsArr = routeObj["points"] as? JsonArray ?: return emptyList()
        if (ptsArr.size < 3) return emptyList()
        val rawLatLon = ptsArr.mapNotNull { el ->
            val pair = el as? JsonArray ?: return@mapNotNull null
            if (pair.size >= 2) {
                val lat = pair[0].jsonPrimitive.doubleOrNull ?: return@mapNotNull null
                val lon = pair[1].jsonPrimitive.doubleOrNull ?: return@mapNotNull null
                lat to lon
            } else null
        }
        if (rawLatLon.size < 3) return emptyList()
        val minLat = routeObj["minLat"]?.jsonPrimitive?.doubleOrNull ?: rawLatLon.minOf { it.first }
        val maxLat = routeObj["maxLat"]?.jsonPrimitive?.doubleOrNull ?: rawLatLon.maxOf { it.first }
        val minLon = routeObj["minLon"]?.jsonPrimitive?.doubleOrNull ?: rawLatLon.minOf { it.second }
        val maxLon = routeObj["maxLon"]?.jsonPrimitive?.doubleOrNull ?: rawLatLon.maxOf { it.second }
        val latSpan = max(0.0001, maxLat - minLat)
        val lonSpan = max(0.0001, maxLon - minLon)

        val step = max(1, rawLatLon.size / 90)
        return rawLatLon.filterIndexed { idx, _ -> idx % step == 0 || idx == rawLatLon.lastIndex }.map { (lat, lon) ->
            val nx = ((lon - minLon) / lonSpan).toFloat().coerceIn(0f, 1f)
            val ny = (1.0 - ((lat - minLat) / latSpan)).toFloat().coerceIn(0f, 1f)
            nx to ny
        }
    }

    private fun parseRealBiolabDashboardJson(
        raw: String,
        currentExtra: WebParityExtraBundle,
        n1Trial: ActiveN1TrialState,
        pdfCatalog: PdfDownloadCenterState,
        remoteRunning: Boolean,
        fallbackSyncId: Int
    ): SyncOutcome {
        return runCatching {
            val root = json.parseToJsonElement(raw).jsonObject
            val payload = root["result"]?.jsonObject ?: root["data"]?.jsonObject ?: root
            val rawDaysArr = payload["days"] as? JsonArray ?: JsonArray(emptyList())
            val actsArr = payload["activities"] as? JsonArray ?: JsonArray(emptyList())
            val actDetailsObj = payload["activityDetails"] as? JsonObject
            val pascaPerActObj = payload["analisisPascaOlahraga"]?.jsonObject?.get("perAktivitas") as? JsonObject
            val savedSrpeMap = localStore.getSavedSrpeMap()

            // GH-BUG-02 FIX: Read authoritative server `kesiapan` (`skor = 42`, `zona = "Kuning"`, `alasan`)!
            val kesiapanObj = payload["kesiapan"] as? JsonObject
            val serverReadinessDate = kesiapanObj?.get("tanggal")?.jsonPrimitive?.content
            val serverReadinessScore = kesiapanObj?.get("skor")?.jsonPrimitive?.doubleOrNull?.roundToInt()
            val serverReadinessZone = kesiapanObj?.get("zona")?.jsonPrimitive?.content
            val serverReadinessReason = kesiapanObj?.get("alasan")?.jsonPrimitive?.content
            val serverReadinessDirection = kesiapanObj?.get("arahAktivitas")?.jsonPrimitive?.content

            val bebanObj = payload["bebanLatihan"] as? JsonObject
            val trimpByDate = mutableMapOf<String, Double>()
            (bebanObj?.get("seri28Hari") as? JsonArray)?.forEach { item ->
                val o = item.jsonObject
                val dt = o["tanggal"]?.jsonPrimitive?.content ?: return@forEach
                val tr = o["trimp"]?.jsonPrimitive?.doubleOrNull ?: return@forEach
                trimpByDate[dt] = tr
            }

            // GH-BUG-06 FIX: Full 7-category sport classification + GPS route + post-sport analysis + saved sRPE!
            val parsedSessions = mutableListOf<SportSessionRecord>()
            for (actEl in actsArr.take(40)) {
                val a = actEl.jsonObject
                val actId = a["id"]?.jsonPrimitive?.content ?: continue
                val detailObj = actDetailsObj?.get(actId) as? JsonObject
                val pascaObj = pascaPerActObj?.get(actId) as? JsonObject
                val startLocal = a["startLocal"]?.jsonPrimitive?.content ?: ""
                val datePart = if (startLocal.length >= 10) startLocal.substring(0, 10) else "Terbaru"
                val timePart = if (startLocal.length >= 16) "${startLocal.substring(11, 16)} WIB" else "WIB"
                val rawKat = a["kategori"]?.jsonPrimitive?.content.orEmpty().lowercase()
                val rawType = a["type"]?.jsonPrimitive?.content.orEmpty().lowercase()

                val cat = when {
                    rawKat == "trail_running" || rawType.contains("trail") -> "trail"
                    rawKat == "jalan_kaki" || rawType.contains("walk") || rawType.contains("hiking") -> "jalan"
                    rawKat == "lari_jalan" || rawType.contains("run") -> "lari"
                    rawKat == "raket_padel" || rawType.contains("tennis") || rawType.contains("padel") || rawType.contains("badminton") -> "tenis"
                    rawKat == "bersepeda" || rawType.contains("cycl") || rawType.contains("bike") -> "bersepeda"
                    rawKat == "renang" || rawType.contains("swim") -> "renang"
                    else -> "lainnya"
                }
                val badge = when (cat) {
                    "lari" -> "Lari Garmin FR965"
                    "trail" -> "Trail Running FR965"
                    "jalan" -> "Jalan Kaki FR965"
                    "tenis" -> "Tenis / Raket FR965"
                    "bersepeda" -> "Bersepeda FR965"
                    "renang" -> "Renang FR965"
                    else -> rawType.replaceFirstChar { it.uppercase() }.ifBlank { "Olahraga FR965" }
                }
                val title = a["name"]?.jsonPrimitive?.content
                    ?: a["activityName"]?.jsonPrimitive?.content
                    ?: badge
                val durSec = a["durationSeconds"]?.jsonPrimitive?.doubleOrNull ?: 0.0
                val durMin = ((durSec / 60.0) * 10.0).roundToInt() / 10.0
                val distMeters = a["distanceMeters"]?.jsonPrimitive?.doubleOrNull
                val distKm = if (distMeters != null && distMeters >= 100.0 && cat != "tenis") {
                    ((distMeters / 1000.0) * 100.0).roundToInt() / 100.0
                } else null
                val paceStr = when {
                    cat == "bersepeda" && distKm != null && durSec > 60 -> {
                        val kmh = distKm / (durSec / 3600.0)
                        "${Fmt.dec1(kmh)} km/j"
                    }
                    cat == "renang" && distMeters != null && distMeters > 25 && durSec > 0 -> {
                        val secPer100 = ((durSec / distMeters) * 100.0).roundToInt()
                        "${secPer100 / 60}:${Fmt.twoDigits(secPer100 % 60)} /100m"
                    }
                    distKm != null && distKm > 0.1 && durSec > 0 -> {
                        val secPerKm = (durSec / distKm).roundToInt()
                        "${secPerKm / 60}:${Fmt.twoDigits(secPerKm % 60)} /km"
                    }
                    else -> null
                }
                val avgHr = a["avgHeartRate"]?.jsonPrimitive?.doubleOrNull?.roundToInt() ?: 0
                val maxHr = a["maxHeartRate"]?.jsonPrimitive?.doubleOrNull?.roundToInt() ?: 0
                val cad = (a["avgCadenceSpm"]?.jsonPrimitive?.doubleOrNull
                    ?: detailObj?.get("avgCadenceSpm")?.jsonPrimitive?.doubleOrNull)?.roundToInt()
                val pow = (a["avgPower"]?.jsonPrimitive?.doubleOrNull
                    ?: detailObj?.get("avgPower")?.jsonPrimitive?.doubleOrNull)?.roundToInt()
                val gct = detailObj?.get("groundContactTimeMs")?.jsonPrimitive?.doubleOrNull?.roundToInt()
                val strideCm = detailObj?.get("strideLengthCm")?.jsonPrimitive?.doubleOrNull
                val elev = (a["elevationGainMeters"]?.jsonPrimitive?.doubleOrNull
                    ?: a["elevationGain"]?.jsonPrimitive?.doubleOrNull
                    ?: detailObj?.get("elevationGain")?.jsonPrimitive?.doubleOrNull)?.roundToInt()
                val cal = a["calories"]?.jsonPrimitive?.doubleOrNull?.roundToInt()
                val aerTe = a["aerobicTrainingEffect"]?.jsonPrimitive?.doubleOrNull
                    ?: detailObj?.get("trainingEffect")?.jsonPrimitive?.doubleOrNull
                val anaTe = a["anaerobicTrainingEffect"]?.jsonPrimitive?.doubleOrNull
                    ?: detailObj?.get("anaerobicTrainingEffect")?.jsonPrimitive?.doubleOrNull
                val trimp = a["trimp"]?.jsonPrimitive?.doubleOrNull
                    ?: a["activityTrainingLoad"]?.jsonPrimitive?.doubleOrNull
                    ?: pascaObj?.get("fakta")?.jsonObject?.get("ringkasan")?.jsonObject?.get("beban")?.jsonPrimitive?.doubleOrNull
                    ?: if (avgHr > 70 && durMin > 0) (durMin * ((avgHr - 60).coerceAtLeast(15) / 85.0) * 1.4) else 0.0

                if (datePart.length == 10 && datePart !in trimpByDate) {
                    trimpByDate[datePart] = (trimpByDate[datePart] ?: 0.0) + trimp
                }

                val pascaZona = pascaObj?.get("fakta")?.jsonObject?.get("zonaDetak")?.jsonObject?.get("zona")
                val zonesParsed = parseHrZonesFromActivity(a["hrZones"] ?: pascaZona)
                val gpsNormalized = parseNormalizedGpsPoints(detailObj?.get("route") as? JsonObject)
                val savedSrpe = savedSrpeMap[actId]
                val narasiPasca = pascaObj?.get("narasi")?.jsonPrimitive?.content.orEmpty()
                val intensityLabel = pascaObj?.get("fakta")?.jsonObject?.get("intensitas")?.jsonObject
                    ?.get("labelSejenis")?.jsonPrimitive?.content
                    ?: pascaObj?.get("fakta")?.jsonObject?.get("intensitas")?.jsonObject
                        ?.get("labelSemua")?.jsonPrimitive?.content

                val rec = SportSessionRecord(
                    id = actId,
                    date = datePart,
                    startWib = timePart,
                    category = cat,
                    badge = badge,
                    title = title,
                    durationMinutes = durMin,
                    distanceKm = distKm,
                    pacePerKm = paceStr,
                    baselinePacePerKm = null,
                    avgHr = avgHr,
                    maxHr = maxHr,
                    hrDrop2Min = 0,
                    avgCadenceSpm = cad,
                    avgPowerW = pow,
                    gctMs = gct,
                    strideMeters = strideCm?.let { ((it / 100.0) * 100.0).roundToInt() / 100.0 },
                    elevationGainM = elev,
                    caloriesKcal = cal,
                    aerobicTe = aerTe,
                    anaerobicTe = anaTe,
                    efficiencyFactor = if (pow != null && avgHr > 80) ((pow.toDouble() / avgHr) * 100.0).roundToInt() / 100.0 else null,
                    decouplingPct = null,
                    trimp = trimp,
                    srpeRating = savedSrpe,
                    weatherTempC = null,
                    verdictBadge = when {
                        savedSrpe != null && aerTe != null -> "TE ${Fmt.dec1(aerTe)} · RPE $savedSrpe"
                        aerTe != null -> "TE ${Fmt.dec1(aerTe)}"
                        savedSrpe != null -> "RPE $savedSrpe/10"
                        !intensityLabel.isNullOrBlank() -> intensityLabel.replaceFirstChar { it.uppercase() }
                        else -> "Garmin Live"
                    },
                    verdictTone = SemanticTone.RECOVERY,
                    insightExecution = narasiPasca.ifBlank { "Sesi asli Garmin FR965 ($datePart · $timePart)" },
                    insightRecovery = if (avgHr > 0) "HR Rata-rata $avgHr bpm · Maks $maxHr bpm" else "Sesi tercatat tanpa HR",
                    nextRecommendation = "Ketuk untuk rincian zona detak, rute GPS & beban sRPE.",
                    zones = zonesParsed,
                    gpsTrackNormalized = gpsNormalized
                )
                parsedSessions.add(rec)
                localStore.upsertLiveSportSession(rec, startLocal.ifBlank { datePart })
            }

            val excludedDates = (payload["lifeEvents"]?.jsonObject?.get("tanggalDikecualikan") as? JsonArray)
                ?.mapNotNull { it.jsonPrimitive.content }?.toSet().orEmpty()

            val dayObjsSorted = rawDaysArr.mapNotNull { it as? JsonObject }
                .sortedBy { it["date"]?.jsonPrimitive?.content.orEmpty() }

            val atAGlanceObj = payload["atAGlance"] as? JsonObject
            val glanceDate = atAGlanceObj?.get("date")?.jsonPrimitive?.content
            val glanceBbWake = atAGlanceObj?.get("bodyBattery")?.jsonObject?.get("atWake")?.jsonPrimitive?.intOrNull
                ?: atAGlanceObj?.get("bodyBattery")?.jsonObject?.get("current")?.jsonPrimitive?.intOrNull

            var count = 0
            var lastValidHrv = 60.0
            var lastValidRhr = 53
            val parsedDailyList = mutableListOf<DailyBiometricRow>()

            for ((idx, d) in dayObjsSorted.withIndex()) {
                val date = d["date"]?.jsonPrimitive?.content ?: continue
                val isLastDay = idx == dayObjsSorted.lastIndex
                val rawHrv = d["hrvLastNightAvg"]?.jsonPrimitive?.doubleOrNull
                    ?: d["hrv_ms"]?.jsonPrimitive?.doubleOrNull
                val rawRhr = d["restingHeartRate"]?.jsonPrimitive?.intOrNull
                    ?: d["rhr_bpm"]?.jsonPrimitive?.intOrNull
                if (rawHrv == null && rawRhr == null && d["steps"]?.jsonPrimitive?.intOrNull == null) continue

                val hrv = rawHrv ?: lastValidHrv
                if (rawHrv != null) lastValidHrv = rawHrv
                val rhr = rawRhr ?: lastValidRhr
                if (rawRhr != null) lastValidRhr = rawRhr

                val sleepSec = d["sleepSeconds"]?.jsonPrimitive?.doubleOrNull
                val rawSleepHours = d["sleepHours"]?.jsonPrimitive?.doubleOrNull
                val sleepHours = when {
                    sleepSec != null && sleepSec >= 1800.0 -> ((sleepSec / 3600.0) * 100.0).roundToInt() / 100.0
                    rawSleepHours != null && rawSleepHours >= 0.5 -> rawSleepHours
                    else -> 0.0
                }
                val isOffWristSleep = sleepHours < 1.0
                val sleepScore = if (isOffWristSleep) 0 else (d["sleepScore"]?.jsonPrimitive?.intOrNull ?: 0)
                val deepMin = if (isOffWristSleep) 0 else ((d["sleepDeepSeconds"]?.jsonPrimitive?.intOrNull ?: 0) / 60)
                val remMin = if (isOffWristSleep) 0 else ((d["sleepRemSeconds"]?.jsonPrimitive?.intOrNull ?: 0) / 60)
                val bbWake = if (isLastDay && date == glanceDate && glanceBbWake != null && glanceBbWake > 0) {
                    glanceBbWake
                } else {
                    d["bodyBatteryMax"]?.jsonPrimitive?.intOrNull ?: 0
                }
                val stress = d["stressAvg"]?.jsonPrimitive?.intOrNull ?: 0
                val respSleep = d["respirasiTidur"]?.jsonPrimitive?.doubleOrNull
                    ?: d["avgSleepRespiration"]?.jsonPrimitive?.doubleOrNull ?: 0.0
                val steps = d["steps"]?.jsonPrimitive?.intOrNull ?: 0
                val dayTrimp = d["trimp"]?.jsonPrimitive?.doubleOrNull
                    ?: d["activityTrainingLoad"]?.jsonPrimitive?.doubleOrNull
                    ?: trimpByDate[date]
                    ?: 0.0

                // GH-BUG-02 FIX: Use authoritative `kesiapan.skor` (`42`) for today's readiness!
                val readiness = when {
                    (isLastDay || date == serverReadinessDate) && serverReadinessScore != null && serverReadinessScore > 0 ->
                        serverReadinessScore
                    d["readiness"]?.jsonPrimitive?.intOrNull != null ->
                        d["readiness"]!!.jsonPrimitive.intOrNull!!
                    rawHrv != null -> {
                        val slpFactor = if (isOffWristSleep) 0 else ((sleepHours - 7.5) * 6.5).roundToInt()
                        (58 + ((hrv - 78.0) * 0.8).roundToInt() + slpFactor).coerceIn(22, 96)
                    }
                    else -> 0
                }

                val row = DailyBiometricRow(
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
                    trimp = dayTrimp,
                    excludedFromBaseline = date in excludedDates,
                    offWristSleep = isOffWristSleep
                )
                parsedDailyList.add(row)
                localStore.upsertDailyRow(row, isSample = false)
                count++
            }

            val hrMatrix = parseHeartRateMatrix(payload["petaPanasDetakJam"] as? JsonObject)

            val pitaObj = payload["pitaHrv"] as? JsonObject
            val hrMalamObj = payload["hrMalam"] as? JsonObject
            val kerataanObj = payload["kerataanMinggu"] as? JsonObject
            val pelatihObj = payload["pelatihTidur"] as? JsonObject
            val simMatArr = payload["simulatorKeputusan"]?.jsonObject?.get("data")?.jsonObject?.get("matriks") as? JsonArray

            val parsedSimMatrix = simMatArr?.mapNotNull { el ->
                val o = el as? JsonObject ?: return@mapNotNull null
                SimulatorScenarioCell(
                    loadKey = o["beban"]?.jsonPrimitive?.content ?: return@mapNotNull null,
                    loadLabel = o["bebanLabel"]?.jsonPrimitive?.content ?: "",
                    sleepHours = o["tidurMalamIniJam"]?.jsonPrimitive?.doubleOrNull ?: 7.5,
                    tsbTomorrow = o["tsbBesok"]?.jsonPrimitive?.doubleOrNull ?: 0.0,
                    acwrTomorrow = o["acwrEwmaBesok"]?.jsonPrimitive?.doubleOrNull ?: 0.8,
                    readinessCapTomorrow = o["batasKesiapanBesok"]?.jsonPrimitive?.intOrNull ?: 50,
                    zoneTomorrow = o["zonaKesiapanBesok"]?.jsonPrimitive?.content ?: "Kuning"
                )
            }.orEmpty()

            val serverOverrides = ServerPhysiologyOverrides(
                readinessScore = serverReadinessScore,
                readinessZone = serverReadinessZone,
                readinessReason = serverReadinessReason,
                readinessDirection = serverReadinessDirection,
                ctl = bebanObj?.get("ctl")?.jsonPrimitive?.doubleOrNull?.roundToInt(),
                atl = bebanObj?.get("atl")?.jsonPrimitive?.doubleOrNull?.roundToInt(),
                tsb = bebanObj?.get("tsb")?.jsonPrimitive?.doubleOrNull?.roundToInt(),
                acwr = bebanObj?.get("acwr")?.jsonPrimitive?.doubleOrNull,
                trimpToday = bebanObj?.get("trimpHariIni")?.jsonPrimitive?.doubleOrNull,
                monotony = kerataanObj?.get("kerataan")?.jsonPrimitive?.doubleOrNull
                    ?: kerataanObj?.get("nilai")?.jsonPrimitive?.doubleOrNull,
                nadirHrBpm = pelatihObj?.get("hrNadir")?.jsonObject?.get("bpm")?.jsonPrimitive?.intOrNull
                    ?: hrMalamObj?.get("malamTarget")?.jsonObject?.get("minimumBergulirBpm")?.jsonPrimitive?.intOrNull,
                hrvCvPct = pitaObj?.get("cv7HariPersen")?.jsonPrimitive?.doubleOrNull
                    ?: pitaObj?.get("cv7Hari")?.jsonPrimitive?.doubleOrNull,
                lnRmssd = pitaObj?.get("lnRmssd7Hari")?.jsonPrimitive?.doubleOrNull
                    ?: pitaObj?.get("lnRmssd")?.jsonPrimitive?.doubleOrNull,
                sleepDebtHours = payload["fiturGelombang1"]?.jsonObject
                    ?.get("f03HutangTidurPeluruhan")?.jsonObject
                    ?.get("defisit7MalamTerukurJam")?.jsonPrimitive?.doubleOrNull
                    ?: pelatihObj?.get("utang7Hari")?.jsonObject?.get("jam")?.jsonPrimitive?.doubleOrNull,
                simulatorMatrix = parsedSimMatrix
            )

            val cloudJournals = parseCloudLifeEvents(payload["lifeEvents"] as? JsonObject)
            localStore.replaceCloudJournalEvents(cloudJournals)

            val cloudLabs = parseCloudHealthRecords(payload["healthRecords"])
            localStore.replaceCloudLabMarkers(cloudLabs)

            val realMonthly = parseRealMonthlyAggregates(payload, parsedDailyList)
            val realRecords = computeRealAllTimeRecords(parsedDailyList, parsedSessions)

            val briefObj = payload["briefMalam"] as? JsonObject
            val kartuSoreObj = payload["kartuHarian"]?.jsonObject?.get("sore") as? JsonObject
            val briefTarget = kartuSoreObj?.get("targetTidurJam")?.jsonPrimitive?.content
                ?: briefObj?.get("targetTidur")?.jsonObject?.get("jam")?.jsonPrimitive?.content
                ?: pelatihObj?.get("jamTidurTarget")?.jsonPrimitive?.content.orEmpty()
            val briefBaris = (briefObj?.get("baris") as? JsonArray)?.firstOrNull()?.jsonObject
                ?.get("teks")?.jsonPrimitive?.content.orEmpty()

            val rencanaObj = payload["rencanaAdaptif"] as? JsonObject
            val rencanaHari = (rencanaObj?.get("hari") as? JsonArray)?.take(5)?.mapNotNull { el ->
                val o = el.jsonObject
                val h = o["namaHari"]?.jsonPrimitive?.content ?: return@mapNotNull null
                val f = o["fokus"]?.jsonPrimitive?.content ?: return@mapNotNull null
                "$h: $f"
            }.orEmpty()
            val rencanaText = if (rencanaHari.isNotEmpty()) rencanaHari.joinToString(" · ") else ""

            val sriVal = payload["keteraturanSirkadian"]?.jsonObject?.get("sri14Hari")?.jsonPrimitive?.doubleOrNull

            val latestDay = dayObjsSorted.lastOrNull()
            val updatedSteps = atAGlanceObj?.get("steps")?.jsonObject?.get("total")?.jsonPrimitive?.intOrNull
                ?: latestDay?.get("steps")?.jsonPrimitive?.intOrNull ?: 0
            val updatedGoal = atAGlanceObj?.get("steps")?.jsonObject?.get("goal")?.jsonPrimitive?.intOrNull
                ?: latestDay?.get("stepGoal")?.jsonPrimitive?.intOrNull ?: 10000
            val updatedCal = atAGlanceObj?.get("calories")?.jsonObject?.get("total")?.jsonPrimitive?.intOrNull
                ?: latestDay?.get("caloriesTotal")?.jsonPrimitive?.intOrNull ?: 0
            val updatedCalAct = atAGlanceObj?.get("calories")?.jsonObject?.get("active")?.jsonPrimitive?.intOrNull
                ?: latestDay?.get("caloriesActive")?.jsonPrimitive?.intOrNull ?: 0
            val updatedFloors = latestDay?.get("floorsAscended")?.jsonPrimitive?.intOrNull ?: 0

            val hrvBandArr = payload["baselines"]?.jsonObject
                ?.get("metrik")?.jsonObject
                ?.get("hrv")?.jsonObject
                ?.get("rentangNormal") as? JsonArray
            val bandStr = if (hrvBandArr != null && hrvBandArr.size >= 2) {
                val b0 = hrvBandArr[0].jsonPrimitive.doubleOrNull
                val b1 = hrvBandArr[1].jsonPrimitive.doubleOrNull
                if (b0 != null && b1 != null) "${Fmt.dec0(b0)} – ${Fmt.dec0(b1)} ms" else ""
            } else ""

            val updatedBundle = currentExtra.copy(
                heartRateMatrix = hrMatrix,
                serverOverrides = serverOverrides,
                n1Trial = n1Trial,
                pitaHrvNormalBand = bandStr,
                briefMalamTargetWib = briefTarget,
                briefMalamHeadline = briefBaris,
                sri14Days = sriVal,
                rencanaPekanIniSummary = rencanaText,
                monthlyMedians = realMonthly,
                allTimeRecords = realRecords,
                stepsAmbient = currentExtra.stepsAmbient.copy(
                    stepsToday = updatedSteps,
                    stepGoal = updatedGoal,
                    caloriesTotal = updatedCal,
                    caloriesActive = updatedCalAct,
                    floorsAscended = updatedFloors
                )
            )

            val metaDate = payload["meta"]?.jsonObject?.get("generatedForDate")?.jsonPrimitive?.content
                ?: latestDay?.get("date")?.jsonPrimitive?.content
                ?: "Terbaru"
            val gateSyncId = payload["syncGate"]?.jsonObject?.get("syncId")?.jsonPrimitive?.intOrNull
                ?: fallbackSyncId
            val syncTimeWib = nowWibHHmm()

            if (count > 0) {
                vault.hasEverSyncedLiveGarmin = true
                vault.lastSyncedDataDate = metaDate
                vault.lastSyncTimestampWib = syncTimeWib
                if (gateSyncId > 0) vault.lastKnownSyncId = gateSyncId
            }

            SyncOutcome(
                ok = count > 0,
                originMode = if (count > 0) DataOriginMode.LIVE_CLOUD_GARMIN else DataOriginMode.UNCONFIGURED_PREVIEW,
                latestSyncId = gateSyncId,
                latestDataDate = metaDate,
                pipelineRunningRemote = remoteRunning,
                statusHeadline = buildString {
                    append("Live Garmin")
                    if (gateSyncId > 0) append(" #$gateSyncId")
                    append(" · Data $metaDate · $syncTimeWib")
                },
                updatedRows = count,
                extraBundle = updatedBundle,
                pdfState = pdfCatalog
            )
        }.getOrElse { e ->
            SyncOutcome(
                ok = false,
                originMode = if (vault.hasEverSyncedLiveGarmin) DataOriginMode.SQLITE_CACHED_REAL else DataOriginMode.UNCONFIGURED_PREVIEW,
                latestSyncId = fallbackSyncId,
                latestDataDate = vault.lastSyncedDataDate.ifBlank { "Error Parse" },
                pipelineRunningRemote = remoteRunning,
                statusHeadline = "Gangguan baca data Garmin",
                errorDetail = "Respons diterima tetapi gagal diparse: ${e.message}"
            )
        }
    }

    private fun parseHeartRateMatrix(block: JsonObject?): HeartRateHeatmapMatrix {
        if (block == null) return HeartRateHeatmapMatrix(isLiveFromServer = false)
        val scaleArr = (block["ambangSkalaBpm"] as? JsonArray)?.mapNotNull { it.jsonPrimitive.intOrNull }
        val thresholds = if (scaleArr != null && scaleArr.size == 3) scaleArr else listOf(40, 75, 110)

        fun parseLens(lensObj: JsonObject?, fallbackLabel: String): HeartRateLensData? {
            if (lensObj == null) return null
            val dari = lensObj["jendelaDari"]?.jsonPrimitive?.content
            val sampai = lensObj["jendelaSampai"]?.jsonPrimitive?.content
            val winLbl = if (!dari.isNullOrBlank() && !sampai.isNullOrBlank()) "$dari s.d. $sampai" else fallbackLabel

            val ringkasan = lensObj["ringkasan"] as? JsonObject
            val totalTitik = ringkasan?.get("totalTitik")?.jsonPrimitive?.intOrNull ?: 0

            fun formatSlot(slot: JsonObject?, prefix: String): String? {
                if (slot == null) return null
                val hari = slot["hari"]?.jsonPrimitive?.content ?: return null
                val jam = slot["jam"]?.jsonPrimitive?.intOrNull ?: return null
                val bpm = slot["medianBpm"]?.jsonPrimitive?.doubleOrNull?.roundToInt() ?: return null
                return "$prefix: $hari pukul ${Fmt.twoDigits(jam)}.00 — nilai tengah $bpm bpm"
            }

            val calmText = formatSlot(ringkasan?.get("slotTenang") as? JsonObject, "Paling tenang")
            val activeText = formatSlot(ringkasan?.get("slotAktif") as? JsonObject, "Paling aktif")

            val medOuter = lensObj["medianBpm"] as? JsonArray ?: return null
            val cntOuter = lensObj["jumlahSampel"] as? JsonArray

            val medGrid = (0 until 7).map { dayIdx ->
                val dayArr = medOuter.getOrNull(dayIdx) as? JsonArray
                (0 until 24).map { hrIdx ->
                    val cell = dayArr?.getOrNull(hrIdx)
                    if (cell == null || cell is JsonNull) null
                    else (cell as? JsonPrimitive)?.doubleOrNull?.roundToInt()
                }
            }
            val cntGrid = (0 until 7).map { dayIdx ->
                val dayArr = cntOuter?.getOrNull(dayIdx) as? JsonArray
                (0 until 24).map { hrIdx ->
                    val cell = dayArr?.getOrNull(hrIdx)
                    if (cell == null || cell is JsonNull) 0
                    else (cell as? JsonPrimitive)?.intOrNull ?: 0
                }
            }

            return HeartRateLensData(
                windowLabel = winLbl,
                totalSamples = totalTitik,
                calmestSummary = calmText,
                mostActiveSummary = activeText,
                medianBpmGrid = medGrid,
                sampleCountGrid = cntGrid
            )
        }

        val l30 = parseLens(block["lensa30Hari"] as? JsonObject, "30 hari lengkap terakhir")
        val lAll = parseLens(block["lensaSeluruhRiwayat"] as? JsonObject, "Seluruh riwayat rekaman")
        return HeartRateHeatmapMatrix(
            isLiveFromServer = l30 != null || lAll != null,
            scaleThresholdsBpm = thresholds,
            lens30Days = l30,
            lensAllHistory = lAll ?: l30
        )
    }

    private fun parseCloudLifeEvents(lifeObj: JsonObject?): List<JournalEventRecord> {
        if (lifeObj == null) return emptyList()
        val excludedSet = (lifeObj["tanggalDikecualikan"] as? JsonArray)
            ?.mapNotNull { it.jsonPrimitive.content }?.toSet().orEmpty()
        val evArr = lifeObj["events"] as? JsonArray ?: return emptyList()
        return evArr.mapIndexedNotNull { idx, el ->
            val o = el as? JsonObject ?: return@mapIndexedNotNull null
            val dt = o["tanggal"]?.jsonPrimitive?.content ?: o["date"]?.jsonPrimitive?.content ?: return@mapIndexedNotNull null
            val lbl = o["label"]?.jsonPrimitive?.content ?: o["tipe"]?.jsonPrimitive?.content ?: "Jurnal"
            val note = o["catatan"]?.jsonPrimitive?.content?.takeIf { it.isNotBlank() } ?: lbl
            val excl = (o["dikecualikan"]?.jsonPrimitive?.booleanOrNull == true) || (dt in excludedSet)
            JournalEventRecord(
                id = (idx + 1).toLong(),
                date = dt,
                category = lbl,
                note = note,
                excludeFromBaseline = excl,
                autoDetected = false
            )
        }
    }

    private fun parseCloudHealthRecords(hrElement: JsonElement?): List<LabMarkerRecord> {
        val arr: JsonArray = when (hrElement) {
            is JsonArray -> hrElement
            is JsonObject -> (hrElement["records"] as? JsonArray) ?: (hrElement["items"] as? JsonArray) ?: return emptyList()
            else -> return emptyList()
        }
        return arr.mapIndexedNotNull { idx, el ->
            val o = el as? JsonObject ?: return@mapIndexedNotNull null
            val dt = o["tanggal"]?.jsonPrimitive?.content ?: o["date"]?.jsonPrimitive?.content ?: return@mapIndexedNotNull null
            val param = o["parameter"]?.jsonPrimitive?.content ?: return@mapIndexedNotNull null
            val unit = o["satuan"]?.jsonPrimitive?.content.orEmpty()
            val valRaw = o["nilaiTeks"]?.jsonPrimitive?.content
                ?: o["nilaiAngka"]?.jsonPrimitive?.content
                ?: return@mapIndexedNotNull null
            val valTxt = if (unit.isNotBlank() && !valRaw.contains(unit)) "$valRaw $unit" else valRaw
            val ref = o["rujukanTeks"]?.jsonPrimitive?.content
                ?: o["kategori"]?.jsonPrimitive?.content
                ?: "Rekam MCU"
            val status = o["status"]?.jsonPrimitive?.content.orEmpty().lowercase()
            val tone = when (status) {
                "tinggi" -> SemanticTone.ALERT
                "perhatian", "rendah" -> SemanticTone.CONTEXT
                else -> SemanticTone.RECOVERY
            }
            LabMarkerRecord(
                id = (idx + 1).toLong(),
                date = dt,
                parameter = param,
                valueText = valTxt,
                referenceRange = ref,
                normalizedPct = 65,
                tone = tone
            )
        }
    }

    private fun parseRealMonthlyAggregates(payload: JsonObject, dailyList: List<DailyBiometricRow>): List<MonthlyMedianRow> {
        val topArr = payload["monthlyAggregates"] as? JsonArray
        val layerArr = payload["layers"]?.jsonObject?.get("monthlyAggregates") as? JsonArray
        val sourceArr = if (!topArr.isNullOrEmpty()) topArr else layerArr

        if (!sourceArr.isNullOrEmpty()) {
            return sourceArr.mapNotNull { el ->
                val o = el as? JsonObject ?: return@mapNotNull null
                val month = o["month"]?.jsonPrimitive?.content ?: return@mapNotNull null
                val days = o["daysWithData"]?.jsonPrimitive?.intOrNull
                    ?: o["daysValid"]?.jsonPrimitive?.intOrNull ?: 0
                val hrv = o["hrvMedian"]?.jsonPrimitive?.doubleOrNull?.roundToInt() ?: 0
                val rhr = o["rhrMedian"]?.jsonPrimitive?.doubleOrNull?.roundToInt() ?: 0
                val slpSecOrHr = o["sleepMedian"]?.jsonPrimitive?.doubleOrNull ?: 0.0
                val slpHr = if (slpSecOrHr > 40.0) ((slpSecOrHr / 3600.0) * 10.0).roundToInt() / 10.0 else slpSecOrHr
                val steps = o["stepsMedian"]?.jsonPrimitive?.doubleOrNull?.roundToInt() ?: 0
                MonthlyMedianRow(
                    monthLabel = month,
                    daysRecorded = days,
                    hrvMedianMs = hrv,
                    rhrMedianBpm = rhr,
                    sleepMedianHours = slpHr,
                    stepsMedian = steps,
                    deltaLabel = "$days hari data",
                    improved = true
                )
            }.sortedByDescending { it.monthLabel }
        }

        if (dailyList.isEmpty()) return emptyList()
        return dailyList.groupBy { it.date.take(7) }
            .entries
            .sortedByDescending { it.key }
            .map { (ym, rows) ->
                val validSleep = rows.filter { !it.offWristSleep && it.sleepHours >= 1.5 }
                MonthlyMedianRow(
                    monthLabel = ym,
                    daysRecorded = rows.size,
                    hrvMedianMs = rows.map { it.hrvMs }.average().roundToInt(),
                    rhrMedianBpm = rows.map { it.rhrBpm }.average().roundToInt(),
                    sleepMedianHours = if (validSleep.isNotEmpty()) ((validSleep.map { it.sleepHours }.average() * 10.0).roundToInt() / 10.0) else 0.0,
                    stepsMedian = rows.map { it.steps }.average().roundToInt(),
                    deltaLabel = "${rows.size} hari tercatat",
                    improved = true
                )
            }
    }

    private fun computeRealAllTimeRecords(
        days: List<DailyBiometricRow>,
        sessions: List<SportSessionRecord>
    ): List<AllTimeRecordItem> {
        if (days.isEmpty()) return emptyList()
        val out = mutableListOf<AllTimeRecordItem>()

        days.filter { it.hrvMs > 10.0 }.maxByOrNull { it.hrvMs }?.let {
            out.add(AllTimeRecordItem("HRV Malam Tertinggi", "${Fmt.dec0(it.hrvMs)} ms", it.date, SemanticTone.RECOVERY))
        }
        days.filter { it.rhrBpm > 30 }.minByOrNull { it.rhrBpm }?.let {
            out.add(AllTimeRecordItem("Detak Istirahat Terendah", "${it.rhrBpm} bpm", it.date, SemanticTone.RECOVERY))
        }
        days.filter { !it.offWristSleep && it.sleepScore > 0 }.maxByOrNull { it.sleepScore }?.let {
            out.add(AllTimeRecordItem("Skor Tidur Terbaik", "${it.sleepScore} / 100", it.date, SemanticTone.SLEEP))
        }
        days.filter { it.steps > 0 }.maxByOrNull { it.steps }?.let {
            out.add(AllTimeRecordItem("Langkah Harian Tertinggi", "${Fmt.intId(it.steps)} langkah", it.date, SemanticTone.SPORT))
        }
        days.filter { it.bodyBatteryWake > 0 }.maxByOrNull { it.bodyBatteryWake }?.let {
            out.add(AllTimeRecordItem("Body Battery Tertinggi", "${it.bodyBatteryWake} / 100", it.date, SemanticTone.RECOVERY))
        }
        sessions.maxByOrNull { it.trimp }?.let {
            out.add(AllTimeRecordItem("Beban Sesi Tertinggi", "TRIMP ${Fmt.dec0(it.trimp)}", "${it.title} (${it.date})", SemanticTone.SPORT))
        }
        return out
    }

    private fun parseHrZonesFromActivity(el: JsonElement?): List<SportZoneSlice> {
        val tones = listOf(SemanticTone.SLEEP, SemanticTone.RECOVERY, SemanticTone.SPORT, SemanticTone.CONTEXT, SemanticTone.ALERT)
        val labels = listOf("Z1", "Z2", "Z3", "Z4", "Z5")
        if (el is JsonArray && el.size >= 5) {
            return (0..4).map { idx ->
                val item = el[idx]
                val pct = when (item) {
                    is JsonPrimitive -> item.doubleOrNull?.roundToInt() ?: 0
                    is JsonObject -> (item["pct"]?.jsonPrimitive?.doubleOrNull
                        ?: item["percent"]?.jsonPrimitive?.doubleOrNull
                        ?: item["persen"]?.jsonPrimitive?.doubleOrNull)?.roundToInt() ?: 0
                    else -> 0
                }
                SportZoneSlice(labels[idx], pct.coerceAtLeast(0), tones[idx])
            }
        }
        if (el is JsonObject) {
            return listOf("z1", "z2", "z3", "z4", "z5").mapIndexed { idx, key ->
                val v = el[key]
                val pct = when (v) {
                    is JsonPrimitive -> v.doubleOrNull?.roundToInt() ?: 0
                    is JsonObject -> (v["pct"]?.jsonPrimitive?.doubleOrNull
                        ?: v["percent"]?.jsonPrimitive?.doubleOrNull)?.roundToInt() ?: 0
                    else -> 0
                }
                SportZoneSlice(labels[idx], pct.coerceAtLeast(0), tones[idx])
            }
        }
        return emptyList()
    }

    suspend fun fetchPurwokertoWeather(current: LiveWeatherTelemetry): LiveWeatherTelemetry = withContext(Dispatchers.IO) {
        val url = "https://api.open-meteo.com/v1/forecast?latitude=-7.4244&longitude=109.2302&current=temperature_2m,relative_humidity_2m,apparent_temperature,precipitation,weather_code,wind_speed_10m,uv_index,is_day&timezone=Asia%2FJakarta"
        runCatching {
            val req = Request.Builder().url(url).get().build()
            httpClient.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return@withContext current
                val root = json.parseToJsonElement(resp.body?.string().orEmpty()).jsonObject
                val cur = root["current"]?.jsonObject ?: return@withContext current
                val temp = cur["temperature_2m"]?.jsonPrimitive?.doubleOrNull ?: current.tempC
                val rh = cur["relative_humidity_2m"]?.jsonPrimitive?.intOrNull ?: current.humidityPct
                val feels = cur["apparent_temperature"]?.jsonPrimitive?.doubleOrNull ?: (temp + 3.2)
                val wind = cur["wind_speed_10m"]?.jsonPrimitive?.doubleOrNull ?: current.windKmh
                val precip = cur["precipitation"]?.jsonPrimitive?.doubleOrNull ?: 0.0
                val uv = cur["uv_index"]?.jsonPrimitive?.doubleOrNull ?: 0.5
                val code = cur["weather_code"]?.jsonPrimitive?.intOrNull ?: 2
                val isDay = (cur["is_day"]?.jsonPrimitive?.intOrNull ?: 1) == 1

                val isRaining = precip >= 0.15 || code in 51..99
                val condition = when {
                    isRaining -> WeatherCondition.HUJAN_TROPIS
                    !isDay -> WeatherCondition.MALAM_SEJUK
                    temp >= 30.2 || feels >= 34.5 -> WeatherCondition.PANAS_TERIK
                    else -> WeatherCondition.CERAH_BERAWAN
                }
                val label = when {
                    code in 95..99 -> "Hujan Petir Tropis"
                    code in 61..82 -> "Hujan Sedang"
                    code in 51..57 -> "Gerimis Lembap"
                    !isDay -> "Malam Purwokerto"
                    temp >= 30.2 -> "Panas Tropis"
                    else -> "Cerah Berawan"
                }

                val driftBpm = AndroidPassiveSensors.computeHeatHrCorrectionBpm(temp, rh)
                val heatExcess = max(0.0, feels - 24.0)
                val paceSlowdownSec = (heatExcess * 1.15).roundToInt().coerceIn(0, 25)
                val hydrationMl = (500 + (heatExcess * 28.0).roundToInt() + (if (rh > 80) 60 else 0))
                    .coerceIn(500, 1000)

                val courtStatus = when {
                    isRaining -> "Aspal & Lapangan Luar Basah"
                    feels >= 33.5 -> "Beban Termal Tinggi (Heat Index ${Fmt.dec1(feels)}°C)"
                    !isDay && temp <= 26.0 -> "Kondisi Ideal Lari & Tenis Malam"
                    else -> "Kondisi Aman Latihan Luar Ruang"
                }

                val sportAdvice = when {
                    isRaining ->
                        "Gerimis/hujan live (${Fmt.dec1(precip)} mm, RH $rh%): lapangan tenis terbuka licin — utamakan lapangan indoor atau treadmill Z2; bila tetap lari luar, longgarkan pace +$paceSlowdownSec dtk/km."
                    feels >= 32.5 ->
                        "Terasa ${Fmt.dec1(feels)}°C (RH $rh%): detak jantung naik sekitar ${kotlin.math.abs(driftBpm)} bpm pada pace yang sama. Longgarkan target pace lari Z2 +$paceSlowdownSec dtk/km & minum ~$hydrationMl ml/jam + elektrolit."
                    else ->
                        "Cuaca nyaman (terasa ${Fmt.dec1(feels)}°C, angin ${Fmt.dec1(wind)} km/j): koreksi pace minimal (+$paceSlowdownSec dtk/km) dengan target hidrasi ~$hydrationMl ml/jam untuk lari atau tenis."
                }

                current.copy(
                    isLiveApiVerified = true,
                    condition = condition,
                    conditionLabel = label,
                    tempC = (temp * 10.0).roundToInt() / 10.0,
                    feelsLikeHeatIndexC = (feels * 10.0).roundToInt() / 10.0,
                    humidityPct = rh,
                    precipMm = (precip * 10.0).roundToInt() / 10.0,
                    windKmh = (wind * 10.0).roundToInt() / 10.0,
                    uvIndex = (uv * 10.0).roundToInt() / 10.0,
                    hrDriftCorrectionBpm = driftBpm,
                    paceAdjustmentSecPerKm = paceSlowdownSec,
                    hydrationMlPerHour = hydrationMl,
                    courtAndRoadStatus = courtStatus,
                    sportImpactHeadline = sportAdvice,
                    updatedAtWib = nowWibHHmm()
                )
            }
        }.getOrDefault(current)
    }

    suspend fun probeEcosystemMonitoring(
        current: EcosystemMonitoringSnapshot,
        wssConnected: Boolean,
        wssRttMs: Long,
        wssRttHistory: List<Long>
    ): EcosystemMonitoringSnapshot = withContext(Dispatchers.IO) {
        coroutineScope {
            val (nextCronWib, nextCronCd) = computeNextWibCronCountdown()
            val issues = mutableListOf<String>()

            if (vault.biolabSyncToken.isEmpty() && vault.deviceHmacSecret.isEmpty()) {
                issues.add("Token otentikasi belum diisi: masukkan BIOLAB_SYNC_TOKEN di Setelan -> API Keys & Token untuk membuka sinkronisasi Garmin & AI Cloud.")
            }

            val nexusJob = async {
                if (!vault.hasAuthCredentials()) return@async Triple(false, 0L, "SIN" to "NO_TOKEN")
                val t0 = System.currentTimeMillis()
                runCatching {
                    val req = attachAuthHeaders(Request.Builder().url("${vault.nexusBaseUrl}/v1/vault-admin").get()).build()
                    httpClient.newCall(req).execute().use { resp ->
                        val rtt = (System.currentTimeMillis() - t0).coerceAtLeast(1L)
                        val cfRay = resp.header("cf-ray").orEmpty()
                        val colo = cfRay.substringAfterLast("-", "").ifEmpty { "SIN" }
                        val body = resp.body?.string().orEmpty()
                        Triple(resp.isSuccessful, rtt, colo to (if (resp.isSuccessful) body else "HTTP_${resp.code}"))
                    }
                }.getOrElse { e -> Triple(false, 0L, "SIN" to "ERR:${e.message}") }
            }

            val biolabJob = async {
                val t0 = System.currentTimeMillis()
                runCatching {
                    val req = Request.Builder().url("${vault.biolabWebUrl}/api/health").get().build()
                    httpClient.newCall(req).execute().use { resp ->
                        val rtt = (System.currentTimeMillis() - t0).coerceAtLeast(1L)
                        Triple(resp.isSuccessful, rtt, resp.body?.string().orEmpty())
                    }
                }.getOrElse { Triple(false, 0L, "") }
            }

            val cronJob = async {
                val t0 = System.currentTimeMillis()
                runCatching {
                    val req = Request.Builder().url("${vault.cronWorkerUrl}/health").get().build()
                    httpClient.newCall(req).execute().use { resp ->
                        val rtt = (System.currentTimeMillis() - t0).coerceAtLeast(1L)
                        Triple(resp.isSuccessful, rtt, resp.body?.string().orEmpty())
                    }
                }.getOrElse { Triple(false, 0L, "") }
            }

            val supaPingJob = async {
                val t0 = System.currentTimeMillis()
                runCatching {
                    val req = Request.Builder().url("${vault.supabaseProjectUrl}/rest/v1/").head().build()
                    httpClient.newCall(req).execute().use { resp ->
                        val rtt = (System.currentTimeMillis() - t0).coerceAtLeast(1L)
                        (resp.code in 200..499) to rtt
                    }
                }.getOrElse { false to 0L }
            }

            val (nexusOk, nexusRtt, coloAndVaultBody) = nexusJob.await()
            val (colo, vaultRaw) = coloAndVaultBody
            val (biolabOk, biolabRtt, biolabHealthRaw) = biolabJob.await()
            val (cronOk, cronRtt, cronHealthRaw) = cronJob.await()
            val (supaReachable, supaRtt) = supaPingJob.await()

            if (vault.hasAuthCredentials() && !nexusOk && vaultRaw.startsWith("HTTP_401")) {
                issues.add("Endpoint /v1/vault-admin menolak kredensial (HTTP 401): isi DEVICE_HMAC_SECRET jika ingin membuka konsol admin provider_vault Nexus.")
            }
            if (!biolabOk) {
                issues.add("Endpoint gayuh-biolab.pages.dev/api/health tidak terjangkau — periksa koneksi internet.")
            }

            var parsedProviders = current.providerQuotas
            var parsedModels = current.frontierModels
            var parsedLedger = current.turnLedger
            var kvSynced = current.cloudflare.kvBiolabSynced
            var kvDate = current.cloudflare.kvLastMetricDate
            var dnaVer = current.supabase.dnaVersion
            var habitsCnt = current.supabase.habitsCount
            var entitiesCnt = current.supabase.entitiesCount
            var bioRecentCnt = current.supabase.biolabRowsRecent

            if (nexusOk && vaultRaw.isNotEmpty() && !vaultRaw.startsWith("HTTP_")) {
                runCatching {
                    val root = json.parseToJsonElement(vaultRaw).jsonObject
                    val provArr = root["providers"] as? JsonArray
                    if (!provArr.isNullOrEmpty()) {
                        parsedProviders = provArr.map { el ->
                            val o = el.jsonObject
                            ProviderTokenQuota(
                                provider = o["provider"]?.jsonPrimitive?.content ?: "unknown",
                                tier = o["detected_tier"]?.jsonPrimitive?.content ?: "PRO_SCALE",
                                tpmLimit = o["tpm_limit"]?.jsonPrimitive?.intOrNull ?: 0,
                                remainingTokens = o["remaining_tokens"]?.jsonPrimitive?.intOrNull ?: 0,
                                hasEncryptedKey = o["has_encrypted_key"]?.jsonPrimitive?.booleanOrNull ?: false,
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
                                modelId = o["model_id"]?.jsonPrimitive?.content ?: "claude-haiku-5-5",
                                provider = o["provider"]?.jsonPrimitive?.content ?: "gemini",
                                tier = o["min_tier"]?.jsonPrimitive?.content ?: "PRO_SCALE",
                                personalElo = o["personal_elo"]?.jsonPrimitive?.intOrNull ?: 1500,
                                reasoningScore = o["global_reasoning_score"]?.jsonPrimitive?.intOrNull ?: 90,
                                speedScore = o["global_speed_score"]?.jsonPrimitive?.intOrNull ?: 90,
                                sEff = ((o["s_eff"]?.jsonPrimitive?.doubleOrNull ?: 82.0) * 10.0).roundToInt() / 10.0,
                                isActive = o["is_active"]?.jsonPrimitive?.booleanOrNull ?: true,
                                hasEncryptedKey = o["provider_has_key"]?.jsonPrimitive?.booleanOrNull ?: false
                            )
                        }
                    }

                    val ledArr = root["system_audit_ledger"] as? JsonArray
                    if (!ledArr.isNullOrEmpty()) {
                        val remoteEntries = ledArr.take(10).mapIndexed { idx, el ->
                            val o = el.jsonObject
                            val summary = o["summary"]?.jsonPrimitive?.content ?: "Audit event"
                            val lead = o["lead_model"]?.jsonPrimitive?.content?.takeIf { it != "null" && it.isNotBlank() } ?: "system"
                            val critic = o["critic_model"]?.jsonPrimitive?.content?.takeIf { it != "null" && it.isNotBlank() } ?: "—"
                            val lat = o["latency_ms"]?.jsonPrimitive?.longOrNull ?: 0L
                            val createdIso = o["created_at"]?.jsonPrimitive?.content.orEmpty()
                            val shortTime = convertUtcIsoToWibShort(createdIso)
                            TurnTokenLedgerEntry(
                                id = o["id"]?.jsonPrimitive?.content ?: "rem_$idx",
                                timestampWib = shortTime,
                                traceId = o["trace_id"]?.jsonPrimitive?.content ?: "trace_$idx",
                                leadModel = lead,
                                criticModel = critic,
                                promptTokens = 0,
                                completionTokens = 0,
                                totalTokens = 0,
                                tokensPerSec = 0.0,
                                latencyMs = lat,
                                status = o["event_status"]?.jsonPrimitive?.content ?: "OK",
                                verified = o["resolved"]?.jsonPrimitive?.booleanOrNull ?: true,
                                summary = summary
                            )
                        }
                        val localOnly = current.turnLedger.filter { it.id.startsWith("local_") }
                        val localTimes = localOnly.map { it.timestampWib }.toSet()
                        val dedupRemote = remoteEntries.filter { it.timestampWib !in localTimes }
                        parsedLedger = (localOnly + dedupRemote).take(12)
                    }

                    val kvObj = root["biolab_kv_state"] as? JsonObject
                    if (kvObj != null) {
                        kvSynced = true
                        kvDate = kvObj["metric_date"]?.jsonPrimitive?.content ?: kvDate
                    }
                    dnaVer = root["core_dna"]?.jsonObject?.get("version")?.jsonPrimitive?.intOrNull ?: dnaVer
                    habitsCnt = (root["habits"] as? JsonArray)?.size ?: habitsCnt
                    entitiesCnt = (root["vault_items"] as? JsonArray)?.size
                        ?: (root["entities"] as? JsonArray)?.size ?: entitiesCnt
                    bioRecentCnt = (root["biolab_recent"] as? JsonArray)?.size ?: bioRecentCnt
                }
            }

            var manifestPresent = current.cloudflare.r2ManifestPresent
            var manifestBytes = current.cloudflare.r2ManifestBytes
            if (biolabOk && biolabHealthRaw.isNotEmpty()) {
                runCatching {
                    val h = json.parseToJsonElement(biolabHealthRaw).jsonObject
                    manifestPresent = h["manifest_present"]?.jsonPrimitive?.booleanOrNull ?: false
                    manifestBytes = h["manifest_bytes"]?.jsonPrimitive?.longOrNull ?: manifestBytes
                }
            }

            var cronDispatchReady = current.cloudflare.cronDispatchReady
            if (cronOk && cronHealthRaw.isNotEmpty()) {
                runCatching {
                    val c = json.parseToJsonElement(cronHealthRaw).jsonObject
                    cronDispatchReady = c["biolab_dispatch_ready"]?.jsonPrimitive?.booleanOrNull ?: false
                }
            }

            val checkedWib = nowWibHHmm()
            current.copy(
                isProbing = false,
                lastProbeWib = checkedWib,
                total24hPromptTokens = vault.total24hPromptTokens,
                total24hCachedTokens = vault.total24hCachedTokens,
                total24hCompletionTokens = vault.total24hCompletionTokens,
                cumulativeCostUsd = vault.totalCumulativeCostUsdMicros / 1_000_000.0,
                diagnosticIssues = issues,
                activeRoster = current.activeRoster.copy(
                    leadModel = if (AiTextCleaner.isRetiredOrLockedModel(current.activeRoster.leadModel)) vault.preferredModelId else current.activeRoster.leadModel,
                    criticModel = if (AiTextCleaner.isRetiredOrLockedModel(current.activeRoster.criticModel)) "gpt-6-luna" else current.activeRoster.criticModel,
                    scoutModel = if (AiTextCleaner.isRetiredOrLockedModel(current.activeRoster.scoutModel)) "gemini-3.5-flash-lite" else current.activeRoster.scoutModel
                ),
                frontierModels = parsedModels,
                providerQuotas = parsedProviders,
                turnLedger = parsedLedger,
                supabase = current.supabase.copy(
                    reachable = supaReachable,
                    vaultUnlocked = nexusOk,
                    rttMs = supaRtt,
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
                    nexusRttMs = nexusRtt,
                    wssConnected = wssConnected,
                    wssRttMs = wssRttMs,
                    wssRttHistory = wssRttHistory,
                    kvBiolabSynced = kvSynced,
                    kvLastMetricDate = kvDate,
                    biolabPagesReachable = biolabOk,
                    biolabRttMs = biolabRtt,
                    r2ManifestPresent = manifestPresent,
                    r2ManifestBytes = manifestBytes,
                    latestSyncId = vault.lastKnownSyncId,
                    cronWorkerReachable = cronOk,
                    cronRttMs = cronRtt,
                    cronDispatchReady = cronDispatchReady,
                    nextCronScheduleWib = nextCronWib,
                    nextCronCountdownText = nextCronCd
                )
            )
        }
    }
}
