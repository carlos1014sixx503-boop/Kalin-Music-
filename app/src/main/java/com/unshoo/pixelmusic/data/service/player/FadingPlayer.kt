package com.unshoo.pixelmusic.data.service.player

import androidx.media3.common.ForwardingPlayer
import androidx.media3.common.Player
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/**
 * Wraps the session-facing player so play/pause ramp the volume over a short fade instead
 * of cutting the audio hard.
 *
 * The fade target is captured from the inner player at fade start: ReplayGain writes its
 * normalized volume directly on the engine's master player (not through this wrapper), so
 * tracking only wrapper-side [setVolume] calls would make every fade end at full volume and
 * defeat the normalization. [getVolume] reports the logical volume during a fade rather
 * than the transient mid-ramp value.
 */
class FadingPlayer(
    val innerPlayer: Player,
    private val scope: CoroutineScope,
    private val onSkipRequested: (() -> Unit)? = null,
    private val onPlayRequested: (() -> Unit)? = null,
) : ForwardingPlayer(innerPlayer) {

    private var fadeJob: Job? = null
    // Volume the player should sit at when no fade is running.
    private var logicalVolume = innerPlayer.volume

    private fun prepareForImmediateSkip() {
        fadeJob?.cancel()
        fadeJob = null
        // Never leave the incoming skipped track stuck at 0f if a fade was interrupted.
        val restored = logicalVolume.coerceAtLeast(0.01f).coerceAtMost(1f)
        if (innerPlayer.volume <= 0.001f) {
            super.setVolume(restored)
        }
        onSkipRequested?.invoke()
    }

    override fun seekToNext() {
        prepareForImmediateSkip()
        super.seekToNext()
        if (playbackState == Player.STATE_IDLE || playbackState == Player.STATE_ENDED) {
            super.prepare()
        }
    }

    override fun seekToNextMediaItem() {
        prepareForImmediateSkip()
        super.seekToNextMediaItem()
        if (playbackState == Player.STATE_IDLE || playbackState == Player.STATE_ENDED) {
            super.prepare()
        }
    }

    override fun seekToPrevious() {
        prepareForImmediateSkip()
        super.seekToPrevious()
        if (playbackState == Player.STATE_IDLE || playbackState == Player.STATE_ENDED) {
            super.prepare()
        }
    }

    override fun seekToPreviousMediaItem() {
        prepareForImmediateSkip()
        super.seekToPreviousMediaItem()
        if (playbackState == Player.STATE_IDLE || playbackState == Player.STATE_ENDED) {
            super.prepare()
        }
    }

    override fun setVolume(volume: Float) {
        logicalVolume = volume
        if (fadeJob?.isActive != true) {
            super.setVolume(volume)
        }
    }

    override fun getVolume(): Float {
        return if (fadeJob?.isActive == true) logicalVolume else super.getVolume()
    }

    override fun play() {
        fadeJob?.cancel()
        fadeJob = null
        onPlayRequested?.invoke()
        if (isPlaying) {
            super.play()
            return
        }

        // Capture the volume ReplayGain (or the user) set directly on the engine player.
        logicalVolume = innerPlayer.volume
        val targetVolume = logicalVolume

        // When waking from lockscreen to buffer a remote stream, start at target volume
        // so the user hears audio immediately the instant the first frame arrives.
        if (playbackState != Player.STATE_READY) {
            super.setVolume(targetVolume)
            super.play()
            return
        }

        super.setVolume(0f)
        super.play()

        fadeJob = scope.launch(Dispatchers.Main) {
            val stepTime = FADE_DURATION_MS / FADE_STEPS
            for (i in 1..FADE_STEPS) {
                if (!isActive) break
                val volume = (i.toFloat() / FADE_STEPS) * targetVolume
                super.setVolume(volume)
                delay(stepTime)
            }
            super.setVolume(targetVolume)
        }
    }

    override fun pause() {
        fadeJob?.cancel()
        if (!isPlaying) {
            super.pause()
            return
        }

        val startVolume = innerPlayer.volume
        logicalVolume = startVolume
        fadeJob = scope.launch(Dispatchers.Main) {
            val stepTime = FADE_DURATION_MS / FADE_STEPS
            for (i in 1..FADE_STEPS) {
                if (!isActive) break
                val volume = ((FADE_STEPS - i).toFloat() / FADE_STEPS) * startVolume
                super.setVolume(volume)
                delay(stepTime)
            }
            super.setVolume(0f)
            super.pause()
            // Restore the logical volume so the paused player resumes from the right level.
            super.setVolume(startVolume)
        }
    }

    private companion object {
        const val FADE_DURATION_MS = 500L
        const val FADE_STEPS = 25
    }
}
