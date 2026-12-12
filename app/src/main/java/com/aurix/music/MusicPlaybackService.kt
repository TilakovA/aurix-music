package com.aurix.music

import android.content.Intent
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSessionService

class MusicPlaybackService : MediaSessionService() {
    private var player: ExoPlayer? = null
    private var mediaSession: MediaSession? = null

    override fun onCreate() {
        super.onCreate()
        val exoPlayer = ExoPlayer.Builder(this).build()
        player = exoPlayer
        mediaSession = MediaSession.Builder(this, exoPlayer).build()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val exoPlayer = player
        when (intent?.action) {
            ACTION_PLAY -> {
                val uri = intent.data
                if (uri != null && exoPlayer != null) {
                    val title = intent.getStringExtra(EXTRA_TITLE) ?: "Unknown track"
                    val artist = intent.getStringExtra(EXTRA_ARTIST) ?: "Unknown artist"
                    val item = MediaItem.Builder()
                        .setUri(uri)
                        .setMediaId(uri.toString())
                        .setMediaMetadata(
                            androidx.media3.common.MediaMetadata.Builder()
                                .setTitle(title)
                                .setArtist(artist)
                                .build()
                        ).build()
                    exoPlayer.setMediaItem(item)
                    exoPlayer.prepare()
                    exoPlayer.playWhenReady = true
                }
            }
            ACTION_TOGGLE -> exoPlayer?.let {
                if (it.isPlaying) it.pause() else it.play()
            }
            ACTION_SHUFFLE -> exoPlayer?.let {
                it.shuffleModeEnabled = !it.shuffleModeEnabled
            }
            ACTION_REPEAT -> exoPlayer?.let {
                it.repeatMode = when (it.repeatMode) {
                    Player.REPEAT_MODE_OFF -> Player.REPEAT_MODE_ALL
                    Player.REPEAT_MODE_ALL -> Player.REPEAT_MODE_ONE
                    else -> Player.REPEAT_MODE_OFF
                }
            }
            ACTION_NEXT -> exoPlayer?.seekToNextMediaItem()
            ACTION_PREVIOUS -> exoPlayer?.seekToPreviousMediaItem()
        }
        return super.onStartCommand(intent, flags, startId)
    }

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaSession? = mediaSession

    override fun onDestroy() {
        mediaSession?.release()
        mediaSession = null
        player?.release()
        player = null
        super.onDestroy()
    }

    companion object {
        const val ACTION_PLAY = "com.aurix.music.PLAY"
        const val ACTION_TOGGLE = "com.aurix.music.TOGGLE"
        const val ACTION_SHUFFLE = "com.aurix.music.SHUFFLE"
        const val ACTION_REPEAT = "com.aurix.music.REPEAT"
        const val ACTION_NEXT = "com.aurix.music.NEXT"
        const val ACTION_PREVIOUS = "com.aurix.music.PREVIOUS"
        const val EXTRA_TITLE = "track_title"
        const val EXTRA_ARTIST = "track_artist"
    }
}
