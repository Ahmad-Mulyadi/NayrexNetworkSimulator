package com.example.audio

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.media.MediaPlayer
import android.os.Bundle
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.speech.tts.Voice
import android.util.Log
import com.example.R
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.util.Locale
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.sin
import kotlin.random.Random

enum class SoundEffect {
    UI_CLICK,
    CASH_REGISTER,
    NOTIFICATION,
    PHONE_RING,
    MINIGAME_SUCCESS,
    MINIGAME_ERROR,
    ROUTER_BEEP,
    WORK_REPAIR,
    DOOR_CHIME,
    THUNDER,
    PRINTER_RECEIPT,
    SOLDER_SPARK,
    CRIMP_SNAP,
    BRUSH_CLEAN,
    SCREW_TURN,
    BOLT_DROP_TRAY,
    CASING_SNAP,
    PCB_THUD,
    METER_DIAL,
    WIRE_SNIP,
    COMPONENT_PICK,
    COMPONENT_SNAP,
    CABLE_RUSTLE,
    LADDER_STEP
}

class VoiceAndAudioManager(context: Context) : TextToSpeech.OnInitListener {

    private val appContext = context.applicationContext
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var tts: TextToSpeech? = null
    private var ttsReady = false

    private var defaultIdVoice: Voice? = null
    private var femaleVoices: List<Voice> = emptyList()
    private var maleVoices: List<Voice> = emptyList()

    @Volatile
    var voiceVolume: Float = 0.85f

    @Volatile
    var sfxVolume: Float = 0.80f

    @Volatile
    var musicVolume: Float = 0.60f

    @Volatile
    var ambienceVolume: Float = 0.70f

    @Volatile
    private var musicPaused: Boolean = false

    @Volatile
    private var rainAmbienceIntensity: Float = 0f

    @Volatile
    private var isVoiceSpeaking: Boolean = false

    @Volatile
    private var released: Boolean = false

    private var musicJob: Job? = null

    init {
        try {
            tts = TextToSpeech(appContext, this)
        } catch (e: Exception) {
            Log.w("VoiceAudio", "TTS init unavailable", e)
        }
        startBackgroundMusicLoop()
    }

    override fun onInit(status: Int) {
        if (status == TextToSpeech.SUCCESS) {
            val idLocale = Locale.Builder().setLanguage("id").setRegion("ID").build()
            val result = tts?.setLanguage(idLocale)
            ttsReady = result != TextToSpeech.LANG_MISSING_DATA &&
                result != TextToSpeech.LANG_NOT_SUPPORTED
            if (!ttsReady) {
                tts?.setLanguage(Locale.getDefault())
                ttsReady = true
            }

            discoverNaturalVoices()

            tts?.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                override fun onStart(utteranceId: String?) {
                    isVoiceSpeaking = true
                }

                override fun onDone(utteranceId: String?) {
                    if (utteranceId?.endsWith("_end") == true) {
                        isVoiceSpeaking = false
                    }
                }

                @Deprecated("Deprecated in Java")
                override fun onError(utteranceId: String?) {
                    isVoiceSpeaking = false
                }
            })
        }
    }

    private fun discoverNaturalVoices() {
        val voices = try {
            tts?.voices?.toList().orEmpty()
        } catch (_: Exception) {
            emptyList()
        }
        val idVoices = voices
            .filter {
                val lang = it.locale?.language?.lowercase().orEmpty()
                lang == "id" || lang == "in"
            }
            .sortedWith(
                compareByDescending<Voice> { !it.isNetworkConnectionRequired }
                    .thenByDescending { it.quality }
                    .thenBy { it.latency }
            )

        if (idVoices.isNotEmpty()) {
            defaultIdVoice = idVoices.firstOrNull()
            // Google Indonesian TTS standard Wavenet/Neural voice code conventions:
            // idc / ide / dfz -> female timbre; idd / idf -> male timbre
            val females = idVoices.filter { v ->
                val n = v.name.lowercase()
                n.contains("idc") || n.contains("ide") || n.contains("dfz") || n.contains("female")
            }
            val males = idVoices.filter { v ->
                val n = v.name.lowercase()
                n.contains("idd") || n.contains("idf") || n.contains("male")
            }
            femaleVoices = if (females.isNotEmpty()) females else idVoices
            maleVoices = if (males.isNotEmpty()) males else idVoices
        }
    }

    fun setMusicPaused(paused: Boolean) {
        musicPaused = paused
    }

    fun setWeatherAmbience(rainIntensity: Float) {
        rainAmbienceIntensity = rainIntensity.coerceIn(0f, 1f)
    }

    /**
     * Speaks dialogue using natural Indonesian voice selection and human-like phrasing/prosody.
     * Tutorial voice ("derrex") uses crisp clear intonation; customers & staff use human conversational phrasing.
     */
    fun speakDialogue(
        text: String,
        voiceType: String = "derrex"
    ) {
        if (voiceVolume <= 0.02f || text.isBlank() || !ttsReady) return

        try {
            val isHumanActor = voiceType != "derrex"
            val chosenVoice = when (voiceType) {
                "customer_female" -> femaleVoices.firstOrNull() ?: defaultIdVoice
                "customer_male", "tech" -> maleVoices.firstOrNull() ?: defaultIdVoice
                else -> defaultIdVoice
            }
            if (chosenVoice != null) {
                tts?.voice = chosenVoice
            }

            if (!isHumanActor) {
                // Standard clear tutorial voice for Derrex
                tts?.setPitch(0.98f)
                tts?.setSpeechRate(1.02f)
                val params = Bundle().apply {
                    putFloat(TextToSpeech.Engine.KEY_PARAM_VOLUME, voiceVolume)
                }
                tts?.speak(text, TextToSpeech.QUEUE_FLUSH, params, "nayrex_tut_${System.currentTimeMillis()}_end")
                return
            }

            // Human-like natural conversational phrasing for customers and technicians:
            // 1. Expand abbreviations into spoken Indonesian words
            // 2. Split into breath clauses with subtle micro-pauses & organic pitch/rate variation
            val spokenText = normalizeIndonesianSpeech(text)
            val clauses = splitIntoSpeechClauses(spokenText)
            if (clauses.isEmpty()) return

            val basePitch = when (voiceType) {
                "customer_female" -> if (femaleVoices != maleVoices) 1.01f else 1.11f
                "customer_male" -> if (femaleVoices != maleVoices) 0.94f else 0.90f
                "tech" -> 0.97f
                else -> 0.98f
            }
            val baseRate = when (voiceType) {
                "customer_female" -> 0.98f
                "customer_male" -> 0.95f
                "tech" -> 1.01f
                else -> 1.0f
            }

            val stamp = System.currentTimeMillis()
            clauses.forEachIndexed { idx, clause ->
                val isFirst = idx == 0
                val isLast = idx == clauses.lastIndex
                val jitterPitch = (Random.nextFloat() - 0.5f) * 0.04f
                val questionLift = if (clause.endsWith("?")) 0.04f else 0f
                val clausePitch = (basePitch + jitterPitch + questionLift).coerceIn(0.84f, 1.18f)
                val clauseRate = (baseRate + (Random.nextFloat() - 0.5f) * 0.05f).coerceIn(0.88f, 1.10f)

                tts?.setPitch(clausePitch)
                tts?.setSpeechRate(clauseRate)

                val params = Bundle().apply {
                    putFloat(TextToSpeech.Engine.KEY_PARAM_VOLUME, voiceVolume)
                }
                val utteranceId = if (isLast) "nayrex_human_${stamp}_${idx}_end" else "nayrex_human_${stamp}_$idx"
                tts?.speak(
                    clause,
                    if (isFirst) TextToSpeech.QUEUE_FLUSH else TextToSpeech.QUEUE_ADD,
                    params,
                    utteranceId
                )

                if (!isLast) {
                    val pauseMs = when {
                        clause.endsWith("?") || clause.endsWith("!") || clause.endsWith(".") -> 170L
                        else -> 95L
                    }
                    tts?.playSilentUtterance(pauseMs, TextToSpeech.QUEUE_ADD, "nayrex_pause_${stamp}_$idx")
                }
            }
        } catch (e: Exception) {
            isVoiceSpeaking = false
            Log.w("VoiceAudio", "TTS speak error", e)
        }
    }

    private fun normalizeIndonesianSpeech(raw: String): String {
        return raw
            .replace(Regex("Rp\\s*([0-9.,]+)rb", RegexOption.IGNORE_CASE), "$1 ribu rupiah")
            .replace(Regex("Rp\\s*([0-9.,]+)jt", RegexOption.IGNORE_CASE), "$1 juta rupiah")
            .replace(Regex("\\bRp\\s*"), "rupiah ")
            .replace(Regex("\\bMbps\\b", RegexOption.IGNORE_CASE), "megabit per detik")
            .replace(Regex("\\bWiFi\\b", RegexOption.IGNORE_CASE), "waifai")
            .replace(Regex("\\bONT\\b"), "modem optik")
            .replace(Regex("\\bOLT\\b"), "pusat jaringan")
            .replace(Regex("\\bCCTV\\b"), "kamera pengawas")
            .replace(Regex("\\bPC\\b"), "komputer")
            .replace(Regex("\\bCS\\b"), "customer service")
            .replace(Regex("\\bSLA\\b"), "kualitas koneksi")
            .replace("•", ",")
            .replace("—", ", ")
            .trim()
    }

    private fun splitIntoSpeechClauses(text: String): List<String> {
        val rawParts = text.split(Regex("(?<=[.!?,;])\\s+"))
            .map { it.trim() }
            .filter { it.isNotEmpty() }
        if (rawParts.size <= 1) return rawParts

        // Merge overly short fragments (< 3 words) with neighbors for smoother natural flow
        val merged = mutableListOf<String>()
        var buffer = ""
        for (part in rawParts) {
            buffer = if (buffer.isEmpty()) part else "$buffer $part"
            if (buffer.split(" ").size >= 4 || part.endsWith(".") || part.endsWith("!") || part.endsWith("?")) {
                merged += buffer
                buffer = ""
            }
        }
        if (buffer.isNotEmpty()) {
            if (merged.isNotEmpty() && buffer.split(" ").size < 3) {
                merged[merged.lastIndex] = "${merged.last()} $buffer"
            } else {
                merged += buffer
            }
        }
        return merged
    }

    fun stopVoice() {
        isVoiceSpeaking = false
        try {
            tts?.stop()
        } catch (_: Exception) {
        }
    }

    private fun startBackgroundMusicLoop() {
        musicJob?.cancel()
        musicJob = scope.launch(Dispatchers.Default) {
            val sampleRate = 22050
            val chunkSamples = 2048
            val minBuf = AudioTrack.getMinBufferSize(
                sampleRate,
                AudioFormat.CHANNEL_OUT_MONO,
                AudioFormat.ENCODING_PCM_16BIT
            ).coerceAtLeast(chunkSamples * 4)

            var track: AudioTrack? = null
            try {
                track = AudioTrack.Builder()
                    .setAudioAttributes(
                        AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_GAME)
                            .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                            .build()
                    )
                    .setAudioFormat(
                        AudioFormat.Builder()
                            .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                            .setSampleRate(sampleRate)
                            .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                            .build()
                    )
                    .setBufferSizeInBytes(minBuf)
                    .setTransferMode(AudioTrack.MODE_STREAM)
                    .build()
                track.play()
            } catch (e: Exception) {
                Log.w("VoiceAudio", "Ambient music AudioTrack init failed", e)
                return@launch
            }

            // Cozy 4-bar Lo-Fi Tech-Sim chord progression: Cmaj9 -> Am9 -> Fmaj7 -> G6
            val chords = arrayOf(
                doubleArrayOf(130.81, 261.63, 329.63, 392.00, 493.88, 587.33), // Cmaj9
                doubleArrayOf(110.00, 220.00, 261.63, 329.63, 392.00, 493.88), // Am9
                doubleArrayOf(87.31, 174.61, 220.00, 261.63, 329.63, 440.00),  // Fmaj7
                doubleArrayOf(98.00, 196.00, 246.94, 293.66, 329.63, 440.00)   // G6
            )
            // Gentle calm pentatonic melody notes (Hz) per 8th-step across 4 bars (32 steps)
            val melodyNotes = doubleArrayOf(
                523.25, 0.0, 659.25, 587.33, 523.25, 0.0, 493.88, 0.0,
                440.00, 0.0, 523.25, 587.33, 659.25, 0.0, 523.25, 0.0,
                349.23, 0.0, 440.00, 523.25, 587.33, 0.0, 523.25, 440.00,
                392.00, 0.0, 493.88, 587.33, 659.25, 0.0, 587.33, 0.0
            )

            val barDurationSec = 3.2 // ~75 BPM 4/4 warm chill pace
            val stepDurationSec = barDurationSec / 8.0
            val pcm = ShortArray(chunkSamples)
            var sampleCursor = 0L
            var smoothedGain = 0f

            while (isActive && !released) {
                val targetGain = if (musicPaused || musicVolume <= 0.01f) {
                    0f
                } else {
                    val duck = if (isVoiceSpeaking) 0.30f else 1.0f
                    musicVolume.coerceIn(0f, 1f) * duck * 0.24f
                }

                val hasAmbience = rainAmbienceIntensity > 0.05f && ambienceVolume > 0.02f
                if (smoothedGain < 0.001f && targetGain < 0.001f && !hasAmbience) {
                    // Sleep lightly while muted/paused to avoid wasting battery
                    delay(120L)
                    continue
                }

                    val targetRain = if (musicPaused) 0f else rainAmbienceIntensity * ambienceVolume.coerceIn(0f, 1f) * 0.16f
                    var rainLP = 0.0
                    for (i in 0 until chunkSamples) {
                        smoothedGain += (targetGain - smoothedGain) * 0.0025f
                        val t = sampleCursor.toDouble() / sampleRate.toDouble()
                        val cyclePos = (t / (barDurationSec * chords.size))
                        val barFloat = (cyclePos - kotlin.math.floor(cyclePos)) * chords.size
                        val barIdx = barFloat.toInt().coerceIn(0, chords.lastIndex)
                        val barLocalSec = (barFloat - barIdx) * barDurationSec

                        val attack = (barLocalSec / 0.28).coerceIn(0.0, 1.0)
                        val release = ((barDurationSec - barLocalSec) / 0.35).coerceIn(0.0, 1.0)
                        val padEnv = attack * release * (0.65 + 0.35 * exp(-0.45 * barLocalSec))

                        val chord = chords[barIdx]
                        var sample = 0.0
                        sample += sin(2.0 * PI * chord[0] * t) * 0.32 * padEnv
                        for (v in 1 until chord.size) {
                            val f = chord[v]
                            val harmonic = sin(2.0 * PI * f * t) + 0.16 * sin(2.0 * PI * f * 2.0 * t) * exp(-1.2 * barLocalSec)
                            sample += harmonic * 0.12 * padEnv
                        }

                        val stepIdx = ((t / stepDurationSec).toLong() % melodyNotes.size).toInt()
                        val stepLocalSec = t - kotlin.math.floor(t / stepDurationSec) * stepDurationSec
                        val melFreq = melodyNotes[stepIdx]
                        if (melFreq > 0.0 && stepLocalSec < stepDurationSec * 1.4) {
                            val pluckEnv = (stepLocalSec / 0.015).coerceIn(0.0, 1.0) * exp(-4.8 * stepLocalSec)
                            sample += (sin(2.0 * PI * melFreq * t) + 0.12 * sin(2.0 * PI * melFreq * 3.0 * t) * exp(-12.0 * stepLocalSec)) * 0.16 * pluckEnv
                        }

                        val noise = (Random.nextDouble() * 2.0 - 1.0)
                        rainLP = rainLP * 0.86 + noise * 0.14
                        val mixed = (sample * smoothedGain + rainLP * targetRain).coerceIn(-0.85, 0.85)
                        pcm[i] = (mixed * Short.MAX_VALUE).toInt().toShort()
                        sampleCursor++
                    }

                try {
                    track.write(pcm, 0, pcm.size)
                } catch (_: Exception) {
                    break
                }
            }

            try {
                track.pause()
                track.flush()
                track.release()
            } catch (_: Exception) {
            }
        }
    }

    private val activeSfxCount = java.util.concurrent.atomic.AtomicInteger(0)
    private val lastSfxMs = java.util.concurrent.ConcurrentHashMap<SoundEffect, Long>()

    fun playSfx(effect: SoundEffect) {
        val vol = sfxVolume
        if (vol <= 0.02f || released) return
        val nowMs = System.currentTimeMillis()
        val prevMs = lastSfxMs[effect] ?: 0L
        val minCooldown = if (effect == SoundEffect.SCREW_TURN || effect == SoundEffect.CABLE_RUSTLE) 65L else 95L
        if (nowMs - prevMs < minCooldown) return
        lastSfxMs[effect] = nowMs
        if (activeSfxCount.get() >= 3) return
        scope.launch {
            if (activeSfxCount.incrementAndGet() > 4) {
                activeSfxCount.decrementAndGet()
                return@launch
            }
            try {
                when (effect) {
                    SoundEffect.UI_CLICK -> playTone(760.0, 42, vol * 0.34f)
                SoundEffect.ROUTER_BEEP -> playTone(1240.0, 75, vol * 0.45f)
                SoundEffect.WORK_REPAIR -> {
                    playTone(520.0, 60, vol * 0.35f)
                    playTone(640.0, 60, vol * 0.35f)
                }
                SoundEffect.MINIGAME_ERROR -> playTone(210.0, 180, vol * 0.5f)
                SoundEffect.CASH_REGISTER -> {
                    playTone(1046.5, 90, vol * 0.55f)
                    playTone(1567.98, 170, vol * 0.55f)
                }
                SoundEffect.NOTIFICATION -> {
                    playTone(880.0, 80, vol * 0.45f)
                    playTone(1174.66, 120, vol * 0.45f)
                }
                SoundEffect.MINIGAME_SUCCESS -> {
                    playTone(587.33, 80, vol * 0.5f)
                    playTone(783.99, 80, vol * 0.5f)
                    playTone(1174.66, 160, vol * 0.55f)
                }
                SoundEffect.PHONE_RING -> {
                    playTone(698.46, 120, vol * 0.45f)
                    playTone(880.0, 140, vol * 0.45f)
                }
                SoundEffect.DOOR_CHIME -> {
                    playDoorBellMp3(vol * 0.85f)
                }
                SoundEffect.THUNDER -> {
                    playNoiseBurst(540, vol * 0.55f, lowPass = 0.94)
                }
                SoundEffect.PRINTER_RECEIPT -> {
                    playNoiseBurst(210, vol * 0.28f, lowPass = 0.60)
                    playTone(1480.0, 45, vol * 0.25f)
                }
                SoundEffect.SOLDER_SPARK -> {
                    playNoiseBurst(95, vol * 0.34f, lowPass = 0.45)
                }
                SoundEffect.CRIMP_SNAP -> {
                    playTone(920.0, 35, vol * 0.45f)
                    playTone(1380.0, 45, vol * 0.38f)
                }
                SoundEffect.BRUSH_CLEAN -> {
                    playNoiseBurst(115, vol * 0.25f, lowPass = 0.55)
                }
                SoundEffect.SCREW_TURN -> {
                    val f = 410.0 + Random.nextDouble(-35.0, 45.0)
                    playTone(f, 38, vol * 0.30f)
                    playTone(f * 1.26, 32, vol * 0.26f)
                }
                SoundEffect.BOLT_DROP_TRAY -> {
                    val f = 1850.0 + Random.nextDouble(-140.0, 180.0)
                    playTone(f, 28, vol * 0.36f)
                    playTone(f * 1.18, 22, vol * 0.24f)
                }
                SoundEffect.CASING_SNAP -> {
                    playNoiseBurst(45, vol * 0.28f, lowPass = 0.35)
                    playTone(320.0 + Random.nextDouble(-20.0, 20.0), 55, vol * 0.42f)
                }
                SoundEffect.PCB_THUD -> {
                    playTone(175.0 + Random.nextDouble(-15.0, 15.0), 65, vol * 0.44f)
                }
                SoundEffect.METER_DIAL -> {
                    playTone(1120.0 + Random.nextDouble(-60.0, 60.0), 26, vol * 0.38f)
                }
                SoundEffect.WIRE_SNIP -> {
                    playNoiseBurst(38, vol * 0.32f, lowPass = 0.28)
                    playTone(1540.0, 24, vol * 0.30f)
                }
                SoundEffect.COMPONENT_PICK -> {
                    playTone(680.0 + Random.nextDouble(-35.0, 35.0), 28, vol * 0.32f)
                }
                SoundEffect.COMPONENT_SNAP -> {
                    playTone(860.0, 24, vol * 0.42f)
                    playTone(1320.0, 42, vol * 0.38f)
                }
                SoundEffect.CABLE_RUSTLE -> {
                    playNoiseBurst(70, vol * 0.26f, lowPass = 0.62)
                }
                SoundEffect.LADDER_STEP -> {
                    playTone(215.0 + Random.nextDouble(-15.0, 20.0), 40, vol * 0.36f)
                    playNoiseBurst(26, vol * 0.24f, lowPass = 0.42)
                }
                }
            } finally {
                activeSfxCount.decrementAndGet()
            }
        }
    }

    private fun playNoiseBurst(durationMs: Int, gain: Float, lowPass: Double = 0.7) {
        if (released) return
        val sampleRate = 22050
        val count = (sampleRate * durationMs / 1000).coerceAtLeast(1)
        val samples = ShortArray(count)
        var lp = 0.0
        for (i in 0 until count) {
            val env = exp(-3.4 * i / count)
            val white = Random.nextDouble() * 2.0 - 1.0
            lp = lp * lowPass + white * (1.0 - lowPass)
            val wave = lp * env * gain
            samples[i] = (wave.coerceIn(-1.0, 1.0) * Short.MAX_VALUE).toInt().toShort()
        }
        try {
            val track = AudioTrack.Builder()
                .setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_GAME)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                        .build()
                )
                .setAudioFormat(
                    AudioFormat.Builder()
                        .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                        .setSampleRate(sampleRate)
                        .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                        .build()
                )
                .setBufferSizeInBytes(samples.size * 2)
                .setTransferMode(AudioTrack.MODE_STATIC)
                .build()
            track.write(samples, 0, samples.size)
            track.play()
            Thread.sleep(abs(durationMs.toLong()) + 30L)
            track.release()
        } catch (_: Exception) {
        }
    }

    private fun playTone(freqHz: Double, durationMs: Int, gain: Float) {
        if (released) return
        val sampleRate = 22050
        val count = (sampleRate * durationMs / 1000).coerceAtLeast(1)
        val samples = ShortArray(count)
        for (i in 0 until count) {
            val t = i.toDouble() / sampleRate
            val env = exp(-4.5 * i / count) * (i.toDouble() / (sampleRate * 0.006)).coerceIn(0.0, 1.0)
            val wave = sin(2.0 * PI * freqHz * t) * env * gain
            samples[i] = (wave.coerceIn(-1.0, 1.0) * Short.MAX_VALUE).toInt().toShort()
        }
        try {
            val track = AudioTrack.Builder()
                .setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_GAME)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                        .build()
                )
                .setAudioFormat(
                    AudioFormat.Builder()
                        .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                        .setSampleRate(sampleRate)
                        .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                        .build()
                )
                .setBufferSizeInBytes(samples.size * 2)
                .setTransferMode(AudioTrack.MODE_STATIC)
                .build()
            track.write(samples, 0, samples.size)
            track.play()
            Thread.sleep(abs(durationMs.toLong()) + 30L)
            track.release()
        } catch (_: Exception) {
        }
    }

    private fun playDoorBellChime(gain: Float) {
        if (released) return
        val sampleRate = 22050
        val durationMs = 460
        val count = sampleRate * durationMs / 1000
        val samples = ShortArray(count)
        val noteSwitchSample = (sampleRate * 0.14).toInt()
        for (i in 0 until count) {
            val t1 = i.toDouble() / sampleRate
            val env1 = exp(-7.5 * t1) * (t1 / 0.004).coerceIn(0.0, 1.0)
            val bell1 = (sin(2.0 * PI * 1318.5 * t1) + 0.35 * sin(2.0 * PI * 2637.0 * t1) + 0.18 * sin(2.0 * PI * 3639.0 * t1)) * env1
            val bell2 = if (i >= noteSwitchSample) {
                val t2 = (i - noteSwitchSample).toDouble() / sampleRate
                val env2 = exp(-6.2 * t2) * (t2 / 0.004).coerceIn(0.0, 1.0)
                (sin(2.0 * PI * 987.77 * t2) + 0.35 * sin(2.0 * PI * 1975.5 * t2) + 0.18 * sin(2.0 * PI * 2726.0 * t2)) * env2
            } else 0.0
            val mixed = (bell1 + bell2) * gain * 0.55
            samples[i] = (mixed.coerceIn(-1.0, 1.0) * Short.MAX_VALUE).toInt().toShort()
        }
        try {
            val track = AudioTrack.Builder()
                .setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_GAME)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                        .build()
                )
                .setAudioFormat(
                    AudioFormat.Builder()
                        .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                        .setSampleRate(sampleRate)
                        .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                        .build()
                )
                .setBufferSizeInBytes(samples.size * 2)
                .setTransferMode(AudioTrack.MODE_STATIC)
                .build()
            track.write(samples, 0, samples.size)
            track.play()
            Thread.sleep(durationMs.toLong() + 30L)
            track.release()
        } catch (_: Exception) {
        }
    }

    @Volatile
    private var activeDoorBellPlayer: MediaPlayer? = null

    private fun playDoorBellMp3(gain: Float) {
        if (released) return
        try {
            activeDoorBellPlayer?.let { prev ->
                try {
                    if (prev.isPlaying) prev.stop()
                    prev.release()
                } catch (_: Exception) {
                }
                activeDoorBellPlayer = null
            }
            val mp = MediaPlayer.create(appContext, R.raw.door_bell)
            if (mp == null) {
                playDoorBellChime(gain * 0.65f)
                return
            }
            val v = gain.coerceIn(0f, 1f)
            mp.setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_GAME)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                    .build()
            )
            mp.setVolume(v, v)
            mp.setOnCompletionListener { player ->
                try {
                    player.release()
                } catch (_: Exception) {
                }
                if (activeDoorBellPlayer === player) {
                    activeDoorBellPlayer = null
                }
            }
            mp.setOnErrorListener { player, _, _ ->
                try {
                    player.release()
                } catch (_: Exception) {
                }
                if (activeDoorBellPlayer === player) {
                    activeDoorBellPlayer = null
                }
                true
            }
            activeDoorBellPlayer = mp
            mp.start()
        } catch (_: Exception) {
            playDoorBellChime(gain * 0.65f)
        }
    }

    fun release() {
        released = true
        musicJob?.cancel()
        try {
            activeDoorBellPlayer?.let {
                if (it.isPlaying) it.stop()
                it.release()
            }
            activeDoorBellPlayer = null
        } catch (_: Exception) {
        }
        try {
            tts?.stop()
            tts?.shutdown()
        } catch (_: Exception) {
        }
        scope.cancel()
    }
}
