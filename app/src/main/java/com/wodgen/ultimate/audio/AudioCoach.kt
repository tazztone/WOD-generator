package com.wodgen.ultimate.audio

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioTrack
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.speech.tts.TextToSpeech
import java.util.Locale
import java.util.concurrent.Executors
import kotlin.math.PI
import kotlin.math.sin

class AudioCoach(context: Context) {
    private val appContext = context.applicationContext
    private val audioManager = appContext.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
    private val executor = Executors.newSingleThreadExecutor()
    private val mainHandler = Handler(Looper.getMainLooper())
    private val ttsLock = Any()
    private var tts: TextToSpeech? = null
    private var lastAppliedLang: String? = null
    private var released = false

    @Volatile
    private var ttsReady = false

    @Volatile
    var volume: Float = 0.7f

    init {
        synchronized(ttsLock) {
            tts = TextToSpeech(appContext) { status ->
                synchronized(ttsLock) {
                    if (!released) {
                        ttsReady = status == TextToSpeech.SUCCESS
                    }
                }
            }
        }
    }

    private fun localeFor(lang: String): Locale {
        val sys = Locale.getDefault()
        if (sys.language.equals(lang, ignoreCase = true)) {
            return sys
        }
        return when (lang) {
            "de" -> Locale.GERMAN
            "es" -> Locale.forLanguageTag("es-ES")
            "fr" -> Locale.FRENCH
            "pt" -> Locale.forLanguageTag("pt-BR")
            else -> Locale.US
        }
    }

    fun speak(text: String, lang: String) {
        if (volume <= 0f || text.isBlank()) return
        synchronized(ttsLock) {
            if (released || !ttsReady) return
            val engine = tts ?: return
            if (lastAppliedLang != lang) {
                val target = localeFor(lang)
                val availability = engine.setLanguage(target)
                if (availability == TextToSpeech.LANG_MISSING_DATA || availability == TextToSpeech.LANG_NOT_SUPPORTED) {
                    if (target != Locale.US) {
                        val fallback = engine.setLanguage(Locale.US)
                        if (fallback == TextToSpeech.LANG_MISSING_DATA || fallback == TextToSpeech.LANG_NOT_SUPPORTED) {
                            return
                        }
                    } else {
                        return
                    }
                }
                lastAppliedLang = lang
                engine.setSpeechRate(1.08f)
            }
            val params = android.os.Bundle().apply {
                putFloat(TextToSpeech.Engine.KEY_PARAM_VOLUME, volume.coerceIn(0f, 1f))
            }
            engine.speak(text, TextToSpeech.QUEUE_ADD, params, "wod-${System.nanoTime()}")
        }
    }

    fun clearSpeechQueue() {
        mainHandler.removeCallbacksAndMessages(null)
        synchronized(ttsLock) {
            tts?.stop()
        }
    }

    private fun requestTransientDuck(attrs: AudioAttributes): AudioFocusRequest? {
        val mgr = audioManager ?: return null
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val req = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK)
                .setAudioAttributes(attrs)
                .setOnAudioFocusChangeListener { }
                .build()
            mgr.requestAudioFocus(req)
            req
        } else {
            @Suppress("DEPRECATION")
            mgr.requestAudioFocus(null, AudioManager.STREAM_MUSIC, AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK)
            null
        }
    }

    private fun abandonFocus(req: AudioFocusRequest?) {
        val mgr = audioManager ?: return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && req != null) {
            mgr.abandonAudioFocusRequest(req)
        } else {
            @Suppress("DEPRECATION")
            mgr.abandonAudioFocus(null)
        }
    }

    private fun playTone(freqHz: Double, durationMs: Int, volumeMult: Float = 1.0f, square: Boolean = false) {
        val gain = (volume * volumeMult).coerceIn(0f, 1f)
        if (gain <= 0f || executor.isShutdown || released) return
        runCatching {
            executor.execute {
                runCatching {
                    val sampleRate = 22050
                    val numSamples = (sampleRate * durationMs) / 1000
                    val samples = ShortArray(numSamples)
                    val fadeSamples = minOf(numSamples / 10, 220)
                    for (i in 0 until numSamples) {
                        val phase = 2.0 * PI * i * freqHz / sampleRate
                        val wave = if (square) (if (sin(phase) >= 0.0) 0.65 else -0.65) else sin(phase)
                        val env = when {
                            i < fadeSamples -> i.toDouble() / fadeSamples
                            i > numSamples - fadeSamples -> (numSamples - i).toDouble() / fadeSamples
                            else -> 1.0
                        }
                        samples[i] = (wave * env * gain * 0.45 * Short.MAX_VALUE).toInt().toShort()
                    }
                    val attrs = AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_MEDIA)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                        .build()
                    val focusReq = requestTransientDuck(attrs)
                    val track = AudioTrack.Builder()
                        .setAudioAttributes(attrs)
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
                    try {
                        track.write(samples, 0, samples.size)
                        track.play()
                        Thread.sleep(durationMs.toLong() + 60L)
                        track.stop()
                    } finally {
                        track.release()
                        abandonFocus(focusReq)
                    }
                }
            }
        }
    }

    fun playCountdown() = playTone(440.0, 150, 0.8f)
    fun playStart() = playTone(880.0, 480, 1.0f, square = true)
    fun playRound() = playTone(660.0, 280, 0.75f)
    fun playHalfway() {
        playTone(523.0, 110, 0.65f)
        mainHandler.postDelayed({ playTone(659.0, 110, 0.65f) }, 150)
    }
    fun playEnd() {
        playTone(440.0, 190, 1.0f, square = true)
        mainHandler.postDelayed({ playTone(440.0, 190, 1.0f, square = true) }, 250)
        mainHandler.postDelayed({ playTone(880.0, 650, 1.0f, square = true) }, 500)
    }

    @Suppress("DEPRECATION")
    private fun vibrator(): Vibrator? {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val vm = appContext.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager
            vm?.defaultVibrator
        } else {
            appContext.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
        }
    }

    fun vibrateLight() = vibrateOneShot(45L, 110)
    fun vibrateMedium() = vibrateOneShot(140L, 180)
    fun vibrateStart() = vibratePattern(longArrayOf(0, 180, 100, 180))
    fun vibrateEnd() = vibratePattern(longArrayOf(0, 380, 160, 380))

    @Suppress("DEPRECATION")
    private fun vibrateOneShot(durationMs: Long, amplitude: Int) {
        val v = vibrator() ?: return
        if (!v.hasVibrator()) return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            v.vibrate(VibrationEffect.createOneShot(durationMs, amplitude))
        } else {
            v.vibrate(durationMs)
        }
    }

    @Suppress("DEPRECATION")
    private fun vibratePattern(pattern: LongArray) {
        val v = vibrator() ?: return
        if (!v.hasVibrator()) return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            v.vibrate(VibrationEffect.createWaveform(pattern, -1))
        } else {
            v.vibrate(pattern, -1)
        }
    }

    fun release() {
        mainHandler.removeCallbacksAndMessages(null)
        synchronized(ttsLock) {
            released = true
            ttsReady = false
            tts?.stop()
            tts?.shutdown()
            tts = null
            lastAppliedLang = null
        }
        executor.shutdown()
    }
}
