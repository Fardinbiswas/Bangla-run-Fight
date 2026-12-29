package com.example.friendsfight.game

import android.content.Context
import android.content.SharedPreferences
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioFormat
import android.media.AudioManager as SysAudioManager
import android.media.AudioTrack
import android.media.MediaPlayer
import android.os.Build
import android.os.Bundle
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import androidx.core.content.edit
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin
import kotlin.random.Random
import kotlin.time.Duration.Companion.milliseconds

class AudioManager(val context: Context) {
    enum class AudioMode {
        FIGHTING, BOSS_FIGHT, CITY_RUN
    }

    private val appContext = context.applicationContext
    private val prefs: SharedPreferences = appContext.getSharedPreferences("friends_fight_prefs", Context.MODE_PRIVATE)

    companion object {
        private const val SAMPLE_RATE = 44100
        private val sharedScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
        private val bgmLock = Any()
        private var bgmTrack: AudioTrack? = null
        private var ambientTrack: AudioTrack? = null
        @Volatile private var isBgmPlaying = false
        @Volatile private var bgmGeneration = 0L
        @Volatile private var isAmbientPlaying = false
        @Volatile private var currentAmbientKey: String = ""
        @Volatile private var currentBgmMode: AudioMode = AudioMode.FIGHTING
        @Volatile private var bgmDuckMultiplier = 1.0f
        @Volatile private var lastModeRef: AudioMode = AudioMode.FIGHTING
        private var audioFocusRequest: Any? = null
        @Volatile private var hasAudioFocus = false

        private fun requestGameAudioFocus(context: Context) {
            if (hasAudioFocus) return
            try {
                val sys = context.getSystemService(Context.AUDIO_SERVICE) as? SysAudioManager ?: return
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    val req = AudioFocusRequest.Builder(SysAudioManager.AUDIOFOCUS_GAIN)
                        .setAudioAttributes(
                            AudioAttributes.Builder()
                                .setUsage(AudioAttributes.USAGE_GAME)
                                .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                                .build()
                        )
                        .setAcceptsDelayedFocusGain(true)
                        .setOnAudioFocusChangeListener { change ->
                            bgmDuckMultiplier = when (change) {
                                SysAudioManager.AUDIOFOCUS_LOSS_TRANSIENT_CAN_DUCK -> 0.30f
                                SysAudioManager.AUDIOFOCUS_GAIN -> 1.0f
                                else -> 1.0f
                            }
                        }
                        .build()
                    audioFocusRequest = req
                    hasAudioFocus = sys.requestAudioFocus(req) == SysAudioManager.AUDIOFOCUS_REQUEST_GRANTED
                } else {
                    @Suppress("DEPRECATION")
                    hasAudioFocus = sys.requestAudioFocus(
                        null,
                        SysAudioManager.STREAM_MUSIC,
                        SysAudioManager.AUDIOFOCUS_GAIN
                    ) == SysAudioManager.AUDIOFOCUS_REQUEST_GRANTED
                }
            } catch (_: Exception) {
                hasAudioFocus = false
            }
        }

        private fun abandonGameAudioFocus(context: Context) {
            if (!hasAudioFocus) return
            try {
                val sys = context.getSystemService(Context.AUDIO_SERVICE) as? SysAudioManager ?: return
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    (audioFocusRequest as? AudioFocusRequest)?.let { sys.abandonAudioFocusRequest(it) }
                } else {
                    @Suppress("DEPRECATION")
                    sys.abandonAudioFocus(null)
                }
            } catch (_: Exception) {
            } finally {
                hasAudioFocus = false
            }
        }

        private val sfxCache = ConcurrentHashMap<String, ShortArray>()
        private val sfxLastPlayedMs = ConcurrentHashMap<String, Long>()
        private val sfxMinIntervalMs = mapOf(
            "bounce_fall" to 420L,
            "bounce_jump" to 140L,
            "bounce_land" to 140L,
            "bounce_boing" to 160L,
            "bounce_collect" to 65L,
            "ludo_step" to 70L,
            "ludo_dice_roll" to 380L,
            "vehicle_skid" to 260L,
            "car_crash_light" to 180L,
            "car_crash_heavy" to 200L,
            "car_knock_away" to 200L,
            "chain_spin" to 220L,
            "electric_zap" to 140L
        )

        @Volatile private var sharedTts: TextToSpeech? = null
        @Volatile private var isTtsReady = false
        @Volatile private var isBengaliVoiceAvailable = false
        @Volatile private var pendingSpeechText: String? = null
        @Volatile private var pendingSpeechVolume: Float = 1.0f
        @Volatile private var lastSpeechTimestamp = 0L
        private val ttsInitLock = Any()

        private val BENGALI_RAW_KEYS = mapOf(
            "দৌড়া পাগলা, দৌড়া!" to "bn_run_start",
            "দৌড়া পাগলা দৌড়া!" to "bn_run_start",
            "আরও জোরে দৌড়াও!" to "bn_run_faster",
            "আরও জোরে!" to "bn_run_faster",
            "সামনে বাধা! সাবধান!" to "bn_run_danger",
            "ওভি কুত্তা পায়ে কামড় দিয়েছে" to "bn_ovi_bite",
            "মার! আরও জোরে মার!" to "bn_fight_attack",
            "সাবধান! শত্রু আক্রমণ করছে!" to "bn_fight_danger",
            "দারুণ! দুর্দান্ত আঘাত!" to "bn_fight_great",
            "দারুণ আঘাত!" to "bn_fight_great",
            "সুপার পাঞ্চ!" to "bn_super_punch",
            "শত্রুকে শেষ করে দাও!" to "bn_fight_finish",
            "জিতে গেছিস!" to "bn_fight_win",
            "সামনে ট্রেন! সাবধান!" to "bn_train_warn",
            "চমৎকার! ট্রেনের ছাদে উঠে গেছ!" to "bn_train_roof",
            "দারুণ! মিশন সম্পন্ন!" to "bn_mission_done",
            "সব জয় বাংলা করে দিলি!" to "bn_joy_bangla_three_crash"
        )

        private val BENGALI_PHONETIC_FALLBACK = mapOf(
            "দৌড়া পাগলা দৌড়া!" to "Dowra pagla dowra!",
            "দৌড়া পাগলা, দৌড়া!" to "Dowra pagla, dowra!",
            "আরও জোরে দৌড়াও!" to "Aaro jore dowrao!",
            "আরও জোরে!" to "Aaro jore!",
            "সামনে বাধা! সাবধান!" to "Shamne badha! Shabdhan!",
            "সামনে গাড়ি!" to "Shamne gari!",
            "কয়েনগুলো সংগ্রহ করো!" to "Coin gulo shongroho koro!",
            "কয়েন ধর!" to "Coin dhor!",
            "বাইক নিয়ে দে!" to "Bike niye de!",
            "সাইকেল চালা!" to "Cycle chala!",
            "উড়ে যা!" to "Ure jaa!",
            "সাবধানে!" to "Shabdhane!",
            "ওভি কুত্তা পায়ে কামড় দিয়েছে" to "Ovi kutta paye kamor diyeche!",
            "মার!" to "Maar!",
            "মার! আরও জোরে মার!" to "Maar! Aaro jore maar!",
            "আরও জোরে মার!" to "Aaro jore maar!",
            "সাবধান! শত্রু আক্রমণ করছে!" to "Shabdhan! Shotru akromon korche!",
            "দারুণ! দুর্দান্ত আঘাত!" to "Darun! Durdanto aghat!",
            "দারুণ আঘাত!" to "Darun aghat!",
            "সুপার পাঞ্চ!" to "Super punch!",
            "দারুণ চাল!" to "Darun chaal!",
            "শত্রুকে শেষ করে দাও!" to "Shotruke shesh kore dao!",
            "ব্লক কর!" to "Block kor!",
            "কিক মার!" to "Kick maar!",
            "স্পেশাল অ্যাটাক!" to "Special attack!",
            "এবার শেষ করে দে!" to "Ebar shesh kore de!",
            "জিতে গেছিস!" to "Jite gechis!",
            "সাবধান! বস চলে এসেছে!" to "Shabdhane! Boss chole esheche!",
            "এবার কঠিন লড়াই!" to "Ebar kothin lorai!",
            "আরও জোরে আক্রমণ কর!" to "Aaro jore akromon kor!",
            "বজ্র আঘাত!" to "Bojro aghat!",
            "রয়্যাল নোভা!" to "Royal Nova!",
            "ঘূর্ণি কিক!" to "Ghurni kick!",
            "অ্যামারেল্ড টেম্পেস্ট!" to "Emerald Tempest!",
            "ফ্লাইং কিক!" to "Flying kick!",
            "ব্লেজ অ্যাসল্ট!" to "Blaze assault!",
            "টাইডাল হ্যামার!" to "Tidal hammer!",
            "ফোর্ট্রেস ব্রেকার!" to "Fortress breaker!",
            "স্টারলাইট রাশ!" to "Starlight rush!",
            "ক্রিমসন এক্লিপ্স!" to "Crimson eclipse!",
            "ভূমিকম্প আঘাত!" to "Bhumikompo aghat!",
            "গার্ডিয়ান ক্র্যাশ!" to "Guardian crash!",
            "প্লাজমা বিম!" to "Plasma beam!",
            "সুপারনোভা!" to "Supernova!",
            "এলিয়েন লেজার!" to "Alien laser!",
            "দানব গর্জন!" to "Danob gorjon!",
            "গ্রামে দৌড়া!" to "Grame dowra!",
            "সামনে ট্রেন! সাবধান!" to "Shamne train! Shabdhan!",
            "চমৎকার! ট্রেনের ছাদে উঠে গেছ!" to "Chomotkar! Trainer chhade uthe gecho!",
            "দারুণ! মিশন সম্পন্ন!" to "Darun! Mission shomponno!",
            "আরও কয়েন সংগ্রহ করো!" to "Aaro coin shongroho koro!",
            "সব জয় বাংলা করে দিলি!" to "Shob Joy Bangla kore dili!"
        )

        /**
         * Attempts to play a bundled human-recorded Bangladeshi Bengali audio clip
         * from `app/src/main/res/raw/<clipName>.mp3|.ogg|.wav` if present.
         * Returns true if played; false falls back to best available Bengali TTS voice.
         */
        private val PROHIBITED_VOICE_PHRASES = listOf(
            "কয়েন ধর", "কয়েন ধর", "কয়েনগুলো সংগ্রহ", "আরও কয়েন সংগ্রহ",
            "সাইকেল চালা", "বাইক চালা", "বাইক নিয়ে দে", "উড়ে যা",
            "স্পেশাল অ্যাটাক", "Special Attack", "Ultimate Attack"
        )

        /**
         * Returns false for unnatural/repetitive voice prompts that must never be spoken aloud.
         */
        fun isAllowedVoiceDialogue(text: String): Boolean {
            if (text.isBlank()) return false
            return PROHIBITED_VOICE_PHRASES.none { text.contains(it, ignoreCase = true) }
        }

        private fun tryPlayRecordedClip(context: Context, text: String, volume: Float): Boolean {
            if (!isAllowedVoiceDialogue(text)) return false
            val rawName = BENGALI_RAW_KEYS[text] ?: return false
            val resId = context.resources.getIdentifier(rawName, "raw", context.packageName)
            if (resId == 0) return false
            return try {
                val mp = MediaPlayer.create(context, resId) ?: return false
                mp.setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_GAME)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                        .build()
                )
                val v = volume.coerceIn(0f, 1f)
                mp.setVolume(v, v)
                mp.setOnCompletionListener { player ->
                    bgmDuckMultiplier = 1.0f
                    try { player.release() } catch (_: Exception) {}
                }
                mp.setOnErrorListener { player, _, _ ->
                    bgmDuckMultiplier = 1.0f
                    try { player.release() } catch (_: Exception) {}
                    true
                }
                bgmDuckMultiplier = 0.25f
                mp.start()
                true
            } catch (_: Exception) {
                false
            }
        }

        fun initSharedTts(context: Context) {
            if (sharedTts != null) return
            synchronized(ttsInitLock) {
                if (sharedTts == null) {
                    try {
                        val appCtx = context.applicationContext
                        sharedTts = TextToSpeech(appCtx) { status ->
                            if (status == TextToSpeech.SUCCESS) {
                                val tts = sharedTts
                                try {
                                    // Natural human speaking rhythm and un-distorted pitch
                                    tts?.setSpeechRate(0.96f)
                                    tts?.setPitch(1.00f)
                                    tts?.setAudioAttributes(
                                        AudioAttributes.Builder()
                                            .setUsage(AudioAttributes.USAGE_GAME)
                                            .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                                            .build()
                                    )
                                } catch (_: Exception) {}

                                // Prefer the highest-quality Bangladeshi Bengali (bn-BD) neural/network/local voice
                                var foundBengali = false
                                try {
                                    val voices = tts?.voices
                                    if (!voices.isNullOrEmpty()) {
                                        val bestBn = voices
                                            .filter { v ->
                                                val lang = v.locale?.language?.lowercase() ?: ""
                                                lang == "bn"
                                            }
                                            .maxByOrNull { v ->
                                                val countryScore = if (v.locale?.country?.equals("BD", true) == true) 100 else 60
                                                val qualityScore = v.quality
                                                val latencyBonus = if (!v.isNetworkConnectionRequired) 15 else 0
                                                val neuralBonus = if (v.name.lowercase().contains("neural") || v.name.lowercase().contains("wavenet")) 25 else 0
                                                countryScore + qualityScore + latencyBonus + neuralBonus
                                            }
                                        if (bestBn != null) {
                                            tts?.voice = bestBn
                                            foundBengali = true
                                        }
                                    }
                                } catch (_: Exception) {}

                                if (!foundBengali) {
                                    val candidates = listOf(
                                        Locale.forLanguageTag("bn-BD"),
                                        Locale.forLanguageTag("bn-IN"),
                                        Locale.forLanguageTag("bn")
                                    )
                                    for (loc in candidates) {
                                        val avail = tts?.isLanguageAvailable(loc) ?: TextToSpeech.LANG_NOT_SUPPORTED
                                        if (avail >= TextToSpeech.LANG_AVAILABLE) {
                                            val res = tts?.setLanguage(loc)
                                            if (res != TextToSpeech.LANG_MISSING_DATA && res != TextToSpeech.LANG_NOT_SUPPORTED) {
                                                foundBengali = true
                                                break
                                            }
                                        }
                                    }
                                }
                                if (!foundBengali) {
                                    tts?.setLanguage(Locale.US)
                                }
                                isBengaliVoiceAvailable = foundBengali

                                tts?.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                                    override fun onStart(utteranceId: String?) {
                                        bgmDuckMultiplier = 0.25f
                                    }
                                    override fun onDone(utteranceId: String?) {
                                        bgmDuckMultiplier = 1.0f
                                    }
                                    @Suppress("OVERRIDE_DEPRECATION")
                                    @Deprecated("Deprecated in Java")
                                    override fun onError(utteranceId: String?) {
                                        bgmDuckMultiplier = 1.0f
                                    }
                                    override fun onError(utteranceId: String?, errorCode: Int) {
                                        bgmDuckMultiplier = 1.0f
                                    }
                                })

                                isTtsReady = true
                                pendingSpeechText?.let { text ->
                                    val vol = pendingSpeechVolume
                                    pendingSpeechText = null
                                    speakNow(text, vol)
                                }
                            }
                        }
                    } catch (e: Exception) {
                        android.util.Log.w("AudioManager", "TTS init failed", e)
                    }
                }
            }
        }

        private fun speakNow(text: String, volume: Float, speechRate: Float = 0.96f, pitch: Float = 1.00f) {
            try {
                val tts = sharedTts ?: return
                if (!isTtsReady) return
                val now = System.currentTimeMillis()
                // Avoid cutting off an utterance started less than 650ms ago
                val queueMode = if (tts.isSpeaking && (now - lastSpeechTimestamp) < 650L) {
                    TextToSpeech.QUEUE_ADD
                } else {
                    TextToSpeech.QUEUE_FLUSH
                }
                lastSpeechTimestamp = now
                tts.setSpeechRate(speechRate.coerceIn(0.65f, 1.85f))
                tts.setPitch(pitch.coerceIn(0.75f, 1.45f))
                val spokenText = if (isBengaliVoiceAvailable) {
                    text
                } else {
                    BENGALI_PHONETIC_FALLBACK[text] ?: text
                }
                val params = Bundle().apply {
                    putFloat(TextToSpeech.Engine.KEY_PARAM_VOLUME, volume.coerceIn(0f, 1f))
                }
                tts.speak(spokenText, queueMode, params, "bangla_tts_$now")
            } catch (e: Exception) {
                android.util.Log.w("AudioManager", "TTS speak failed", e)
            }
        }

        fun speak(
            context: Context,
            text: String,
            isMuted: Boolean,
            volume: Float = 1.0f,
            speechRate: Float = 0.96f,
            pitch: Float = 1.00f
        ) {
            if (isMuted || volume <= 0.01f || !isAllowedVoiceDialogue(text)) return
            // Prioritize bundled human-recorded Bangladeshi Bengali clip when available
            if (tryPlayRecordedClip(context, text, volume)) return
            initSharedTts(context)
            if (isTtsReady) {
                speakNow(text, volume, speechRate, pitch)
            } else {
                pendingSpeechText = text
                pendingSpeechVolume = volume
            }
        }
    }

    init {
        initSharedTts(appContext)
    }

    fun duckBgmForSpeech(durationMs: Long = 2200L) {
        sharedScope.launch {
            bgmDuckMultiplier = 0.25f
            delay(durationMs)
            bgmDuckMultiplier = 1.0f
        }
    }

    fun speakBangla(text: String) {
        if (isSoundMuted() || !isVoiceAnnouncementsEnabled() || !isAllowedVoiceDialogue(text)) return
        val voiceVol = getVoiceVolume()
        if (voiceVol <= 0.01f) return
        duckBgmForSpeech(2200L)
        sharedScope.launch(Dispatchers.Main) {
            speak(appContext, text, false, voiceVol, speechRate = 0.96f, pitch = 1.00f)
        }
    }

    /**
     * Expressive very fast, energetic Bengali reaction (e.g., 3-car-crash milestone).
     * Always plays an energetic sting SFX first, then checks optional res/raw/bn_joy_bangla_three_crash
     * clip, falling back to high-energy Android bn-BD TTS. Does NOT impersonate any real person.
     */
    fun speakBanglaExpressive(text: String, speechRate: Float = 1.62f, pitch: Float = 1.18f) {
        if (isSoundMuted() || !isVoiceAnnouncementsEnabled() || !isAllowedVoiceDialogue(text)) return
        playSoundEffect("three_car_reaction")
        val voiceVol = getVoiceVolume()
        if (voiceVol <= 0.01f) return
        duckBgmForSpeech(2000L)
        sharedScope.launch(Dispatchers.Main) {
            speak(appContext, text, false, voiceVol, speechRate = speechRate, pitch = pitch)
        }
    }

    fun isVoiceAnnouncementsEnabled(): Boolean = prefs.getBoolean("voice_announcements_enabled", true)
    fun setVoiceAnnouncementsEnabled(enabled: Boolean) {
        prefs.edit { putBoolean("voice_announcements_enabled", enabled) }
    }

    fun isMusicMuted(): Boolean = prefs.getBoolean("music_muted", false)
    fun setMusicMuted(muted: Boolean) {
        prefs.edit { putBoolean("music_muted", muted) }
        if (muted) {
            stopBackgroundMusic()
        } else {
            startBackgroundMusic(lastModeRef)
        }
    }

    fun isSoundMuted(): Boolean = prefs.getBoolean("sound_muted", false)
    fun setSoundMuted(muted: Boolean) {
        prefs.edit { putBoolean("sound_muted", muted) }
    }

    fun getMusicVolume(): Float = prefs.getFloat("music_volume", 0.75f).coerceIn(0f, 1f)
    fun setMusicVolume(volume: Float) {
        prefs.edit { putFloat("music_volume", volume.coerceIn(0f, 1f)) }
    }

    fun getSfxVolume(): Float = prefs.getFloat("sfx_volume", 0.90f).coerceIn(0f, 1f)
    fun setSfxVolume(volume: Float) {
        prefs.edit { putFloat("sfx_volume", volume.coerceIn(0f, 1f)) }
    }

    fun getVoiceVolume(): Float = prefs.getFloat("voice_volume", 1.0f).coerceIn(0f, 1f)
    fun setVoiceVolume(volume: Float) {
        prefs.edit { putFloat("voice_volume", volume.coerceIn(0f, 1f)) }
    }

    fun startBackgroundMusic() {
        startBackgroundMusic(lastModeRef)
    }

    fun startBackgroundMusic(mode: AudioMode) {
        lastModeRef = mode
        requestGameAudioFocus(appContext)
        val myGen: Long
        synchronized(bgmLock) {
            if (isMusicMuted()) return
            if (isBgmPlaying && currentBgmMode == mode) return
            // Bump generation token so any exiting previous-mode coroutine terminates immediately (no overlap!)
            bgmGeneration++
            myGen = bgmGeneration
            if (isBgmPlaying) {
                isBgmPlaying = false
                try {
                    bgmTrack?.pause()
                    bgmTrack?.flush()
                    bgmTrack?.stop()
                } catch (_: Exception) {}
            }
            currentBgmMode = mode
            isBgmPlaying = true
        }

        sharedScope.launch {
            var localTrack: AudioTrack? = null
            try {
                val minBuf = AudioTrack.getMinBufferSize(
                    SAMPLE_RATE,
                    AudioFormat.CHANNEL_OUT_MONO,
                    AudioFormat.ENCODING_PCM_16BIT
                )
                val bufferSize = minBuf.coerceAtLeast(SAMPLE_RATE / 2)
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
                            .setSampleRate(SAMPLE_RATE)
                            .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                            .build()
                    )
                    .setBufferSizeInBytes(bufferSize)
                    .build()

                synchronized(bgmLock) {
                    if (!isBgmPlaying || bgmGeneration != myGen || isMusicMuted()) {
                        localTrack.release()
                        return@launch
                    }
                    bgmTrack = localTrack
                }

                localTrack.play()

                val stepMs = when (mode) {
                    AudioMode.CITY_RUN -> 160
                    AudioMode.FIGHTING -> 136    // Punchy driving battle tempo (~110 BPM 16th feel)
                    AudioMode.BOSS_FIGHT -> 116  // Intense rapid war-drum boss tempo (~129 BPM)
                }
                val stepSamples = (SAMPLE_RATE * stepMs) / 1000
                val pcm = ShortArray(stepSamples)

                // Original Run Mode adventure melody (preserved!)
                val runLead = doubleArrayOf(329.63, 392.0, 440.0, 523.25, 440.0, 392.0, 329.63, 293.66, 329.63, 440.0, 523.25, 587.33, 523.25, 440.0, 392.0, 329.63)
                val runBass = doubleArrayOf(164.81, 164.81, 196.0, 196.0, 220.0, 220.0, 146.83, 164.81)

                // Original Fight Mode heavy battle riff (D minor cinematic action percussion + power bass + brass stabs)
                val fightBass = doubleArrayOf(73.42, 73.42, 87.31, 73.42, 98.00, 73.42, 65.41, 58.27, 73.42, 73.42, 110.00, 98.00, 87.31, 82.41, 65.41, 55.00)
                val fightBrass = doubleArrayOf(293.66, 0.0, 293.66, 349.23, 329.63, 0.0, 261.63, 0.0, 293.66, 0.0, 440.00, 392.00, 349.23, 329.63, 261.63, 220.00)

                // Original Boss Battle intense Phrygian war-drums + dramatic chord pulse
                val bossBass = doubleArrayOf(73.42, 77.78, 73.42, 92.50, 98.00, 73.42, 110.00, 116.54, 110.00, 77.78, 73.42, 69.30, 73.42, 73.42, 110.00, 58.27)
                val bossBrass = doubleArrayOf(293.66, 311.13, 0.0, 369.99, 440.00, 0.0, 466.16, 440.00, 349.23, 0.0, 311.13, 293.66, 440.00, 466.16, 523.25, 0.0)

                var step = 0
                var phase = 0L
                while (isBgmPlaying && bgmGeneration == myGen && !isMusicMuted()) {
                    val userVol = getMusicVolume()
                    val vol = userVol * bgmDuckMultiplier
                    val sIdx = step
                    step++

                    for (i in pcm.indices) {
                        val t = i.toDouble() / SAMPLE_RATE
                        val norm = i.toDouble() / pcm.size
                        phase++
                        val sample: Double = when (mode) {
                            AudioMode.CITY_RUN -> {
                                val leadFreq = runLead[sIdx % runLead.size]
                                val bassFreq = runBass[sIdx % runBass.size]
                                val leadEnv = exp(-norm * 3.4)
                                val bassEnv = exp(-norm * 2.2)
                                val leadWave = (sin(2.0 * PI * leadFreq * t) + 0.35 * sin(4.0 * PI * leadFreq * t)) * 0.40 * leadEnv
                                val bassWave = sin(2.0 * PI * bassFreq * t) * 0.42 * bassEnv
                                val kickWave = if (sIdx % 2 == 0 && norm < 0.35) {
                                    sin(2.0 * PI * (115.0 - norm * 220.0).coerceAtLeast(45.0) * t) * 0.50 * exp(-norm * 10.0)
                                } else 0.0
                                val hatWave = if (sIdx % 4 == 2 && norm < 0.20) {
                                    ((i * 73 % 200) / 100.0 - 1.0) * 0.16 * exp(-norm * 16.0)
                                } else 0.0
                                (leadWave + bassWave + kickWave + hatWave) * 6200.0 * vol
                            }
                            AudioMode.FIGHTING, AudioMode.BOSS_FIGHT -> {
                                val isBoss = mode == AudioMode.BOSS_FIGHT
                                val bFreq = if (isBoss) bossBass[sIdx % bossBass.size] else fightBass[sIdx % fightBass.size]
                                val hFreq = if (isBoss) bossBrass[sIdx % bossBrass.size] else fightBrass[sIdx % fightBrass.size]

                                // Heavy rhythmic battle sub-bass + grit harmonic (power-chord punch)
                                val bEnv = exp(-norm * 2.6)
                                val subBass = sin(2.0 * PI * bFreq * t) * 0.56
                                val fifthGrit = (sin(2.0 * PI * bFreq * 1.498 * t) + 0.32 * sin(2.0 * PI * bFreq * 3.0 * t)) * 0.28
                                val bassRiff = kotlin.math.tanh((subBass + fifthGrit) * (if (isBoss) 2.2 else 1.8)) * 0.55 * bEnv

                                // Cinematic brass / synth battle stabs
                                val brass = if (hFreq > 1.0) {
                                    val hEnv = exp(-norm * (if (isBoss) 2.2 else 2.8))
                                    val rawSaw = (sin(2.0 * PI * hFreq * t) + 0.55 * sin(4.0 * PI * hFreq * t) + 0.30 * sin(6.0 * PI * hFreq * t))
                                    rawSaw * (if (isBoss) 0.24 else 0.20) * hEnv
                                } else 0.0

                                // War taiko drum + double kick pattern
                                val hitKick = if (isBoss) (sIdx % 2 == 0 || sIdx % 8 == 5) else (sIdx % 4 == 0 || sIdx % 4 == 3 || sIdx % 8 == 6)
                                val kick = if (hitKick && norm < 0.42) {
                                    val sweep = (138.0 - norm * 290.0).coerceAtLeast(42.0)
                                    sin(2.0 * PI * sweep * t) * (if (isBoss) 0.72 else 0.64) * exp(-norm * 9.0)
                                } else 0.0

                                // Deep taiko accent on downbeats
                                val taiko = if ((sIdx % 8 == 0 || sIdx % 8 == 3 || (isBoss && sIdx % 8 == 6)) && norm < 0.55) {
                                    sin(2.0 * PI * (92.0 - norm * 65.0).coerceAtLeast(48.0) * t) * 0.48 * exp(-norm * 6.5)
                                } else 0.0

                                // Crisp battle snare / clap crack on backbeats
                                val snare = if ((sIdx % 4 == 2) && norm < 0.32) {
                                    val n = (((phase * 1103515245L + 12345L) and 0xFFFFL) / 32768.0) - 1.0
                                    (n * 0.52 + sin(2.0 * PI * 195.0 * t) * 0.28) * exp(-norm * 13.0)
                                } else 0.0

                                // Tight off-beat metallic hi-hat pulse
                                val hat = if (norm < 0.14) {
                                    val n = (((phase * 48271L) and 0xFFFFL) / 32768.0) - 1.0
                                    n * (if (isBoss) 0.18 else 0.12) * exp(-norm * 24.0)
                                } else 0.0

                                (bassRiff + brass + kick + taiko + snare + hat) * (if (isBoss) 7800.0 else 7200.0) * vol
                            }
                        }
                        pcm[i] = sample.toInt().coerceIn(-32000, 32000).toShort()
                    }
                    if (!isBgmPlaying || bgmGeneration != myGen) break
                    localTrack.write(pcm, 0, pcm.size)
                }
            } catch (e: Exception) {
                android.util.Log.w("AudioManager", "BGM loop error", e)
            } finally {
                synchronized(bgmLock) {
                    try { localTrack?.stop() } catch (_: Exception) {}
                    try { localTrack?.release() } catch (_: Exception) {}
                    if (bgmTrack === localTrack) {
                        bgmTrack = null
                    }
                }
            }
        }
    }

    fun pauseBackgroundMusic() {
        stopBackgroundMusic()
    }

    fun stopBackgroundMusic() {
        synchronized(bgmLock) {
            isBgmPlaying = false
            try {
                bgmTrack?.pause()
                bgmTrack?.flush()
                bgmTrack?.stop()
            } catch (_: Exception) {}
        }
        abandonGameAudioFocus(appContext)
    }

    fun startAmbientSound(themeKey: String) {
        if (isSoundMuted()) return
        synchronized(bgmLock) {
            if (isAmbientPlaying && currentAmbientKey == themeKey) return
            if (isAmbientPlaying) {
                isAmbientPlaying = false
                try {
                    ambientTrack?.pause()
                    ambientTrack?.flush()
                    ambientTrack?.stop()
                } catch (_: Exception) {}
            }
            currentAmbientKey = themeKey
            isAmbientPlaying = true
        }
        sharedScope.launch {
            var localTrack: AudioTrack? = null
            try {
                val minBuf = AudioTrack.getMinBufferSize(
                    SAMPLE_RATE, AudioFormat.CHANNEL_OUT_MONO, AudioFormat.ENCODING_PCM_16BIT
                )
                localTrack = AudioTrack.Builder()
                    .setAudioAttributes(
                        AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_GAME)
                            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                            .build()
                    )
                    .setAudioFormat(
                        AudioFormat.Builder()
                            .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                            .setSampleRate(SAMPLE_RATE)
                            .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                            .build()
                    )
                    .setBufferSizeInBytes(minBuf.coerceAtLeast(SAMPLE_RATE / 2))
                    .build()
                synchronized(bgmLock) {
                    if (!isAmbientPlaying || isSoundMuted()) {
                        localTrack.release()
                        return@launch
                    }
                    ambientTrack = localTrack
                }
                localTrack.play()
                val chunk = ShortArray(SAMPLE_RATE / 5) // 200ms chunk
                var phase = 0.0
                var tick = 0
                val isVillage = themeKey.contains("VILLAGE") || themeKey.contains("RAJBARI")
                val isLava = themeKey.contains("LAVA") || themeKey.contains("CORRUPTED")
                val isSciFi = themeKey.contains("ALIEN") || themeKey.contains("SPACESHIP") ||
                    themeKey.contains("COSMIC") || themeKey.contains("RIFT") || themeKey.contains("BIOMECH")
                val isForest = themeKey.contains("FOREST") || themeKey.contains("MONSTER") ||
                    themeKey.contains("SWAMP") || themeKey.contains("CAVE")

                while (isAmbientPlaying && !isSoundMuted()) {
                    val vol = getSfxVolume() * 0.28f
                    tick++
                    val chirpNow = isVillage && (tick % 11 == 0 || tick % 19 == 0)
                    val chirpBase = 2100.0 + (tick % 4) * 260.0
                    for (i in chunk.indices) {
                        val t = i.toDouble() / SAMPLE_RATE
                        phase += 1.0 / SAMPLE_RATE
                        val noise = (Random.nextDouble() * 2.0 - 1.0)
                        var sig = when {
                            isVillage -> {
                                // Gentle wind breeze + occasional bird chirps
                                val wind = noise * (0.14 + 0.08 * sin(phase * 0.9))
                                val bird = if (chirpNow && t < 0.14) {
                                    val sweep = chirpBase + sin(t * 95.0) * 420.0
                                    sin(2.0 * PI * sweep * t) * exp(-t * 16.0) * 0.48
                                } else 0.0
                                wind + bird
                            }
                            isLava -> {
                                // Deep magma rumble
                                val rumble = sin(2.0 * PI * 54.0 * phase) * 0.28 + noise * 0.22
                                rumble
                            }
                            isSciFi -> {
                                // Subtle starship harmonic hum
                                sin(2.0 * PI * 82.0 * phase) * 0.18 + sin(2.0 * PI * 164.0 * phase) * 0.08
                            }
                            isForest -> {
                                // Night wind + distant cricket pulse
                                val cricket = if (tick % 5 == 0) sin(2.0 * PI * 3600.0 * t) * 0.09 * (0.5 + 0.5 * sin(t * 48.0)) else 0.0
                                noise * 0.12 + cricket
                            }
                            else -> {
                                // Soft urban / desert wind bed
                                noise * (0.10 + 0.04 * sin(phase * 0.6))
                            }
                        }
                        chunk[i] = (sig * 12000.0 * vol).toInt().coerceIn(-32000, 32000).toShort()
                    }
                    if (!isAmbientPlaying) break
                    localTrack.write(chunk, 0, chunk.size)
                }
            } catch (_: Exception) {
            } finally {
                synchronized(bgmLock) {
                    try { localTrack?.stop() } catch (_: Exception) {}
                    try { localTrack?.release() } catch (_: Exception) {}
                    if (ambientTrack === localTrack) ambientTrack = null
                }
            }
        }
    }

    fun stopAmbientSound() {
        synchronized(bgmLock) {
            isAmbientPlaying = false
            try {
                ambientTrack?.pause()
                ambientTrack?.flush()
                ambientTrack?.stop()
            } catch (_: Exception) {}
        }
    }

    fun playSoundEffect(effectName: String, gainMultiplier: Float = 1.0f) {
        if (isSoundMuted()) return
        val sfxVol = (getSfxVolume() * gainMultiplier).coerceIn(0f, 1f)
        if (sfxVol <= 0.01f) return
        val minGap = sfxMinIntervalMs[effectName] ?: 45L
        val now = System.currentTimeMillis()
        val prev = sfxLastPlayedMs[effectName] ?: 0L
        if (now - prev < minGap) return
        sfxLastPlayedMs[effectName] = now
        sharedScope.launch {
            try {
                playCachedEffect(effectName, sfxVol)
            } catch (e: Exception) {
                android.util.Log.w("AudioManager", "SFX playback failed: $effectName", e)
            }
        }
    }

    private fun playCachedEffect(name: String, volume: Float) {
        val basePcm = sfxCache.getOrPut(name) { synthesizeEffectBuffer(name) }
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
                    .setSampleRate(SAMPLE_RATE)
                    .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                    .build()
            )
            .setBufferSizeInBytes(basePcm.size * 2)
            .setTransferMode(AudioTrack.MODE_STATIC)
            .build()

        track.write(basePcm, 0, basePcm.size)
        track.setVolume(volume.coerceIn(0f, 1f))
        track.play()
        val durationMs = (basePcm.size * 1000L) / SAMPLE_RATE
        sharedScope.launch {
            delay((durationMs + 80).milliseconds)
            try {
                track.stop()
                track.release()
            } catch (_: Exception) {}
        }
    }

    private fun synthesizeEffectBuffer(name: String): ShortArray {
        val durationMs = when (name) {
            "punch" -> 95
            "kick" -> 140
            "heavy" -> 175
            "block" -> 80
            "hit" -> 115
            "special" -> 300
            "jump" -> 115
            "land" -> 85
            "ko" -> 460
            "dog_bark" -> 150
            "dog_catch" -> 320
            "coin" -> 120
            "motorcycle_horn" -> 360
            "bicycle_bell" -> 280
            "jetpack" -> 320
            "powerup_pickup" -> 240
            "powerup_expire" -> 210
            "dodge" -> 110
            "counter" -> 200
            "uppercut" -> 190
            "boss_intro" -> 480
            "roar" -> 420
            "laser" -> 260
            "weapon_swing" -> 125
            "weapon_hit" -> 150
            "knife_slash" -> 95
            "knife_hit" -> 115
            "sword_slash" -> 145
            "stick_swing" -> 130
            "stick_crack" -> 125
            "heavy_weapon_swing" -> 210
            "heavy_weapon_impact" -> 230
            "shield_absorb" -> 220
            "train_horn" -> 620
            "train_passing" -> 420
            "crossing_bell" -> 360
            "mission_complete" -> 480
            "gap_bonus" -> 210
            // Bounce Mode SFX
            "bounce_jump" -> 125
            "bounce_fall" -> 220
            "bounce_land" -> 110
            "bounce_boing" -> 175
            "bounce_collect" -> 140
            "bounce_hit" -> 165
            "bounce_death" -> 420
            "bounce_win" -> 520
            // Ludo Mode SFX
            "ludo_dice_roll" -> 460
            "ludo_dice_land" -> 110
            "ludo_select" -> 65
            "ludo_step" -> 75
            "ludo_capture" -> 240
            "ludo_home" -> 360
            "ludo_turn" -> 95
            "ludo_win" -> 540
            // Chess Mode SFX
            "chess_move" -> 85
            "chess_capture" -> 125
            "chess_check" -> 185
            // Run Mode Vehicle Boarding & Crash SFX
            "car_door" -> 210
            "car_crash_light" -> 220
            "car_crash_heavy" -> 380
            "vehicle_skid" -> 280
            "car_knock_away" -> 310
            "boat_splash" -> 260
            // Fight Mode New Weapon SFX
            "chain_spin" -> 260
            "chain_hit" -> 190
            "hammer_slam" -> 280
            "spear_thrust" -> 150
            "staff_spin" -> 190
            "energy_slash" -> 185
            "electric_zap" -> 175
            "enemy_death" -> 380
            "three_car_reaction" -> 420
            "flow_up" -> 220
            "near_miss" -> 115
            "stunt_jump" -> 240
            "thunder" -> 680
            "hitstop_heavy" -> 160
            else -> 90
        }
        val numSamples = (SAMPLE_RATE * (durationMs / 1000.0)).toInt()
        val buffer = ShortArray(numSamples)

        when (name) {
            "flow_up" -> {
                for (i in buffer.indices) {
                    val t = i.toDouble() / SAMPLE_RATE
                    val step = if (t < 0.07) 523.25 else if (t < 0.14) 659.25 else 783.99
                    val env = exp(-t * 8.0)
                    buffer[i] = ((sin(2.0 * PI * step * t) * 0.75 + sin(2.0 * PI * step * 2.0 * t) * 0.25) * 19000 * env).toInt().toShort()
                }
            }
            "near_miss" -> {
                for (i in buffer.indices) {
                    val t = i.toDouble() / SAMPLE_RATE
                    val freq = 900.0 + t * 4800.0
                    val whoosh = (Random.nextDouble() * 2.0 - 1.0) * 0.35
                    val env = sin((i.toDouble() / numSamples) * PI)
                    buffer[i] = (((sin(2.0 * PI * freq * t) * 0.45 + whoosh).coerceIn(-1.0, 1.0)) * 16500 * env).toInt().toShort()
                }
            }
            "stunt_jump" -> {
                for (i in buffer.indices) {
                    val t = i.toDouble() / SAMPLE_RATE
                    val freq = 340.0 + t * 1850.0 + sin(t * 42.0) * 40.0
                    val env = (1.0 - (i.toDouble() / numSamples)).coerceIn(0.0, 1.0)
                    buffer[i] = (sin(2.0 * PI * freq * t) * 18500 * env).toInt().toShort()
                }
            }
            "thunder" -> {
                for (i in buffer.indices) {
                    val t = i.toDouble() / SAMPLE_RATE
                    val env = exp(-t * 3.1) * (0.65 + 0.35 * sin(t * 28.0))
                    val rumble = sin(2.0 * PI * (48.0 - t * 18.0).coerceAtLeast(24.0) * t) * 0.55
                    val crack = (Random.nextDouble() * 2.0 - 1.0) * 0.55
                    buffer[i] = ((rumble + crack).coerceIn(-1.0, 1.0) * 19500 * env).toInt().toShort()
                }
            }
            "hitstop_heavy" -> {
                for (i in buffer.indices) {
                    val t = i.toDouble() / SAMPLE_RATE
                    val sub = sin(2.0 * PI * (92.0 - t * 280.0).coerceAtLeast(30.0) * t)
                    val crunch = (Random.nextDouble() * 2.0 - 1.0) * 0.42
                    val env = exp(-t * 16.0)
                    buffer[i] = ((sub + crunch).coerceIn(-1.0, 1.0) * 26500 * env).toInt().toShort()
                }
            }
            "motorcycle_horn" -> {
                for (i in buffer.indices) {
                    val t = i.toDouble() / SAMPLE_RATE
                    val wave = sin(2.0 * PI * 420.0 * t) + sin(2.0 * PI * 525.0 * t)
                    val env = (1.0 - (i.toDouble() / numSamples)).coerceIn(0.0, 1.0)
                    buffer[i] = (wave * 11500 * env).toInt().toShort()
                }
            }
            "bicycle_bell" -> {
                for (i in buffer.indices) {
                    val t = i.toDouble() / SAMPLE_RATE
                    val freq = if ((i / 800) % 2 == 0) 1760.0 else 2200.0
                    val env = (1.0 - (i.toDouble() / numSamples)).coerceIn(0.0, 1.0)
                    buffer[i] = (sin(2.0 * PI * freq * t) * 15500 * env).toInt().toShort()
                }
            }
            "jetpack" -> {
                for (i in buffer.indices) {
                    val t = i.toDouble() / SAMPLE_RATE
                    val noise = (Random.nextDouble() * 2.0 - 1.0) * 0.7
                    val hum = sin(2.0 * PI * 180.0 * t) * 0.3
                    val env = (1.0 - (i.toDouble() / numSamples)).coerceIn(0.0, 1.0)
                    buffer[i] = ((noise + hum) * 14000 * env).toInt().toShort()
                }
            }
            "powerup_pickup" -> {
                for (i in buffer.indices) {
                    val t = i.toDouble() / SAMPLE_RATE
                    val freq = 420.0 + (t * 2500.0)
                    val env = (1.0 - (i.toDouble() / numSamples)).coerceIn(0.0, 1.0)
                    buffer[i] = (sin(2.0 * PI * freq * t) * 18500 * env).toInt().toShort()
                }
            }
            "powerup_expire" -> {
                for (i in buffer.indices) {
                    val t = i.toDouble() / SAMPLE_RATE
                    val freq = (1200.0 - t * 1800.0).coerceAtLeast(200.0)
                    val env = (1.0 - (i.toDouble() / numSamples)).coerceIn(0.0, 1.0)
                    buffer[i] = (sin(2.0 * PI * freq * t) * 15000 * env).toInt().toShort()
                }
            }
            "punch" -> {
                for (i in buffer.indices) {
                    val t = i.toDouble() / SAMPLE_RATE
                    val freq = (180.0 - (t * 950.0)).coerceAtLeast(42.0)
                    val sine = sin(2.0 * PI * freq * t)
                    val noise = (Random.nextDouble() * 2.0 - 1.0) * 0.38
                    val env = (1.0 - (i.toDouble() / numSamples)).coerceIn(0.0, 1.0)
                    buffer[i] = ((sine + noise).coerceIn(-1.0, 1.0) * 18500 * env).toInt().toShort()
                }
            }
            "kick" -> {
                for (i in buffer.indices) {
                    val t = i.toDouble() / SAMPLE_RATE
                    val freq = (150.0 - t * 720.0).coerceAtLeast(38.0)
                    val env = (1.0 - (i.toDouble() / numSamples)).coerceIn(0.0, 1.0)
                    buffer[i] = (sin(2.0 * PI * freq * t) * 24000 * env).toInt().toShort()
                }
            }
            "heavy" -> {
                for (i in buffer.indices) {
                    val t = i.toDouble() / SAMPLE_RATE
                    val freq = (230.0 - t * 1150.0).coerceAtLeast(32.0)
                    val wave = sin(2.0 * PI * freq * t) + (Random.nextDouble() - 0.5) * 0.5
                    val env = (1.0 - (i.toDouble() / numSamples)).coerceIn(0.0, 1.0)
                    buffer[i] = (wave.coerceIn(-1.0, 1.0) * 26000 * env).toInt().toShort()
                }
            }
            "block" -> {
                for (i in buffer.indices) {
                    val t = i.toDouble() / SAMPLE_RATE
                    val env = (1.0 - (i.toDouble() / numSamples)).coerceIn(0.0, 1.0)
                    buffer[i] = (sin(2.0 * PI * 860.0 * t) * 15500 * env).toInt().toShort()
                }
            }
            "hit" -> {
                for (i in buffer.indices) {
                    val t = i.toDouble() / SAMPLE_RATE
                    val freq = (250.0 - t * 650.0).coerceAtLeast(50.0)
                    val env = (1.0 - (i.toDouble() / numSamples)).coerceIn(0.0, 1.0)
                    buffer[i] = (sin(2.0 * PI * freq * t) * 19500 * env).toInt().toShort()
                }
            }
            "special" -> {
                for (i in buffer.indices) {
                    val t = i.toDouble() / SAMPLE_RATE
                    val freq = 320.0 + (t * 4200.0)
                    val env = (1.0 - (i.toDouble() / numSamples)).coerceIn(0.0, 1.0)
                    buffer[i] = (sin(2.0 * PI * freq * t) * 22000 * env).toInt().toShort()
                }
            }
            "jump" -> {
                for (i in buffer.indices) {
                    val t = i.toDouble() / SAMPLE_RATE
                    val freq = 230.0 + (t * 3200.0)
                    val env = (1.0 - (i.toDouble() / numSamples)).coerceIn(0.0, 1.0)
                    buffer[i] = (sin(2.0 * PI * freq * t) * 14500 * env).toInt().toShort()
                }
            }
            "land" -> {
                for (i in buffer.indices) {
                    val t = i.toDouble() / SAMPLE_RATE
                    val env = (1.0 - (i.toDouble() / numSamples)).coerceIn(0.0, 1.0)
                    buffer[i] = (sin(2.0 * PI * 100.0 * t) * 17500 * env).toInt().toShort()
                }
            }
            "ko" -> {
                for (i in buffer.indices) {
                    val t = i.toDouble() / SAMPLE_RATE
                    val freq = (420.0 - t * 800.0).coerceAtLeast(70.0)
                    val env = (1.0 - (i.toDouble() / numSamples)).coerceIn(0.0, 1.0)
                    buffer[i] = (sin(2.0 * PI * freq * t) * 24000 * env).toInt().toShort()
                }
            }
            "dog_bark" -> {
                for (i in buffer.indices) {
                    val t = i.toDouble() / SAMPLE_RATE
                    val mod = if ((i / 700) % 2 == 0) 1.0 else 0.25
                    val sine = sin(2.0 * PI * 480.0 * t) + (Random.nextDouble() - 0.5) * 0.35
                    val env = (1.0 - (i.toDouble() / numSamples)).coerceIn(0.0, 1.0)
                    buffer[i] = (sine * 20000 * mod * env).toInt().toShort()
                }
            }
            "dog_catch" -> {
                for (i in buffer.indices) {
                    val t = i.toDouble() / SAMPLE_RATE
                    val freq = 190.0 + (Random.nextDouble() * 50.0)
                    val env = (1.0 - (i.toDouble() / numSamples)).coerceIn(0.0, 1.0)
                    buffer[i] = (sin(2.0 * PI * freq * t) * 24000 * env).toInt().toShort()
                }
            }
            "coin" -> {
                for (i in buffer.indices) {
                    val t = i.toDouble() / SAMPLE_RATE
                    val freq = if (t < 0.05) 1046.5 else 1318.5
                    val env = (1.0 - (i.toDouble() / numSamples)).coerceIn(0.0, 1.0)
                    buffer[i] = (sin(2.0 * PI * freq * t) * 18000 * env).toInt().toShort()
                }
            }
            "dodge" -> {
                for (i in buffer.indices) {
                    val t = i.toDouble() / SAMPLE_RATE
                    val noise = (Random.nextDouble() * 2.0 - 1.0) * 0.55
                    val whoosh = sin(2.0 * PI * (340.0 - t * 1400.0).coerceAtLeast(90.0) * t) * 0.45
                    val env = (1.0 - (i.toDouble() / numSamples)).coerceIn(0.0, 1.0)
                    buffer[i] = ((noise + whoosh) * 15000 * env).toInt().toShort()
                }
            }
            "counter", "uppercut" -> {
                for (i in buffer.indices) {
                    val t = i.toDouble() / SAMPLE_RATE
                    val freq = 220.0 + t * 1900.0
                    val wave = sin(2.0 * PI * freq * t) + (Random.nextDouble() - 0.5) * 0.4
                    val env = (1.0 - (i.toDouble() / numSamples)).coerceIn(0.0, 1.0)
                    buffer[i] = (wave.coerceIn(-1.0, 1.0) * 23000 * env).toInt().toShort()
                }
            }
            "boss_intro", "roar" -> {
                for (i in buffer.indices) {
                    val t = i.toDouble() / SAMPLE_RATE
                    val freq = (135.0 - t * 140.0).coerceAtLeast(48.0)
                    val growl = sin(2.0 * PI * freq * t) + 0.5 * sin(2.0 * PI * freq * 1.5 * t) + (Random.nextDouble() - 0.5) * 0.45
                    val env = (1.0 - (i.toDouble() / numSamples) * 0.85).coerceIn(0.0, 1.0)
                    buffer[i] = (growl.coerceIn(-1.0, 1.0) * 22000 * env).toInt().toShort()
                }
            }
            "laser" -> {
                for (i in buffer.indices) {
                    val t = i.toDouble() / SAMPLE_RATE
                    val freq = (1400.0 - t * 3800.0).coerceAtLeast(220.0)
                    val env = (1.0 - (i.toDouble() / numSamples)).coerceIn(0.0, 1.0)
                    buffer[i] = (sin(2.0 * PI * freq * t) * 20000 * env).toInt().toShort()
                }
            }
            "weapon_swing" -> {
                for (i in buffer.indices) {
                    val t = i.toDouble() / SAMPLE_RATE
                    val whoosh = (Random.nextDouble() * 2.0 - 1.0) * 0.50
                    val ring = sin(2.0 * PI * (560.0 - t * 1800.0).coerceAtLeast(180.0) * t) * 0.50
                    val env = (1.0 - (i.toDouble() / numSamples)).coerceIn(0.0, 1.0)
                    buffer[i] = ((whoosh + ring) * 16000 * env).toInt().toShort()
                }
            }
            "weapon_hit" -> {
                for (i in buffer.indices) {
                    val t = i.toDouble() / SAMPLE_RATE
                    val clang = sin(2.0 * PI * 980.0 * t) * 0.45 + sin(2.0 * PI * 1420.0 * t) * 0.35 + (Random.nextDouble() - 0.5) * 0.5
                    val env = exp(-t * 24.0)
                    buffer[i] = (clang.coerceIn(-1.0, 1.0) * 24000 * env).toInt().toShort()
                }
            }
            "knife_slash" -> {
                for (i in buffer.indices) {
                    val t = i.toDouble() / SAMPLE_RATE
                    val zip = (Random.nextDouble() * 2.0 - 1.0) * 0.55 + sin(2.0 * PI * (2400.0 - t * 9000.0).coerceAtLeast(680.0) * t) * 0.45
                    val env = exp(-t * 28.0)
                    buffer[i] = (zip.coerceIn(-1.0, 1.0) * 18500 * env).toInt().toShort()
                }
            }
            "knife_hit" -> {
                for (i in buffer.indices) {
                    val t = i.toDouble() / SAMPLE_RATE
                    val slice = (Random.nextDouble() * 2.0 - 1.0) * 0.65 + sin(2.0 * PI * 1850.0 * t) * 0.35
                    val env = exp(-t * 32.0)
                    buffer[i] = (slice.coerceIn(-1.0, 1.0) * 22000 * env).toInt().toShort()
                }
            }
            "sword_slash" -> {
                for (i in buffer.indices) {
                    val t = i.toDouble() / SAMPLE_RATE
                    val air = (Random.nextDouble() * 2.0 - 1.0) * 0.45 + sin(2.0 * PI * (1200.0 - t * 4600.0).coerceAtLeast(240.0) * t) * 0.55
                    val env = (1.0 - (i.toDouble() / numSamples)).coerceIn(0.0, 1.0)
                    buffer[i] = (air.coerceIn(-1.0, 1.0) * 20000 * env).toInt().toShort()
                }
            }
            "stick_swing" -> {
                for (i in buffer.indices) {
                    val t = i.toDouble() / SAMPLE_RATE
                    val whoosh = (Random.nextDouble() * 2.0 - 1.0) * 0.6 + sin(2.0 * PI * (360.0 + sin(t * 24.0) * 140.0) * t) * 0.4
                    val env = sin((i.toDouble() / numSamples) * PI)
                    buffer[i] = (whoosh.coerceIn(-1.0, 1.0) * 18000 * env).toInt().toShort()
                }
            }
            "stick_crack" -> {
                for (i in buffer.indices) {
                    val t = i.toDouble() / SAMPLE_RATE
                    val wood = sin(2.0 * PI * 420.0 * t) * 0.55 + sin(2.0 * PI * 760.0 * t) * 0.25 + (Random.nextDouble() - 0.5) * 0.6
                    val env = exp(-t * 36.0)
                    buffer[i] = (wood.coerceIn(-1.0, 1.0) * 25500 * env).toInt().toShort()
                }
            }
            "heavy_weapon_swing" -> {
                for (i in buffer.indices) {
                    val t = i.toDouble() / SAMPLE_RATE
                    val deepWhoosh = (Random.nextDouble() * 2.0 - 1.0) * 0.5 + sin(2.0 * PI * (240.0 - t * 650.0).coerceAtLeast(70.0) * t) * 0.5
                    val env = sin((i.toDouble() / numSamples) * PI)
                    buffer[i] = (deepWhoosh.coerceIn(-1.0, 1.0) * 21000 * env).toInt().toShort()
                }
            }
            "heavy_weapon_impact" -> {
                for (i in buffer.indices) {
                    val t = i.toDouble() / SAMPLE_RATE
                    val boom = sin(2.0 * PI * (120.0 - t * 240.0).coerceAtLeast(42.0) * t) * 0.6 + sin(2.0 * PI * 860.0 * t) * 0.25 + (Random.nextDouble() - 0.5) * 0.5
                    val env = exp(-t * 16.0)
                    buffer[i] = (boom.coerceIn(-1.0, 1.0) * 27000 * env).toInt().toShort()
                }
            }
            "shield_absorb" -> {
                for (i in buffer.indices) {
                    val t = i.toDouble() / SAMPLE_RATE
                    val freq = 320.0 + sin(t * 24.0) * 120.0
                    val env = (1.0 - (i.toDouble() / numSamples)).coerceIn(0.0, 1.0)
                    buffer[i] = (sin(2.0 * PI * freq * t) * 20000 * env).toInt().toShort()
                }
            }
            "train_horn" -> {
                // Classic deep Bangladeshi twin-tone diesel locomotive horn
                for (i in buffer.indices) {
                    val t = i.toDouble() / SAMPLE_RATE
                    val env = when {
                        t < 0.06 -> t / 0.06
                        t > 0.48 -> ((0.62 - t) / 0.14).coerceIn(0.0, 1.0)
                        else -> 1.0
                    }
                    val tone = sin(2.0 * PI * 277.0 * t) * 0.46 +
                        sin(2.0 * PI * 349.0 * t) * 0.40 +
                        sin(2.0 * PI * 554.0 * t) * 0.14
                    buffer[i] = (tone * 21000 * env).toInt().coerceIn(-32000, 32000).toShort()
                }
            }
            "train_passing" -> {
                // Rhythmic rail joint clack-clack + rushing air whoosh
                for (i in buffer.indices) {
                    val t = i.toDouble() / SAMPLE_RATE
                    val clack = if (t in 0.04..0.09 || t in 0.22..0.27) {
                        sin(2.0 * PI * 140.0 * t) * 0.65 + (Random.nextDouble() - 0.5) * 0.5
                    } else 0.0
                    val rush = (Random.nextDouble() * 2.0 - 1.0) * 0.30 * sin((t / 0.42) * PI)
                    buffer[i] = ((clack + rush).coerceIn(-1.0, 1.0) * 19500).toInt().toShort()
                }
            }
            "crossing_bell" -> {
                // High metallic railway level-crossing warning ding-ding
                for (i in buffer.indices) {
                    val t = i.toDouble() / SAMPLE_RATE
                    val strikeT = t % 0.18
                    val bell = sin(2.0 * PI * 1560.0 * strikeT) * 0.6 + sin(2.0 * PI * 2480.0 * strikeT) * 0.35
                    val env = exp(-strikeT * 18.0)
                    buffer[i] = (bell * 18500 * env).toInt().coerceIn(-32000, 32000).toShort()
                }
            }
            "mission_complete" -> {
                // Bright celebratory ascending triad chime (C5 - E5 - G5 - C6)
                val notes = doubleArrayOf(523.25, 659.25, 783.99, 1046.50)
                for (i in buffer.indices) {
                    val t = i.toDouble() / SAMPLE_RATE
                    val noteIdx = (t / 0.11).toInt().coerceIn(0, notes.lastIndex)
                    val nt = t - noteIdx * 0.11
                    val env = exp(-nt * 8.5)
                    val sig = sin(2.0 * PI * notes[noteIdx] * t) + 0.3 * sin(2.0 * PI * notes[noteIdx] * 2.0 * t)
                    buffer[i] = (sig * 16500 * env).toInt().coerceIn(-32000, 32000).toShort()
                }
            }
            "gap_bonus" -> {
                for (i in buffer.indices) {
                    val t = i.toDouble() / SAMPLE_RATE
                    val freq = if (t < 0.09) 784.0 else 1174.66
                    val env = exp(-(t % 0.09) * 14.0)
                    buffer[i] = (sin(2.0 * PI * freq * t) * 19000 * env).toInt().toShort()
                }
            }
            "bounce_jump" -> {
                for (i in buffer.indices) {
                    val t = i.toDouble() / SAMPLE_RATE
                    val freq = 260.0 + t * 2600.0
                    val env = (1.0 - (i.toDouble() / numSamples)).coerceIn(0.0, 1.0)
                    buffer[i] = (sin(2.0 * PI * freq * t) * 17500 * env).toInt().toShort()
                }
            }
            "bounce_fall" -> {
                for (i in buffer.indices) {
                    val t = i.toDouble() / SAMPLE_RATE
                    val freq = (620.0 - t * 1800.0).coerceAtLeast(140.0)
                    val whoosh = (Random.nextDouble() * 2.0 - 1.0) * 0.25 + sin(2.0 * PI * freq * t) * 0.75
                    val env = sin((i.toDouble() / numSamples) * PI)
                    buffer[i] = (whoosh.coerceIn(-1.0, 1.0) * 11500 * env).toInt().toShort()
                }
            }
            "bounce_land" -> {
                for (i in buffer.indices) {
                    val t = i.toDouble() / SAMPLE_RATE
                    val freq = (135.0 - t * 520.0).coerceAtLeast(52.0)
                    val env = exp(-t * 28.0)
                    buffer[i] = (sin(2.0 * PI * freq * t) * 19500 * env).toInt().toShort()
                }
            }
            "bounce_boing" -> {
                for (i in buffer.indices) {
                    val t = i.toDouble() / SAMPLE_RATE
                    val freq = 220.0 + sin(t * 48.0) * 120.0 + t * 720.0
                    val env = exp(-t * 9.5)
                    buffer[i] = (sin(2.0 * PI * freq * t) * 20000 * env).toInt().toShort()
                }
            }
            "bounce_collect" -> {
                for (i in buffer.indices) {
                    val t = i.toDouble() / SAMPLE_RATE
                    val freq = if (t < 0.06) 880.0 else 1318.5
                    val env = exp(-(t % 0.06) * 16.0)
                    buffer[i] = (sin(2.0 * PI * freq * t) * 18500 * env).toInt().toShort()
                }
            }
            "bounce_hit" -> {
                for (i in buffer.indices) {
                    val t = i.toDouble() / SAMPLE_RATE
                    val wave = sin(2.0 * PI * 180.0 * t) * 0.5 + (Random.nextDouble() * 2.0 - 1.0) * 0.5
                    val env = exp(-t * 20.0)
                    buffer[i] = (wave.coerceIn(-1.0, 1.0) * 22500 * env).toInt().toShort()
                }
            }
            "bounce_death" -> {
                for (i in buffer.indices) {
                    val t = i.toDouble() / SAMPLE_RATE
                    val freq = (420.0 - t * 780.0).coerceAtLeast(85.0)
                    val env = (1.0 - (i.toDouble() / numSamples)).coerceIn(0.0, 1.0)
                    buffer[i] = ((sin(2.0 * PI * freq * t) * 0.7 + sin(2.0 * PI * freq * 0.5 * t) * 0.3) * 23000 * env).toInt().toShort()
                }
            }
            "bounce_win", "ludo_win" -> {
                val notes = doubleArrayOf(523.25, 659.25, 783.99, 1046.50, 1318.50)
                for (i in buffer.indices) {
                    val t = i.toDouble() / SAMPLE_RATE
                    val idx = (t / 0.10).toInt().coerceIn(0, notes.lastIndex)
                    val nt = t - idx * 0.10
                    val env = exp(-nt * 7.5)
                    buffer[i] = ((sin(2.0 * PI * notes[idx] * t) + 0.3 * sin(2.0 * PI * notes[idx] * 2.0 * t)) * 18000 * env).toInt().coerceIn(-32000, 32000).toShort()
                }
            }
            "ludo_dice_roll" -> {
                for (i in buffer.indices) {
                    val t = i.toDouble() / SAMPLE_RATE
                    val clickPhase = (t * 26.0) % 1.0
                    val env = exp(-clickPhase * 18.0) * (1.0 - t * 0.65).coerceIn(0.2, 1.0)
                    val rattle = sin(2.0 * PI * (680.0 + ((i / 1700) % 5) * 145.0) * t) * 0.55 + (Random.nextDouble() * 2.0 - 1.0) * 0.45
                    buffer[i] = (rattle.coerceIn(-1.0, 1.0) * 19500 * env).toInt().toShort()
                }
            }
            "ludo_dice_land", "chess_move" -> {
                for (i in buffer.indices) {
                    val t = i.toDouble() / SAMPLE_RATE
                    val thud = sin(2.0 * PI * (if (name == "chess_move") 290.0 else 360.0) * t) * 0.72 + (Random.nextDouble() * 2.0 - 1.0) * 0.28
                    val env = exp(-t * 36.0)
                    buffer[i] = (thud.coerceIn(-1.0, 1.0) * 21000 * env).toInt().toShort()
                }
            }
            "ludo_select", "ludo_turn" -> {
                for (i in buffer.indices) {
                    val t = i.toDouble() / SAMPLE_RATE
                    val freq = if (name == "ludo_select") 880.0 else 659.25
                    val env = exp(-t * 28.0)
                    buffer[i] = (sin(2.0 * PI * freq * t) * 14500 * env).toInt().toShort()
                }
            }
            "ludo_step" -> {
                for (i in buffer.indices) {
                    val t = i.toDouble() / SAMPLE_RATE
                    val env = exp(-t * 42.0)
                    buffer[i] = (sin(2.0 * PI * 540.0 * t) * 15500 * env).toInt().toShort()
                }
            }
            "ludo_capture", "chess_capture" -> {
                for (i in buffer.indices) {
                    val t = i.toDouble() / SAMPLE_RATE
                    val freq = (620.0 - t * 2400.0).coerceAtLeast(160.0)
                    val env = exp(-t * 16.0)
                    buffer[i] = ((sin(2.0 * PI * freq * t) * 0.65 + (Random.nextDouble() - 0.5) * 0.5) * 23000 * env).toInt().toShort()
                }
            }
            "ludo_home" -> {
                val notes = doubleArrayOf(587.33, 783.99, 1046.50)
                for (i in buffer.indices) {
                    val t = i.toDouble() / SAMPLE_RATE
                    val idx = (t / 0.11).toInt().coerceIn(0, notes.lastIndex)
                    val env = exp(-(t % 0.11) * 10.0)
                    buffer[i] = (sin(2.0 * PI * notes[idx] * t) * 19500 * env).toInt().toShort()
                }
            }
            "chess_check" -> {
                for (i in buffer.indices) {
                    val t = i.toDouble() / SAMPLE_RATE
                    val env = exp(-t * 16.0)
                    buffer[i] = ((sin(2.0 * PI * 987.77 * t) + 0.5 * sin(2.0 * PI * 1480.0 * t)) * 16000 * env).toInt().toShort()
                }
            }
            "car_door" -> {
                for (i in buffer.indices) {
                    val t = i.toDouble() / SAMPLE_RATE
                    val latch = if (t > 0.08) sin(2.0 * PI * 150.0 * (t - 0.08)) * exp(-(t - 0.08) * 32.0) else 0.0
                    val creak = if (t < 0.08) sin(2.0 * PI * 320.0 * t) * 0.3 else 0.0
                    buffer[i] = ((latch + creak).coerceIn(-1.0, 1.0) * 22000).toInt().toShort()
                }
            }
            "car_crash_light", "car_crash_heavy" -> {
                val heavy = name == "car_crash_heavy"
                for (i in buffer.indices) {
                    val t = i.toDouble() / SAMPLE_RATE
                    val metal = sin(2.0 * PI * (if (heavy) 210.0 else 320.0) * t) * 0.42 +
                        sin(2.0 * PI * 890.0 * t) * 0.28 +
                        (Random.nextDouble() * 2.0 - 1.0) * (if (heavy) 0.72 else 0.48)
                    val crunch = exp(-t * (if (heavy) 7.5 else 14.0))
                    buffer[i] = (metal.coerceIn(-1.0, 1.0) * (if (heavy) 29000 else 21500) * crunch).toInt().toShort()
                }
            }
            "vehicle_skid" -> {
                for (i in buffer.indices) {
                    val t = i.toDouble() / SAMPLE_RATE
                    val screech = sin(2.0 * PI * (1280.0 + sin(t * 22.0) * 140.0) * t) * 0.48 +
                        (Random.nextDouble() * 2.0 - 1.0) * 0.36
                    val env = sin((i.toDouble() / numSamples) * PI)
                    buffer[i] = (screech.coerceIn(-1.0, 1.0) * 16500 * env).toInt().toShort()
                }
            }
            "car_knock_away" -> {
                for (i in buffer.indices) {
                    val t = i.toDouble() / SAMPLE_RATE
                    val whoosh = (Random.nextDouble() * 2.0 - 1.0) * 0.50 +
                        sin(2.0 * PI * (480.0 - t * 1150.0).coerceAtLeast(110.0) * t) * 0.50
                    val env = sin((i.toDouble() / numSamples) * PI)
                    buffer[i] = (whoosh.coerceIn(-1.0, 1.0) * 20500 * env).toInt().toShort()
                }
            }
            "boat_splash" -> {
                for (i in buffer.indices) {
                    val t = i.toDouble() / SAMPLE_RATE
                    val noise = (Random.nextDouble() * 2.0 - 1.0) * 0.85
                    val env = exp(-t * 10.5)
                    buffer[i] = (noise * 18500 * env).toInt().toShort()
                }
            }
            "chain_spin", "staff_spin" -> {
                for (i in buffer.indices) {
                    val t = i.toDouble() / SAMPLE_RATE
                    val rattle = if (name == "chain_spin") sin(2.0 * PI * 1420.0 * t) * (if ((i / 600) % 2 == 0) 0.45 else 0.1) else 0.0
                    val swirl = (Random.nextDouble() * 2.0 - 1.0) * 0.45 + sin(2.0 * PI * (280.0 + sin(t * 28.0) * 160.0) * t) * 0.35
                    val env = sin((i.toDouble() / numSamples) * PI)
                    buffer[i] = ((swirl + rattle).coerceIn(-1.0, 1.0) * 19500 * env).toInt().toShort()
                }
            }
            "chain_hit" -> {
                for (i in buffer.indices) {
                    val t = i.toDouble() / SAMPLE_RATE
                    val clang = sin(2.0 * PI * 1180.0 * t) * 0.5 + sin(2.0 * PI * 2240.0 * t) * 0.3 + (Random.nextDouble() - 0.5) * 0.55
                    val env = exp(-t * 20.0)
                    buffer[i] = (clang.coerceIn(-1.0, 1.0) * 25500 * env).toInt().toShort()
                }
            }
            "hammer_slam" -> {
                for (i in buffer.indices) {
                    val t = i.toDouble() / SAMPLE_RATE
                    val boom = sin(2.0 * PI * (95.0 - t * 180.0).coerceAtLeast(32.0) * t) * 0.72 + (Random.nextDouble() - 0.5) * 0.55
                    val env = exp(-t * 10.5)
                    buffer[i] = (boom.coerceIn(-1.0, 1.0) * 29500 * env).toInt().toShort()
                }
            }
            "spear_thrust" -> {
                for (i in buffer.indices) {
                    val t = i.toDouble() / SAMPLE_RATE
                    val zip = sin(2.0 * PI * (1100.0 - t * 4800.0).coerceAtLeast(220.0) * t) * 0.5 + (Random.nextDouble() * 2.0 - 1.0) * 0.5
                    val env = exp(-t * 22.0)
                    buffer[i] = (zip.coerceIn(-1.0, 1.0) * 20500 * env).toInt().toShort()
                }
            }
            "energy_slash" -> {
                for (i in buffer.indices) {
                    val t = i.toDouble() / SAMPLE_RATE
                    val hum = sin(2.0 * PI * (480.0 + sin(t * 42.0) * 260.0) * t) * 0.65 + (Random.nextDouble() * 2.0 - 1.0) * 0.25
                    val env = exp(-t * 12.0)
                    buffer[i] = (hum.coerceIn(-1.0, 1.0) * 23500 * env).toInt().toShort()
                }
            }
            "electric_zap" -> {
                for (i in buffer.indices) {
                    val t = i.toDouble() / SAMPLE_RATE
                    val buzz = (if (sin(2.0 * PI * 380.0 * t) > 0) 0.5 else -0.5) + (Random.nextDouble() * 2.0 - 1.0) * 0.5
                    val env = exp(-t * 18.0)
                    buffer[i] = (buzz.coerceIn(-1.0, 1.0) * 23000 * env).toInt().toShort()
                }
            }
            "enemy_death" -> {
                for (i in buffer.indices) {
                    val t = i.toDouble() / SAMPLE_RATE
                    val freq = (320.0 - t * 620.0).coerceAtLeast(52.0)
                    val env = exp(-t * 6.5)
                    buffer[i] = ((sin(2.0 * PI * freq * t) * 0.65 + (Random.nextDouble() - 0.5) * 0.35) * 23500 * env).toInt().toShort()
                }
            }
            "three_car_reaction" -> {
                // Energetic fast comedic horn/crowd cheer sting played on 3rd unique car crash milestone
                val notes = doubleArrayOf(587.33, 739.99, 880.0, 1174.66)
                for (i in buffer.indices) {
                    val t = i.toDouble() / SAMPLE_RATE
                    val idx = (t / 0.085).toInt().coerceIn(0, notes.lastIndex)
                    val nt = t - idx * 0.085
                    val env = exp(-nt * 9.0)
                    val brass = sin(2.0 * PI * notes[idx] * t) * 0.58 + sin(4.0 * PI * notes[idx] * t) * 0.30
                    buffer[i] = (brass * 22500 * env).toInt().coerceIn(-32000, 32000).toShort()
                }
            }
            else -> {
                for (i in buffer.indices) {
                    val t = i.toDouble() / SAMPLE_RATE
                    val env = (1.0 - (i.toDouble() / numSamples)).coerceIn(0.0, 1.0)
                    buffer[i] = (sin(2.0 * PI * 440.0 * t) * 12000 * env).toInt().toShort()
                }
            }
        }
        return buffer
    }
}
