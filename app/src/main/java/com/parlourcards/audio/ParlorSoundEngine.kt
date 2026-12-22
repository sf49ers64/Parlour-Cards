package com.parlourcards.audio

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import kotlinx.coroutines.*
import kotlinx.coroutines.sync.Semaphore
import java.util.Collections
import kotlin.math.*

enum class ParlorSfx {
    CARD_SHUFFLE,
    CARD_DEAL,
    CARD_SNAP,
    CARD_FLIP,
    BOOK_OR_TRICK,
    WILD_OR_BONUS,
    HINT_CHIME,
    UNDO_TAP,
    VICTORY_FANFARE,
    DEFEAT_CADENCE,
    DRAW_CADENCE
}

enum class ParlorMusicTrack(val id: String, val displayName: String, val subtitle: String) {
    EVENING_WALTZ(
        id = "waltz",
        displayName = "Evening Waltz",
        subtitle = "Warm felt-piano chamber 3/4"
    ),
    FIRESIDE_PARLOR(
        id = "parlor",
        displayName = "Fireside Ragtime",
        subtitle = "Breezy vintage Hoyle parlour swing"
    );

    companion object {
        fun fromId(id: String): ParlorMusicTrack = entries.find { it.id == id } ?: EVENING_WALTZ
    }
}

/**
 * Pure-Kotlin procedural audio engine for Parlor Classics.
 * Synthesizes crisp linen card shuffles, deals, flips, and baize-table snaps alongside
 * looping cozy parlor chamber music using Android AudioTrack with zero external audio assets.
 */
class ParlorSoundEngine {
    companion object {
        private const val MAX_CONCURRENT_SFX = 6
    }

    private val sampleRate = 22050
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
                        sfxCache[sfx] = synthesizeSfx(sfx)
                    }
                }
            }
        }
    }

    fun updateSettings(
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

    fun onForegroundChanged(inForeground: Boolean) {
        appInForeground = inForeground
        if (inForeground && musicEnabled) {
            startMusicInternal()
        } else {
            stopMusicInternal()
        }
    }

    fun playSfx(sfx: ParlorSfx) {
        if (!sfxEnabled) return
        if (!sfxVoices.tryAcquire()) return
        engineScope.launch {
            try {
                val pcm = synchronized(sfxCache) {
                    sfxCache.getOrPut(sfx) { synthesizeSfx(sfx) }
                }
                playOneShotPcm(pcm, volume = 0.84f)
            } finally {
                sfxVoices.release()
            }
        }
    }

    fun release() {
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
                trackCache.getOrPut(trackToPlay) { synthesizeMusicLoop(trackToPlay) }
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

    // --- PROCEDURAL CARD-TABLE SOUND EFFECTS ---

    private fun synthesizeSfx(sfx: ParlorSfx): ShortArray = when (sfx) {
        ParlorSfx.CARD_SHUFFLE -> renderBuffer(0.56f) { buf ->
            // Classic riffle bridge cascade: 16 accelerating crisp cardstock flicks + deck square-up tap
            var t = 0.015f
            for (i in 0 until 16) {
                val arc = sin(PI * (i + 1) / 17.0).toFloat()
                val amp = 0.28f + 0.34f * arc
                val tone = 1900f + (i % 4) * 260f
                addCardFlick(buf, startSec = t, durationSec = 0.022f, amp = amp, centerHz = tone, seed = 101 + i * 37)
                // Slightly accelerate through the middle of the riffle
                t += 0.024f - 0.008f * arc
            }
            // Bridge settle whoosh + deck tap onto baize
            addCardSlide(buf, startSec = 0.35f, durationSec = 0.11f, amp = 0.36f, seed = 777)
            addFeltThump(buf, startSec = 0.45f, baseFreq = 135f, amp = 0.44f, decay = 48f)
        }
        ParlorSfx.CARD_DEAL -> renderBuffer(0.14f) { buf ->
            // Airy linen slide off the deck followed by a soft felt landing
            addCardSlide(buf, startSec = 0.0f, durationSec = 0.088f, amp = 0.56f, seed = 313)
            addCardFlick(buf, startSec = 0.062f, durationSec = 0.028f, amp = 0.28f, centerHz = 2150f, seed = 419)
            addFeltThump(buf, startSec = 0.068f, baseFreq = 155f, amp = 0.26f, decay = 58f)
        }
        ParlorSfx.CARD_SNAP -> renderBuffer(0.11f) { buf ->
            // Authoritative crisp cardstock snap onto baize felt
            addCardFlick(buf, startSec = 0.0f, durationSec = 0.032f, amp = 0.74f, centerHz = 2650f, seed = 521)
            addCardSlide(buf, startSec = 0.006f, durationSec = 0.048f, amp = 0.34f, seed = 617)
            addFeltThump(buf, startSec = 0.003f, baseFreq = 148f, amp = 0.52f, decay = 52f)
        }
        ParlorSfx.CARD_FLIP -> renderBuffer(0.13f) { buf ->
            // Quick crisp flick-turn of a face-down card
            addCardFlick(buf, startSec = 0.0f, durationSec = 0.024f, amp = 0.46f, centerHz = 2900f, seed = 823)
            addCardSlide(buf, startSec = 0.018f, durationSec = 0.072f, amp = 0.42f, seed = 911)
            addFeltThump(buf, startSec = 0.072f, baseFreq = 185f, amp = 0.22f, decay = 62f)
        }
        ParlorSfx.BOOK_OR_TRICK -> renderBuffer(0.28f) { buf ->
            // Gathering cards into a swept stack + warm brass-harp accent
            addCardSlide(buf, startSec = 0.0f, durationSec = 0.085f, amp = 0.48f, seed = 1021)
            addCardSnapAccent(buf, startSec = 0.065f, amp = 0.52f, seed = 1103)
            addFeltNote(buf, startSec = 0.07f, freq = 523.25f, duration = 0.14f, amp = 0.24f)
            addFeltNote(buf, startSec = 0.12f, freq = 659.25f, duration = 0.14f, amp = 0.24f)
        }
        ParlorSfx.WILD_OR_BONUS -> renderBuffer(0.46f) { buf ->
            addCardSnapAccent(buf, startSec = 0.0f, amp = 0.58f, seed = 1231)
            addFeltNote(buf, 0.02f, 523.25f, 0.20f, 0.32f) // C5
            addFeltNote(buf, 0.09f, 659.25f, 0.22f, 0.34f) // E5
            addFeltNote(buf, 0.16f, 783.99f, 0.26f, 0.36f) // G5
            addFeltNote(buf, 0.24f, 1046.50f, 0.20f, 0.32f) // C6
        }
        ParlorSfx.HINT_CHIME -> renderBuffer(0.32f) { buf ->
            addBrassChime(buf, 0.00f, 987.77f, 0.26f) // B5
            addFeltNote(buf, 0.06f, 1318.51f, 0.24f, 0.24f) // E6
        }
        ParlorSfx.UNDO_TAP -> renderBuffer(0.14f) { buf ->
            // Gentle reverse card slide back to hand
            addCardSlide(buf, startSec = 0.0f, durationSec = 0.09f, amp = 0.44f, seed = 1409)
            addCardFlick(buf, startSec = 0.055f, durationSec = 0.022f, amp = 0.28f, centerHz = 1800f, seed = 1487)
        }
        ParlorSfx.VICTORY_FANFARE -> renderBuffer(1.05f) { buf ->
            addCardSnapAccent(buf, startSec = 0.0f, amp = 0.36f, seed = 1601)
            addFeltNote(buf, 0.02f, 349.23f, 0.24f, 0.34f)
            addFeltNote(buf, 0.13f, 440.00f, 0.24f, 0.36f)
            addFeltNote(buf, 0.24f, 523.25f, 0.28f, 0.38f)
            addFeltNote(buf, 0.36f, 698.46f, 0.64f, 0.42f)
            addFeltNote(buf, 0.36f, 523.25f, 0.64f, 0.26f)
            addFeltNote(buf, 0.36f, 440.00f, 0.64f, 0.22f)
            addFeltNote(buf, 0.36f, 174.61f, 0.64f, 0.26f)
        }
        ParlorSfx.DEFEAT_CADENCE -> renderBuffer(0.85f) { buf ->
            addFeltNote(buf, 0.00f, 440.00f, 0.26f, 0.30f)
            addFeltNote(buf, 0.18f, 392.00f, 0.26f, 0.28f)
            addFeltNote(buf, 0.36f, 349.23f, 0.46f, 0.32f)
            addFeltNote(buf, 0.36f, 293.66f, 0.46f, 0.24f)
            addFeltNote(buf, 0.36f, 220.00f, 0.46f, 0.22f)
        }
        ParlorSfx.DRAW_CADENCE -> renderBuffer(0.55f) { buf ->
            addFeltNote(buf, 0.00f, 392.00f, 0.26f, 0.30f)
            addFeltNote(buf, 0.16f, 440.00f, 0.36f, 0.30f)
            addFeltNote(buf, 0.16f, 329.63f, 0.36f, 0.22f)
        }
    }

    // --- PROCEDURAL PARLOR BACKGROUND MUSIC LOOPS ---

    private fun synthesizeMusicLoop(track: ParlorMusicTrack): ShortArray = when (track) {
        ParlorMusicTrack.EVENING_WALTZ -> synthesizeEveningWaltz()
        ParlorMusicTrack.FIRESIDE_PARLOR -> synthesizeFiresideParlor()
    }

    /**
     * Cozy 16-bar 3/4 chamber felt-piano waltz in F major / D minor (seamless loop ~23.2s).
     */
    private fun synthesizeEveningWaltz(): ShortArray {
        val beatSec = 0.485f
        val bars = 16
        val totalSec = bars * 3 * beatSec
        val buf = FloatArray((totalSec * sampleRate).toInt())

        val chords = listOf(
            53 to listOf(60, 65, 69),
            53 to listOf(60, 65, 69),
            50 to listOf(57, 62, 65),
            50 to listOf(57, 62, 65),
            46 to listOf(58, 62, 65),
            48 to listOf(60, 64, 67),
            53 to listOf(60, 65, 69),
            48 to listOf(60, 64, 70),
            50 to listOf(57, 62, 65),
            45 to listOf(57, 60, 64),
            46 to listOf(58, 62, 65),
            53 to listOf(60, 65, 69),
            55 to listOf(62, 67, 70),
            48 to listOf(60, 64, 67),
            53 to listOf(60, 65, 69),
            48 to listOf(60, 64, 67)
        )

        chords.forEachIndexed { barIdx, (bassMidi, triad) ->
            val barStart = barIdx * 3 * beatSec
            addWarmBass(buf, barStart, midiToFreq(bassMidi - 12), beatSec * 1.4f, 0.20f)
            triad.forEach { note ->
                addFeltNote(buf, barStart + beatSec, midiToFreq(note), beatSec * 0.85f, 0.095f)
                addFeltNote(buf, barStart + beatSec * 2f, midiToFreq(note), beatSec * 0.80f, 0.080f)
            }
        }

        val melody = listOf(
            Quad(0, 0f, 72, 2f), Quad(0, 2f, 74, 1f),
            Quad(1, 0f, 77, 2f), Quad(1, 2f, 76, 1f),
            Quad(2, 0f, 74, 2f), Quad(2, 2f, 72, 1f),
            Quad(3, 0f, 69, 3f),
            Quad(4, 0f, 70, 2f), Quad(4, 2f, 74, 1f),
            Quad(5, 0f, 72, 2f), Quad(5, 2f, 67, 1f),
            Quad(6, 0f, 69, 3f),
            Quad(7, 0f, 67, 2f), Quad(7, 2f, 70, 1f),
            Quad(8, 0f, 74, 2f), Quad(8, 2f, 77, 1f),
            Quad(9, 0f, 76, 2f), Quad(9, 2f, 72, 1f),
            Quad(10, 0f, 74, 2f), Quad(10, 2f, 70, 1f),
            Quad(11, 0f, 69, 2f), Quad(11, 2f, 72, 1f),
            Quad(12, 0f, 70, 1.5f), Quad(12, 1.5f, 74, 1.5f),
            Quad(13, 0f, 72, 2f), Quad(13, 2f, 67, 1f),
            Quad(14, 0f, 65, 2.5f), Quad(14, 2.5f, 69, 0.5f),
            Quad(15, 0f, 72, 2f), Quad(15, 2f, 70, 1f)
        )

        melody.forEach { (bar, beat, midi, durBeats) ->
            val start = (bar * 3f + beat) * beatSec
            addFeltNote(buf, start, midiToFreq(midi), durBeats * beatSec * 0.95f, 0.16f)
        }

        return normalizeAndCrossfadeLoop(buf)
    }

    /**
     * Playful, breezy 16-bar vintage Hoyle parlor ragtime/stride groove in C major (~21s loop).
     */
    private fun synthesizeFiresideParlor(): ShortArray {
        val beatSec = 0.34f
        val bars = 16
        val totalSec = bars * 4 * beatSec
        val buf = FloatArray((totalSec * sampleRate).toInt())

        val progression = listOf(
            48 to listOf(60, 64, 67),
            48 to listOf(60, 64, 67),
            53 to listOf(60, 65, 69),
            53 to listOf(60, 65, 69),
            55 to listOf(59, 62, 67),
            55 to listOf(59, 62, 65),
            48 to listOf(60, 64, 67),
            45 to listOf(57, 60, 64),
            50 to listOf(57, 62, 65),
            55 to listOf(59, 62, 67),
            48 to listOf(60, 64, 67),
            45 to listOf(57, 60, 64),
            53 to listOf(60, 65, 69),
            55 to listOf(59, 62, 67),
            48 to listOf(60, 64, 67),
            55 to listOf(59, 62, 67)
        )

        progression.forEachIndexed { barIdx, (bassMidi, triad) ->
            val barStart = barIdx * 4 * beatSec
            addWarmBass(buf, barStart, midiToFreq(bassMidi - 12), beatSec * 0.9f, 0.20f)
            addWarmBass(buf, barStart + beatSec * 2f, midiToFreq(bassMidi - 5), beatSec * 0.9f, 0.17f)
            triad.forEach { n ->
                addFeltNote(buf, barStart + beatSec, midiToFreq(n), beatSec * 0.65f, 0.085f)
                addFeltNote(buf, barStart + beatSec * 3f, midiToFreq(n), beatSec * 0.65f, 0.085f)
            }
        }

        val melody = listOf(
            Quad(0, 0f, 72, 1f), Quad(0, 1f, 76, 0.5f), Quad(0, 1.5f, 79, 1.5f), Quad(0, 3f, 76, 1f),
            Quad(1, 0f, 74, 1f), Quad(1, 1f, 72, 2f), Quad(1, 3f, 67, 1f),
            Quad(2, 0f, 69, 1f), Quad(2, 1f, 72, 0.5f), Quad(2, 1.5f, 77, 1.5f), Quad(2, 3f, 76, 1f),
            Quad(3, 0f, 74, 1f), Quad(3, 1f, 72, 2.5f),
            Quad(4, 0f, 71, 1f), Quad(4, 1f, 74, 0.5f), Quad(4, 1.5f, 79, 1.5f), Quad(4, 3f, 77, 1f),
            Quad(5, 0f, 74, 1f), Quad(5, 1f, 71, 2f), Quad(5, 3f, 74, 1f),
            Quad(6, 0f, 76, 1.5f), Quad(6, 1.5f, 72, 1.5f), Quad(6, 3f, 76, 1f),
            Quad(7, 0f, 72, 2.5f), Quad(7, 3f, 69, 1f),
            Quad(8, 0f, 74, 1f), Quad(8, 1f, 77, 1f), Quad(8, 2f, 76, 1f), Quad(8, 3f, 74, 1f),
            Quad(9, 0f, 71, 1.5f), Quad(9, 1.5f, 74, 1.5f), Quad(9, 3f, 79, 1f),
            Quad(10, 0f, 76, 1f), Quad(10, 1f, 72, 1f), Quad(10, 2f, 74, 1f), Quad(10, 3f, 76, 1f),
            Quad(11, 0f, 72, 2f), Quad(11, 2f, 69, 2f),
            Quad(12, 0f, 77, 1.5f), Quad(12, 1.5f, 76, 1f), Quad(12, 2.5f, 74, 1.5f),
            Quad(13, 0f, 71, 1f), Quad(13, 1f, 74, 1f), Quad(13, 2f, 77, 1f), Quad(13, 3f, 74, 1f),
            Quad(14, 0f, 72, 3f), Quad(14, 3f, 76, 1f),
            Quad(15, 0f, 74, 1.5f), Quad(15, 1.5f, 71, 1.5f), Quad(15, 3f, 67, 1f)
        )

        melody.forEach { (bar, beat, midi, durBeats) ->
            val start = (bar * 4f + beat) * beatSec
            addFeltNote(buf, start, midiToFreq(midi), durBeats * beatSec * 0.88f, 0.15f)
        }

        return normalizeAndCrossfadeLoop(buf)
    }

    // --- DSP BUILDING BLOCKS FOR CARDSTOCK & PARLOR PIANO ---

    private data class Quad(val bar: Int, val beat: Float, val midi: Int, val dur: Float)

    private fun renderBuffer(durationSec: Float, block: (FloatArray) -> Unit): ShortArray {
        val buf = FloatArray((durationSec * sampleRate).toInt().coerceAtLeast(1))
        block(buf)
        return floatToPcm16(buf)
    }

    /**
     * Crisp linen cardstock edge flick using bandpass-filtered deterministic noise + paper resonance.
     */
    private fun addCardFlick(
        buf: FloatArray,
        startSec: Float,
        durationSec: Float,
        amp: Float,
        centerHz: Float,
        seed: Int
    ) {
        val start = (startSec * sampleRate).toInt()
        val len = (durationSec * sampleRate).toInt().coerceAtLeast(1)
        var rng = seed * 1664525 + 1013904223
        var prevIn = 0f
        var hpOut = 0f
        var lpOut = 0f
        val hpAlpha = 0.78f
        val lpAlpha = (centerHz / (sampleRate * 0.45f)).coerceIn(0.18f, 0.85f)

        for (i in 0 until len) {
            val idx = start + i
            if (idx !in buf.indices) continue
            rng = rng * 1664525 + 1013904223
            val white = ((rng ushr 16) and 0x7FFF) / 16383.5f - 1f
            // High-pass then low-pass for crisp paper crackle band
            hpOut = hpAlpha * (hpOut + white - prevIn)
            prevIn = white
            lpOut += lpAlpha * (hpOut - lpOut)

            val t = i.toFloat() / sampleRate
            val env = minOf(1f, t / 0.0022f) * exp(-t * (5.2f / durationSec))
            val paperBody = 0.22f * sin(2.0 * PI * centerHz * 0.42 * t).toFloat()
            buf[idx] += (lpOut * 1.45f + paperBody) * env * amp
        }
    }

    /**
     * Smooth airy linen-on-baize friction slide for dealing, drawing, and sweeping cards.
     */
    private fun addCardSlide(
        buf: FloatArray,
        startSec: Float,
        durationSec: Float,
        amp: Float,
        seed: Int
    ) {
        val start = (startSec * sampleRate).toInt()
        val len = (durationSec * sampleRate).toInt().coerceAtLeast(1)
        var rng = seed * 1103515245 + 12345
        var prev = 0f
        var hp = 0f
        var lp = 0f

        for (i in 0 until len) {
            val idx = start + i
            if (idx !in buf.indices) continue
            val u = i.toFloat() / len
            rng = rng * 1103515245 + 12345
            val white = ((rng ushr 16) and 0x7FFF) / 16383.5f - 1f
            hp = 0.84f * (hp + white - prev)
            prev = white
            // Gentle brightness sweep as card slides off deck
            val cutoff = 0.22f + 0.36f * sin(PI * u).toFloat()
            lp += cutoff * (hp - lp)

            val env = sin(PI * u).toFloat().pow(0.85f) * (1f - 0.35f * u)
            buf[idx] += lp * env * amp * 1.35f
        }
    }

    private fun addCardSnapAccent(buf: FloatArray, startSec: Float, amp: Float, seed: Int) {
        addCardFlick(buf, startSec, 0.026f, amp, 2500f, seed)
        addFeltThump(buf, startSec + 0.002f, 150f, amp * 0.55f, 54f)
    }

    /**
     * Soft damped felt-table thump beneath a card snap or deck tap.
     */
    private fun addFeltThump(buf: FloatArray, startSec: Float, baseFreq: Float, amp: Float, decay: Float) {
        val start = (startSec * sampleRate).toInt()
        val len = (0.075f * sampleRate).toInt()
        for (i in 0 until len) {
            val idx = start + i
            if (idx !in buf.indices) continue
            val t = i.toFloat() / sampleRate
            val env = exp(-t * decay) * minOf(1f, t * 800f)
            val freq = baseFreq * (1f + 0.28f * exp(-t * 110f))
            val body = sin(2.0 * PI * freq * t)
            buf[idx] += (body * env * amp).toFloat()
        }
    }

    private fun addBrassChime(buf: FloatArray, startSec: Float, freq: Float, amp: Float) {
        val start = (startSec * sampleRate).toInt()
        val len = (0.10f * sampleRate).toInt()
        for (i in 0 until len) {
            val idx = start + i
            if (idx !in buf.indices) continue
            val t = i.toFloat() / sampleRate
            val env = exp(-t * 42f) * minOf(1f, t * 1400f)
            val tone = sin(2.0 * PI * freq * t) + 0.42 * sin(2.0 * PI * freq * 2.71 * t)
            buf[idx] += (tone * env * amp).toFloat()
        }
    }

    private fun addFeltNote(buf: FloatArray, startSec: Float, freq: Float, duration: Float, amp: Float) {
        val start = (startSec * sampleRate).toInt()
        val len = ((duration + 0.08f) * sampleRate).toInt()
        for (i in 0 until len) {
            val idx = start + i
            if (idx !in buf.indices) continue
            val t = i.toFloat() / sampleRate
            val attack = minOf(1f, t / 0.014f)
            val release = if (t > duration) maxOf(0f, 1f - (t - duration) / 0.08f) else 1f
            val decay = exp(-t * 2.8f)
            val env = attack * release * decay
            val wave = sin(2.0 * PI * freq * t) +
                0.24 * sin(2.0 * PI * freq * 2.0 * t) * exp(-t * 4.5) +
                0.08 * sin(2.0 * PI * freq * 3.0 * t) * exp(-t * 8.0)
            buf[idx] += (wave * env * amp).toFloat()
        }
    }

    private fun addWarmBass(buf: FloatArray, startSec: Float, freq: Float, duration: Float, amp: Float) {
        val start = (startSec * sampleRate).toInt()
        val len = ((duration + 0.08f) * sampleRate).toInt()
        for (i in 0 until len) {
            val idx = start + i
            if (idx !in buf.indices) continue
            val t = i.toFloat() / sampleRate
            val attack = minOf(1f, t / 0.018f)
            val release = if (t > duration) maxOf(0f, 1f - (t - duration) / 0.08f) else 1f
            val env = attack * release * exp(-t * 2.1f)
            val wave = sin(2.0 * PI * freq * t) + 0.28 * sin(2.0 * PI * freq * 2.0 * t)
            buf[idx] += (wave * env * amp).toFloat()
        }
    }

    private fun normalizeAndCrossfadeLoop(buf: FloatArray): ShortArray {
        val fadeSamples = (0.04f * sampleRate).toInt().coerceAtMost(buf.size / 10)
        for (i in 0 until fadeSamples) {
            val g = i.toFloat() / fadeSamples
            buf[i] *= g
            buf[buf.size - 1 - i] *= g
        }
        var peak = 0.001f
        for (v in buf) {
            val a = abs(v)
            if (a > peak) peak = a
        }
        val gain = (0.78f / peak).coerceAtMost(1.2f)
        for (i in buf.indices) {
            buf[i] *= gain
        }
        return floatToPcm16(buf)
    }

    private fun floatToPcm16(buf: FloatArray): ShortArray {
        val out = ShortArray(buf.size)
        for (i in buf.indices) {
            val shaped = tanh(buf[i].toDouble()).toFloat()
            out[i] = (shaped * Short.MAX_VALUE).toInt().coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
        }
        return out
    }

    private fun midiToFreq(midi: Int): Float = (440.0 * 2.0.pow((midi - 69) / 12.0)).toFloat()
}
