package com.zonepulse.app.audio

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioTrack
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import java.io.ByteArrayOutputStream
import java.io.Closeable
import java.io.File
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.Executors
import java.util.concurrent.ScheduledExecutorService
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicLong

enum class TtsAvailabilityStatus {
    IDLE,
    INITIALIZING,
    READY,
    VOICE_MISSING,
    LANGUAGE_NOT_SUPPORTED,
    ENGINE_UNAVAILABLE,
    CLOSED,
}

data class TtsStatusSnapshot(
    val status: TtsAvailabilityStatus,
    val targetLocale: Locale,
    val availableLocales: List<Locale> = emptyList(),
)

/**
 * Optional system-TTS companion controller for tactile radio-style callouts.
 *
 * Uses the active Android app/device locale by default (no forced language) and verifies
 * voice availability before speaking so missing voices never fall back to a mismatched accent.
 *
 * Designed strictly for discrete tactical events (never continuous OCR streams):
 * - Single active utterance slot (new requests supersede stale audio)
 * - Global burst cooldown + same-text deduplication cooldown
 * - Local PCM radio shaping via [RadioAudioProcessor] when synthesis callbacks or WAV output yield supported PCM
 * - Automatic fallback to normal system [TextToSpeech.speak] if synthesis callbacks/format are unavailable
 */
class RadioSpeechController(context: Context) : Closeable {

    private val appContext: Context = context.applicationContext
    private val audioManager: AudioManager =
        appContext.getSystemService(Context.AUDIO_SERVICE) as AudioManager
    private val mainHandler = Handler(Looper.getMainLooper())

    private val audioExecutor: ScheduledExecutorService =
        Executors.newSingleThreadScheduledExecutor { runnable ->
            Thread(runnable, "ZonePulse-RadioTTS").apply { isDaemon = true }
        }

    private val speechAttributes: AudioAttributes = AudioAttributes.Builder()
        .setUsage(AudioAttributes.USAGE_ASSISTANCE_NAVIGATION_GUIDANCE)
        .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
        .build()

    private val stateLock = Any()
    private val trackLock = Any()
    private val generation = AtomicLong(0L)
    private val closed = AtomicBoolean(false)

    @Volatile
    private var tts: TextToSpeech? = null

    @Volatile
    private var initState: InitState = InitState.IDLE

    @Volatile
    private var engineReady: Boolean = false

    @Volatile
    private var initSucceeded: Boolean = false

    @Volatile
    private var activeAudioTrack: AudioTrack? = null

    @Volatile
    private var lastSnapshot: TtsStatusSnapshot = TtsStatusSnapshot(
        status = TtsAvailabilityStatus.IDLE,
        targetLocale = resolveEffectiveAppLocale(),
    )

    @Volatile
    var onStatusChanged: ((TtsStatusSnapshot) -> Unit)? = null

    private val readyCallbacks = mutableListOf<(Boolean) -> Unit>()
    private val statusCallbacks = mutableListOf<Pair<Locale?, (TtsStatusSnapshot) -> Unit>>()
    private var pendingSpeak: SpeakRequest? = null

    private var lastDispatchElapsedMs: Long = 0L
    private var lastSpokenText: String? = null
    private var lastSpokenElapsedMs: Long = 0L

    private val synthesisSessions = ConcurrentHashMap<String, SynthesisSession>()
    private val plainFallbackCloseCues = ConcurrentHashMap<String, Pair<Long, Float>>()

    fun currentStatus(): TtsStatusSnapshot = lastSnapshot

    fun initialize(onReady: (Boolean) -> Unit = {}) {
        if (closed.get()) {
            val closedSnap = TtsStatusSnapshot(TtsAvailabilityStatus.CLOSED, resolveEffectiveAppLocale())
            publishStatus(closedSnap)
            postToMain { onReady(false) }
            return
        }

        var oldEngineToShutdown: TextToSpeech? = null
        synchronized(stateLock) {
            when (initState) {
                InitState.READY -> {
                    if (engineReady) {
                        val effectiveLocale = resolveEffectiveAppLocale()
                        val engine = tts
                        val check = if (engine != null) {
                            checkLanguageSupport(engine, effectiveLocale)
                        } else {
                            LanguageCheckResult.EngineUnavailable(effectiveLocale)
                        }
                        val available = if (engine != null) queryAvailableLocales(engine, effectiveLocale) else emptyList()
                        val snapshot = TtsStatusSnapshot(check.status, effectiveLocale, available)
                        initSucceeded = check.status == TtsAvailabilityStatus.READY
                        publishStatus(snapshot)
                        postToMain { onReady(initSucceeded) }
                        return
                    }
                    // Allow retry if a previous initialization failed or voice data was just installed
                    oldEngineToShutdown = tts
                    tts = null
                    engineReady = false
                    initState = InitState.INITIALIZING
                    readyCallbacks.add(onReady)
                }
                InitState.INITIALIZING -> {
                    readyCallbacks.add(onReady)
                    return
                }
                InitState.IDLE -> {
                    initState = InitState.INITIALIZING
                    readyCallbacks.add(onReady)
                }
            }
        }

        publishStatus(
            TtsStatusSnapshot(
                status = TtsAvailabilityStatus.INITIALIZING,
                targetLocale = resolveEffectiveAppLocale(),
            ),
        )

        oldEngineToShutdown?.let { runCatching { it.shutdown() } }
        cleanupStaleTempFiles()

        val instance = TextToSpeech(appContext) { status ->
            handleTtsInit(status)
        }
        instance.setAudioAttributes(speechAttributes)
        instance.setOnUtteranceProgressListener(utteranceListener)

        synchronized(stateLock) {
            if (closed.get()) {
                runCatching { instance.shutdown() }
                return
            }
            tts = instance
        }
    }

    fun checkAvailability(
        locale: Locale? = null,
        onResult: (TtsStatusSnapshot) -> Unit,
    ) {
        if (closed.get()) {
            val closedSnap = TtsStatusSnapshot(
                status = TtsAvailabilityStatus.CLOSED,
                targetLocale = locale ?: resolveEffectiveAppLocale(),
            )
            postToMain { onResult(closedSnap) }
            return
        }

        val shouldInit: Boolean
        var readySnapshot: TtsStatusSnapshot? = null
        synchronized(stateLock) {
            when (initState) {
                InitState.IDLE -> {
                    statusCallbacks.add(locale to onResult)
                    shouldInit = true
                }
                InitState.INITIALIZING -> {
                    statusCallbacks.add(locale to onResult)
                    shouldInit = false
                }
                InitState.READY -> {
                    shouldInit = false
                    val target = locale ?: resolveEffectiveAppLocale()
                    val engine = tts
                    readySnapshot = if (engineReady && engine != null) {
                        val check = checkLanguageSupport(engine, target)
                        val available = queryAvailableLocales(engine, target)
                        TtsStatusSnapshot(check.status, target, available)
                    } else {
                        TtsStatusSnapshot(TtsAvailabilityStatus.ENGINE_UNAVAILABLE, target)
                    }
                }
            }
        }

        readySnapshot?.let { snap ->
            publishStatus(snap)
            postToMain { onResult(snap) }
            return
        }

        if (shouldInit) {
            initialize()
        }
    }

    fun speak(
        text: String,
        locale: Locale? = null,
        radioStyle: Boolean = true,
        soundCues: Boolean = true,
        volume: Float = 0.85f,
    ): TtsAvailabilityStatus {
        if (closed.get()) return TtsAvailabilityStatus.CLOSED

        val normalized = text.trim().replace(Regex("\\s+"), " ")
        if (normalized.isEmpty()) return lastSnapshot.status
        val cappedText = if (normalized.length > MAX_UTTERANCE_CHARS) {
            normalized.substring(0, MAX_UTTERANCE_CHARS).trimEnd()
        } else {
            normalized
        }

        val clampedVolume = volume.coerceIn(0f, 1f)
        if (clampedVolume <= 0.001f) return lastSnapshot.status

        val targetLocale = locale ?: resolveEffectiveAppLocale()
        val nowMs = SystemClock.elapsedRealtime()
        synchronized(stateLock) {
            if (closed.get()) return TtsAvailabilityStatus.CLOSED
            if (lastDispatchElapsedMs > 0L && nowMs - lastDispatchElapsedMs < GLOBAL_COOLDOWN_MS) {
                return lastSnapshot.status
            }
            if (cappedText == lastSpokenText &&
                lastSpokenElapsedMs > 0L &&
                nowMs - lastSpokenElapsedMs < SAME_TEXT_COOLDOWN_MS
            ) {
                return lastSnapshot.status
            }
            lastDispatchElapsedMs = nowMs
            lastSpokenText = cappedText
            lastSpokenElapsedMs = nowMs
        }

        val request = SpeakRequest(
            text = cappedText,
            locale = targetLocale,
            radioStyle = radioStyle,
            soundCues = soundCues,
            volume = clampedVolume,
        )

        val shouldInit = synchronized(stateLock) {
            when (initState) {
                InitState.IDLE -> {
                    pendingSpeak = request
                    true
                }
                InitState.INITIALIZING -> {
                    pendingSpeak = request
                    false
                }
                InitState.READY -> false
            }
        }

        if (shouldInit) {
            initialize()
            return TtsAvailabilityStatus.INITIALIZING
        }

        if (initState == InitState.INITIALIZING) {
            return TtsAvailabilityStatus.INITIALIZING
        }

        val engine = tts
        if (!engineReady || engine == null) {
            val unavailable = TtsStatusSnapshot(TtsAvailabilityStatus.ENGINE_UNAVAILABLE, targetLocale)
            publishStatus(unavailable)
            return TtsAvailabilityStatus.ENGINE_UNAVAILABLE
        }

        val check = checkLanguageSupport(engine, targetLocale)
        if (check !is LanguageCheckResult.Ready) {
            val available = queryAvailableLocales(engine, targetLocale)
            publishStatus(TtsStatusSnapshot(check.status, targetLocale, available))
            return check.status
        }

        dispatchSpeak(request, check.resolvedLocale)
        return TtsAvailabilityStatus.READY
    }

    fun stop() {
        val currentGen = generation.incrementAndGet()
        synchronized(stateLock) {
            pendingSpeak = null
            lastDispatchElapsedMs = 0L
            lastSpokenText = null
            lastSpokenElapsedMs = 0L
        }

        // Discard any pending synthesis files/sessions
        val iterator = synthesisSessions.entries.iterator()
        while (iterator.hasNext()) {
            val entry = iterator.next()
            if (entry.value.generation <= currentGen) {
                iterator.remove()
                entry.value.deleteTempFile()
            }
        }
        plainFallbackCloseCues.clear()

        stopActiveAudioTrack()
        runCatching { tts?.stop() }
    }

    override fun close() {
        if (!closed.compareAndSet(false, true)) return
        stop()

        val callbacksToFail: List<(Boolean) -> Unit>
        val statusCallbacksToFail: List<Pair<Locale?, (TtsStatusSnapshot) -> Unit>>
        val engineToShutdown: TextToSpeech?
        synchronized(stateLock) {
            callbacksToFail = readyCallbacks.toList()
            readyCallbacks.clear()
            statusCallbacksToFail = statusCallbacks.toList()
            statusCallbacks.clear()
            engineToShutdown = tts
            tts = null
            engineReady = false
            initState = InitState.READY
            initSucceeded = false
        }

        val closedSnap = TtsStatusSnapshot(TtsAvailabilityStatus.CLOSED, resolveEffectiveAppLocale())
        publishStatus(closedSnap)

        for (cb in callbacksToFail) {
            postToMain { cb(false) }
        }
        for ((loc, cb) in statusCallbacksToFail) {
            postToMain { cb(closedSnap.copy(targetLocale = loc ?: closedSnap.targetLocale)) }
        }

        runCatching { engineToShutdown?.shutdown() }
        audioExecutor.shutdownNow()
        cleanupStaleTempFiles()
    }

    private fun handleTtsInit(status: Int) {
        val engine = synchronized(stateLock) { tts }
        if (!closed.get() && engine == null && initState == InitState.INITIALIZING) {
            // In case a TTS implementation invokes OnInitListener synchronously before assignment completes
            postToMain { handleTtsInit(status) }
            return
        }

        val defaultLocale = resolveEffectiveAppLocale()
        val isEngineOk = !closed.get() && status == TextToSpeech.SUCCESS && engine != null
        val availableLocales = if (isEngineOk && engine != null) {
            queryAvailableLocales(engine, defaultLocale)
        } else {
            emptyList()
        }

        val defaultCheck = if (isEngineOk && engine != null) {
            checkLanguageSupport(engine, defaultLocale)
        } else {
            LanguageCheckResult.EngineUnavailable(defaultLocale)
        }
        val defaultReady = defaultCheck is LanguageCheckResult.Ready

        val callbacks: List<(Boolean) -> Unit>
        val pendingStatusListeners: List<Pair<Locale?, (TtsStatusSnapshot) -> Unit>>
        val deferredSpeak: SpeakRequest?
        synchronized(stateLock) {
            engineReady = isEngineOk
            initSucceeded = defaultReady
            initState = InitState.READY
            callbacks = readyCallbacks.toList()
            readyCallbacks.clear()
            pendingStatusListeners = statusCallbacks.toList()
            statusCallbacks.clear()
            deferredSpeak = if (isEngineOk && !closed.get()) pendingSpeak else null
            pendingSpeak = null
        }

        val defaultSnapshot = TtsStatusSnapshot(
            status = defaultCheck.status,
            targetLocale = defaultLocale,
            availableLocales = availableLocales,
        )
        publishStatus(defaultSnapshot)

        for (cb in callbacks) {
            postToMain { cb(defaultReady) }
        }
        for ((requestedLocale, cb) in pendingStatusListeners) {
            val target = requestedLocale ?: defaultLocale
            val snap = if (target == defaultLocale || !isEngineOk || engine == null) {
                defaultSnapshot.copy(targetLocale = target)
            } else {
                val check = checkLanguageSupport(engine, target)
                TtsStatusSnapshot(check.status, target, availableLocales)
            }
            postToMain { cb(snap) }
        }

        if (deferredSpeak != null && engine != null) {
            val speakCheck = checkLanguageSupport(engine, deferredSpeak.locale)
            if (speakCheck is LanguageCheckResult.Ready) {
                dispatchSpeak(deferredSpeak, speakCheck.resolvedLocale)
            } else {
                publishStatus(TtsStatusSnapshot(speakCheck.status, deferredSpeak.locale, availableLocales))
            }
        }
    }

    private fun dispatchSpeak(request: SpeakRequest, resolvedLocale: Locale) {
        if (closed.get()) return
        val engine = tts ?: return

        val gen = generation.incrementAndGet()
        stopActiveAudioTrack()
        runCatching { engine.stop() }
        plainFallbackCloseCues.clear()

        audioExecutor.execute {
            if (closed.get() || generation.get() != gen) return@execute

            val setLangResult = runCatching { engine.setLanguage(resolvedLocale) }
                .getOrDefault(TextToSpeech.LANG_NOT_SUPPORTED)
            if (setLangResult < TextToSpeech.LANG_AVAILABLE) {
                val failureStatus = if (setLangResult == TextToSpeech.LANG_MISSING_DATA) {
                    TtsAvailabilityStatus.VOICE_MISSING
                } else {
                    TtsAvailabilityStatus.LANGUAGE_NOT_SUPPORTED
                }
                publishStatus(
                    TtsStatusSnapshot(
                        status = failureStatus,
                        targetLocale = request.locale,
                        availableLocales = queryAvailableLocales(engine, request.locale),
                    ),
                )
                return@execute
            }

            runCatching {
                engine.setSpeechRate(if (request.radioStyle) RADIO_SPEECH_RATE else NORMAL_SPEECH_RATE)
                engine.setPitch(1.0f)
            }

            if (!request.radioStyle) {
                speakPlainSystemTts(engine, request, gen)
                return@execute
            }

            val utteranceId = "zp_radio_$gen"
            val tempFile = File(appContext.cacheDir, "$TEMP_WAV_PREFIX$gen.wav")
            val session = SynthesisSession(
                generation = gen,
                request = request,
                tempWavFile = tempFile,
            )
            synthesisSessions[utteranceId] = session

            val params = Bundle().apply {
                putString(TextToSpeech.Engine.KEY_PARAM_UTTERANCE_ID, utteranceId)
            }

            val synthResult = runCatching {
                engine.synthesizeToFile(request.text, params, tempFile, utteranceId)
            }.getOrDefault(TextToSpeech.ERROR)

            if (synthResult != TextToSpeech.SUCCESS) {
                synthesisSessions.remove(utteranceId)?.deleteTempFile()
                if (!closed.get() && generation.get() == gen) {
                    speakPlainSystemTts(engine, request, gen)
                }
                return@execute
            }

            // Watchdog in case an OEM TTS engine drops onDone/onError for synthesizeToFile
            audioExecutor.schedule({
                val timedOut = synthesisSessions.remove(utteranceId) ?: return@schedule
                if (!timedOut.completed.compareAndSet(false, true)) return@schedule
                timedOut.deleteTempFile()
                if (!closed.get() && generation.get() == timedOut.generation) {
                    speakPlainSystemTts(engine, timedOut.request, timedOut.generation)
                }
            }, SYNTHESIS_TIMEOUT_MS, TimeUnit.MILLISECONDS)
        }
    }

    private fun speakPlainSystemTts(
        engine: TextToSpeech,
        request: SpeakRequest,
        gen: Long,
    ) {
        if (closed.get() || generation.get() != gen) return

        if (request.soundCues) {
            val openCue = RadioAudioProcessor.synthesizePttCuePcm16(
                isOpen = true,
                sampleRateHz = CUE_SAMPLE_RATE_HZ,
                volume = request.volume,
            )
            playPcm16Sync(openCue, CUE_SAMPLE_RATE_HZ, gen)
            if (closed.get() || generation.get() != gen) return
        }

        val utteranceId = "zp_plain_$gen"
        if (request.soundCues) {
            plainFallbackCloseCues[utteranceId] = gen to request.volume
        }

        val params = Bundle().apply {
            putString(TextToSpeech.Engine.KEY_PARAM_UTTERANCE_ID, utteranceId)
            putFloat(TextToSpeech.Engine.KEY_PARAM_VOLUME, request.volume)
        }

        val result = runCatching {
            engine.speak(request.text, TextToSpeech.QUEUE_FLUSH, params, utteranceId)
        }.getOrDefault(TextToSpeech.ERROR)

        if (result != TextToSpeech.SUCCESS) {
            plainFallbackCloseCues.remove(utteranceId)
        }
    }

    private fun completeRadioSynthesis(utteranceId: String, succeeded: Boolean) {
        val session = synthesisSessions.remove(utteranceId) ?: return
        if (!session.completed.compareAndSet(false, true)) {
            session.deleteTempFile()
            return
        }

        audioExecutor.execute {
            try {
                if (closed.get() || generation.get() != session.generation) return@execute

                val decoded = if (succeeded) {
                    extractDecodedPcm(session)
                } else {
                    null
                }

                if (decoded == null) {
                    val engine = tts
                    if (engine != null && !closed.get() && generation.get() == session.generation) {
                        speakPlainSystemTts(engine, session.request, session.generation)
                    }
                    return@execute
                }

                val processed = RadioAudioProcessor.processToRadioPcm16(
                    monoInput = decoded.monoSamples,
                    sampleRateHz = decoded.sampleRateHz,
                    soundCues = session.request.soundCues,
                    volume = session.request.volume,
                )

                if (processed.isEmpty()) return@execute
                playPcm16Sync(processed, decoded.sampleRateHz, session.generation)
            } finally {
                session.deleteTempFile()
            }
        }
    }

    private fun extractDecodedPcm(session: SynthesisSession): RadioAudioProcessor.DecodedPcm? {
        val callbackBytes = session.snapshotAudioBytes()
        if (callbackBytes.isNotEmpty() && session.sampleRateHz >= 8000 && session.channelCount in 1..8) {
            RadioAudioProcessor.decodeRawPcmToMono(
                bytes = callbackBytes,
                sampleRateHz = session.sampleRateHz,
                audioFormat = session.audioFormat,
                channelCount = session.channelCount,
            )?.let { return it }
        }

        val wavFile = session.tempWavFile
        if (wavFile.exists() && wavFile.length() in 44L..MAX_WAV_BYTES) {
            val wavBytes = runCatching { wavFile.readBytes() }.getOrNull()
            if (wavBytes != null) {
                RadioAudioProcessor.parseWavToMono(wavBytes)?.let { return it }
            }
        }
        return null
    }

    private fun playPcm16Sync(samples: ShortArray, sampleRateHz: Int, expectedGen: Long) {
        if (samples.isEmpty() || closed.get() || generation.get() != expectedGen) return

        val minBufBytes = AudioTrack.getMinBufferSize(
            sampleRateHz,
            AudioFormat.CHANNEL_OUT_MONO,
            AudioFormat.ENCODING_PCM_16BIT,
        )
        if (minBufBytes <= 0) return

        val bufferBytes = maxOf(minBufBytes, STREAM_CHUNK_SAMPLES * 2)
        val audioFormat = AudioFormat.Builder()
            .setSampleRate(sampleRateHz)
            .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
            .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
            .build()

        val track = runCatching {
            AudioTrack.Builder()
                .setAudioAttributes(speechAttributes)
                .setAudioFormat(audioFormat)
                .setBufferSizeInBytes(bufferBytes)
                .setTransferMode(AudioTrack.MODE_STREAM)
                .build()
        }.getOrNull() ?: return

        if (track.state != AudioTrack.STATE_INITIALIZED) {
            runCatching { track.release() }
            return
        }

        val focusHandle = requestTransientDuckFocus()
        try {
            synchronized(trackLock) {
                if (closed.get() || generation.get() != expectedGen) {
                    runCatching { track.release() }
                    return
                }
                activeAudioTrack = track
            }

            track.play()

            var offset = 0
            while (offset < samples.size && !closed.get() && generation.get() == expectedGen) {
                val count = minOf(STREAM_CHUNK_SAMPLES, samples.size - offset)
                val written = track.write(samples, offset, count, AudioTrack.WRITE_BLOCKING)
                if (written <= 0) break
                offset += written
            }

            if (!closed.get() && generation.get() == expectedGen && offset >= samples.size) {
                // Allow the final buffered samples to drain cleanly when not cancelled
                val drainMs = ((bufferBytes / 2) * 1000L / sampleRateHz).coerceIn(20L, 180L)
                runCatching { Thread.sleep(drainMs) }
            }
        } catch (_: Throwable) {
            // Interrupted/stopped playback exits cleanly
        } finally {
            synchronized(trackLock) {
                if (activeAudioTrack === track) {
                    activeAudioTrack = null
                }
                runCatching {
                    if (track.playState == AudioTrack.PLAYSTATE_PLAYING) {
                        track.pause()
                    }
                    track.flush()
                    track.stop()
                }
                runCatching { track.release() }
            }
            abandonTransientFocus(focusHandle)
        }
    }

    private fun stopActiveAudioTrack() {
        synchronized(trackLock) {
            activeAudioTrack?.let { track ->
                runCatching {
                    if (track.playState == AudioTrack.PLAYSTATE_PLAYING) {
                        track.pause()
                    }
                    track.flush()
                    track.stop()
                }
            }
        }
    }

    private fun resolveEffectiveAppLocale(): Locale {
        val appLocales = appContext.resources.configuration.locales
        if (!appLocales.isEmpty) {
            appLocales[0]?.let { return it }
        }
        return Locale.getDefault()
    }

    private fun checkLanguageSupport(engine: TextToSpeech, requested: Locale): LanguageCheckResult {
        val primary = runCatching { engine.isLanguageAvailable(requested) }
            .getOrDefault(TextToSpeech.LANG_NOT_SUPPORTED)
        if (primary >= TextToSpeech.LANG_AVAILABLE) {
            return LanguageCheckResult.Ready(requested)
        }

        // Check language-only base (e.g., de-AT -> de)
        val baseStatus = if (requested.country.isNotEmpty() || requested.variant.isNotEmpty()) {
            val languageOnly = Locale.forLanguageTag(requested.language)
            val status = runCatching { engine.isLanguageAvailable(languageOnly) }
                .getOrDefault(TextToSpeech.LANG_NOT_SUPPORTED)
            if (status >= TextToSpeech.LANG_AVAILABLE) {
                return LanguageCheckResult.Ready(languageOnly)
            }
            status
        } else {
            primary
        }

        // Check other variants of the exact same language offered by the system TTS engine (never cross-language)
        val sameLanguageVariant = queryAvailableLocales(engine, requested).firstOrNull { candidate ->
            candidate.language.equals(requested.language, ignoreCase = true)
        }
        if (sameLanguageVariant != null) {
            return LanguageCheckResult.Ready(sameLanguageVariant)
        }

        return if (primary == TextToSpeech.LANG_MISSING_DATA || baseStatus == TextToSpeech.LANG_MISSING_DATA) {
            LanguageCheckResult.VoiceMissing(requested)
        } else {
            LanguageCheckResult.NotSupported(requested)
        }
    }

    private fun queryAvailableLocales(engine: TextToSpeech, displayLocale: Locale): List<Locale> {
        val fromLanguages = runCatching { engine.availableLanguages }.getOrNull().orEmpty()
        val fromVoices = runCatching { engine.voices?.mapNotNull { it.locale } }.getOrNull().orEmpty()

        val uniqueByTag = LinkedHashMap<String, Locale>()
        for (loc in fromLanguages + fromVoices) {
            val available = runCatching { engine.isLanguageAvailable(loc) }
                .getOrDefault(TextToSpeech.LANG_NOT_SUPPORTED) >= TextToSpeech.LANG_AVAILABLE
            if (available) {
                uniqueByTag.putIfAbsent(loc.toLanguageTag(), loc)
            }
        }
        return uniqueByTag.values.sortedBy { it.getDisplayName(displayLocale).lowercase(displayLocale) }
    }

    private fun publishStatus(snapshot: TtsStatusSnapshot) {
        lastSnapshot = snapshot
        onStatusChanged?.let { listener ->
            postToMain { listener(snapshot) }
        }
    }

    private sealed class LanguageCheckResult(val status: TtsAvailabilityStatus) {
        data class Ready(val resolvedLocale: Locale) : LanguageCheckResult(TtsAvailabilityStatus.READY)
        data class VoiceMissing(val requested: Locale) : LanguageCheckResult(TtsAvailabilityStatus.VOICE_MISSING)
        data class NotSupported(val requested: Locale) : LanguageCheckResult(TtsAvailabilityStatus.LANGUAGE_NOT_SUPPORTED)
        data class EngineUnavailable(val requested: Locale) : LanguageCheckResult(TtsAvailabilityStatus.ENGINE_UNAVAILABLE)
    }

    private fun requestTransientDuckFocus(): Any? {
        val listener = AudioManager.OnAudioFocusChangeListener { }
        val request = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK)
            .setAudioAttributes(speechAttributes)
            .setOnAudioFocusChangeListener(listener)
            .build()
        audioManager.requestAudioFocus(request)
        return request
    }

    private fun abandonTransientFocus(handle: Any?) {
        if (handle == null) return
        runCatching {
            if (handle is AudioFocusRequest) {
                audioManager.abandonAudioFocusRequest(handle)
            } else if (handle is AudioManager.OnAudioFocusChangeListener) {
                @Suppress("DEPRECATION")
                audioManager.abandonAudioFocus(handle)
            }
        }
    }

    private fun cleanupStaleTempFiles() {
        runCatching {
            appContext.cacheDir
                .listFiles { _, name -> name.startsWith(TEMP_WAV_PREFIX) && name.endsWith(".wav") }
                ?.forEach { it.delete() }
        }
    }

    private fun postToMain(block: () -> Unit) {
        if (Looper.myLooper() == Looper.getMainLooper()) {
            block()
        } else {
            mainHandler.post(block)
        }
    }

    private val utteranceListener = object : UtteranceProgressListener() {
        override fun onStart(utteranceId: String?) = Unit

        override fun onBeginSynthesis(
            utteranceId: String?,
            sampleRateInHz: Int,
            audioFormat: Int,
            channelCount: Int,
        ) {
            if (utteranceId == null) return
            synthesisSessions[utteranceId]?.apply {
                this.sampleRateHz = sampleRateInHz
                this.audioFormat = audioFormat
                this.channelCount = channelCount
            }
        }

        override fun onAudioAvailable(utteranceId: String?, audio: ByteArray?) {
            if (utteranceId == null || audio == null || audio.isEmpty()) return
            synthesisSessions[utteranceId]?.appendAudio(audio)
        }

        override fun onDone(utteranceId: String?) {
            if (utteranceId == null) return
            if (utteranceId.startsWith("zp_radio_")) {
                completeRadioSynthesis(utteranceId, succeeded = true)
                return
            }
            val cueMeta = plainFallbackCloseCues.remove(utteranceId) ?: return
            val (cueGen, cueVolume) = cueMeta
            if (!closed.get() && generation.get() == cueGen) {
                audioExecutor.execute {
                    if (!closed.get() && generation.get() == cueGen) {
                        val closeCue = RadioAudioProcessor.synthesizePttCuePcm16(
                            isOpen = false,
                            sampleRateHz = CUE_SAMPLE_RATE_HZ,
                            volume = cueVolume,
                        )
                        playPcm16Sync(closeCue, CUE_SAMPLE_RATE_HZ, cueGen)
                    }
                }
            }
        }

        @Deprecated("Deprecated in API 21")
        override fun onError(utteranceId: String?) {
            if (utteranceId == null) return
            plainFallbackCloseCues.remove(utteranceId)
            if (utteranceId.startsWith("zp_radio_")) {
                completeRadioSynthesis(utteranceId, succeeded = false)
            }
        }

        override fun onError(utteranceId: String?, errorCode: Int) {
            if (utteranceId == null) return
            plainFallbackCloseCues.remove(utteranceId)
            if (utteranceId.startsWith("zp_radio_")) {
                completeRadioSynthesis(utteranceId, succeeded = false)
            }
        }

        override fun onStop(utteranceId: String?, interrupted: Boolean) {
            if (utteranceId == null) return
            plainFallbackCloseCues.remove(utteranceId)
            synthesisSessions.remove(utteranceId)?.let { session ->
                session.completed.set(true)
                session.deleteTempFile()
            }
        }
    }

    private enum class InitState {
        IDLE,
        INITIALIZING,
        READY,
    }

    private data class SpeakRequest(
        val text: String,
        val locale: Locale,
        val radioStyle: Boolean,
        val soundCues: Boolean,
        val volume: Float,
    )

    private class SynthesisSession(
        val generation: Long,
        val request: SpeakRequest,
        val tempWavFile: File,
    ) {
        val completed = AtomicBoolean(false)

        @Volatile
        var sampleRateHz: Int = 0

        @Volatile
        var audioFormat: Int = AudioFormat.ENCODING_PCM_16BIT

        @Volatile
        var channelCount: Int = 1

        private val bufferLock = Any()
        private val audioBytes = ByteArrayOutputStream()

        fun appendAudio(chunk: ByteArray) {
            synchronized(bufferLock) {
                if (audioBytes.size() + chunk.size <= MAX_CALLBACK_PCM_BYTES) {
                    audioBytes.write(chunk)
                }
            }
        }

        fun snapshotAudioBytes(): ByteArray = synchronized(bufferLock) {
            audioBytes.toByteArray()
        }

        fun deleteTempFile() {
            runCatching { if (tempWavFile.exists()) tempWavFile.delete() }
        }
    }

    private companion object {
        const val TEMP_WAV_PREFIX = "zp_tts_"
        const val MAX_UTTERANCE_CHARS = 200
        const val GLOBAL_COOLDOWN_MS = 1_500L
        const val SAME_TEXT_COOLDOWN_MS = 12_000L
        const val SYNTHESIS_TIMEOUT_MS = 4_000L
        const val MAX_CALLBACK_PCM_BYTES = 2 * 1024 * 1024
        const val MAX_WAV_BYTES = 4L * 1024L * 1024L
        const val STREAM_CHUNK_SAMPLES = 1024
        const val CUE_SAMPLE_RATE_HZ = 22_050
        const val RADIO_SPEECH_RATE = 1.05f
        const val NORMAL_SPEECH_RATE = 1.0f

        fun speakQuickAnnouncement(context: Context, text: String) {
            runCatching {
                val controller = RadioSpeechController(context)
                controller.speak(text)
            }
        }
    }
}
