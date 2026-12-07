package id.gayuh.biolab.data

import kotlin.math.ceil
import kotlin.math.max
import kotlin.math.roundToInt

/**
 * Bulletproof AI Stream & TTS Sanitizer + Honest Token/Cost Calculator (`v1.5.0`):
 * - Catches BOTH complete and server-split `logger { ... }` blocks (single or double quotes, newlines,
 *   and split ISO timestamp fragments like `435294+07:00', 'data': { 'hrv': 85 ... }`)!
 * - Removes robotic self-introductions and unnecessary trailing data recaps so replies read & sound 100% human.
 */
object AiTextCleaner {

    // Matches `logger { ...` or `logger: { ...` anywhere to the end of text (single or double quotes, multi-line)
    private val loggerStartRegex = Regex("""(?i)(?:```(?:json|[a-z]*)?\s*)?\blogger\s*[:\-]?\s*\{[\s\S]*$""")
    private val rawJsonObjectTailRegex = Regex(
        """(?i)(?:\n|\s*)\{\s*["'](?:event|description|timestamp|data|hrv|rhr|readiness|metric_date|trace_id)["']\s*:[\s\S]*$"""
    )
    private val fencedBlockTailRegex = Regex("""(?i)```(?:json)?\s*\{[\s\S]*$""")
    private val trailingDataSectionRegex = Regex(
        """(?im)\n+(?:#{1,4}\s*|\*\*)?(?:data lengkap|ringkasan data|data terkait|data biometrik|metrik saat ini|snapshot data|log sistem|catatan logger|ringkasan angka)\b[\s\S]*$"""
    )
    private val traceBracketRegex = Regex("""\[Trace:\s*[^\]]+\]""", RegexOption.IGNORE_CASE)
    private val stiffIntroRegex = Regex(
        """(?i)^(?:halo!?\s*)?saya adalah 3-cortex,?\s*asisten kesehatan pribadi (?:anda|kamu),?\s*(?:gayuh)?\.?\s*(?:saya diintegrasikan dengan[^\n.]*\.\s*)?"""
    )

    // Detects ANY server-split fragment of a logger/JSON block (e.g. after server splits on `.` in `.000Z` or `.435294+07:00`)!
    private val splitTelemetryFragmentRegex = Regex(
        """(?i)(?:\blogger\s*[:\-]?\s*\{|["'](?:event|description|timestamp|readiness)["']\s*:|["']data["']\s*:\s*\{|\d{3}Z["']\s*,|\+\d{2}:\d{2}["']\s*,|["']hrv["']\s*:\s*\d)"""
    )

    private val boldRegex = Regex("""\*\*(.*?)\*\*""")
    private val singleStarRegex = Regex("""(?<!\*)\*(?!\*)(.*?)(?<!\*)\*(?!\*)""")
    private val headingRegex = Regex("""(?m)^\s*#{1,4}\s*""")
    private val backtickRegex = Regex("""`([^`]*)`""")

    /**
     * True if a chunk or TTS_SENTENCE frame is part of a `logger { ... }` or raw JSON dump (even if split mid-timestamp!).
     */
    fun containsLoggerOrTelemetryJson(fragment: String): Boolean {
        val t = fragment.trim()
        if (t.isEmpty()) return false
        if (t.startsWith("{") || t.endsWith("}}") || t.contains("{\"") || t.contains("{'")) return true
        return splitTelemetryFragmentRegex.containsMatchIn(t)
    }

    /**
     * Strips `logger { ... }`, split JSON fragments, trailing raw data dumps, stiff robotic introductions, and trace tags.
     */
    fun stripLoggerAndArtifacts(raw: String): Pair<String, String?> {
        if (raw.isBlank()) return "" to null

        var detectedEvent: String? = null
        val eventMatch = Regex("""(?i)\blogger\s*[:\-]?\s*\{[^}]*["']event["']\s*:\s*["']([^"']+)["']""").find(raw)
        if (eventMatch != null) {
            detectedEvent = eventMatch.groupValues.getOrNull(1)?.trim()
        }

        var cleaned = raw
            .replace(fencedBlockTailRegex, "")
            .replace(loggerStartRegex, "")
            .replace(rawJsonObjectTailRegex, "")
            .replace(trailingDataSectionRegex, "")
            .replace(traceBracketRegex, "")
            .replace(Regex("""(?i)(?:\n|\s+)logger\s*[:\-]?\s*$"""), "")
            .replace(Regex("""(?i)```\s*(?:json)?\s*$"""), "")
            .trim()

        // Extra safety: if a split JSON tail leaked without the word `logger`, cut from the first `{ "event"` or `'event'` or `'data': {`
        val leakIdx = splitTelemetryFragmentRegex.find(cleaned)?.range?.first
        if (leakIdx != null && leakIdx >= 0) {
            cleaned = cleaned.substring(0, leakIdx).trim()
        }

        cleaned = cleaned.replace(stiffIntroRegex, "").trim()
        return cleaned to detectedEvent
    }

    /**
     * Converts cleaned answer text into 100% natural spoken Bahasa Indonesia for TTS:
     * Returns empty string `""` if the sentence is a logger/JSON/telemetry fragment so TTS NEVER speaks it!
     */
    fun toNaturalSpokenIndonesian(raw: String): String {
        if (containsLoggerOrTelemetryJson(raw)) {
            // If a sentence ends with `logger { ...`, salvage only the human sentence before `logger`
            val (beforeLogger, _) = stripLoggerAndArtifacts(raw)
            if (beforeLogger.isBlank() || containsLoggerOrTelemetryJson(beforeLogger)) return ""
            return cleanMarkdownForSpeech(beforeLogger)
        }
        val (noLogger, _) = stripLoggerAndArtifacts(raw)
        if (noLogger.isBlank() || containsLoggerOrTelemetryJson(noLogger)) return ""
        return cleanMarkdownForSpeech(noLogger)
    }

    private fun cleanMarkdownForSpeech(text: String): String {
        val t = text.trim()
        if (t.startsWith("{") || t.startsWith("}") || t.count { it == '{' || it == '}' } >= 2) return ""
        return t
            .replace(headingRegex, "")
            .replace(boldRegex, "$1")
            .replace(singleStarRegex, "$1")
            .replace(backtickRegex, "$1")
            .replace(Regex("""(?m)^\s*[-•]\s+"""), "")
            .replace(Regex("""\b(\d+)\s*ms\b"""), "$1 milidetik")
            .replace(Regex("""\s+"""), " ")
            .trim()
    }

    fun estimateHonestTokens(text: String): Int {
        val clean = text.trim()
        if (clean.isEmpty()) return 0
        return max(1, ceil(clean.length / 4.0).toInt())
    }

    fun isPhantomInvalidModel(modelId: String): Boolean {
        val m = modelId.lowercase().trim()
        return m.startsWith("gemini-3.") || m.contains("gemini-3-")
    }

    fun friendlyModelName(modelId: String): String {
        val m = modelId.lowercase()
        return when {
            m.contains("llama-3.3-70b") -> "Llama 3.3 70B (Fallback)"
            m.contains("claude-sonnet-4") -> "Claude Sonnet 4"
            m.contains("claude-3-5-haiku") || m.contains("claude-haiku") -> "Claude Haiku"
            m.contains("gemini-2.5-pro") -> "Gemini 2.5 Pro"
            m.contains("gemini-2.5-flash") -> "Gemini 2.5 Flash"
            m.contains("gpt-4.1-mini") -> "GPT-4.1 Mini"
            m.contains("gpt-4.1") -> "GPT-4.1"
            m.contains("gpt-4o-mini") -> "GPT-4o Mini"
            m.contains("gpt-4o") -> "GPT-4o"
            isPhantomInvalidModel(m) -> "$modelId (ID 404)"
            else -> modelId.substringAfterLast('/')
        }
    }

    fun providerOfModel(modelId: String): String {
        val m = modelId.lowercase()
        return when {
            m.contains("claude") -> "claude"
            m.contains("gpt-") || m.contains("o1") || m.contains("o3") -> "openai"
            m.contains("gemini") -> "gemini"
            m.contains("@cf/") || m.contains("llama") -> "cloudflare_free"
            else -> "other"
        }
    }

    fun computeModelCostUsd(modelId: String, promptTokens: Int, completionTokens: Int): Double {
        val m = modelId.lowercase()
        val (inPerM, outPerM) = when {
            m.contains("@cf/") || m.contains("llama") -> 0.0 to 0.0
            m.contains("claude-sonnet-4") -> 3.00 to 15.00
            m.contains("claude") && m.contains("haiku") -> 0.80 to 4.00
            m.contains("gemini-2.5-pro") -> 1.25 to 10.00
            m.contains("gemini-2.5-flash") -> 0.30 to 2.50
            m.contains("gemini") -> 0.30 to 2.50
            m.contains("gpt-4.1-mini") -> 0.40 to 1.60
            m.contains("gpt-4o-mini") -> 0.15 to 0.60
            m.contains("gpt-4.1") || m.contains("gpt-4o") -> 2.00 to 8.00
            else -> 0.0 to 0.0
        }
        return (promptTokens / 1_000_000.0) * inPerM + (completionTokens / 1_000_000.0) * outPerM
    }

    fun formatCostIdrAndUsd(usd: Double): String {
        if (usd <= 0.000001) return "Rp 0 (Gratis)"
        val idr = (usd * 16_200.0).roundToInt()
        return if (idr < 1) "Kurang dari Rp 1" else "Rp ${Fmt.intId(idr)}"
    }

    fun isHealthOrSportRelatedQuery(question: String): Boolean {
        val q = question.lowercase()
        val keywords = listOf(
            "tidur", "hrv", "rhr", "detak", "jantung", "lari", "tenis", "olahraga", "latihan",
            "lemas", "capek", "lelah", "pulih", "kesiapan", "readiness", "pace", "cuaca",
            "langkah", "kalori", "stres", "stress", "kopi", "kafein", "lab", "mcu", "kolesterol",
            "garmin", "trimp", "vo2", "acwr", "ctl", "atl", "tsb", "badan", "fisik", "sehat", "sakit"
        )
        return keywords.any { q.contains(it) }
    }
}
