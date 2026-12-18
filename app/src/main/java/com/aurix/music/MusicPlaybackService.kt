package com.aurix.music

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Bundle
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.Player
import androidx.media3.exoplayer.DefaultLoadControl
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.extractor.DefaultExtractorsFactory
import androidx.media3.extractor.mp3.Mp3Extractor
import androidx.media3.session.CommandButton
import androidx.media3.session.DefaultMediaNotificationProvider
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSessionService
import androidx.media3.session.SessionCommand
import androidx.media3.session.SessionResult
import androidx.media3.common.util.BitmapLoader
import androidx.media3.common.util.UnstableApi
import com.google.common.collect.ImmutableList
import com.google.common.util.concurrent.Futures
import com.google.common.util.concurrent.ListenableFuture
import java.util.Locale
import java.util.concurrent.Callable
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors

private const val ACTION_TOGGLE_SHUFFLE = "com.aurix.music.TOGGLE_SHUFFLE"
private const val ACTION_CYCLE_REPEAT = "com.aurix.music.CYCLE_REPEAT"

/** Tells MainActivity to open straight on the Player screen instead of
 *  wherever it last was, when launched by tapping the media notification. */
const val EXTRA_OPEN_PLAYER = "com.aurix.music.OPEN_PLAYER"

// Playback buffer tuning for local-file playback, pulled out as named
// constants so a regression test can assert they stay well under
// ExoPlayer's network-streaming-sized defaults (see BufferTuningTest) -
// those defaults are exactly what caused the multi-second pause on every
// track change before this was tuned down.
internal const val MIN_BUFFER_MS = 3_000
internal const val MAX_BUFFER_MS = 8_000
internal const val BUFFER_FOR_PLAYBACK_MS = 80
internal const val BUFFER_FOR_PLAYBACK_AFTER_REBUFFER_MS = 80

/**
 * Single playback engine. MediaSession exposes playback to Android's media
 * notification and lock screen, plus two custom buttons (shuffle, repeat)
 * since the platform's default transport controls only cover play/pause/
 * skip — those aren't standard session commands.
 *
 * Custom session commands, the custom notification layout (CommandButton)
 * and MediaSession.ConnectionResult are all part of Media3's opt-in
 * "unstable" surface (its API can still change between releases), which is
 * why this whole class is marked @UnstableApi rather than every call site
 * individually — it's exactly the set of APIs the shuffle/repeat buttons
 * above need.
 */
@UnstableApi
class MusicPlaybackService : MediaSessionService() {
    private var player: ExoPlayer? = null
    private var mediaSession: MediaSession? = null
    private var bitmapLoader: LocalArtBitmapLoader? = null

    private val shuffleCommand = SessionCommand(ACTION_TOGGLE_SHUFFLE, Bundle.EMPTY)
    private val repeatCommand = SessionCommand(ACTION_CYCLE_REPEAT, Bundle.EMPTY)

    override fun onCreate() {
        super.onCreate()
        // Files are local, so there's no need for the network-streaming-sized
        // playback buffer ExoPlayer defaults to (2.5s / 5s) — that's exactly
        // the multi-second pause felt on every track change. A tiny buffer is
        // enough for a file already sitting on disk. Skipping MP3's embedded
        // ID3 artwork during extraction (we already read artwork from
        // MediaStore ourselves) also shaves noticeable prepare time off files
        // that carry a large embedded cover image.
        val extractorsFactory = DefaultExtractorsFactory()
            .setMp3ExtractorFlags(Mp3Extractor.FLAG_DISABLE_ID3_METADATA)
        val loadControl = DefaultLoadControl.Builder()
            .setBufferDurationsMs(
                MIN_BUFFER_MS,
                MAX_BUFFER_MS,
                BUFFER_FOR_PLAYBACK_MS,
                BUFFER_FOR_PLAYBACK_AFTER_REBUFFER_MS
            )
            .setPrioritizeTimeOverSizeThresholds(true)
            .build()
        val exoPlayer = ExoPlayer.Builder(this)
            .setMediaSourceFactory(DefaultMediaSourceFactory(this, extractorsFactory))
            .setLoadControl(loadControl)
            .build().apply {
            setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(C.USAGE_MEDIA)
                    .setContentType(C.AUDIO_CONTENT_TYPE_MUSIC)
                    .build(), true
            )
            setHandleAudioBecomingNoisy(true)
            repeatMode = Player.REPEAT_MODE_OFF
            shuffleModeEnabled = false
        }
        player = exoPlayer

        val callback = object : MediaSession.Callback {
            override fun onConnect(
                session: MediaSession,
                controller: MediaSession.ControllerInfo
            ): MediaSession.ConnectionResult {
                val commands = MediaSession.ConnectionResult.DEFAULT_SESSION_AND_LIBRARY_COMMANDS
                    .buildUpon()
                    .add(shuffleCommand)
                    .add(repeatCommand)
                    .build()
                return MediaSession.ConnectionResult.accept(
                    commands,
                    MediaSession.ConnectionResult.DEFAULT_PLAYER_COMMANDS
                )
            }

            override fun onPostConnect(session: MediaSession, controller: MediaSession.ControllerInfo) {
                updateCustomLayout()
            }

            override fun onCustomCommand(
                session: MediaSession,
                controller: MediaSession.ControllerInfo,
                customCommand: SessionCommand,
                args: Bundle
            ): ListenableFuture<SessionResult> {
                when (customCommand.customAction) {
                    ACTION_TOGGLE_SHUFFLE -> exoPlayer.shuffleModeEnabled = !exoPlayer.shuffleModeEnabled
                    ACTION_CYCLE_REPEAT -> exoPlayer.repeatMode = when (exoPlayer.repeatMode) {
                        Player.REPEAT_MODE_OFF -> Player.REPEAT_MODE_ALL
                        Player.REPEAT_MODE_ALL -> Player.REPEAT_MODE_ONE
                        else -> Player.REPEAT_MODE_OFF
                    }
                }
                updateCustomLayout()
                return Futures.immediateFuture(SessionResult(SessionResult.RESULT_SUCCESS))
            }
        }

        // Tapping the system media notification / lock-screen controls should
        // bring the app back to the foreground instead of doing nothing, and
        // on some OEM skins (Samsung included) a session without a launch
        // intent is treated as low priority and its notification gets hidden.
        val openAppIntent = packageManager.getLaunchIntentForPackage(packageName)?.apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_NEW_TASK
            putExtra(EXTRA_OPEN_PLAYER, true)
        }
        val sessionActivityPendingIntent = openAppIntent?.let {
            PendingIntent.getActivity(
                this, 0, it,
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
            )
        }

        // The default BitmapLoader doesn't reliably resolve local MediaStore
        // content:// URIs for the system notification / lock-screen artwork,
        // which was showing up blank. This loader decodes the artwork
        // ourselves, in-process, so the real album art always shows there.
        val localBitmapLoader = LocalArtBitmapLoader(this)
        bitmapLoader = localBitmapLoader

        mediaSession = MediaSession.Builder(this, exoPlayer)
            .setCallback(callback)
            .setBitmapLoader(localBitmapLoader)
            .apply { sessionActivityPendingIntent?.let { setSessionActivity(it) } }
            .build()

        // Swaps in our own branded small icon for the status-bar / lock-screen
        // notification - without this, Media3 falls back to a generic icon.
        // setSmallIcon() is an instance method on the provider itself (not on
        // its Builder) in this Media3 version.
        setMediaNotificationProvider(
            DefaultMediaNotificationProvider.Builder(this).build().apply {
                setSmallIcon(R.drawable.ic_notification)
            }
        )

        exoPlayer.addListener(object : Player.Listener {
            override fun onShuffleModeEnabledChanged(shuffleModeEnabled: Boolean) = updateCustomLayout()
            override fun onRepeatModeChanged(repeatMode: Int) = updateCustomLayout()
        })
        updateCustomLayout()
    }

    /** Rebuilds the two custom notification/lock-screen buttons to reflect current state. */
    private fun updateCustomLayout() {
        val session = mediaSession ?: return
        val p = player ?: return

        val isUzbek = Locale.getDefault().language == "uz"
        val shuffleButton = CommandButton.Builder()
            .setDisplayName(
                if (p.shuffleModeEnabled) {
                    if (isUzbek) "Aralash yoqilgan" else "Shuffle on"
                } else {
                    if (isUzbek) "Aralash o'chiq" else "Shuffle off"
                }
            )
            .setIconResId(if (p.shuffleModeEnabled) R.drawable.ic_shuffle_on else R.drawable.ic_shuffle_off)
            .setSessionCommand(shuffleCommand)
            .build()

        val repeatIcon = when (p.repeatMode) {
            Player.REPEAT_MODE_ONE -> R.drawable.ic_repeat_one
            Player.REPEAT_MODE_ALL -> R.drawable.ic_repeat_on
            else -> R.drawable.ic_repeat_off
        }
        val repeatLabel = when (p.repeatMode) {
            Player.REPEAT_MODE_ONE -> if (isUzbek) "Bittasini takrorlash" else "Repeat one"
            Player.REPEAT_MODE_ALL -> if (isUzbek) "Hammasini takrorlash" else "Repeat all"
            else -> if (isUzbek) "Takrorlash o'chiq" else "Repeat off"
        }
        val repeatButton = CommandButton.Builder()
            .setDisplayName(repeatLabel)
            .setIconResId(repeatIcon)
            .setSessionCommand(repeatCommand)
            .build()

        session.setCustomLayout(ImmutableList.of(shuffleButton, repeatButton))
    }

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaSession? = mediaSession

    override fun onTaskRemoved(rootIntent: Intent?) {
        if (player?.isPlaying != true) stopSelf()
    }

    override fun onDestroy() {
        mediaSession?.release()
        player?.release()
        bitmapLoader?.shutdown()
        mediaSession = null
        player = null
        bitmapLoader = null
        super.onDestroy()
    }
}

/**
 * Decodes real album art (from the MediaItem's artworkUri, which points at a
 * local MediaStore `content://` URI) for the system media notification and
 * lock-screen controls. Media3's own default BitmapLoader wasn't reliably
 * resolving those local URIs, leaving the notification artwork blank - this
 * loader decodes the image itself via the content resolver so the real cover
 * always shows up there.
 */
@UnstableApi
private class LocalArtBitmapLoader(private val context: Context) : BitmapLoader {
    private val executor: ExecutorService = Executors.newSingleThreadExecutor()

    override fun supportsMimeType(mimeType: String): Boolean = mimeType.startsWith("image/")

    override fun decodeBitmap(data: ByteArray): ListenableFuture<Bitmap> =
        Futures.submit(
            Callable {
                BitmapFactory.decodeByteArray(data, 0, data.size)
                    ?: throw IllegalArgumentException("Could not decode bitmap data")
            },
            executor
        )

    override fun loadBitmap(uri: Uri): ListenableFuture<Bitmap> =
        Futures.submit(
            Callable {
                decodeSampledArtBitmap(context, uri, NOTIFICATION_ART_SIZE)
                    ?: throw IllegalArgumentException("Could not load bitmap from $uri")
            },
            executor
        )

    fun shutdown() = executor.shutdown()
}

private const val NOTIFICATION_ART_SIZE = 512

/** Same bounds-then-downsample approach as MainActivity's AlbumArt loader,
 *  kept as its own copy here since that one is private to its file. */
private fun decodeSampledArtBitmap(context: Context, uri: Uri, reqSize: Int): Bitmap? {
    val resolver = context.contentResolver
    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) } ?: return null
    var sampleSize = 1
    var w = bounds.outWidth
    var h = bounds.outHeight
    while (w / 2 >= reqSize && h / 2 >= reqSize) { w /= 2; h /= 2; sampleSize *= 2 }
    val options = BitmapFactory.Options().apply { inSampleSize = sampleSize }
    return resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, options) }
}
