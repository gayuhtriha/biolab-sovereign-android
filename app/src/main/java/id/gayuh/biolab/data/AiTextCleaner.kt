package id.gayuh.biolab.data

import kotlin.math.ceil
import kotlin.math.max
import kotlin.math.roundToInt

data class V12ModelCostSpec(
    val modelId: String,
    val friendlyName: String,
    val tierBadge: String,
    val specialtyNote: String,
    val inputUsdPerM: Double,
    val cachedUsdPerM: Double,
    val outputUsdPerM: Double,
    val isFreeTier: Boolean,
    val rateDisplayId: String,
    val tenDollarRunwayLabel: String
)

/**
 * Bulletproof AI Stream & TTS Sanitizer + Official Tri-Core Nexus v1.5.0 Token & Cache Cost Calculator (`v1.8.0`):
 * - Supports `"auto"` (Smart Router 5-Tier), `"council"` (Sidang 3-Cortex), and all 5 specialist models.
 * - Holds back partial `<deep_layers`, `<memory_extract`, `vault_ops`, and `logger {` tails during streaming.
 */
object AiTextCleaner {

    val V12_SPECIALIST_MODELS: List<V12ModelCostSpec> = listOf(
        V12ModelCostSpec(
            modelId = "claude-haiku-5-5",
            friendlyName = "Claude Haiku 5.5",
            tierBadge = "Tier 1A · Suara & Harian",
            specialtyNote = "Spesialis empati bahasa Indonesia natural & voice cepat (effort: low)",
            inputUsdPerM = 0.10,
            cachedUsdPerM = 0.01,
            outputUsdPerM = 0.50,
            isFreeTier = false,
            rateDisplayId = "In $0,10 · Cache $0,01 · Out $0,50 /1M",
            tenDollarRunwayLabel = "~63.690 chat / saldo $10"
        ),
        V12ModelCostSpec(
            modelId = "gpt-6-luna",
            friendlyName = "GPT-6 Luna",
            tierBadge = "Tier 1B · Angka & JSON",
            specialtyNote = "Spesialis kuantitatif HRV/TRIMP, finansial & ekstraksi presisi (effort: none)",
            inputUsdPerM = 0.10,
            cachedUsdPerM = 0.01,
            outputUsdPerM = 0.50,
            isFreeTier = false,
            rateDisplayId = "In $0,10 · Cache $0,01 · Out $0,50 /1M",
            tenDollarRunwayLabel = "~63.690 chat / saldo $10"
        ),
        V12ModelCostSpec(
            modelId = "gemini-3.5-flash-lite",
            friendlyName = "Gemini 3.5 Flash-Lite",
            tierBadge = "Tier 0 · Gratis Umum",
            specialtyNote = "Grounding fakta publik, cuaca & pengetahuan umum non-sensitif (Free Tier)",
            inputUsdPerM = 0.00,
            cachedUsdPerM = 0.00,
            outputUsdPerM = 0.00,
            isFreeTier = true,
            rateDisplayId = "Rp 0 Gratis (Free Tier) · Paid $0,30/$2,50",
            tenDollarRunwayLabel = "Gratis (0 potong saldo)"
        ),
        V12ModelCostSpec(
            modelId = "claude-sonnet-5-5",
            friendlyName = "Claude Sonnet 5.5",
            tierBadge = "Tier 2A · Analisis Klinis",
            specialtyNote = "Sintesis mendalam korelasi tidur, pemulihan & hasil MCU multi-minggu",
            inputUsdPerM = 2.00,
            cachedUsdPerM = 0.10,
            outputUsdPerM = 10.00,
            isFreeTier = false,
            rateDisplayId = "In $2,00 · Cache $0,10 · Out $10,00 /1M",
            tenDollarRunwayLabel = "~3.310 analisis / saldo $10"
        ),
        V12ModelCostSpec(
            modelId = "gpt-6.2-sol",
            friendlyName = "GPT-6.2 Sol",
            tierBadge = "Tier 2B · Riset & Sains",
            specialtyNote = "Audit kuantitatif tingkat lanjut, korelasi longitudinal & kode kompleks",
            inputUsdPerM = 2.00,
            cachedUsdPerM = 0.10,
            outputUsdPerM = 10.00,
            isFreeTier = false,
            rateDisplayId = "In $2,00 · Cache $0,10 · Out $10,00 /1M",
            tenDollarRunwayLabel = "~3.310 analisis / saldo $10"
        )
    )

    private val deepTagBlockRegex = Regex("""(?is)<(?:deep_layers|memory_extract|vault_ops)\b[^>]*>.*?(?:</(?:deep_layers|memory_extract|vault_ops)>|$)""")
    private val loggerStartRegex = Regex("""(?i)(?:```(?:json|[a-z]*)?\s*)?\blogger\s*[:\-]?\s*\{[\s\S]*$""")
    private val rawJsonObjectTailRegex = Regex(
        """(?i)(?:\n|\s*)\{\s*["'](?:event|description|timestamp|data|hrv|rhr|readiness|metric_date|trace_id|memory_ops|vault_ops)["']\s*:[\s\S]*$"""
    )
    private val fencedBlockTailRegex = Regex("""(?i)```(?:json|deep_layers|memory_op|vault_ops|logger)?\s*\{[\s\S]*$""")
    private val trailingDataSectionRegex = Regex(
        """(?im)\n+(?:#{1,4}\s*|\*\*)?(?:data lengkap|ringkasan data|data terkait|data biometrik|metrik saat ini|snapshot data|log sistem|catatan logger|ringkasan angka)\b[\s\S]*$"""
    )
    private val traceBracketRegex = Regex("""\[Trace:\s*[^\]]+\]""", RegexOption.IGNORE_CASE)
    private val outOfLibraryRegex = Regex("""\*?\(\s*Di\s+luar\s+pustaka\s+proyek\.?\s*\)\*?""", RegexOption.IGNORE_CASE)
    private val stiffIntroRegex = Regex(
        """(?i)^(?:halo!?\s*)?saya adalah 3-cortex,?\s*asisten kesehatan pribadi (?:anda|kamu),?\s*(?:gayuh)?\.?\s*(?:saya diintegrasikan dengan[^\n.]*\.\s*)?"""
    )

    private val splitTelemetryFragmentRegex = Regex(
        """(?i)(?:\blogger\s*[:\-]?\s*\{|<(?:deep_layers|memory_extract|vault_ops)|["'](?:event|description|timestamp|readiness)["']\s*:|["']data["']\s*:\s*\{|\d{3}Z["']\s*,|\+\d{2}:\d{2}["']\s*,|["']hrv["']\s*:\s*\d)"""
    )

    private val boldRegex = Regex("""\*\*(.*?)\*\*""")
    private val singleStarRegex = Regex("""(?<!\*)\*(?!\*)(.*?)(?<!\*)\*(?!\*)""")
    private val headingRegex = Regex("""(?m)^\s*#{1,4}\s*""")
    private val backtickRegex = Regex("""`([^`]*)`""")

    fun containsLoggerOrTelemetryJson(fragment: String): Boolean {
        val t = fragment.trim()
        if (t.isEmpty()) return false
        if (t.startsWith("{") || t.endsWith("}}") || t.contains("{\"") || t.contains("{'")) return true
        return splitTelemetryFragmentRegex.containsMatchIn(t)
    }

    fun stripLoggerAndArtifacts(raw: String): Pair<String, String?> {
        if (raw.isBlank()) return "" to null

        var detectedEvent: String? = null
        val eventMatch = Regex("""(?i)\blogger\s*[:\-]?\s*\{[^}]*["']event["']\s*:\s*["']([^"']+)["']""").find(raw)
        if (eventMatch != null) {
            detectedEvent = eventMatch.groupValues.getOrNull(1)?.trim()
        }

        var cleaned = raw
            .replace(deepTagBlockRegex, "")
            .replace(outOfLibraryRegex, "")
            .replace(fencedBlockTailRegex, "")
            .replace(loggerStartRegex, "")
            .replace(rawJsonObjectTailRegex, "")
            .replace(trailingDataSectionRegex, "")
            .replace(traceBracketRegex, "")
            .replace(Regex("""(?i)(?:\n|\s+)logger\s*[:\-]?\s*$"""), "")
            .replace(Regex("""(?i)<(?:deep_layers|memory_extract|vault_ops)?$"""), "")
            .replace(Regex("""(?i)```\s*(?:json)?\s*$"""), "")
            .trim()

        val leakIdx = splitTelemetryFragmentRegex.find(cleaned)?.range?.first
        if (leakIdx != null && leakIdx >= 0) {
            cleaned = cleaned.substring(0, leakIdx).trim()
        }

        cleaned = humanizeDisplayIndonesian(cleaned.replace(stiffIntroRegex, "").trim())
        return cleaned to detectedEvent
    }

    fun humanizeDisplayIndonesian(text: String): String {
        if (text.isBlank()) return ""
        if (text.contains("```")) return text
        return text
            .replace(Regex("\\[\\[([^\\]|#\\n]+)(?:\\|([^\\]\\n]+))?]]")) { mr ->
                val alias = mr.groupValues.getOrNull(2)?.trim().orEmpty()
                if (alias.isNotEmpty()) alias else mr.groupValues[1].trim()
            }
            .replace(Regex("(?i)^(?:Tentu(?: saja)?!?\\s*|Baik,?\\s*|Pertanyaan (?:yang )?(?:bagus|menarik)[!.]?\\s*)?(?:Mari kita (?:bedah|bahas|analisis)[^.\\n]*\\.\\s*|Penting untuk dicatat bahwa\\s+|Perlu diketahui bahwa\\s+)"), "")
            .replace(Regex("(?i)\\bkeseimbangan\\s+segar-lelah(?:mu)?\\b"), "kondisi pemulihan (TSB)")
            .replace(Regex("(?i)\\bpilihan\\s+yang\\s+didukung\\s+bukti\\b"), "langkah yang paling masuk akal")
            .replace(Regex("(?i)Ini\\s+bukan\\s+tentang\\s+kamu;\\s*ini\\s+efek\\s+malam\\s+yang\\s+buruk\\s+pada\\s+hampir\\s+semua\\s+orang\\.?"), "")
            .replace(Regex("(?i)\\bjendela\\s+(?:fokus\\s+)?emas\\b"), "waktu pagi")
            .replace(Regex("(?i)\\bketajaman\\s+korteks(?:\\s+pagi)?\\b"), "fokus pagi")
            .replace(Regex("(?i)\\bPenting\\s+untuk\\s+dicatat\\s+bahwa\\s+"), "")
            .replace(Regex("(?i)\\bHal\\s+ini\\s+menunjukkan\\s+bahwa\\s+"), "Artinya, ")
            .replace(Regex("\\bAnda\\b"), "kamu")
            .replace(Regex("(?i)\\bsaya\\s+(catat|simpan|rangkum|cek|bantu|sarankan)\\b"), "aku $1")
            .replace(" -> ", " → ")
            .replace(" -- ", " — ")
            .replace(Regex("[ \\t]{2,}"), " ")
            .trim()
    }

    fun tidyUiCardText(raw: String): String {
        if (raw.isBlank()) return ""
        return humanizeDisplayIndonesian(raw)
            .replace(Regex("(?i)^(?:\\[PINNED]\\s*|\\[topik:[^\\]]+]\\s*|\\[v\\d+]\\s*)+"), "")
            .replace(Regex("\\[([^\\]]+)]\\([^)]+\\)"), "$1")
            .replace("**", "")
            .replace("__", "")
            .replace("`", "")
            .replace(Regex("[ \\t]{2,}"), " ")
            .replace(Regex("\\n{3,}"), "\n\n")
            .trim()
    }

    private fun fmtClockSpoken(hStr: String, mStr: String): String {
        val h = hStr.toIntOrNull() ?: return "$hStr:$mStr"
        val m = mStr.toIntOrNull() ?: return "$hStr:$mStr"
        return if (m == 0) "jam $h" else "jam $h lewat $m"
    }

    fun toNaturalSpokenIndonesian(raw: String): String {
        val (noLogger, _) = stripLoggerAndArtifacts(raw)
        if (noLogger.isBlank() || containsLoggerOrTelemetryJson(noLogger)) return ""
        return cleanMarkdownForSpeech(noLogger)
    }

    private fun cleanMarkdownForSpeech(text: String): String {
        val t = humanizeDisplayIndonesian(text.trim())
        if (t.startsWith("{") || t.startsWith("}") || t.count { it == '{' || it == '}' } >= 2) return ""
        var s = t
            .replace(headingRegex, "")
            .replace(boldRegex, "$1")
            .replace(singleStarRegex, "$1")
            .replace(backtickRegex, "$1")
            .replace(Regex("(?m)^\\s*[-•]\\s+"), "")
        s = Regex("\\b(\\d{1,2})[:.](\\d{2})\\s*(?:→|->|–|—|-|s/d|sampai)\\s*(\\d{1,2})[:.](\\d{2})(?:\\s*WIB)?\\b", RegexOption.IGNORE_CASE)
            .replace(s) { mr -> "${fmtClockSpoken(mr.groupValues[1], mr.groupValues[2])} sampai ${fmtClockSpoken(mr.groupValues[3], mr.groupValues[4])} WIB" }
        s = Regex("\\b(\\d{1,2})[:.](\\d{2})\\s*WIB\\b", RegexOption.IGNORE_CASE)
            .replace(s) { mr -> "${fmtClockSpoken(mr.groupValues[1], mr.groupValues[2])} WIB" }
        return s
            .replace(Regex("\\b(\\d{1,3})\\s*/\\s*100\\b"), "$1 dari 100")
            .replace(Regex("±\\s*(\\d+)"), "kurang lebih $1")
            .replace(Regex("(\\d+)\\s*%"), "$1 persen")
            .replace(Regex("\\b(\\d+),(\\d+)\\b"), "$1 koma $2")
            .replace(Regex("(?i)\\bSpO2\\b"), "saturasi oksigen")
            .replace(Regex("(?i)\\bVO2\\s*Max\\b"), "V O 2 maks")
            .replace(Regex("(?i)\\b(\\d+(?:\\s+koma\\s+\\d+)?)\\s*mnt\\b"), "$1 menit")
            .replace(Regex("(?i)\\b(\\d+(?:\\s+koma\\s+\\d+)?)\\s*dtk\\b"), "$1 detik")
            .replace(Regex("(?i)\\b(\\d+(?:\\s+koma\\s+\\d+)?)\\s*ms\\b"), "$1 milidetik")
            .replace(Regex("(?i)\\b(\\d+(?:\\s+koma\\s+\\d+)?)\\s*bpm\\b"), "$1 detak per menit")
            .replace(Regex("(?i)\\bkm/j\\b"), "kilometer per jam")
            .replace(Regex("(?i)\\bs/d\\b"), "sampai")
            .replace(Regex("(?i)\\bdll\\.?\\b"), "dan lain-lain")
            .replace(Regex("\\s+"), " ")
            .trim()
    }

    fun estimateHonestTokens(text: String): Int {
        val clean = text.trim()
        if (clean.isEmpty()) return 0
        return max(1, ceil(clean.length / 4.0).toInt())
    }

    fun isRetiredOrLockedModel(modelId: String): Boolean {
        val m = modelId.lowercase().trim()
        if (m.isEmpty() || m == "auto" || m == "council") return false
        return m.startsWith("gemini-2.5") ||
            m.startsWith("gemini-2.0") ||
            m.startsWith("gemini-1.5") ||
            m.contains("claude-sonnet-4") ||
            m.contains("claude-3-") ||
            m.startsWith("gpt-4") ||
            m.contains("opus-5-5") ||
            m.contains("fable-5-2") ||
            m.contains("gpt-6.2-astra")
    }

    fun isPhantomInvalidModel(modelId: String): Boolean = isRetiredOrLockedModel(modelId)

    fun normalizeToV12Model(modelId: String): String {
        val m = modelId.lowercase().trim()
        return when {
            m == "auto" || m == "council" ||
                m == "claude-haiku-5-5" || m == "gpt-6-luna" || m == "gemini-3.5-flash-lite" ||
                m == "claude-sonnet-5-5" || m == "gpt-6.2-sol" -> m
            m.contains("haiku") -> "claude-haiku-5-5"
            m.contains("luna") || m.startsWith("gpt-4.1-mini") || m.startsWith("gpt-4o-mini") -> "gpt-6-luna"
            m.contains("sonnet") -> "claude-sonnet-5-5"
            m.contains("6.2-sol") || m.startsWith("gpt-4.1") || m.startsWith("gpt-4o") -> "gpt-6.2-sol"
            m.contains("gemini-3.5") || m.startsWith("gemini-2.5-flash") -> "gemini-3.5-flash-lite"
            m.startsWith("gemini-2.5-pro") -> "claude-sonnet-5-5"
            isRetiredOrLockedModel(m) -> "claude-haiku-5-5"
            else -> "auto"
        }
    }

    fun friendlyModelName(modelId: String): String {
        val m = modelId.lowercase().trim()
        return when {
            m == "auto" -> "Otomatis · 3-Cortex"
            m == "council" -> "Sidang 3-Cortex"
            m.contains("claude-haiku-5-5") && m.contains("gpt-6-luna") -> "Micro-Council (Haiku + Luna)"
            m.contains("claude-haiku-5-5") -> "Claude Haiku 5.5"
            m.contains("gpt-6-luna") -> "GPT-6 Luna"
            m.contains("gemini-3.5-flash-lite") -> "Gemini 3.5 Flash-Lite"
            m.contains("claude-sonnet-5-5") -> "Claude Sonnet 5.5"
            m.contains("gpt-6.2-sol") -> "GPT-6.2 Sol"
            m.contains("gemini-3.8-flash") -> "Gemini 3.8 Flash"
            m.contains("llama-3.3-70b") || m.startsWith("@cf/") -> "Llama 3.3 70B (Edge Free)"
            m.contains("opus-5-5") -> "Claude Opus 5.5 (Tier-3 Locked)"
            m.contains("fable-5-2") -> "Claude Fable 5.2 (Tier-3 Locked)"
            m.contains("gpt-6.2-astra") -> "GPT-6.2 Astra (Tier-3 Locked)"
            m.startsWith("gemini-2.5") -> "$modelId (Retired Dec 2026)"
            m.contains("claude-sonnet-4") -> "Claude Sonnet 4 (Legacy)"
            m.startsWith("gpt-4") -> "$modelId (Legacy)"
            else -> modelId.substringAfterLast('/').ifBlank { "3-Cortex Smart" }
        }
    }

    fun providerOfModel(modelId: String): String {
        val m = modelId.lowercase()
        return when {
            m == "auto" || m == "council" -> "nexus_smart"
            m.contains("claude") -> "claude"
            m.contains("gpt-") || m.contains("o1") || m.contains("o3") || m.contains("o4") -> "openai"
            m.contains("gemini") -> "gemini"
            m.contains("@cf/") || m.contains("llama") -> "cloudflare_free"
            else -> "other"
        }
    }

    fun formatMemoryBadge(saved: Boolean, ops: List<String> = emptyList()): String? {
        if (!saved) return null
        val first = ops.firstOrNull().orEmpty()
        val vMatch = Regex(""":v(\d+)""").find(first)
        val ver = vMatch?.groupValues?.getOrNull(1)
        return if (ver != null) "Tersimpan di Memori Global · v$ver" else "Tersimpan di Memori Global"
    }

    fun computeModelCostUsd(
        modelId: String,
        promptTokens: Int,
        completionTokens: Int,
        cachedPromptTokens: Int = 0
    ): Double {
        val m = modelId.lowercase()
        val safeTotalPrompt = promptTokens.coerceAtLeast(0)
        val safeCached = cachedPromptTokens.coerceIn(0, safeTotalPrompt)
        val safeUncached = (safeTotalPrompt - safeCached).coerceAtLeast(0)
        val safeOut = completionTokens.coerceAtLeast(0)

        val (inPerM, cachedPerM, outPerM) = when {
            m.contains("@cf/") || m.contains("llama") -> Triple(0.0, 0.0, 0.0)
            m.contains("gemini-3.5-flash-lite") -> Triple(0.0, 0.0, 0.0)
            m.contains("claude-haiku-5-5") -> Triple(0.10, 0.01, 0.50)
            m.contains("gpt-6-luna") -> Triple(0.10, 0.01, 0.50)
            m.contains("claude-sonnet-5-5") || m == "council" -> Triple(2.00, 0.10, 10.00)
            m.contains("gpt-6.2-sol") -> Triple(2.00, 0.10, 10.00)
            m.contains("gemini-3.8-flash") -> Triple(0.30, 0.03, 2.50)
            m.contains("opus-5-5") -> Triple(4.00, 0.40, 20.00)
            m.contains("fable-5-2") || m.contains("gpt-6.2-astra") -> Triple(8.00, 0.80, 40.00)
            m.contains("claude-sonnet-4") -> Triple(3.00, 0.30, 15.00)
            m.contains("claude") && m.contains("haiku") -> Triple(0.10, 0.01, 0.50)
            m.contains("gpt-4.1-mini") || m.contains("gpt-4o-mini") -> Triple(0.15, 0.02, 0.60)
            m.contains("gemini") -> Triple(0.0, 0.0, 0.0)
            else -> Triple(0.10, 0.01, 0.50)
        }

        return (safeUncached / 1_000_000.0) * inPerM +
            (safeCached / 1_000_000.0) * cachedPerM +
            (safeOut / 1_000_000.0) * outPerM
    }

    fun formatCostIdrAndUsd(usd: Double): String {
        if (usd <= 0.0000005) return "Rp 0 (Gratis)"
        val idr = (usd * 16_200.0).roundToInt()
        return if (idr < 1) {
            val subRp = ((usd * 16_200.0) * 100.0).roundToInt() / 100.0
            "Rp ${Fmt.dec2(subRp)}"
        } else {
            "Rp ${Fmt.intId(idr)}"
        }
    }

    fun isHealthOrSportRelatedQuery(question: String): Boolean {
        val q = question.lowercase()
        val keywords = listOf(
            "tidur", "hrv", "rhr", "detak", "jantung", "lari", "tenis", "olahraga", "latihan",
            "lemas", "capek", "lelah", "pulih", "kesiapan", "readiness", "pace", "cuaca",
            "langkah", "kalori", "stres", "stress", "kopi", "kafein", "lab", "mcu", "kolesterol",
            "garmin", "trimp", "vo2", "acwr", "ctl", "atl", "tsb", "badan", "fisik", "sehat", "sakit",
            "sepeda", "renang", "trail", "jadwal"
        )
        return keywords.any { q.contains(it) }
    }
}
