package com.truelight.ime.ui

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioManager
import android.media.SoundPool
import com.truelight.ime.config.KeyboardPrefs
import com.truelight.ime.config.ThemeAssetStore
import java.io.File
import java.io.FileOutputStream
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.pow
import kotlin.math.sin

/**
 * Thread-safe, zero-asset lazy SoundPool keypress audio player supporting:
 *  - Programmable 16-bit PCM mono 44.1 kHz WAV synthesizer (profile, pitchHz, decayMs,
 *    clickNoise, pitchVariance, modifierOffset)
 *  - 4-channel custom audio files (normal, space, backspace, enter) via [ThemeAssetStore]
 *    with automatic per-channel fallback to synth
 *  - Zero-allocation hot-path [play] with xorshift pitch jitter
 *  - Holds 0 KB audio RAM when sound is disabled or after [release].
 */
class KeypressSoundPlayer(context: Context) {

    private companion object {
        private const val LEGACY_CACHE_DIR_NAME = "key_sfx_v1"
        private const val LEGACY_CACHE_DIR_V2 = "key_sfx_v2"
        private const val CACHE_DIR_NAME = "key_sfx_v3"
        private const val SAMPLE_RATE = 44100
        private const val MAX_STREAMS = 4
        private const val WAV_HEADER_SIZE = 44

        private const val VOL_STD = 0.88f
        private const val VOL_DEL = 0.88f
        private const val VOL_SPACE = 0.95f
        private const val VOL_ENTER = 0.95f
        private const val FALLBACK_VOL = 0.95f
    }

    private data class SoundConfigKey(
        val mode: Int,
        val profile: Int,
        val pitchHz: Int,
        val decayMs: Int,
        val clickNoise: Int,
        val modifierOffset: Boolean,
        val assetsRevision: Int
    )

    private val appContext: Context = context.applicationContext
    private val lock = Any()

    @Volatile
    private var soundPool: SoundPool? = null

    @Volatile
    private var soundEnabled: Boolean = false

    @Volatile
    private var targetConfig: SoundConfigKey = SoundConfigKey(
        mode = KeyboardPrefs.DEFAULT_SOUND_MODE,
        profile = KeyboardPrefs.SOUND_PROFILE_SOFT,
        pitchHz = KeyboardPrefs.DEFAULT_SOUND_PITCH_HZ,
        decayMs = KeyboardPrefs.DEFAULT_SOUND_DECAY_MS,
        clickNoise = KeyboardPrefs.DEFAULT_SOUND_CLICK_NOISE,
        modifierOffset = KeyboardPrefs.DEFAULT_SOUND_MODIFIER_OFFSET,
        assetsRevision = 0
    )

    @Volatile
    private var loadedConfig: SoundConfigKey? = null

    @Volatile
    private var volumeScale: Float = KeyboardPrefs.DEFAULT_SOUND_VOLUME / 100f

    @Volatile
    private var pitchVariancePercent: Int = KeyboardPrefs.DEFAULT_SOUND_PITCH_VARIANCE

    @Volatile
    private var stdSampleId: Int = 0

    @Volatile
    private var spaceSampleId: Int = 0

    @Volatile
    private var delSampleId: Int = 0

    @Volatile
    private var enterSampleId: Int = 0

    @Volatile
    private var stdReady: Boolean = false

    @Volatile
    private var spaceReady: Boolean = false

    @Volatile
    private var delReady: Boolean = false

    @Volatile
    private var enterReady: Boolean = false

    private var currentGeneration: Int = 0
    private var loadingGeneration: Int = -1
    private var loadingConfig: SoundConfigKey? = null
    private var pendingPreviewChannel: String? = null
    private var jitterState: Int = 0x5A17C3E1

    fun configure(context: Context, enabled: Boolean, profile: Int, volumePercent: Int) {
        val safeProfile = profile.coerceIn(
            KeyboardPrefs.SOUND_PROFILE_SOFT,
            KeyboardPrefs.SOUND_PROFILE_POP
        )
        val safeScale = volumePercent.coerceIn(
            KeyboardPrefs.MIN_SOUND_VOLUME,
            KeyboardPrefs.MAX_SOUND_VOLUME
        ) / 100f
        volumeScale = safeScale
        soundEnabled = enabled

        if (!enabled) {
            release()
            return
        }

        val current = targetConfig
        val nextConfig = current.copy(profile = safeProfile)
        requestLoadIfNeeded(context.applicationContext, nextConfig)
    }

    fun updateSettings(
        mode: Int,
        profile: Int,
        volume: Int,
        pitchHz: Int,
        decayMs: Int,
        clickNoise: Int,
        pitchVariance: Int,
        modifierOffset: Boolean,
        assetsRevision: Int
    ) {
        val nextConfig = buildSafeConfig(
            mode = mode,
            profile = profile,
            pitchHz = pitchHz,
            decayMs = decayMs,
            clickNoise = clickNoise,
            modifierOffset = modifierOffset,
            assetsRevision = assetsRevision
        )
        volumeScale = volume.coerceIn(
            KeyboardPrefs.MIN_SOUND_VOLUME,
            KeyboardPrefs.MAX_SOUND_VOLUME
        ) / 100f
        pitchVariancePercent = pitchVariance.coerceIn(0, 15)

        if (!soundEnabled) {
            synchronized(lock) {
                targetConfig = nextConfig
            }
            return
        }
        requestLoadIfNeeded(appContext, nextConfig)
    }

    fun ensureLoaded(context: Context) {
        val ctx: Context
        val gen: Int
        val config: SoundConfigKey
        synchronized(lock) {
            config = targetConfig
            if ((soundPool != null && loadedConfig == config) ||
                (loadingGeneration == currentGeneration && loadingConfig == config)
            ) {
                return
            }
            gen = currentGeneration
            loadingGeneration = gen
            loadingConfig = config
            ctx = context.applicationContext
        }
        startLoadThread(ctx, gen, config)
    }

    fun playClick(keyType: Int = KeyModel.TYPE_NORMAL, audioManager: AudioManager? = null) {
        play(keyType, audioManager)
    }

    fun play(keyType: Int, audioManager: AudioManager?) {
        if (!isRingerNormal(audioManager)) return

        val scale = volumeScale
        val sampleId: Int
        val isReady: Boolean
        val volume: Float
        val fallbackFx: Int
        when (keyType) {
            KeyModel.TYPE_DELETE -> {
                sampleId = delSampleId
                isReady = delReady
                volume = (VOL_DEL * scale).coerceIn(0.01f, 1.0f)
                fallbackFx = AudioManager.FX_KEYPRESS_DELETE
            }
            KeyModel.TYPE_SPACE -> {
                sampleId = spaceSampleId
                isReady = spaceReady
                volume = (VOL_SPACE * scale).coerceIn(0.01f, 1.0f)
                fallbackFx = AudioManager.FX_KEYPRESS_SPACEBAR
            }
            KeyModel.TYPE_ENTER -> {
                sampleId = enterSampleId
                isReady = enterReady
                volume = (VOL_ENTER * scale).coerceIn(0.01f, 1.0f)
                fallbackFx = AudioManager.FX_KEYPRESS_RETURN
            }
            else -> {
                sampleId = stdSampleId
                isReady = stdReady
                volume = (VOL_STD * scale).coerceIn(0.01f, 1.0f)
                fallbackFx = AudioManager.FX_KEYPRESS_STANDARD
            }
        }

        val pool = soundPool
        if (pool != null && isReady && sampleId > 0) {
            val rate = nextPlaybackRate()
            try {
                pool.play(sampleId, volume, volume, 1, 0, rate)
            } catch (_: Throwable) {
                // Ignore audio playback errors
            }
        } else {
            ensureLoaded(appContext)
            try {
                audioManager?.playSoundEffect(
                    fallbackFx,
                    (FALLBACK_VOL * scale).coerceIn(0.01f, 1.0f)
                )
            } catch (_: Throwable) {
                // Ignore audio playback errors
            }
        }
    }

    fun playPreview(
        context: Context,
        profile: Int,
        volumePercent: Int,
        audioManager: AudioManager?
    ) {
        if (!isRingerNormal(audioManager)) return
        val current = targetConfig
        previewInternal(
            context = context,
            config = current.copy(
                profile = profile.coerceIn(
                    KeyboardPrefs.SOUND_PROFILE_SOFT,
                    KeyboardPrefs.SOUND_PROFILE_POP
                )
            ),
            volumePercent = volumePercent,
            pitchVariance = pitchVariancePercent,
            channel = ThemeAssetStore.SOUND_NORMAL
        )
    }

    fun previewCustomSynth(
        context: Context,
        mode: Int,
        profile: Int,
        volume: Int,
        pitchHz: Int,
        decayMs: Int,
        clickNoise: Int,
        pitchVariance: Int,
        modifierOffset: Boolean,
        channel: String = ThemeAssetStore.SOUND_NORMAL
    ) {
        val audioManager = context.applicationContext.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
        if (!isRingerNormal(audioManager)) return
        val config = buildSafeConfig(
            mode = mode,
            profile = profile,
            pitchHz = pitchHz,
            decayMs = decayMs,
            clickNoise = clickNoise,
            modifierOffset = modifierOffset,
            assetsRevision = targetConfig.assetsRevision + 1
        )
        previewInternal(
            context = context,
            config = config,
            volumePercent = volume,
            pitchVariance = pitchVariance,
            channel = channel
        )
    }

    private fun previewInternal(
        context: Context,
        config: SoundConfigKey,
        volumePercent: Int,
        pitchVariance: Int,
        channel: String
    ) {
        val safeScale = volumePercent.coerceIn(
            KeyboardPrefs.MIN_SOUND_VOLUME,
            KeyboardPrefs.MAX_SOUND_VOLUME
        ) / 100f
        val ctx = context.applicationContext

        var immediatePool: SoundPool? = null
        var immediateSampleId = 0
        var immediateVol = 0f
        var oldPoolToRelease: SoundPool? = null
        var shouldStartLoad = false
        var loadGen = -1

        synchronized(lock) {
            volumeScale = safeScale
            pitchVariancePercent = pitchVariance.coerceIn(0, 15)
            targetConfig = config

            val existingPool = soundPool
            val (ready, sampleId, baseVol) = sampleForChannelLocked(channel)
            if (existingPool != null && loadedConfig == config && ready && sampleId > 0) {
                pendingPreviewChannel = null
                immediatePool = existingPool
                immediateSampleId = sampleId
                immediateVol = (baseVol * safeScale).coerceIn(0.01f, 1.0f)
            } else {
                pendingPreviewChannel = channel
                val alreadyLoadingSame =
                    (loadingGeneration == currentGeneration && loadingConfig == config) ||
                        (existingPool != null && loadedConfig == config)
                if (!alreadyLoadingSame) {
                    oldPoolToRelease = detachPoolLocked()
                    currentGeneration++
                    loadGen = currentGeneration
                    loadingGeneration = loadGen
                    loadingConfig = config
                    shouldStartLoad = true
                }
            }
        }

        if (oldPoolToRelease != null) {
            try {
                oldPoolToRelease?.release()
            } catch (_: Throwable) {
            }
        }

        if (immediatePool != null && immediateSampleId > 0) {
            try {
                immediatePool?.play(immediateSampleId, immediateVol, immediateVol, 1, 0, nextPlaybackRate())
            } catch (_: Throwable) {
            }
            return
        }

        if (shouldStartLoad) {
            startLoadThread(ctx, loadGen, config)
        }
    }

    fun release() {
        val poolToRelease: SoundPool?
        synchronized(lock) {
            currentGeneration++
            loadingGeneration = -1
            loadingConfig = null
            pendingPreviewChannel = null
            poolToRelease = detachPoolLocked()
        }
        if (poolToRelease != null) {
            try {
                poolToRelease.release()
            } catch (_: Throwable) {
                // Ignore release errors
            }
        }
    }

    private fun buildSafeConfig(
        mode: Int,
        profile: Int,
        pitchHz: Int,
        decayMs: Int,
        clickNoise: Int,
        modifierOffset: Boolean,
        assetsRevision: Int
    ): SoundConfigKey {
        return SoundConfigKey(
            mode = mode.coerceIn(KeyboardPrefs.SOUND_MODE_SYNTH, KeyboardPrefs.SOUND_MODE_CUSTOM),
            profile = profile.coerceIn(KeyboardPrefs.SOUND_PROFILE_SOFT, KeyboardPrefs.SOUND_PROFILE_POP),
            pitchHz = pitchHz.coerceIn(KeyboardPrefs.MIN_SOUND_PITCH_HZ, KeyboardPrefs.MAX_SOUND_PITCH_HZ),
            decayMs = decayMs.coerceIn(KeyboardPrefs.MIN_SOUND_DECAY_MS, KeyboardPrefs.MAX_SOUND_DECAY_MS),
            clickNoise = clickNoise.coerceIn(0, 100),
            modifierOffset = modifierOffset,
            assetsRevision = assetsRevision
        )
    }

    private fun requestLoadIfNeeded(ctx: Context, nextConfig: SoundConfigKey) {
        var oldPoolToRelease: SoundPool? = null
        var shouldStartLoad = false
        var loadGen = -1

        synchronized(lock) {
            targetConfig = nextConfig
            if (soundPool != null && loadedConfig == nextConfig) {
                return
            }
            if (loadingGeneration == currentGeneration && loadingConfig == nextConfig) {
                return
            }
            oldPoolToRelease = detachPoolLocked()
            currentGeneration++
            loadGen = currentGeneration
            loadingGeneration = loadGen
            loadingConfig = nextConfig
            shouldStartLoad = true
        }

        if (oldPoolToRelease != null) {
            try {
                oldPoolToRelease?.release()
            } catch (_: Throwable) {
            }
        }

        if (shouldStartLoad) {
            startLoadThread(ctx, loadGen, nextConfig)
        }
    }

    private fun sampleForChannelLocked(channel: String): Triple<Boolean, Int, Float> = when (channel) {
        ThemeAssetStore.SOUND_SPACE -> Triple(spaceReady, spaceSampleId, VOL_SPACE)
        ThemeAssetStore.SOUND_BACKSPACE -> Triple(delReady, delSampleId, VOL_DEL)
        ThemeAssetStore.SOUND_ENTER -> Triple(enterReady, enterSampleId, VOL_ENTER)
        else -> Triple(stdReady, stdSampleId, VOL_STD)
    }

    private fun nextPlaybackRate(): Float {
        val variance = pitchVariancePercent
        if (variance <= 0) return 1.0f
        var x = jitterState
        x = x xor (x shl 13)
        x = x xor (x ushr 17)
        x = x xor (x shl 5)
        jitterState = x
        val normalized = ((x and 0x7FFF) / 32767f) * 2f - 1f
        return (1.0f + normalized * (variance / 100f)).coerceIn(0.5f, 2.0f)
    }

    private fun detachPoolLocked(): SoundPool? {
        val prev = soundPool
        soundPool = null
        loadedConfig = null
        stdSampleId = 0
        spaceSampleId = 0
        delSampleId = 0
        enterSampleId = 0
        stdReady = false
        spaceReady = false
        delReady = false
        enterReady = false
        return prev
    }

    private fun isRingerNormal(audioManager: AudioManager?): Boolean {
        if (audioManager == null) return true
        val mode = try {
            audioManager.ringerMode
        } catch (_: Throwable) {
            AudioManager.RINGER_MODE_NORMAL
        }
        return mode == AudioManager.RINGER_MODE_NORMAL
    }

    private fun startLoadThread(ctx: Context, gen: Int, config: SoundConfigKey) {
        Thread {
            loadInBackground(ctx, gen, config)
        }.apply {
            isDaemon = true
            name = "tl-key-sfx"
            start()
        }
    }

    private fun loadInBackground(ctx: Context, gen: Int, config: SoundConfigKey) {
        var createdPool: SoundPool? = null
        var attachedToField = false
        try {
            cleanupLegacyCache(ctx)
            val dir = File(ctx.cacheDir, CACHE_DIR_NAME)
            if (!dir.exists() && !dir.mkdirs()) {
                clearLoadingIfCurrent(gen)
                return
            }

            if (isCancelled(gen)) return
            val stdFile = resolveChannelFile(ctx, dir, config, ThemeAssetStore.SOUND_NORMAL, "std")
            if (isCancelled(gen)) return
            val spaceFile = resolveChannelFile(ctx, dir, config, ThemeAssetStore.SOUND_SPACE, "space")
            if (isCancelled(gen)) return
            val delFile = resolveChannelFile(ctx, dir, config, ThemeAssetStore.SOUND_BACKSPACE, "del")
            if (isCancelled(gen)) return
            val enterFile = resolveChannelFile(ctx, dir, config, ThemeAssetStore.SOUND_ENTER, "enter")
            if (isCancelled(gen)) return

            val attrs = AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_ASSISTANCE_SONIFICATION)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                .build()
            val pool = SoundPool.Builder()
                .setMaxStreams(MAX_STREAMS)
                .setAudioAttributes(attrs)
                .build()
            createdPool = pool

            pool.setOnLoadCompleteListener { completedPool, sampleId, status ->
                if (status != 0) return@setOnLoadCompleteListener
                var playPreviewNow = false
                var previewVol = 0f
                synchronized(lock) {
                    if (currentGeneration != gen || soundPool !== completedPool) {
                        return@setOnLoadCompleteListener
                    }
                    val completedChannel: String? = when (sampleId) {
                        stdSampleId -> {
                            stdReady = true
                            ThemeAssetStore.SOUND_NORMAL
                        }
                        spaceSampleId -> {
                            spaceReady = true
                            ThemeAssetStore.SOUND_SPACE
                        }
                        delSampleId -> {
                            delReady = true
                            ThemeAssetStore.SOUND_BACKSPACE
                        }
                        enterSampleId -> {
                            enterReady = true
                            ThemeAssetStore.SOUND_ENTER
                        }
                        else -> null
                    }
                    if (completedChannel != null && pendingPreviewChannel == completedChannel) {
                        pendingPreviewChannel = null
                        playPreviewNow = true
                        val baseVol = when (completedChannel) {
                            ThemeAssetStore.SOUND_SPACE -> VOL_SPACE
                            ThemeAssetStore.SOUND_BACKSPACE -> VOL_DEL
                            ThemeAssetStore.SOUND_ENTER -> VOL_ENTER
                            else -> VOL_STD
                        }
                        previewVol = (baseVol * volumeScale).coerceIn(0.01f, 1.0f)
                    }
                }
                if (playPreviewNow) {
                    try {
                        completedPool.play(sampleId, previewVol, previewVol, 1, 0, nextPlaybackRate())
                    } catch (_: Throwable) {
                    }
                }
            }

            synchronized(lock) {
                if (currentGeneration != gen) {
                    return
                }
                soundPool = pool
                loadedConfig = config
                attachedToField = true
                stdReady = false
                spaceReady = false
                delReady = false
                enterReady = false
                stdSampleId = pool.load(stdFile.absolutePath, 1)
                spaceSampleId = pool.load(spaceFile.absolutePath, 1)
                delSampleId = pool.load(delFile.absolutePath, 1)
                enterSampleId = pool.load(enterFile.absolutePath, 1)
                if (loadingGeneration == gen) {
                    loadingGeneration = -1
                    loadingConfig = null
                }
            }
        } catch (_: Throwable) {
            clearLoadingIfCurrent(gen)
        } finally {
            if (!attachedToField && createdPool != null) {
                try {
                    createdPool.release()
                } catch (_: Throwable) {
                }
            }
        }
    }

    private fun resolveChannelFile(
        ctx: Context,
        cacheDir: File,
        config: SoundConfigKey,
        channel: String,
        kind: String
    ): File {
        if (config.mode == KeyboardPrefs.SOUND_MODE_CUSTOM) {
            val custom = ThemeAssetStore.getCustomSoundFile(ctx, channel)
            if (custom != null) return custom
        }
        return synthesizeWav(cacheDir, config, kind)
    }

    private fun cleanupLegacyCache(ctx: Context) {
        try {
            for (name in arrayOf(LEGACY_CACHE_DIR_NAME, LEGACY_CACHE_DIR_V2)) {
                val oldDir = File(ctx.cacheDir, name)
                if (oldDir.exists()) {
                    oldDir.listFiles()?.forEach { it.delete() }
                    oldDir.delete()
                }
            }
        } catch (_: Throwable) {
        }
    }

    private fun isCancelled(gen: Int): Boolean {
        synchronized(lock) {
            return currentGeneration != gen
        }
    }

    private fun clearLoadingIfCurrent(gen: Int) {
        synchronized(lock) {
            if (loadingGeneration == gen) {
                loadingGeneration = -1
                loadingConfig = null
                pendingPreviewChannel = null
            }
        }
    }

    private fun synthesizeWav(dir: File, config: SoundConfigKey, kind: String): File {
        val offsetMul = if (!config.modifierOffset) {
            1.0
        } else {
            when (kind) {
                "space" -> 0.74
                "del" -> 0.86
                "enter" -> 1.16
                else -> 1.0
            }
        }

        val startHz = (config.pitchHz * offsetMul).coerceIn(60.0, 3200.0)
        val durationMs = when {
            !config.modifierOffset -> config.decayMs
            kind == "space" -> (config.decayMs * 1.15).toInt().coerceIn(8, 65)
            kind == "del" -> (config.decayMs * 0.88).toInt().coerceIn(8, 60)
            else -> config.decayMs
        }

        val peakHz: Double
        val endHz: Double
        val harmonicGain: Double
        val decayRate: Double
        when (config.profile) {
            KeyboardPrefs.SOUND_PROFILE_THOCK -> {
                peakHz = 0.0
                endHz = (startHz * 0.36).coerceAtLeast(45.0)
                harmonicGain = 0.34
                decayRate = 4.5
            }
            KeyboardPrefs.SOUND_PROFILE_POP -> {
                peakHz = (startHz * 1.48).coerceAtMost(3800.0)
                endHz = (startHz * 0.72).coerceAtLeast(60.0)
                harmonicGain = 0.12
                decayRate = 5.3
            }
            else -> {
                peakHz = 0.0
                endHz = (startHz * 0.42).coerceAtLeast(50.0)
                harmonicGain = 0.18
                decayRate = 5.9
            }
        }

        val transientGain = (config.clickNoise / 100.0) * 0.55
        val fileName = "synth_${kind}.wav"
        return writeSynthWavFile(
            dir = dir,
            fileName = fileName,
            startHz = startHz,
            peakHz = peakHz,
            endHz = endHz,
            durationMs = durationMs,
            harmonicGain = harmonicGain,
            decayRate = decayRate,
            transientGain = transientGain
        )
    }

    private fun writeSynthWavFile(
        dir: File,
        fileName: String,
        startHz: Double,
        peakHz: Double,
        endHz: Double,
        durationMs: Int,
        harmonicGain: Double,
        decayRate: Double,
        transientGain: Double
    ): File {
        val sampleCount = (SAMPLE_RATE * durationMs / 1000.0).toInt().coerceAtLeast(1)
        val dataSize = sampleCount * 2
        val expectedBytes = WAV_HEADER_SIZE + dataSize
        val file = File(dir, fileName)

        val bytes = ByteArray(expectedBytes)
        writeWavHeader(bytes, dataSize)

        val attackSec = if (peakHz > 0.0) 0.0012 else 0.0008
        val attackSamples = (attackSec * SAMPLE_RATE).toInt().coerceAtLeast(1)
        val tailSamples = (0.0016 * SAMPLE_RATE).toInt().coerceAtLeast(1)
        val totalDenom = (sampleCount - 1).coerceAtLeast(1).toDouble()
        val decayDenom = (sampleCount - attackSamples).coerceAtLeast(1).toDouble()
        val normFactor = 1.0 / (1.0 + harmonicGain + transientGain)

        var phase = 0.0
        var clickPhase = 0.0
        var noiseSeed = 0x13579BDF
        for (i in 0 until sampleCount) {
            val progress = i.toDouble() / totalDenom
            val freq = if (peakHz > 0.0) {
                val split = 0.28
                if (progress <= split) {
                    val upT = progress / split
                    startHz * (peakHz / startHz).pow(upT)
                } else {
                    val downT = (progress - split) / (1.0 - split)
                    peakHz * (endHz / peakHz).pow(downT)
                }
            } else {
                startHz * (endHz / startHz).pow(progress)
            }

            phase += 2.0 * PI * freq / SAMPLE_RATE

            val harmonicEnv = exp(-8.0 * progress)
            var wave = sin(phase) + harmonicGain * harmonicEnv * sin(2.0 * phase)

            if (transientGain > 0.0) {
                val tSec = i.toDouble() / SAMPLE_RATE
                if (tSec < 0.0028) {
                    val clickFreq = 1600.0 - 480.0 * (tSec / 0.0028)
                    clickPhase += 2.0 * PI * clickFreq / SAMPLE_RATE
                    val clickEnv = exp(-tSec / 0.00065)
                    noiseSeed = noiseSeed xor (noiseSeed shl 13)
                    noiseSeed = noiseSeed xor (noiseSeed ushr 17)
                    noiseSeed = noiseSeed xor (noiseSeed shl 5)
                    val white = ((noiseSeed and 0xFFFF) / 32767.5) - 1.0
                    wave += transientGain * clickEnv * (0.65 * sin(clickPhase) + 0.35 * white)
                }
            }

            wave *= normFactor

            val attackEnv = if (i < attackSamples) i.toDouble() / attackSamples else 1.0
            val decayProgress = if (i <= attackSamples) 0.0 else (i - attackSamples).toDouble() / decayDenom
            val decayEnv = exp(-decayRate * decayProgress)
            val remaining = sampleCount - 1 - i
            val tailEnv = if (remaining < tailSamples) remaining.toDouble() / tailSamples else 1.0

            val sample = (wave * attackEnv * decayEnv * tailEnv * 0.86 * 32767.0)
                .toInt()
                .coerceIn(-32767, 32767)

            val offset = WAV_HEADER_SIZE + i * 2
            bytes[offset] = (sample and 0xFF).toByte()
            bytes[offset + 1] = ((sample ushr 8) and 0xFF).toByte()
        }

        FileOutputStream(file).use { fos ->
            fos.write(bytes)
        }
        return file
    }

    private fun writeWavHeader(out: ByteArray, dataSize: Int) {
        val totalDataLen = 36 + dataSize
        val byteRate = SAMPLE_RATE * 2

        out[0] = 'R'.code.toByte()
        out[1] = 'I'.code.toByte()
        out[2] = 'F'.code.toByte()
        out[3] = 'F'.code.toByte()
        writeIntLE(out, 4, totalDataLen)
        out[8] = 'W'.code.toByte()
        out[9] = 'A'.code.toByte()
        out[10] = 'V'.code.toByte()
        out[11] = 'E'.code.toByte()

        out[12] = 'f'.code.toByte()
        out[13] = 'm'.code.toByte()
        out[14] = 't'.code.toByte()
        out[15] = ' '.code.toByte()
        writeIntLE(out, 16, 16)
        writeShortLE(out, 20, 1)
        writeShortLE(out, 22, 1)
        writeIntLE(out, 24, SAMPLE_RATE)
        writeIntLE(out, 28, byteRate)
        writeShortLE(out, 32, 2)
        writeShortLE(out, 34, 16)

        out[36] = 'd'.code.toByte()
        out[37] = 'a'.code.toByte()
        out[38] = 't'.code.toByte()
        out[39] = 'a'.code.toByte()
        writeIntLE(out, 40, dataSize)
    }

    private fun writeIntLE(out: ByteArray, offset: Int, value: Int) {
        out[offset] = (value and 0xFF).toByte()
        out[offset + 1] = ((value ushr 8) and 0xFF).toByte()
        out[offset + 2] = ((value ushr 16) and 0xFF).toByte()
        out[offset + 3] = ((value ushr 24) and 0xFF).toByte()
    }

    private fun writeShortLE(out: ByteArray, offset: Int, value: Int) {
        out[offset] = (value and 0xFF).toByte()
        out[offset + 1] = ((value ushr 8) and 0xFF).toByte()
    }
}
