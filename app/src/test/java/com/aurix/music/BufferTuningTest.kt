package com.aurix.music

import androidx.media3.exoplayer.DefaultLoadControl
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Regression guard for the multi-second pause felt when switching tracks
 * (reported and fixed in this app): ExoPlayer's defaults are sized for
 * network streaming, not a file already sitting on local storage. This
 * pins the tuned-down values in MusicPlaybackService.kt to stay well
 * under those defaults, so a future change can't silently reintroduce
 * the pause.
 */
class BufferTuningTest {

    @Test
    fun `playback starts with a much smaller buffer than the streaming default`() {
        assertTrue(
            "BUFFER_FOR_PLAYBACK_MS ($BUFFER_FOR_PLAYBACK_MS) should stay well under " +
                "ExoPlayer's streaming default (${DefaultLoadControl.DEFAULT_BUFFER_FOR_PLAYBACK_MS})",
            BUFFER_FOR_PLAYBACK_MS < DefaultLoadControl.DEFAULT_BUFFER_FOR_PLAYBACK_MS / 10
        )
    }

    @Test
    fun `resuming after a rebuffer - eg a skip - also uses a much smaller buffer`() {
        assertTrue(
            "BUFFER_FOR_PLAYBACK_AFTER_REBUFFER_MS ($BUFFER_FOR_PLAYBACK_AFTER_REBUFFER_MS) should stay well under " +
                "ExoPlayer's streaming default (${DefaultLoadControl.DEFAULT_BUFFER_FOR_PLAYBACK_AFTER_REBUFFER_MS})",
            BUFFER_FOR_PLAYBACK_AFTER_REBUFFER_MS < DefaultLoadControl.DEFAULT_BUFFER_FOR_PLAYBACK_AFTER_REBUFFER_MS / 10
        )
    }

    @Test
    fun `min and max buffer targets are configured sanely`() {
        assertTrue("min buffer must be positive", MIN_BUFFER_MS > 0)
        assertTrue("max buffer must be at least the min buffer", MAX_BUFFER_MS >= MIN_BUFFER_MS)
        assertTrue(
            "playback should be able to start before hitting the min buffer target",
            BUFFER_FOR_PLAYBACK_MS <= MIN_BUFFER_MS
        )
    }
}
