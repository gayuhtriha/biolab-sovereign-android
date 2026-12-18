package id.gayuh.biolab.data

import android.content.Context
import android.content.SharedPreferences
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey
import javax.crypto.Mac
import javax.crypto.spec.SecretKeySpec

/**
 * Hardware-backed Android Keystore AES-256-GCM credential vault, HMAC-SHA256 signer,
 * Tri-Core Nexus v1.2 cached/uncached token & USD cost tracker, specialist AI model selector, and Neural TTS settings.
 */
class HardwareKeystoreVault(context: Context) {

    private val prefs: SharedPreferences = try {
        val masterKey = MasterKey.Builder(context)
            .setKeyScheme(MasterKey.KeyScheme.AES256_GCM)
            .build()
        EncryptedSharedPreferences.create(
            context,
            "biolab_sovereign_vault",
            masterKey,
            EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
            EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM
        )
    } catch (e: Exception) {
        // B9 Fail-Closed: refuse plaintext SharedPreferences fallback for credentials
        throw SecurityException("EncryptedSharedPreferences unavailable; refusing insecure plaintext storage", e)
    }

    var nexusBaseUrl: String
        get() = prefs.getString(KEY_NEXUS_URL, "https://tricore-nexus.pages.dev")
            ?.trim()?.trimEnd('/') ?: "https://tricore-nexus.pages.dev"
        set(value) = prefs.edit().putString(KEY_NEXUS_URL, value.trim().trimEnd('/')).apply()

    var biolabWebUrl: String
        get() = prefs.getString(KEY_BIOLAB_URL, "https://gayuh-biolab.pages.dev")
            ?.trim()?.trimEnd('/') ?: "https://gayuh-biolab.pages.dev"
        set(value) = prefs.edit().putString(KEY_BIOLAB_URL, value.trim().trimEnd('/')).apply()

    var cronWorkerUrl: String
        get() = prefs.getString(KEY_CRON_URL, "https://tricore-nexus-cron.gayuhtri.workers.dev")
            ?.trim()?.trimEnd('/') ?: "https://tricore-nexus-cron.gayuhtri.workers.dev"
        set(value) = prefs.edit().putString(KEY_CRON_URL, value.trim().trimEnd('/')).apply()

    var supabaseProjectUrl: String
        get() = prefs.getString(KEY_SUPABASE_URL, "https://nwuuyaknehmncknhxhih.supabase.co")
            ?.trim()?.trimEnd('/') ?: "https://nwuuyaknehmncknhxhih.supabase.co"
        set(value) = prefs.edit().putString(KEY_SUPABASE_URL, value.trim().trimEnd('/')).apply()

    var githubRepoSlug: String
        get() = prefs.getString(KEY_GITHUB_REPO, "gayuhtriha/biolab-sovereign-android")
            ?.trim() ?: "gayuhtriha/biolab-sovereign-android"
        set(value) = prefs.edit().putString(KEY_GITHUB_REPO, value.trim()).apply()

    var biolabSyncToken: String
        get() = prefs.getString(KEY_BIOLAB_TOKEN, "")?.trim() ?: ""
        set(value) = prefs.edit().putString(KEY_BIOLAB_TOKEN, value.trim()).apply()

    var deviceHmacSecret: String
        get() = prefs.getString(KEY_HMAC_SECRET, "")?.trim() ?: ""
        set(value) = prefs.edit().putString(KEY_HMAC_SECRET, value.trim()).apply()

    fun getLocalProviderKey(provider: String): String =
        prefs.getString("local_api_key_${provider.lowercase()}", "")?.trim() ?: ""

    fun setLocalProviderKey(provider: String, apiKey: String) {
        prefs.edit().putString("local_api_key_${provider.lowercase()}", apiKey.trim()).apply()
    }

    /**
     * Preferred v1.2 Specialist Model ID ("claude-haiku-5-5" default; auto-migrates any retired pre-v1.2 ID!)
     */
    var preferredModelId: String
        get() {
            val raw = prefs.getString(KEY_PREFERRED_MODEL, "claude-haiku-5-5") ?: "claude-haiku-5-5"
            return if (AiTextCleaner.isRetiredOrLockedModel(raw)) {
                val upgraded = AiTextCleaner.normalizeToV12Model(raw)
                prefs.edit().putString(KEY_PREFERRED_MODEL, upgraded).apply()
                upgraded
            } else {
                raw
            }
        }
        set(value) = prefs.edit().putString(KEY_PREFERRED_MODEL, AiTextCleaner.normalizeToV12Model(value)).apply()

    var sleepNeedHours: Double
        get() = prefs.getFloat(KEY_SLEEP_NEED, 7.5f).toDouble()
        set(value) = prefs.edit().putFloat(KEY_SLEEP_NEED, value.toFloat()).apply()

    var autoDndReadinessThreshold: Int
        get() = prefs.getInt(KEY_DND_THRESHOLD, 60)
        set(value) = prefs.edit().putInt(KEY_DND_THRESHOLD, value).apply()

    var unhingedFreeAiMode: Boolean
        get() = prefs.getBoolean(KEY_UNHINGED_FREE_AI, true)
        set(value) = prefs.edit().putBoolean(KEY_UNHINGED_FREE_AI, value).apply()

    var hasEverSyncedLiveGarmin: Boolean
        get() = prefs.getBoolean(KEY_EVER_SYNCED_LIVE, false)
        set(value) = prefs.edit().putBoolean(KEY_EVER_SYNCED_LIVE, value).apply()

    var lastSyncedDataDate: String
        get() = prefs.getString(KEY_LAST_DATA_DATE, "") ?: ""
        set(value) = prefs.edit().putString(KEY_LAST_DATA_DATE, value).apply()

    var lastSyncTimestampWib: String
        get() = prefs.getString(KEY_LAST_SYNC_WIB, "") ?: ""
        set(value) = prefs.edit().putString(KEY_LAST_SYNC_WIB, value).apply()

    var lastKnownSyncId: Int
        get() = prefs.getInt(KEY_LAST_SYNC_ID, 0)
        set(value) = prefs.edit().putInt(KEY_LAST_SYNC_ID, value).apply()

    var ttsVoiceName: String
        get() = prefs.getString(KEY_TTS_VOICE, "") ?: ""
        set(value) = prefs.edit().putString(KEY_TTS_VOICE, value).apply()

    var ttsSpeechRate: Float
        get() = prefs.getFloat(KEY_TTS_RATE, 1.05f).coerceIn(0.65f, 1.75f)
        set(value) = prefs.edit().putFloat(KEY_TTS_RATE, value.coerceIn(0.65f, 1.75f)).apply()

    var ttsPitch: Float
        get() = prefs.getFloat(KEY_TTS_PITCH, 1.0f).coerceIn(0.75f, 1.30f)
        set(value) = prefs.edit().putFloat(KEY_TTS_PITCH, value.coerceIn(0.75f, 1.30f)).apply()

    var total24hPromptTokens: Int
        get() = prefs.getInt(KEY_PROMPT_TOKENS_V15, 0)
        set(value) = prefs.edit().putInt(KEY_PROMPT_TOKENS_V15, value).apply()

    var total24hCachedTokens: Int
        get() = prefs.getInt(KEY_CACHED_TOKENS_V151, 0)
        set(value) = prefs.edit().putInt(KEY_CACHED_TOKENS_V151, value).apply()

    var total24hCompletionTokens: Int
        get() = prefs.getInt(KEY_COMPLETION_TOKENS_V15, 0)
        set(value) = prefs.edit().putInt(KEY_COMPLETION_TOKENS_V15, value).apply()

    var totalCumulativeCostUsdMicros: Long
        get() = prefs.getLong(KEY_COST_USD_MICROS_V15, 0L)
        set(value) = prefs.edit().putLong(KEY_COST_USD_MICROS_V15, value).apply()

    fun getProviderTotalTokens(provider: String): Int =
        prefs.getInt("prov_tok_v15_${provider.lowercase()}", 0)

    fun recordAccurateTurnUsage(
        modelId: String,
        promptTokens: Int,
        completionTokens: Int,
        cachedPromptTokens: Int = 0
    ) {
        val pClean = promptTokens.coerceAtLeast(0)
        val cClean = completionTokens.coerceAtLeast(0)
        val cacheClean = cachedPromptTokens.coerceIn(0, pClean)
        total24hPromptTokens = (total24hPromptTokens + pClean).coerceAtLeast(0)
        total24hCachedTokens = (total24hCachedTokens + cacheClean).coerceAtLeast(0)
        total24hCompletionTokens = (total24hCompletionTokens + cClean).coerceAtLeast(0)

        val usd = AiTextCleaner.computeModelCostUsd(modelId, pClean, cClean, cacheClean)
        val micros = (usd * 1_000_000.0).toLong().coerceAtLeast(0L)
        totalCumulativeCostUsdMicros += micros

        val prov = AiTextCleaner.providerOfModel(modelId)
        val prevProv = getProviderTotalTokens(prov)
        prefs.edit().putInt("prov_tok_v15_$prov", prevProv + pClean + cClean).apply()
    }

    fun resetAllTokenAndCostCounters() {
        val ed = prefs.edit()
            .putInt(KEY_PROMPT_TOKENS_V15, 0)
            .putInt(KEY_CACHED_TOKENS_V151, 0)
            .putInt(KEY_COMPLETION_TOKENS_V15, 0)
            .putLong(KEY_COST_USD_MICROS_V15, 0L)
        listOf("gemini", "claude", "openai", "cloudflare_free", "other").forEach { p ->
            ed.putInt("prov_tok_v15_$p", 0)
        }
        ed.apply()
    }

    fun hasAuthCredentials(): Boolean {
        return biolabSyncToken.isNotEmpty() || deviceHmacSecret.isNotEmpty()
    }

    fun signHmacSha256(timestampMs: Long, rawBody: String = ""): String {
        val secret = deviceHmacSecret
        if (secret.isEmpty()) return ""
        val mac = Mac.getInstance("HmacSHA256")
        val keySpec = SecretKeySpec(secret.toByteArray(Charsets.UTF_8), "HmacSHA256")
        mac.init(keySpec)
        val payload = "$timestampMs.$rawBody".toByteArray(Charsets.UTF_8)
        return mac.doFinal(payload).joinToString("") { byte ->
            val v = byte.toInt() and 0xFF
            v.toString(16).padStart(2, '0')
        }
    }

    fun buildWebSocketUrl(): String {
        val wsBase = nexusBaseUrl
            .replaceFirst("^https://".toRegex(), "wss://")
            .replaceFirst("^http://".toRegex(), "ws://")
        return when {
            deviceHmacSecret.isNotEmpty() -> {
                val ts = System.currentTimeMillis()
                val sig = signHmacSha256(ts, "")
                "$wsBase/v1/biolab-live?ts=$ts&sig=$sig"
            }
            biolabSyncToken.isNotEmpty() ->
                "$wsBase/v1/biolab-live?token=${java.net.URLEncoder.encode(biolabSyncToken, "UTF-8")}"
            else -> ""
        }
    }

    companion object {
        private const val KEY_NEXUS_URL = "nexus_base_url"
        private const val KEY_BIOLAB_URL = "biolab_web_url"
        private const val KEY_CRON_URL = "cron_worker_url"
        private const val KEY_SUPABASE_URL = "supabase_project_url"
        private const val KEY_GITHUB_REPO = "github_repo_slug"
        private const val KEY_BIOLAB_TOKEN = "biolab_sync_token"
        private const val KEY_HMAC_SECRET = "device_hmac_secret"
        private const val KEY_PREFERRED_MODEL = "preferred_frontier_model_v151"
        private const val KEY_SLEEP_NEED = "sleep_need_hours"
        private const val KEY_DND_THRESHOLD = "auto_dnd_threshold"
        private const val KEY_UNHINGED_FREE_AI = "unhinged_free_ai_mode"
        private const val KEY_EVER_SYNCED_LIVE = "ever_synced_live_garmin"
        private const val KEY_LAST_DATA_DATE = "last_synced_data_date"
        private const val KEY_LAST_SYNC_WIB = "last_sync_timestamp_wib"
        private const val KEY_LAST_SYNC_ID = "last_known_sync_id"
        private const val KEY_TTS_VOICE = "tts_voice_name"
        private const val KEY_TTS_RATE = "tts_speech_rate"
        private const val KEY_TTS_PITCH = "tts_pitch"
        private const val KEY_PROMPT_TOKENS_V15 = "prompt_tokens_v15"
        private const val KEY_CACHED_TOKENS_V151 = "cached_tokens_v151"
        private const val KEY_COMPLETION_TOKENS_V15 = "completion_tokens_v15"
        private const val KEY_COST_USD_MICROS_V15 = "cost_usd_micros_v15"
    }
}
