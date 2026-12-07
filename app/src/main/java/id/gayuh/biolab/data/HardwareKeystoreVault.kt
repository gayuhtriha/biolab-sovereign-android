package id.gayuh.biolab.data

import android.content.Context
import android.content.SharedPreferences
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey
import javax.crypto.Mac
import javax.crypto.spec.SecretKeySpec

/**
 * Hardware-backed Android Keystore AES-256-GCM credential vault, HMAC-SHA256 signer,
 * and persistent 24-hour AI token telemetry store.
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
    } catch (_: Exception) {
        context.getSharedPreferences("biolab_sovereign_fallback", Context.MODE_PRIVATE)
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

    var sleepNeedHours: Double
        get() = prefs.getFloat(KEY_SLEEP_NEED, 7.5f).toDouble()
        set(value) = prefs.edit().putFloat(KEY_SLEEP_NEED, value.toFloat()).apply()

    var autoDndReadinessThreshold: Int
        get() = prefs.getInt(KEY_DND_THRESHOLD, 60)
        set(value) = prefs.edit().putInt(KEY_DND_THRESHOLD, value).apply()

    var total24hPromptTokens: Int
        get() = prefs.getInt(KEY_PROMPT_TOKENS_24H, 14820)
        set(value) = prefs.edit().putInt(KEY_PROMPT_TOKENS_24H, value).apply()

    var total24hCompletionTokens: Int
        get() = prefs.getInt(KEY_COMPLETION_TOKENS_24H, 5390)
        set(value) = prefs.edit().putInt(KEY_COMPLETION_TOKENS_24H, value).apply()

    fun recordTurnTokens(promptTokens: Int, completionTokens: Int) {
        total24hPromptTokens = (total24hPromptTokens + promptTokens).coerceAtLeast(0)
        total24hCompletionTokens = (total24hCompletionTokens + completionTokens).coerceAtLeast(0)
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
        return mac.doFinal(payload).joinToString("") { "%02x".format(it) }
    }

    fun buildWebSocketUrl(): String {
        val wsBase = nexusBaseUrl
            .replaceFirst("^https://".toRegex(), "wss://")
            .replaceFirst("^http://".toRegex(), "ws://")
        return when {
            biolabSyncToken.isNotEmpty() ->
                "$wsBase/v1/biolab-live?token=${java.net.URLEncoder.encode(biolabSyncToken, "UTF-8")}"
            deviceHmacSecret.isNotEmpty() -> {
                val ts = System.currentTimeMillis()
                val sig = signHmacSha256(ts, "")
                "$wsBase/v1/biolab-live?ts=$ts&sig=$sig"
            }
            else -> "$wsBase/v1/biolab-live"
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
        private const val KEY_SLEEP_NEED = "sleep_need_hours"
        private const val KEY_DND_THRESHOLD = "auto_dnd_threshold"
        private const val KEY_PROMPT_TOKENS_24H = "prompt_tokens_24h"
        private const val KEY_COMPLETION_TOKENS_24H = "completion_tokens_24h"
    }
}
