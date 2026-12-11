package com.example.friendsfight.game

import android.content.Context
import android.content.SharedPreferences
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.speech.tts.TextToSpeech
import androidx.core.content.edit
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.util.Locale
import kotlin.math.sin
import kotlin.random.Random
import kotlin.time.Duration.Companion.milliseconds

class AudioManager(val context: Context) {
    private val prefs: SharedPreferences = context.getSharedPreferences("friends_fight_prefs", Context.MODE_PRIVATE)
    private val bgmLock = Any()
    private var bgmTrack: AudioTrack? = null
    @Volatile private var isBgmPlaying = false
    @Volatile private var bgmVolumeMultiplier = 1.0f
    private val scope = CoroutineScope(Dispatchers.Default)

    companion object {
        @Volatile private var sharedTts: TextToSpeech? = null
        @Volatile private var isTtsReady = false
        private var pendingSpeechText: String? = null
        private val ttsInitLock = Any()

        fun initSharedTts(context: Context) {
            if (sharedTts != null) return
            synchronized(ttsInitLock) {
                if (sharedTts == null) {
                    try {
                        val appContext = context.applicationContext
                        sharedTts = TextToSpeech(appContext) { status ->
                            if (status == TextToSpeech.SUCCESS) {
                                val tts = sharedTts
                                try {
                                    tts?.setSpeechRate(0.92f)
                                    tts?.setPitch(1.05f)
                                } catch (_: Exception) {}

                                var result = tts?.setLanguage(Locale("bn", "BD"))
                                if (result == TextToSpeech.LANG_MISSING_DATA || result == TextToSpeech.LANG_NOT_SUPPORTED) {
                                    result = tts?.setLanguage(Locale("bn"))
                                }
                                if (result == TextToSpeech.LANG_MISSING_DATA || result == TextToSpeech.LANG_NOT_SUPPORTED) {
                                    tts?.setLanguage(Locale.getDefault())
                                }

                                isTtsReady = true
                                pendingSpeechText?.let { text ->
                                    pendingSpeechText = null
                                    speakNow(text)
                                }
                            }
                        }
                    } catch (e: Exception) {
                        e.printStackTrace()
                    }
                }
            }
        }

        private fun speakNow(text: String) {
            try {
                if (isTtsReady && sharedTts != null) {
                    val params = android.os.Bundle().apply {
                        putFloat(TextToSpeech.Engine.KEY_PARAM_VOLUME, 1.0f)
                    }
                    sharedTts?.speak(text, TextToSpeech.QUEUE_FLUSH, params, "bangla_tts_${System.currentTimeMillis()}")
                }
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }

        fun speak(context: Context, text: String, isMuted: Boolean) {
            if (isMuted) return
            initSharedTts(context)
            if (isTtsReady) {
                speakNow(text)
            } else {
                pendingSpeechText = text
            }
        }
    }

    init {
        initSharedTts(context)
    }

    fun duckBgmForSpeech(durationMs: Long = 2500L) {
        scope.launch {
            bgmVolumeMultiplier = 0.20f
            delay(durationMs)
            bgmVolumeMultiplier = 1.0f
        }
    }

    fun speakBangla(text: String) {
        if (isSoundMuted()) return
        duckBgmForSpeech(2500L)
        scope.launch(Dispatchers.Main) {
            speak(context, text, false)
        }
    }

    fun isMusicMuted(): Boolean = prefs.getBoolean("music_muted", false)
    fun setMusicMuted(muted: Boolean) {
        prefs.edit { putBoolean("music_muted", muted) }
        if (muted) {
            stopBackgroundMusic()
        } else {
            startBackgroundMusic()
        }
    }

    fun isSoundMuted(): Boolean = prefs.getBoolean("sound_muted", false)
    fun setSoundMuted(muted: Boolean) {
        prefs.edit { putBoolean("sound_muted", muted) }
    }

    fun startBackgroundMusic() {
        synchronized(bgmLock) {
            if (isMusicMuted() || isBgmPlaying) return
            isBgmPlaying = true
        }
        scope.launch {
            var localTrack: AudioTrack? = null
            try {
                val sampleRate = 22050
                val minBuf = AudioTrack.getMinBufferSize(
                    sampleRate,
                    AudioFormat.CHANNEL_OUT_MONO,
                    AudioFormat.ENCODING_PCM_16BIT,
                )
                val bufferSize = minBuf.coerceAtLeast(sampleRate / 2)
                localTrack = AudioTrack.Builder()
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
                    .setBufferSizeInBytes(bufferSize)
                    .build()

                synchronized(bgmLock) {
                    if (!isBgmPlaying || isMusicMuted()) {
                        localTrack.release()
                        return@launch
                    }
                    bgmTrack = localTrack
                }

                localTrack.play()
                val notes = intArrayOf(261, 293, 329, 392, 440, 392, 329, 293)
                var noteIdx = 0
                val pcm = ShortArray(sampleRate / 4) // 250ms note length

                while (isBgmPlaying && !isMusicMuted()) {
                    val freq = notes[noteIdx % notes.size]
                    noteIdx++
                    val currentVolMultiplier = bgmVolumeMultiplier
                    for (i in pcm.indices) {
                        val t = i.toDouble() / sampleRate
                        val wave = sin(2.0 * Math.PI * freq * t) * (5500 * currentVolMultiplier)
                        val decay = (1.0 - (i.toDouble() / pcm.size)).coerceIn(0.0, 1.0)
                        pcm[i] = (wave * decay).toInt().toShort()
                    }
                    if (!isBgmPlaying) break
                    localTrack.write(pcm, 0, pcm.size)
                }
            } catch (e: Exception) {
                e.printStackTrace()
            } finally {
                synchronized(bgmLock) {
                    try {
                        localTrack?.stop()
                    } catch (_: Exception) {}
                    try {
                        localTrack?.release()
                    } catch (_: Exception) {}
                    if (bgmTrack === localTrack) {
                        bgmTrack = null
                    }
                }
            }
        }
    }

    fun stopBackgroundMusic() {
        synchronized(bgmLock) {
            isBgmPlaying = false
            try {
                bgmTrack?.pause()
                bgmTrack?.flush()
                bgmTrack?.stop()
            } catch (_: Exception) {
            }
        }
    }

    fun playSoundEffect(effectName: String) {
        if (isSoundMuted()) return
        scope.launch {
            try {
                playSynthesizedEffect(effectName)
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }
    }

    private fun playSynthesizedEffect(name: String) {
        val sampleRate = 22050
        val durationMs = when (name) {
            "punch" -> 90
            "kick" -> 130
            "heavy" -> 160
            "block" -> 70
            "hit" -> 110
            "special" -> 280
            "jump" -> 110
            "land" -> 80
            "ko" -> 450
            "dog_bark" -> 140
            "dog_catch" -> 300
            "coin" -> 110
            "motorcycle_horn" -> 350
            "bicycle_bell" -> 280
            "jetpack" -> 300
            "powerup_pickup" -> 220
            "powerup_expire" -> 200
            else -> 90
        }
        val numSamples = (sampleRate * (durationMs / 1000.0)).toInt()
        val buffer = ShortArray(numSamples)

        when (name) {
            "motorcycle_horn" -> {
                for (i in buffer.indices) {
                    val t = i.toDouble() / sampleRate
                    val wave1 = sin(2.0 * Math.PI * 440.0 * t)
                    val wave2 = sin(2.0 * Math.PI * 520.0 * t)
                    val env = (1.0 - (i.toDouble() / numSamples)).coerceIn(0.0, 1.0)
                    buffer[i] = ((wave1 + wave2) * 12000 * env).toInt().toShort()
                }
            }
            "bicycle_bell" -> {
                for (i in buffer.indices) {
                    val t = i.toDouble() / sampleRate
                    val freq = if ((i / 800) % 2 == 0) 1760.0 else 2200.0
                    val sine = sin(2.0 * Math.PI * freq * t)
                    val env = (1.0 - (i.toDouble() / numSamples)).coerceIn(0.0, 1.0)
                    buffer[i] = (sine * 16000 * env).toInt().toShort()
                }
            }
            "jetpack" -> {
                for (i in buffer.indices) {
                    val t = i.toDouble() / sampleRate
                    val noise = (Random.nextDouble() * 2.0 - 1.0) * 0.7
                    val hum = sin(2.0 * Math.PI * 180.0 * t) * 0.3
                    val env = (1.0 - (i.toDouble() / numSamples)).coerceIn(0.0, 1.0)
                    buffer[i] = ((noise + hum) * 14000 * env).toInt().toShort()
                }
            }
            "powerup_pickup" -> {
                for (i in buffer.indices) {
                    val t = i.toDouble() / sampleRate
                    val freq = 400.0 + (t * 2400.0)
                    val env = (1.0 - (i.toDouble() / numSamples)).coerceIn(0.0, 1.0)
                    buffer[i] = (sin(2.0 * Math.PI * freq * t) * 19000 * env).toInt().toShort()
                }
            }
            "powerup_expire" -> {
                for (i in buffer.indices) {
                    val t = i.toDouble() / sampleRate
                    val freq = (1200.0 - t * 1800.0).coerceAtLeast(200.0)
                    val env = (1.0 - (i.toDouble() / numSamples)).coerceIn(0.0, 1.0)
                    buffer[i] = (sin(2.0 * Math.PI * freq * t) * 15000 * env).toInt().toShort()
                }
            }
            "punch" -> {
                for (i in buffer.indices) {
                    val t = i.toDouble() / sampleRate
                    val freq = (170.0 - (t * 900.0)).coerceAtLeast(40.0)
                    val sine = sin(2.0 * Math.PI * freq * t)
                    val noise = (Random.nextDouble() * 2.0 - 1.0) * 0.35
                    val env = (1.0 - (i.toDouble() / numSamples)).coerceIn(0.0, 1.0)
                    buffer[i] = ((sine + noise) * 18000 * env).toInt().toShort()
                }
            }
            "kick" -> {
                // Impact kick sound
                for (i in buffer.indices) {
                    val t = i.toDouble() / sampleRate
                    val freq = (140.0 - t * 700.0).coerceAtLeast(35.0)
                    val sine = sin(2.0 * Math.PI * freq * t)
                    val env = (1.0 - (i.toDouble() / numSamples)).coerceIn(0.0, 1.0)
                    buffer[i] = (sine * 24000 * env).toInt().toShort()
                }
            }
            "heavy" -> {
                for (i in buffer.indices) {
                    val t = i.toDouble() / sampleRate
                    val freq = (220.0 - t * 1100.0).coerceAtLeast(30.0)
                    val wave = sin(2.0 * Math.PI * freq * t) + (Random.nextDouble() - 0.5) * 0.5
                    val env = (1.0 - (i.toDouble() / numSamples)).coerceIn(0.0, 1.0)
                    buffer[i] = (wave.coerceIn(-1.0, 1.0) * 26000 * env).toInt().toShort()
                }
            }
            "block" -> {
                for (i in buffer.indices) {
                    val t = i.toDouble() / sampleRate
                    val sine = sin(2.0 * Math.PI * 850.0 * t)
                    val env = (1.0 - (i.toDouble() / numSamples)).coerceIn(0.0, 1.0)
                    buffer[i] = (sine * 15000 * env).toInt().toShort()
                }
            }
            "hit" -> {
                for (i in buffer.indices) {
                    val t = i.toDouble() / sampleRate
                    val freq = (240.0 - t * 600.0).coerceAtLeast(50.0)
                    val env = (1.0 - (i.toDouble() / numSamples)).coerceIn(0.0, 1.0)
                    buffer[i] = (sin(2.0 * Math.PI * freq * t) * 19000 * env).toInt().toShort()
                }
            }
            "special" -> {
                for (i in buffer.indices) {
                    val t = i.toDouble() / sampleRate
                    val freq = 320.0 + (t * 4000.0)
                    val env = (1.0 - (i.toDouble() / numSamples)).coerceIn(0.0, 1.0)
                    buffer[i] = (sin(2.0 * Math.PI * freq * t) * 22000 * env).toInt().toShort()
                }
            }
            "jump" -> {
                for (i in buffer.indices) {
                    val t = i.toDouble() / sampleRate
                    val freq = 220.0 + (t * 3200.0)
                    val env = (1.0 - (i.toDouble() / numSamples)).coerceIn(0.0, 1.0)
                    buffer[i] = (sin(2.0 * Math.PI * freq * t) * 14000 * env).toInt().toShort()
                }
            }
            "land" -> {
                for (i in buffer.indices) {
                    val t = i.toDouble() / sampleRate
                    val env = (1.0 - (i.toDouble() / numSamples)).coerceIn(0.0, 1.0)
                    buffer[i] = (sin(2.0 * Math.PI * 100.0 * t) * 18000 * env).toInt().toShort()
                }
            }
            "ko" -> {
                for (i in buffer.indices) {
                    val t = i.toDouble() / sampleRate
                    val freq = (420.0 - t * 800.0).coerceAtLeast(70.0)
                    val env = (1.0 - (i.toDouble() / numSamples)).coerceIn(0.0, 1.0)
                    buffer[i] = (sin(2.0 * Math.PI * freq * t) * 24000 * env).toInt().toShort()
                }
            }
            "dog_bark" -> {
                for (i in buffer.indices) {
                    val t = i.toDouble() / sampleRate
                    val mod = if ((i / 700) % 2 == 0) 1.0 else 0.25
                    val sine = sin(2.0 * Math.PI * 480.0 * t) + (Random.nextDouble() - 0.5) * 0.35
                    val env = (1.0 - (i.toDouble() / numSamples)).coerceIn(0.0, 1.0)
                    buffer[i] = (sine * 20000 * mod * env).toInt().toShort()
                }
            }
            "dog_catch" -> {
                for (i in buffer.indices) {
                    val t = i.toDouble() / sampleRate
                    val freq = 190.0 + (Random.nextDouble() * 50.0)
                    val env = (1.0 - (i.toDouble() / numSamples)).coerceIn(0.0, 1.0)
                    buffer[i] = (sin(2.0 * Math.PI * freq * t) * 24000 * env).toInt().toShort()
                }
            }
            "coin" -> {
                for (i in buffer.indices) {
                    val t = i.toDouble() / sampleRate
                    val freq = if (t < 0.05) 1046.5 else 1318.5
                    val env = (1.0 - (i.toDouble() / numSamples)).coerceIn(0.0, 1.0)
                    buffer[i] = (sin(2.0 * Math.PI * freq * t) * 18000 * env).toInt().toShort()
                }
            }
            else -> {
                for (i in buffer.indices) {
                    val t = i.toDouble() / sampleRate
                    val env = (1.0 - (i.toDouble() / numSamples)).coerceIn(0.0, 1.0)
                    buffer[i] = (sin(2.0 * Math.PI * 440.0 * t) * 12000 * env).toInt().toShort()
                }
            }
        }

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
            .setBufferSizeInBytes(buffer.size * 2)
            .setTransferMode(AudioTrack.MODE_STATIC)
            .build()

        track.write(buffer, 0, buffer.size)
        track.play()
        scope.launch {
            delay((durationMs + 80).milliseconds)
            try {
                track.stop()
                track.release()
            } catch (_: Exception) {}
        }
    }
}
