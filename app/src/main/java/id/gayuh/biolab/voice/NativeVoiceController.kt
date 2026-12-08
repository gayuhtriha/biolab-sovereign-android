package id.gayuh.biolab.voice

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.speech.tts.Voice
import androidx.compose.runtime.Immutable
import id.gayuh.biolab.data.AiTextCleaner
import id.gayuh.biolab.data.HardwareKeystoreVault
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicInteger

enum class VoiceOrbMode { IDLE, LISTENING, THINKING, SPEAKING }

@Immutable
data class TtsSpeakerOption(
    val id: String,
    val displayName: String,
    val subtitle: String,
    val isNetworkNeural: Boolean
)

/**
 * Hardened Low-Latency Native Android Neural Voice & Frame-Locked TTS Controller (`v1.8.0`):
 * - Requests `AudioFocusRequest` (`AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK`) before TTS/Mic and abandons cleanly on idle.
 * - Registers `AudioManager.ACTION_AUDIO_BECOMING_NOISY` so TTS stops immediately if TWS/earphones disconnect.
 * - Stops TTS & Mic cleanly on `onAppBackgrounded()` (`Activity.onStop`).
 * - Enforces `220 ms` debounce on mic taps and runs `SpeechRecognizer` strictly on `Looper.getMainLooper()`.
 * - Supports `handsFreeAutoListen` continuous conversation loop inside Live Voice Sanctuary.
 */
class NativeVoiceController(
    private val context: Context,
    private val vault: HardwareKeystoreVault,
    private val onFinalSpokenTranscript: (String) -> Unit,
    private val onBargeInTriggered: () -> Unit
) {
    private val appCtx = context.applicationContext
    private val mainHandler = Handler(Looper.getMainLooper())
    private val audioManager = appCtx.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
    private var audioFocusRequest: AudioFocusRequest? = null
    private var noisyReceiverRegistered = false
    private var lastMicActionUptimeMs = 0L
    private var sanctuaryActive = false

    private var tts: TextToSpeech? = null
    private var ttsReady = false
    private var speechRecognizer: SpeechRecognizer? = null
    private var rawVoicesMap: Map<String, Voice> = emptyMap()
    private val utteranceMap = ConcurrentHashMap<String, String>()
    private val activeQueuedUtterances = AtomicInteger(0)
    private var submittedInCurrentSession = false

    private val _orbMode = MutableStateFlow(VoiceOrbMode.IDLE)
    val orbMode: StateFlow<VoiceOrbMode> = _orbMode.asStateFlow()

    private val _livePartialTranscript = MutableStateFlow("")
    val livePartialTranscript: StateFlow<String> = _livePartialTranscript.asStateFlow()

    private val _spokenTeleprompterSentence = MutableStateFlow("")
    val spokenTeleprompterSentence: StateFlow<String> = _spokenTeleprompterSentence.asStateFlow()

    private val _voiceAmplitude = MutableStateFlow(0f)
    val voiceAmplitude: StateFlow<Float> = _voiceAmplitude.asStateFlow()

    private val _ttsMuted = MutableStateFlow(false)
    val ttsMuted: StateFlow<Boolean> = _ttsMuted.asStateFlow()

    private val _handsFreeAutoListen = MutableStateFlow(true)
    val handsFreeAutoListen: StateFlow<Boolean> = _handsFreeAutoListen.asStateFlow()

    private val _availableSpeakers = MutableStateFlow<List<TtsSpeakerOption>>(emptyList())
    val availableSpeakers: StateFlow<List<TtsSpeakerOption>> = _availableSpeakers.asStateFlow()

    private val _selectedSpeakerId = MutableStateFlow(vault.ttsVoiceName)
    val selectedSpeakerId: StateFlow<String> = _selectedSpeakerId.asStateFlow()

    private val _speechRate = MutableStateFlow(vault.ttsSpeechRate)
    val speechRate: StateFlow<Float> = _speechRate.asStateFlow()

    private val _speechPitch = MutableStateFlow(vault.ttsPitch)
    val speechPitch: StateFlow<Float> = _speechPitch.asStateFlow()

    private val becomingNoisyReceiver = object : BroadcastReceiver() {
        override fun onReceive(ctx: Context?, intent: Intent?) {
            if (intent?.action == AudioManager.ACTION_AUDIO_BECOMING_NOISY) {
                stopSpeakingAndListeningImmediately()
            }
        }
    }

    private val audioFocusChangeListener = AudioManager.OnAudioFocusChangeListener { focusChange ->
        when (focusChange) {
            AudioManager.AUDIOFOCUS_LOSS,
            AudioManager.AUDIOFOCUS_LOSS_TRANSIENT -> {
                stopSpeakingAndListeningImmediately()
            }
        }
    }

    init {
        registerNoisyReceiverSafely()
        initTts()
    }

    private fun registerNoisyReceiverSafely() {
        if (noisyReceiverRegistered) return
        runCatching {
            val filter = IntentFilter(AudioManager.ACTION_AUDIO_BECOMING_NOISY)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                appCtx.registerReceiver(becomingNoisyReceiver, filter, Context.RECEIVER_NOT_EXPORTED)
            } else {
                appCtx.registerReceiver(becomingNoisyReceiver, filter)
            }
            noisyReceiverRegistered = true
        }
    }

    private fun requestTransientAudioFocus() {
        runCatching {
            val attrs = AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_ASSISTANCE_NAVIGATION_GUIDANCE)
                .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                .build()
            val req = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK)
                .setAudioAttributes(attrs)
                .setOnAudioFocusChangeListener(audioFocusChangeListener, mainHandler)
                .build()
            audioFocusRequest = req
            audioManager?.requestAudioFocus(req)
        }
    }

    private fun abandonTransientAudioFocus() {
        runCatching {
            audioFocusRequest?.let { audioManager?.abandonAudioFocusRequest(it) }
            audioFocusRequest = null
        }
    }

    fun setSanctuaryActive(active: Boolean) {
        sanctuaryActive = active
        if (!active) {
            stopSpeakingAndListeningImmediately()
        }
    }

    fun toggleHandsFreeAutoListen() {
        _handsFreeAutoListen.value = !_handsFreeAutoListen.value
    }

    fun onAppBackgrounded() {
        stopSpeakingAndListeningImmediately()
    }

    private fun stopSpeakingAndListeningImmediately() {
        mainHandler.removeCallbacksAndMessages(null)
        runCatching { tts?.stop() }
        utteranceMap.clear()
        activeQueuedUtterances.set(0)
        mainHandler.post {
            runCatching { speechRecognizer?.cancel() }
        }
        abandonTransientAudioFocus()
        _voiceAmplitude.value = 0f
        _spokenTeleprompterSentence.value = ""
        if (_orbMode.value != VoiceOrbMode.IDLE) {
            _orbMode.value = VoiceOrbMode.IDLE
        }
    }

    private fun initTts() {
        tts = TextToSpeech(appCtx) { status ->
            if (status == TextToSpeech.SUCCESS) {
                val idLocale = Locale("id", "ID")
                val res = tts?.setLanguage(idLocale)
                ttsReady = res != TextToSpeech.LANG_MISSING_DATA && res != TextToSpeech.LANG_NOT_SUPPORTED
                tts?.setSpeechRate(_speechRate.value)
                tts?.setPitch(_speechPitch.value)
                discoverIndonesianSpeakerVoices()

                tts?.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                    override fun onStart(utteranceId: String?) {
                        _orbMode.value = VoiceOrbMode.SPEAKING
                        _voiceAmplitude.value = 0.65f
                        if (utteranceId != null) {
                            utteranceMap[utteranceId]?.let { exactSentence ->
                                _spokenTeleprompterSentence.value = exactSentence
                            }
                        }
                    }

                    override fun onDone(utteranceId: String?) {
                        val isPreview = utteranceId == "biolab_voice_preview"
                        if (utteranceId != null) utteranceMap.remove(utteranceId)
                        val remaining = activeQueuedUtterances.decrementAndGet().coerceAtLeast(0)
                        activeQueuedUtterances.set(remaining)
                        if (remaining == 0) {
                            _voiceAmplitude.value = 0f
                            _spokenTeleprompterSentence.value = ""
                            abandonTransientAudioFocus()
                            if (_orbMode.value == VoiceOrbMode.SPEAKING) {
                                _orbMode.value = VoiceOrbMode.IDLE
                            }
                            if (!isPreview && sanctuaryActive && _handsFreeAutoListen.value && !_ttsMuted.value) {
                                mainHandler.postDelayed({
                                    if (sanctuaryActive && _orbMode.value == VoiceOrbMode.IDLE && _handsFreeAutoListen.value) {
                                        startListeningIndonesian(bypassDebounce = true)
                                    }
                                }, 450L)
                            }
                        }
                    }

                    @Deprecated("Deprecated in Java")
                    override fun onError(utteranceId: String?) {
                        if (utteranceId != null) utteranceMap.remove(utteranceId)
                        activeQueuedUtterances.set(0)
                        abandonTransientAudioFocus()
                        _voiceAmplitude.value = 0f
                        _orbMode.value = VoiceOrbMode.IDLE
                    }
                })
            }
        }
    }

    private fun discoverIndonesianSpeakerVoices() {
        val engineVoices = runCatching { tts?.voices?.toList().orEmpty() }.getOrDefault(emptyList())
        val indoVoices = engineVoices.filter { v ->
            val lang = v.locale.language.lowercase()
            lang == "id" || lang == "in" || lang == "ind"
        }.sortedWith(
            compareByDescending<Voice> { it.quality }
                .thenBy { it.isNetworkConnectionRequired }
                .thenBy { it.name }
        )

        rawVoicesMap = indoVoices.associateBy { it.name }

        val mapped = if (indoVoices.isNotEmpty()) {
            indoVoices.mapIndexed { idx, v ->
                val shortCode = v.name
                    .removePrefix("id-id-x-")
                    .removePrefix("in-id-x-")
                    .uppercase()
                val engineType = if (v.isNetworkConnectionRequired) "Neural HD Cloud" else "Neural On-Device"
                val variantName = when {
                    v.name.contains("dfz") || v.name.contains("idd") -> "Penutur ${idx + 1} · Bariton Tenang ($shortCode)"
                    v.name.contains("ide") || v.name.contains("idc") -> "Penutur ${idx + 1} · Jernih Natural ($shortCode)"
                    else -> "Penutur Indonesia ${idx + 1} ($shortCode)"
                }
                TtsSpeakerOption(
                    id = v.name,
                    displayName = variantName,
                    subtitle = "$engineType · Kualitas ${v.quality}",
                    isNetworkNeural = v.isNetworkConnectionRequired
                )
            }
        } else {
            listOf(
                TtsSpeakerOption("preset_natural", "Penutur Natural (Default ID)", "Google Speech Engine id-ID", false),
                TtsSpeakerOption("preset_bariton", "Penutur Bariton Dalam", "Nada hangat & tenang (Pitch 0,88x)", false),
                TtsSpeakerOption("preset_jernih", "Penutur Jernih Ekspresif", "Artikulasi tajam (Pitch 1,10x)", false)
            )
        }

        _availableSpeakers.value = mapped
        val saved = vault.ttsVoiceName
        val activeId = if (saved.isNotEmpty() && mapped.any { it.id == saved }) saved else mapped.first().id
        applySpeakerSelection(activeId, preview = false)
    }

    fun applySpeakerSelection(speakerId: String, preview: Boolean = true) {
        _selectedSpeakerId.value = speakerId
        vault.ttsVoiceName = speakerId
        val realVoice = rawVoicesMap[speakerId]
        if (realVoice != null) {
            runCatching { tts?.voice = realVoice }
        } else {
            when (speakerId) {
                "preset_bariton" -> updatePitch(0.88f)
                "preset_jernih" -> updatePitch(1.10f)
                "preset_natural" -> updatePitch(1.00f)
            }
        }
        if (preview) previewVoiceSample()
    }

    fun updateSpeechRate(rate: Float) {
        val clamped = rate.coerceIn(0.65f, 1.75f)
        _speechRate.value = clamped
        vault.ttsSpeechRate = clamped
        tts?.setSpeechRate(clamped)
    }

    fun updatePitch(pitch: Float) {
        val clamped = pitch.coerceIn(0.75f, 1.30f)
        _speechPitch.value = clamped
        vault.ttsPitch = clamped
        tts?.setPitch(clamped)
    }

    fun previewVoiceSample() {
        if (!ttsReady) return
        _ttsMuted.value = false
        requestTransientAudioFocus()
        tts?.setSpeechRate(_speechRate.value)
        tts?.setPitch(_speechPitch.value)
        val sample = "Halo Gayuh, suara penutur siap digunakan dengan respons cepat dan ringkas."
        utteranceMap["biolab_voice_preview"] = sample
        activeQueuedUtterances.set(1)
        tts?.speak(sample, TextToSpeech.QUEUE_FLUSH, null, "biolab_voice_preview")
    }

    fun toggleMuteTts() {
        val next = !_ttsMuted.value
        _ttsMuted.value = next
        if (next) {
            tts?.stop()
            utteranceMap.clear()
            activeQueuedUtterances.set(0)
            abandonTransientAudioFocus()
            _voiceAmplitude.value = 0f
            if (_orbMode.value == VoiceOrbMode.SPEAKING) _orbMode.value = VoiceOrbMode.IDLE
        }
    }

    fun markThinkingStarted() {
        if (_orbMode.value != VoiceOrbMode.SPEAKING) {
            _orbMode.value = VoiceOrbMode.THINKING
            _voiceAmplitude.value = 0.25f
        }
    }

    fun markTurnFinishedIfSilent() {
        if (_orbMode.value == VoiceOrbMode.THINKING && activeQueuedUtterances.get() == 0) {
            _orbMode.value = VoiceOrbMode.IDLE
            _voiceAmplitude.value = 0f
            abandonTransientAudioFocus()
        }
    }

    fun enqueueTtsSentence(rawSentence: String, utteranceIndex: Int) {
        if (_ttsMuted.value || !ttsReady) {
            if (_orbMode.value == VoiceOrbMode.THINKING) _orbMode.value = VoiceOrbMode.IDLE
            return
        }
        val clean = AiTextCleaner.toNaturalSpokenIndonesian(rawSentence)
        if (clean.length < 2) return

        if (utteranceIndex == 0) {
            requestTransientAudioFocus()
        }
        tts?.setSpeechRate(_speechRate.value)
        tts?.setPitch(_speechPitch.value)
        val uttId = "utt_${System.currentTimeMillis()}_$utteranceIndex"
        if (utteranceIndex == 0) {
            utteranceMap.clear()
            activeQueuedUtterances.set(1)
        } else {
            activeQueuedUtterances.incrementAndGet()
        }
        utteranceMap[uttId] = clean
        val queueMode = if (utteranceIndex == 0) TextToSpeech.QUEUE_FLUSH else TextToSpeech.QUEUE_ADD
        tts?.speak(clean, queueMode, null, uttId)
    }

    private fun passesMicDebounce(bypass: Boolean): Boolean {
        val now = SystemClock.uptimeMillis()
        if (!bypass && now - lastMicActionUptimeMs < 220L) return false
        lastMicActionUptimeMs = now
        return true
    }

    fun finishListeningAndSubmitNow() {
        if (!passesMicDebounce(false)) return
        if (_orbMode.value == VoiceOrbMode.LISTENING) {
            mainHandler.post { runCatching { speechRecognizer?.stopListening() } }
            val captured = _livePartialTranscript.value.trim()
            if (!submittedInCurrentSession && captured.isNotEmpty() && captured != "Mendengarkan...") {
                submittedInCurrentSession = true
                _orbMode.value = VoiceOrbMode.THINKING
                _voiceAmplitude.value = 0.22f
                onFinalSpokenTranscript(captured)
            }
        }
    }

    fun bargeInStop() {
        if (!passesMicDebounce(false)) return
        stopSpeakingAndListeningImmediately()
        onBargeInTriggered()
    }

    fun startListeningIndonesian(bypassDebounce: Boolean = false) {
        if (!passesMicDebounce(bypassDebounce)) return
        if (_orbMode.value == VoiceOrbMode.SPEAKING || _orbMode.value == VoiceOrbMode.THINKING) {
            tts?.stop()
            utteranceMap.clear()
            activeQueuedUtterances.set(0)
            onBargeInTriggered()
        }

        if (!SpeechRecognizer.isRecognitionAvailable(appCtx)) {
            _livePartialTranscript.value = "Pengenal suara tidak tersedia di perangkat ini."
            return
        }

        requestTransientAudioFocus()
        submittedInCurrentSession = false
        _livePartialTranscript.value = ""

        mainHandler.post {
            runCatching {
                if (speechRecognizer == null) {
                    speechRecognizer = SpeechRecognizer.createSpeechRecognizer(appCtx)
                }
                speechRecognizer?.setRecognitionListener(object : RecognitionListener {
                    override fun onReadyForSpeech(params: Bundle?) {
                        _orbMode.value = VoiceOrbMode.LISTENING
                        _livePartialTranscript.value = ""
                    }

                    override fun onBeginningOfSpeech() {
                        _orbMode.value = VoiceOrbMode.LISTENING
                    }

                    override fun onRmsChanged(rmsdB: Float) {
                        val norm = ((rmsdB + 2f) / 12f).coerceIn(0.08f, 1.0f)
                        _voiceAmplitude.value = norm
                    }

                    override fun onBufferReceived(buffer: ByteArray?) {}

                    override fun onEndOfSpeech() {
                        _voiceAmplitude.value = 0.22f
                        _orbMode.value = VoiceOrbMode.THINKING
                    }

                    override fun onError(error: Int) {
                        val rescued = _livePartialTranscript.value.trim()
                        if (!submittedInCurrentSession && rescued.split(" ").size >= 2) {
                            submittedInCurrentSession = true
                            _orbMode.value = VoiceOrbMode.THINKING
                            onFinalSpokenTranscript(rescued)
                        } else {
                            abandonTransientAudioFocus()
                            _voiceAmplitude.value = 0f
                            _orbMode.value = VoiceOrbMode.IDLE
                        }
                    }

                    override fun onResults(results: Bundle?) {
                        val spoken = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                            ?.firstOrNull()?.trim().orEmpty()
                            .ifEmpty { _livePartialTranscript.value.trim() }

                        if (!submittedInCurrentSession && spoken.isNotEmpty()) {
                            submittedInCurrentSession = true
                            _livePartialTranscript.value = spoken
                            _orbMode.value = VoiceOrbMode.THINKING
                            _voiceAmplitude.value = 0.25f
                            onFinalSpokenTranscript(spoken)
                        } else if (!submittedInCurrentSession) {
                            abandonTransientAudioFocus()
                            _voiceAmplitude.value = 0f
                            _orbMode.value = VoiceOrbMode.IDLE
                        }
                    }

                    override fun onPartialResults(partialResults: Bundle?) {
                        val partial = partialResults
                            ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                            ?.firstOrNull()?.trim().orEmpty()
                        if (partial.isNotEmpty()) {
                            _livePartialTranscript.value = partial
                        }
                    }

                    override fun onEvent(eventType: Int, params: Bundle?) {}
                })

                val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                    putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                    putExtra(RecognizerIntent.EXTRA_LANGUAGE, "id-ID")
                    putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
                    putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1)
                    putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_COMPLETE_SILENCE_LENGTH_MILLIS, 850L)
                    putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_POSSIBLY_COMPLETE_SILENCE_LENGTH_MILLIS, 700L)
                }
                speechRecognizer?.startListening(intent)
            }
        }
    }

    fun release() {
        mainHandler.removeCallbacksAndMessages(null)
        if (noisyReceiverRegistered) {
            runCatching { appCtx.unregisterReceiver(becomingNoisyReceiver) }
            noisyReceiverRegistered = false
        }
        abandonTransientAudioFocus()
        runCatching {
            speechRecognizer?.destroy()
            speechRecognizer = null
            tts?.stop()
            tts?.shutdown()
            tts = null
        }
    }
}
