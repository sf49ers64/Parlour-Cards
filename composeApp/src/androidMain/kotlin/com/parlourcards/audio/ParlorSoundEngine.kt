package com.parlourcards.audio

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import kotlinx.coroutines.*
import kotlinx.coroutines.sync.Semaphore
import java.util.Collections

/**
 * Android AudioTrack implementation of [ParlorAudioEngine].
 * Plays synthesized crisp linen card shuffles, deals, flips, and baize-table snaps alongside
 * looping cozy parlour chamber music with zero external audio assets.
 */
class ParlorSoundEngine : ParlorAudioEngine {
    companion object {
        private const val MAX_CONCURRENT_SFX = 6
    }

    private val sampleRate = ParlorPcmSynthesizer.SAMPLE_RATE
    private val engineScope = CoroutineScope(SupervisorJob() + Dispatchers.IO) // audio threads block on playback; keep them off the game/AI pool
    private val sfxVoices = Semaphore(permits = MAX_CONCURRENT_SFX)
    private val activeSfxTracks = Collections.synchronizedSet(mutableSetOf<AudioTrack>())

    @Volatile
    private var sfxEnabled: Boolean = true
    @Volatile
    private var musicEnabled: Boolean = true
    @Volatile
    private var musicVolume: Float = 0.45f
    @Volatile
    private var currentTrack: ParlorMusicTrack = ParlorMusicTrack.EVENING_WALTZ
    @Volatile
    private var appInForeground: Boolean = true

    private var musicJob: Job? = null
    private var activeMusicTrack: AudioTrack? = null
    private val sfxCache = HashMap<ParlorSfx, ShortArray>()
    private val trackCache = HashMap<ParlorMusicTrack, ShortArray>()
    private val lock = Any()

    init {
        engineScope.launch {
            ParlorSfx.entries.forEach { sfx ->
                synchronized(sfxCache) {
                    if (!sfxCache.containsKey(sfx)) {
                        sfxCache[sfx] = ParlorPcmSynthesizer.synthesizeSfx(sfx)
                    }
                }
            }
        }
    }

    override fun updateSettings(
        sfxEnabled: Boolean,
        musicEnabled: Boolean,
        track: ParlorMusicTrack,
        volume: Float
    ) {
        val trackChanged = this.currentTrack != track
        val musicToggled = this.musicEnabled != musicEnabled
        this.sfxEnabled = sfxEnabled
        this.musicEnabled = musicEnabled
        this.currentTrack = track
        this.musicVolume = volume.coerceIn(0f, 1f)

        synchronized(lock) {
            activeMusicTrack?.setVolume(this.musicVolume)
        }

        if (!musicEnabled || !appInForeground) {
            stopMusicInternal()
        } else if (trackChanged || musicToggled || musicJob?.isActive != true) {
            startMusicInternal()
        }
    }

    override fun onForegroundChanged(inForeground: Boolean) {
        appInForeground = inForeground
        if (inForeground && musicEnabled) {
            startMusicInternal()
        } else {
            stopMusicInternal()
        }
    }

    override fun playSfx(sfx: ParlorSfx) {
        if (!sfxEnabled) return
        if (!sfxVoices.tryAcquire()) return
        engineScope.launch {
            try {
                val pcm = synchronized(sfxCache) {
                    sfxCache.getOrPut(sfx) { ParlorPcmSynthesizer.synthesizeSfx(sfx) }
                }
                playOneShotPcm(pcm, volume = 0.84f)
            } finally {
                sfxVoices.release()
            }
        }
    }

    override fun release() {
        stopMusicInternal()
        synchronized(activeSfxTracks) {
            activeSfxTracks.forEach { track ->
                try {
                    track.stop()
                    track.release()
                } catch (_: Throwable) {
                }
            }
            activeSfxTracks.clear()
        }
        engineScope.cancel()
    }

    private fun startMusicInternal() {
        stopMusicInternal()
        val trackToPlay = currentTrack
        musicJob = engineScope.launch {
            val loopPcm = synchronized(trackCache) {
                trackCache.getOrPut(trackToPlay) { ParlorPcmSynthesizer.synthesizeMusicLoop(trackToPlay) }
            }
            if (!isActive || !musicEnabled || !appInForeground) return@launch

            val minBuf = AudioTrack.getMinBufferSize(
                sampleRate,
                AudioFormat.CHANNEL_OUT_MONO,
                AudioFormat.ENCODING_PCM_16BIT
            ).coerceAtLeast(4096)

            val audioTrack = try {
                AudioTrack.Builder()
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
                    .setBufferSizeInBytes(minBuf * 2)
                    .setTransferMode(AudioTrack.MODE_STREAM)
                    .build()
            } catch (_: Throwable) {
                return@launch
            }

            synchronized(lock) {
                activeMusicTrack = audioTrack
            }

            try {
                audioTrack.setVolume(musicVolume)
                audioTrack.play()
                val chunkSize = 2048
                var offset = 0
                while (isActive && musicEnabled && appInForeground) {
                    val count = minOf(chunkSize, loopPcm.size - offset)
                    val written = audioTrack.write(loopPcm, offset, count)
                    if (written <= 0) break
                    offset += written
                    if (offset >= loopPcm.size) offset = 0
                }
            } catch (_: Throwable) {
                // Gracefully ignore audio teardown exceptions on background/emulator
            } finally {
                try {
                    audioTrack.pause()
                    audioTrack.flush()
                    audioTrack.stop()
                    audioTrack.release()
                } catch (_: Throwable) {
                }
                synchronized(lock) {
                    if (activeMusicTrack === audioTrack) activeMusicTrack = null
                }
            }
        }
    }

    private fun stopMusicInternal() {
        musicJob?.cancel()
        musicJob = null
        synchronized(lock) {
            activeMusicTrack?.let { track ->
                try {
                    track.pause()
                    track.flush()
                } catch (_: Throwable) {
                }
            }
        }
    }

    private suspend fun playOneShotPcm(pcm: ShortArray, volume: Float) {
        val byteSize = (pcm.size * 2).coerceAtLeast(
            AudioTrack.getMinBufferSize(
                sampleRate,
                AudioFormat.CHANNEL_OUT_MONO,
                AudioFormat.ENCODING_PCM_16BIT
            )
        )
        val track = try {
            AudioTrack.Builder()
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
                .setBufferSizeInBytes(byteSize)
                .setTransferMode(AudioTrack.MODE_STATIC)
                .build()
        } catch (_: Throwable) {
            return
        }

        activeSfxTracks.add(track)
        try {
            track.write(pcm, 0, pcm.size)
            track.setVolume(volume)
            track.play()
            val durationMs = ((pcm.size.toLong() * 1000L) / sampleRate) + 45L
            delay(durationMs)
        } catch (ce: CancellationException) {
            throw ce
        } catch (_: Throwable) {
        } finally {
            if (activeSfxTracks.remove(track)) {
                try {
                    track.stop()
                    track.release()
                } catch (_: Throwable) {
                }
            }
        }
    }
}
