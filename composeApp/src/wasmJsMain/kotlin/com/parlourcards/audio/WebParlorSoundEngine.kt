@file:OptIn(ExperimentalWasmJsInterop::class)

package com.parlourcards.audio

import kotlin.js.ExperimentalWasmJsInterop
import kotlin.js.JsAny

private fun jsCreateAudioContext(): JsAny? =
    js("typeof AudioContext !== 'undefined' ? new AudioContext() : (typeof webkitAudioContext !== 'undefined' ? new webkitAudioContext() : null)")

private fun jsIsAudioContextRunning(ctx: JsAny): Boolean =
    js("Boolean(ctx && ctx.state === 'running')")

private fun jsResumeAudioContext(ctx: JsAny, onRunning: () -> Unit): Unit = js(
    """
    (() => {
        if (!ctx) return;
        if (ctx.state === 'running') {
            onRunning();
            return;
        }
        try {
            const p = ctx.resume();
            if (p && typeof p.then === 'function') {
                p.then(() => { if (ctx.state === 'running') onRunning(); }).catch(() => {});
            }
        } catch (e) {}
    })()
    """
)

private fun jsCreateFloat32Array(length: Int): JsAny =
    js("new Float32Array(length)")

private fun jsSetFloat32(arr: JsAny, index: Int, value: Float): Unit =
    js("arr[index] = value")

private fun jsCreateBufferFromFloat32(ctx: JsAny, samples: JsAny, sampleRate: Int): JsAny = js(
    """
    (() => {
        const buf = ctx.createBuffer(1, samples.length, sampleRate);
        buf.copyToChannel(samples, 0);
        return buf;
    })()
    """
)

private fun jsPlayOneShotBuffer(ctx: JsAny, buffer: JsAny, volume: Float): Unit = js(
    """
    (() => {
        if (!ctx || !buffer) return;
        if (ctx.state === 'suspended') {
            try { ctx.resume().catch(function(){}); } catch (e) {}
        }
        const src = ctx.createBufferSource();
        src.buffer = buffer;
        const gain = ctx.createGain();
        gain.gain.value = Math.max(0, Math.min(1, volume));
        src.connect(gain);
        gain.connect(ctx.destination);
        src.start(0);
    })()
    """
)

private fun jsStartLoopingMusic(ctx: JsAny, buffer: JsAny, volume: Float): JsAny = js(
    """
    (() => {
        const src = ctx.createBufferSource();
        src.buffer = buffer;
        src.loop = true;
        const gain = ctx.createGain();
        gain.gain.value = Math.max(0, Math.min(1, volume));
        src.connect(gain);
        gain.connect(ctx.destination);
        src.start(0);
        return { src, gain };
    })()
    """
)

private fun jsSetLoopVolume(handle: JsAny, volume: Float): Unit =
    js("(() => { try { if (handle && handle.gain) handle.gain.gain.value = Math.max(0, Math.min(1, volume)); } catch (e) {} })()")

private fun jsStopLoopingMusic(handle: JsAny): Unit =
    js("(() => { try { if (handle && handle.src) { handle.src.stop(0); handle.src.disconnect(); } if (handle && handle.gain) handle.gain.disconnect(); } catch (e) {} })()")

/**
 * Browser Web Audio API implementation of [ParlorAudioEngine].
 * Synthesizes both tactile card-table SFX and seamless looping parlour piano tracks
 * directly from the shared [ParlorPcmSynthesizer] with zero external audio downloads.
 */
class WebParlorSoundEngine : ParlorAudioEngine {
    private var sfxEnabled: Boolean = true
    private var musicEnabled: Boolean = true
    private var musicVolume: Float = 0.45f
    private var currentTrack: ParlorMusicTrack = ParlorMusicTrack.EVENING_WALTZ
    private var appInForeground: Boolean = true
    private var audioUnlocked: Boolean = false

    private var audioContext: JsAny? = null
    private var activeMusicHandle: JsAny? = null
    private var activeMusicTrack: ParlorMusicTrack? = null
    private val sfxBufferCache = HashMap<ParlorSfx, JsAny>()
    private val musicBufferCache = HashMap<ParlorMusicTrack, JsAny>()

    fun unlockAudio() {
        val ctx = ensureAudioContext() ?: return
        if (jsIsAudioContextRunning(ctx)) {
            audioUnlocked = true
            if (musicEnabled && appInForeground && activeMusicHandle == null) {
                startMusicLoopInternal()
            }
            return
        }
        jsResumeAudioContext(ctx) {
            audioUnlocked = true
            if (musicEnabled && appInForeground && activeMusicHandle == null) {
                startMusicLoopInternal()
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

        activeMusicHandle?.let { jsSetLoopVolume(it, this.musicVolume) }

        if (!musicEnabled || !appInForeground) {
            stopMusicInternal()
        } else if (audioUnlocked && (trackChanged || musicToggled || activeMusicHandle == null)) {
            startMusicLoopInternal()
        }
    }

    override fun onForegroundChanged(inForeground: Boolean) {
        appInForeground = inForeground
        if (!inForeground) {
            stopMusicInternal()
        } else if (musicEnabled && audioUnlocked) {
            startMusicLoopInternal()
        }
    }

    override fun playSfx(sfx: ParlorSfx) {
        if (!sfxEnabled || !appInForeground) return
        val ctx = ensureAudioContext() ?: return
        val buf = sfxBufferCache.getOrPut(sfx) {
            pcm16ToAudioBuffer(ctx, ParlorPcmSynthesizer.synthesizeSfx(sfx))
        }
        jsPlayOneShotBuffer(ctx, buf, 0.85f)
    }

    override fun release() {
        stopMusicInternal()
    }

    private fun startMusicLoopInternal() {
        val ctx = ensureAudioContext() ?: return
        if (!musicEnabled || !appInForeground) return
        if (activeMusicHandle != null && activeMusicTrack == currentTrack) {
            jsSetLoopVolume(activeMusicHandle!!, musicVolume)
            return
        }
        stopMusicInternal()
        val track = currentTrack
        val buf = musicBufferCache.getOrPut(track) {
            pcm16ToAudioBuffer(ctx, ParlorPcmSynthesizer.synthesizeMusicLoop(track))
        }
        activeMusicHandle = jsStartLoopingMusic(ctx, buf, musicVolume)
        activeMusicTrack = track
    }

    private fun stopMusicInternal() {
        activeMusicHandle?.let { jsStopLoopingMusic(it) }
        activeMusicHandle = null
        activeMusicTrack = null
    }

    private fun ensureAudioContext(): JsAny? {
        if (audioContext == null) {
            audioContext = jsCreateAudioContext()
        }
        return audioContext
    }

    private fun pcm16ToAudioBuffer(ctx: JsAny, pcm: ShortArray): JsAny {
        val samples = jsCreateFloat32Array(pcm.size)
        val inv = 1f / 32768f
        for (i in pcm.indices) {
            jsSetFloat32(samples, i, pcm[i] * inv)
        }
        return jsCreateBufferFromFloat32(ctx, samples, ParlorPcmSynthesizer.SAMPLE_RATE)
    }
}
