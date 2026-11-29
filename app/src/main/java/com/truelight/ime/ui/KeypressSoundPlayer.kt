package com.truelight.ime.ui

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioManager
import android.media.SoundPool
import com.truelight.ime.config.KeyboardPrefs
import java.io.File
import java.io.FileOutputStream
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.pow
import kotlin.math.sin

/**
 * Thread-safe, zero-asset lazy SoundPool keypress audio player with 3 distinct acoustic profiles
 * (`Soft`, `Thock`, `Pop`) and independent volume control (`10..100%`).
 *
 * Synthesizes 4 tiny 16-bit PCM mono 44.1 kHz WAV click samples per profile into app cache on a
 * background daemon thread so keypress audio plays reliably even when Android's global Touch Sounds
 * (SOUND_EFFECTS_ENABLED) setting is disabled, while respecting silent/vibrate ringer modes.
 *
 * Holds 0 KB audio RAM when sound is disabled or after [release].
 */
class KeypressSoundPlayer(context: Context) {

    private companion object {
        private const val LEGACY_CACHE_DIR_NAME = "key_sfx_v1"
        private const val CACHE_DIR_NAME = "key_sfx_v2"
        private const val SAMPLE_RATE = 44100
        private const val MAX_STREAMS = 4
        private const val WAV_HEADER_SIZE = 44

        private const val VOL_STD = 0.88f
        private const val VOL_DEL = 0.88f
        private const val VOL_SPACE = 0.95f
        private const val VOL_ENTER = 0.95f
        private const val FALLBACK_VOL = 0.95f
    }

    private val appContext: Context = context.applicationContext
    private val lock = Any()

    @Volatile
    private var soundPool: SoundPool? = null

    @Volatile
    private var targetProfile: Int = KeyboardPrefs.SOUND_PROFILE_SOFT

    @Volatile
    private var loadedProfile: Int = -1

    @Volatile
    private var volumeScale: Float = KeyboardPrefs.DEFAULT_SOUND_VOLUME / 100f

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
    private var loadingProfile: Int = -1
    private var pendingPreviewRequested: Boolean = false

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

        if (!enabled) {
            release()
            return
        }

        var oldPoolToRelease: SoundPool? = null
        var shouldStartLoad = false
        var loadGen = -1
        val ctx = context.applicationContext

        synchronized(lock) {
            targetProfile = safeProfile
            if (soundPool != null && loadedProfile == safeProfile) {
                return
            }
            if (loadingGeneration == currentGeneration && loadingProfile == safeProfile) {
                return
            }
            oldPoolToRelease = detachPoolLocked()
            currentGeneration++
            loadGen = currentGeneration
            loadingGeneration = loadGen
            loadingProfile = safeProfile
            shouldStartLoad = true
        }

        if (oldPoolToRelease != null) {
            try {
                oldPoolToRelease?.release()
            } catch (_: Throwable) {
            }
        }

        if (shouldStartLoad) {
            startLoadThread(ctx, loadGen, safeProfile)
        }
    }

    fun ensureLoaded(context: Context) {
        val ctx: Context
        val gen: Int
        val profile: Int
        synchronized(lock) {
            profile = targetProfile
            if ((soundPool != null && loadedProfile == profile) ||
                (loadingGeneration == currentGeneration && loadingProfile == profile)
            ) {
                return
            }
            gen = currentGeneration
            loadingGeneration = gen
            loadingProfile = profile
            ctx = context.applicationContext
        }

        startLoadThread(ctx, gen, profile)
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
            try {
                pool.play(sampleId, volume, volume, 1, 0, 1.0f)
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

        val safeProfile = profile.coerceIn(
            KeyboardPrefs.SOUND_PROFILE_SOFT,
            KeyboardPrefs.SOUND_PROFILE_POP
        )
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
            targetProfile = safeProfile

            val existingPool = soundPool
            if (existingPool != null && loadedProfile == safeProfile && stdReady && stdSampleId > 0) {
                pendingPreviewRequested = false
                immediatePool = existingPool
                immediateSampleId = stdSampleId
                immediateVol = (VOL_STD * safeScale).coerceIn(0.01f, 1.0f)
            } else {
                pendingPreviewRequested = true
                val alreadyLoadingSame =
                    (loadingGeneration == currentGeneration && loadingProfile == safeProfile) ||
                        (existingPool != null && loadedProfile == safeProfile)
                if (!alreadyLoadingSame) {
                    oldPoolToRelease = detachPoolLocked()
                    currentGeneration++
                    loadGen = currentGeneration
                    loadingGeneration = loadGen
                    loadingProfile = safeProfile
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
                immediatePool?.play(immediateSampleId, immediateVol, immediateVol, 1, 0, 1.0f)
            } catch (_: Throwable) {
            }
            return
        }

        if (shouldStartLoad) {
            startLoadThread(ctx, loadGen, safeProfile)
        }
    }

    fun release() {
        val poolToRelease: SoundPool?
        synchronized(lock) {
            currentGeneration++
            loadingGeneration = -1
            loadingProfile = -1
            pendingPreviewRequested = false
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

    private fun detachPoolLocked(): SoundPool? {
        val prev = soundPool
        soundPool = null
        loadedProfile = -1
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

    private fun startLoadThread(ctx: Context, gen: Int, profile: Int) {
        Thread {
            loadInBackground(ctx, gen, profile)
        }.apply {
            isDaemon = true
            name = "tl-key-sfx"
            start()
        }
    }

    private fun loadInBackground(ctx: Context, gen: Int, profile: Int) {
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
            val stdFile = synthesizeProfileWav(dir, profile, "std")
            if (isCancelled(gen)) return
            val spaceFile = synthesizeProfileWav(dir, profile, "space")
            if (isCancelled(gen)) return
            val delFile = synthesizeProfileWav(dir, profile, "del")
            if (isCancelled(gen)) return
            val enterFile = synthesizeProfileWav(dir, profile, "enter")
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
                    when (sampleId) {
                        stdSampleId -> {
                            stdReady = true
                            if (pendingPreviewRequested) {
                                pendingPreviewRequested = false
                                playPreviewNow = true
                                previewVol = (VOL_STD * volumeScale).coerceIn(0.01f, 1.0f)
                            }
                        }
                        spaceSampleId -> spaceReady = true
                        delSampleId -> delReady = true
                        enterSampleId -> enterReady = true
                    }
                }
                if (playPreviewNow) {
                    try {
                        completedPool.play(sampleId, previewVol, previewVol, 1, 0, 1.0f)
                    } catch (_: Throwable) {
                    }
                }
            }

            synchronized(lock) {
                if (currentGeneration != gen) {
                    return
                }
                soundPool = pool
                loadedProfile = profile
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
                    loadingProfile = -1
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

    private fun cleanupLegacyCache(ctx: Context) {
        try {
            val oldDir = File(ctx.cacheDir, LEGACY_CACHE_DIR_NAME)
            if (oldDir.exists()) {
                oldDir.listFiles()?.forEach { it.delete() }
                oldDir.delete()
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
                loadingProfile = -1
                pendingPreviewRequested = false
            }
        }
    }

    private fun synthesizeProfileWav(dir: File, profile: Int, kind: String): File {
        val fileName = "p${profile}_${kind}.wav"
        return when (profile) {
            KeyboardPrefs.SOUND_PROFILE_THOCK -> when (kind) {
                "space" -> ensureWavFile(
                    dir = dir,
                    fileName = fileName,
                    startHz = 210.0,
                    peakHz = 0.0,
                    endHz = 82.0,
                    durationMs = 18,
                    harmonicGain = 0.32,
                    decayRate = 4.2,
                    transientGain = 0.24
                )
                "del" -> ensureWavFile(
                    dir = dir,
                    fileName = fileName,
                    startHz = 240.0,
                    peakHz = 0.0,
                    endHz = 90.0,
                    durationMs = 15,
                    harmonicGain = 0.30,
                    decayRate = 4.8,
                    transientGain = 0.25
                )
                "enter" -> ensureWavFile(
                    dir = dir,
                    fileName = fileName,
                    startHz = 300.0,
                    peakHz = 0.0,
                    endHz = 110.0,
                    durationMs = 17,
                    harmonicGain = 0.36,
                    decayRate = 4.4,
                    transientGain = 0.28
                )
                else -> ensureWavFile(
                    dir = dir,
                    fileName = fileName,
                    startHz = 270.0,
                    peakHz = 0.0,
                    endHz = 98.0,
                    durationMs = 16,
                    harmonicGain = 0.35,
                    decayRate = 4.6,
                    transientGain = 0.28
                )
            }
            KeyboardPrefs.SOUND_PROFILE_POP -> when (kind) {
                "space" -> ensureWavFile(
                    dir = dir,
                    fileName = fileName,
                    startHz = 310.0,
                    peakHz = 480.0,
                    endHz = 230.0,
                    durationMs = 13,
                    harmonicGain = 0.12,
                    decayRate = 5.2,
                    transientGain = 0.0
                )
                "del" -> ensureWavFile(
                    dir = dir,
                    fileName = fileName,
                    startHz = 340.0,
                    peakHz = 520.0,
                    endHz = 250.0,
                    durationMs = 11,
                    harmonicGain = 0.11,
                    decayRate = 5.6,
                    transientGain = 0.0
                )
                "enter" -> ensureWavFile(
                    dir = dir,
                    fileName = fileName,
                    startHz = 450.0,
                    peakHz = 720.0,
                    endHz = 360.0,
                    durationMs = 13,
                    harmonicGain = 0.14,
                    decayRate = 5.2,
                    transientGain = 0.0
                )
                else -> ensureWavFile(
                    dir = dir,
                    fileName = fileName,
                    startHz = 360.0,
                    peakHz = 560.0,
                    endHz = 260.0,
                    durationMs = 12,
                    harmonicGain = 0.12,
                    decayRate = 5.4,
                    transientGain = 0.0
                )
            }
            else -> when (kind) {
                "space" -> ensureWavFile(
                    dir = dir,
                    fileName = fileName,
                    startHz = 350.0,
                    peakHz = 0.0,
                    endHz = 140.0,
                    durationMs = 13,
                    harmonicGain = 0.16,
                    decayRate = 5.6,
                    transientGain = 0.0
                )
                "del" -> ensureWavFile(
                    dir = dir,
                    fileName = fileName,
                    startHz = 400.0,
                    peakHz = 0.0,
                    endHz = 165.0,
                    durationMs = 10,
                    harmonicGain = 0.16,
                    decayRate = 6.5,
                    transientGain = 0.0
                )
                "enter" -> ensureWavFile(
                    dir = dir,
                    fileName = fileName,
                    startHz = 540.0,
                    peakHz = 0.0,
                    endHz = 240.0,
                    durationMs = 13,
                    harmonicGain = 0.20,
                    decayRate = 5.8,
                    transientGain = 0.0
                )
                else -> ensureWavFile(
                    dir = dir,
                    fileName = fileName,
                    startHz = 480.0,
                    peakHz = 0.0,
                    endHz = 190.0,
                    durationMs = 11,
                    harmonicGain = 0.18,
                    decayRate = 6.2,
                    transientGain = 0.0
                )
            }
        }
    }

    private fun ensureWavFile(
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
        if (file.exists() && file.length() == expectedBytes.toLong() && file.length() > WAV_HEADER_SIZE.toLong()) {
            return file
        }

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
        for (i in 0 until sampleCount) {
            val progress = i.toDouble() / totalDenom
            val freq = if (peakHz > 0.0) {
                // Rounded upward-then-down bubble pop pitch contour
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
                // Crisp ~2ms mechanical bottom-out transient for Thock profile
                val tSec = i.toDouble() / SAMPLE_RATE
                if (tSec < 0.0025) {
                    val clickFreq = 1520.0 - 420.0 * (tSec / 0.0025)
                    clickPhase += 2.0 * PI * clickFreq / SAMPLE_RATE
                    val clickEnv = exp(-tSec / 0.00065)
                    wave += transientGain * clickEnv * sin(clickPhase)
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

        // RIFF chunk descriptor
        out[0] = 'R'.code.toByte()
        out[1] = 'I'.code.toByte()
        out[2] = 'F'.code.toByte()
        out[3] = 'F'.code.toByte()
        writeIntLE(out, 4, totalDataLen)
        out[8] = 'W'.code.toByte()
        out[9] = 'A'.code.toByte()
        out[10] = 'V'.code.toByte()
        out[11] = 'E'.code.toByte()

        // fmt sub-chunk
        out[12] = 'f'.code.toByte()
        out[13] = 'm'.code.toByte()
        out[14] = 't'.code.toByte()
        out[15] = ' '.code.toByte()
        writeIntLE(out, 16, 16) // PCM subchunk size
        writeShortLE(out, 20, 1) // AudioFormat = 1 (PCM)
        writeShortLE(out, 22, 1) // NumChannels = 1 (Mono)
        writeIntLE(out, 24, SAMPLE_RATE)
        writeIntLE(out, 28, byteRate)
        writeShortLE(out, 32, 2) // BlockAlign = NumChannels * BitsPerSample/8
        writeShortLE(out, 34, 16) // BitsPerSample = 16

        // data sub-chunk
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
