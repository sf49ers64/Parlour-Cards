package com.parlourcards.audio

import kotlin.math.*

/**
 * Pure-Kotlin procedural PCM synthesizer for Parlour Cards.
 * Generates tactile cardstock SFX and looping chamber piano tracks for both Android AudioTrack
 * and browser Web Audio API with zero external audio assets.
 */
object ParlorPcmSynthesizer {
    const val SAMPLE_RATE: Int = 22050

    // --- PROCEDURAL CARD-TABLE SOUND EFFECTS ---

    fun synthesizeSfx(sfx: ParlorSfx): ShortArray = when (sfx) {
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

    fun synthesizeSfxFloat(sfx: ParlorSfx): FloatArray {
        val pcm = synthesizeSfx(sfx)
        return FloatArray(pcm.size) { i -> pcm[i] / 32768f }
    }

    // --- DSP BUILDING BLOCKS FOR CARDSTOCK & PARLOR PIANO ---

    private fun renderBuffer(durationSec: Float, block: (FloatArray) -> Unit): ShortArray {
        val buf = FloatArray((durationSec * SAMPLE_RATE).toInt().coerceAtLeast(1))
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
        val start = (startSec * SAMPLE_RATE).toInt()
        val len = (durationSec * SAMPLE_RATE).toInt().coerceAtLeast(1)
        var rng = seed * 1664525 + 1013904223
        var prevIn = 0f
        var hpOut = 0f
        var lpOut = 0f
        val hpAlpha = 0.78f
        val lpAlpha = (centerHz / (SAMPLE_RATE * 0.45f)).coerceIn(0.18f, 0.85f)

        for (i in 0 until len) {
            val idx = start + i
            if (idx !in buf.indices) continue
            rng = rng * 1664525 + 1013904223
            val white = ((rng ushr 16) and 0x7FFF) / 16383.5f - 1f
            // High-pass then low-pass for crisp paper crackle band
            hpOut = hpAlpha * (hpOut + white - prevIn)
            prevIn = white
            lpOut += lpAlpha * (hpOut - lpOut)

            val t = i.toFloat() / SAMPLE_RATE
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
        val start = (startSec * SAMPLE_RATE).toInt()
        val len = (durationSec * SAMPLE_RATE).toInt().coerceAtLeast(1)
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
        val start = (startSec * SAMPLE_RATE).toInt()
        val len = (0.075f * SAMPLE_RATE).toInt()
        for (i in 0 until len) {
            val idx = start + i
            if (idx !in buf.indices) continue
            val t = i.toFloat() / SAMPLE_RATE
            val env = exp(-t * decay) * minOf(1f, t * 800f)
            val freq = baseFreq * (1f + 0.28f * exp(-t * 110f))
            val body = sin(2.0 * PI * freq * t)
            buf[idx] += (body * env * amp).toFloat()
        }
    }

    private fun addBrassChime(buf: FloatArray, startSec: Float, freq: Float, amp: Float) {
        val start = (startSec * SAMPLE_RATE).toInt()
        val len = (0.10f * SAMPLE_RATE).toInt()
        for (i in 0 until len) {
            val idx = start + i
            if (idx !in buf.indices) continue
            val t = i.toFloat() / SAMPLE_RATE
            val env = exp(-t * 42f) * minOf(1f, t * 1400f)
            val tone = sin(2.0 * PI * freq * t) + 0.42 * sin(2.0 * PI * freq * 2.71 * t)
            buf[idx] += (tone * env * amp).toFloat()
        }
    }

    private fun addFeltNote(buf: FloatArray, startSec: Float, freq: Float, duration: Float, amp: Float) {
        val start = (startSec * SAMPLE_RATE).toInt()
        val len = ((duration + 0.08f) * SAMPLE_RATE).toInt()
        for (i in 0 until len) {
            val idx = start + i
            if (idx !in buf.indices) continue
            val t = i.toFloat() / SAMPLE_RATE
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
        val start = (startSec * SAMPLE_RATE).toInt()
        val len = ((duration + 0.08f) * SAMPLE_RATE).toInt()
        for (i in 0 until len) {
            val idx = start + i
            if (idx !in buf.indices) continue
            val t = i.toFloat() / SAMPLE_RATE
            val attack = minOf(1f, t / 0.018f)
            val release = if (t > duration) maxOf(0f, 1f - (t - duration) / 0.08f) else 1f
            val env = attack * release * exp(-t * 2.1f)
            val wave = sin(2.0 * PI * freq * t) + 0.28 * sin(2.0 * PI * freq * 2.0 * t)
            buf[idx] += (wave * env * amp).toFloat()
        }
    }

    private fun normalizeAndCrossfadeLoop(buf: FloatArray): ShortArray {
        val fadeSamples = (0.04f * SAMPLE_RATE).toInt().coerceAtMost(buf.size / 10)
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
