package com.aurix.music

import android.Manifest
import android.content.ComponentName
import android.content.ContentUris
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.MediaStore
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.app.ActivityCompat
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items as gridItems
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bedtime
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.LibraryMusic
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.QueueMusic
import androidx.compose.material.icons.filled.Repeat
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.snapshots.SnapshotStateList
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.Player
import androidx.media3.common.Timeline
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import com.google.common.util.concurrent.ListenableFuture
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import java.util.Locale
import java.util.concurrent.ExecutionException

enum class ThemeMode { SYSTEM, LIGHT, DARK }

/** One place holding every color the UI uses, so switching day/night mode
 *  re-themes the whole app instead of just the system chrome. */
private data class AppPalette(
    val background: Color, val panel: Color, val accent: Color, val muted: Color,
    val onBackground: Color, val navBar: Color, val miniPlayerBg: Color,
    val heroStart: Color, val heroEnd: Color, val isDark: Boolean
)

private val DarkPalette = AppPalette(
    background = Color(0xFF070B14), panel = Color(0xFF141C2B), accent = Color(0xFF55E5CE),
    muted = Color(0xFF91A0BA), onBackground = Color(0xFFF4F7FF), navBar = Color(0xFF0D1421),
    miniPlayerBg = Color(0xFF182333), heroStart = Color(0xFF173B48), heroEnd = Color(0xFF25264A),
    isDark = true
)
private val LightPalette = AppPalette(
    background = Color(0xFFF6F8FC), panel = Color(0xFFE7ECF4), accent = Color(0xFF0E9C86),
    muted = Color(0xFF5C6B82), onBackground = Color(0xFF10131C), navBar = Color(0xFFFFFFFF),
    miniPlayerBg = Color(0xFFEAF0F7), heroStart = Color(0xFFBFEAEA), heroEnd = Color(0xFFD9D6F2),
    isDark = false
)
private val LocalPalette = staticCompositionLocalOf { DarkPalette }

// Existing code throughout this file references these five names directly;
// giving them @Composable getters that read the current palette means every
// call site re-themes automatically without needing to be touched.
private val Night: Color @Composable get() = LocalPalette.current.background
private val Panel: Color @Composable get() = LocalPalette.current.panel
private val Teal: Color @Composable get() = LocalPalette.current.accent
private val Muted: Color @Composable get() = LocalPalette.current.muted
private val White: Color @Composable get() = LocalPalette.current.onBackground
private val NavBarBg: Color @Composable get() = LocalPalette.current.navBar
private val MiniPlayerBg: Color @Composable get() = LocalPalette.current.miniPlayerBg
private val HeroStart: Color @Composable get() = LocalPalette.current.heroStart
private val HeroEnd: Color @Composable get() = LocalPalette.current.heroEnd

class MainActivity : ComponentActivity() {
    private val tracks = mutableStateListOf<AudioTrack>()
    private var mediaController by mutableStateOf<MediaController?>(null)
    private var controllerFuture: ListenableFuture<MediaController>? = null
    private val prefs by lazy { getSharedPreferences("aurix_player", MODE_PRIVATE) }
    private var restorePending = true
    private var audioPermissionGranted by mutableStateOf(false)
    // true once the system dialog has been answered at least once with "deny" —
    // lets us tell a "ask again" denial apart from a permanent one.
    private var audioPermissionDeniedOnce by mutableStateOf(false)
    private var themeMode by mutableStateOf(ThemeMode.SYSTEM)

    private fun applyThemeMode(mode: ThemeMode) {
        themeMode = mode
        prefs.edit().putString("theme_mode", mode.name).apply()
    }

    private val audioPermission = registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        audioPermissionGranted = granted
        if (granted) {
            loadTracks()
            requestNotificationPermission()
        } else {
            audioPermissionDeniedOnce = true
        }
    }
    private val notificationPermission = registerForActivityResult(ActivityResultContracts.RequestPermission()) { }

    private fun audioReadPermission() =
        if (Build.VERSION.SDK_INT >= 33) Manifest.permission.READ_MEDIA_AUDIO else Manifest.permission.READ_EXTERNAL_STORAGE

    /** Requests the audio permission, or — if the user already permanently denied it
     *  ("don't ask again") — sends them to this app's system settings screen instead,
     *  since re-launching the system dialog would silently do nothing in that case. */
    private fun requestAudioAccess() {
        val permission = audioReadPermission()
        when {
            ContextCompat.checkSelfPermission(this, permission) == PackageManager.PERMISSION_GRANTED -> {
                audioPermissionGranted = true
                loadTracks()
                requestNotificationPermission()
            }
            audioPermissionDeniedOnce && !ActivityCompat.shouldShowRequestPermissionRationale(this, permission) -> {
                startActivity(
                    Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", packageName, null))
                )
            }
            else -> audioPermission.launch(permission)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        connectController()
        requestAudioAccess()
        themeMode = runCatching { ThemeMode.valueOf(prefs.getString("theme_mode", ThemeMode.SYSTEM.name)!!) }.getOrDefault(ThemeMode.SYSTEM)

        setContent {
            val systemDark = isSystemInDarkTheme()
            val isDark = when (themeMode) { ThemeMode.DARK -> true; ThemeMode.LIGHT -> false; ThemeMode.SYSTEM -> systemDark }
            val palette = if (isDark) DarkPalette else LightPalette
            val colorScheme = if (isDark) {
                darkColorScheme(background = palette.background, surface = palette.panel, primary = palette.accent, onBackground = palette.onBackground, onSurface = palette.onBackground)
            } else {
                lightColorScheme(background = palette.background, surface = palette.panel, primary = palette.accent, onBackground = palette.onBackground, onSurface = palette.onBackground)
            }
            MaterialTheme(colorScheme = colorScheme) {
                CompositionLocalProvider(LocalPalette provides palette) {
                    NexarApp(
                        tracks = tracks,
                        controller = mediaController,
                        favorites = loadFavoritesState(),
                        playlists = loadPlaylistsState(),
                        audioPermissionGranted = audioPermissionGranted,
                        onRequestAudioAccess = { requestAudioAccess() },
                        onSavePlayback = { savePlayback() },
                        onSaveFavorites = { ids -> saveFavorites(ids) },
                        onSavePlaylist = { name, ids -> savePlaylist(name, ids) },
                        onSavePlaylistNames = { names -> savePlaylistNames(names) },
                        onLoadPlaylist = { name -> prefs.getStringSet("playlist_$name", emptySet()).orEmpty().mapNotNull { it.toLongOrNull() }.toSet() },
                        onRescan = { loadTracks() },
                        themeMode = themeMode,
                        onThemeModeChange = { applyThemeMode(it) }
                    )
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        // Catches the case where the user granted the permission from system
        // Settings and is now returning to the app.
        if (!audioPermissionGranted && ContextCompat.checkSelfPermission(this, audioReadPermission()) == PackageManager.PERMISSION_GRANTED) {
            audioPermissionGranted = true
            loadTracks()
            requestNotificationPermission()
        }
    }

    @Composable
    private fun loadFavoritesState(): SnapshotStateList<Long> {
        val state = remember { mutableStateListOf<Long>() }
        LaunchedEffect(Unit) { state.addAll(prefs.getStringSet("favorites", emptySet()).orEmpty().mapNotNull { it.toLongOrNull() }) }
        return state
    }

    @Composable
    private fun loadPlaylistsState(): SnapshotStateList<String> {
        val state = remember { mutableStateListOf<String>() }
        LaunchedEffect(Unit) { state.addAll(prefs.getStringSet("playlist_names", emptySet()).orEmpty().sorted()) }
        return state
    }

    private fun saveFavorites(ids: List<Long>) { prefs.edit().putStringSet("favorites", ids.map(Long::toString).toSet()).apply() }
    private fun savePlaylistNames(names: List<String>) { prefs.edit().putStringSet("playlist_names", names.toSet()).apply() }
    private fun savePlaylist(name: String, ids: Set<Long>) { prefs.edit().putStringSet("playlist_$name", ids.map(Long::toString).toSet()).apply() }

    private fun connectController() {
        val token = SessionToken(this, ComponentName(this, MusicPlaybackService::class.java))
        controllerFuture = MediaController.Builder(this, token).buildAsync().also { future ->
            future.addListener({
                try {
                    mediaController = future.get()
                    restorePlaybackIfReady()
                } catch (_: ExecutionException) {
                    mediaController = null
                } catch (_: InterruptedException) {
                    Thread.currentThread().interrupt()
                }
            }, ContextCompat.getMainExecutor(this))
        }
    }

    private fun requestNotificationPermission() {
        if (Build.VERSION.SDK_INT >= 33 && ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
            notificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    private fun loadTracks() {
        val collection = MediaStore.Audio.Media.EXTERNAL_CONTENT_URI
        val projection = arrayOf(MediaStore.Audio.Media._ID, MediaStore.Audio.Media.TITLE, MediaStore.Audio.Media.ARTIST,
            MediaStore.Audio.Media.ALBUM, MediaStore.Audio.Media.DURATION, MediaStore.Audio.Media.ALBUM_ID,
            MediaStore.Audio.Media.TRACK)
        val found = mutableListOf<AudioTrack>()
        contentResolver.query(collection, projection, "${MediaStore.Audio.Media.IS_MUSIC} != 0", null,
            "${MediaStore.Audio.Media.TITLE} COLLATE NOCASE ASC")?.use { cursor ->
            val idCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media._ID)
            val titleCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.TITLE)
            val artistCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ARTIST)
            val albumCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ALBUM)
            val durationCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.DURATION)
            val albumIdCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ALBUM_ID)
            val trackCol = cursor.getColumnIndex(MediaStore.Audio.Media.TRACK)
            while (cursor.moveToNext()) {
                val id = cursor.getLong(idCol)
                found += AudioTrack(id,
                    cursor.getString(titleCol)?.takeIf(String::isNotBlank) ?: "Unknown title",
                    cursor.getString(artistCol)?.takeIf(String::isNotBlank) ?: "Unknown artist",
                    cursor.getString(albumCol).orEmpty(), cursor.getLong(durationCol),
                    ContentUris.withAppendedId(collection, id), cursor.getLong(albumIdCol),
                    if (trackCol >= 0) cursor.getInt(trackCol) else 0)
            }
        }
        tracks.clear(); tracks.addAll(found)
        restorePlaybackIfReady()
    }

    private fun restorePlaybackIfReady() {
        val c = mediaController ?: return
        if (tracks.isEmpty() || !restorePending) return
        restorePending = false
        val savedId = prefs.getLong("last_track_id", -1L)
        val index = tracks.indexOfFirst { it.id == savedId }
        if (index >= 0) {
            val queue = tracks.map(::toMediaItem)
            c.setMediaItems(queue, index, prefs.getLong("last_position", 0L).coerceAtLeast(0L))
            c.shuffleModeEnabled = prefs.getBoolean("shuffle", false)
            c.repeatMode = prefs.getInt("repeat", Player.REPEAT_MODE_OFF).coerceIn(Player.REPEAT_MODE_OFF, Player.REPEAT_MODE_ALL)
            c.prepare()
        }
    }

    private fun toMediaItem(track: AudioTrack): MediaItem = MediaItem.Builder()
        .setMediaId(track.id.toString()).setUri(track.uri)
        .setMediaMetadata(MediaMetadata.Builder().setTitle(track.title).setArtist(track.artist)
            .setAlbumTitle(track.album).setArtworkUri(track.artworkUri).build()).build()

    private fun savePlayback() {
        val c = mediaController ?: return
        val id = c.currentMediaItem?.mediaId?.toLongOrNull() ?: return
        prefs.edit().putLong("last_track_id", id).putLong("last_position", c.currentPosition.coerceAtLeast(0L))
            .putBoolean("shuffle", c.shuffleModeEnabled).putInt("repeat", c.repeatMode).apply()
    }

    override fun onPause() { savePlayback(); super.onPause() }
    override fun onDestroy() { savePlayback(); controllerFuture?.let { MediaController.releaseFuture(it) }; mediaController = null; super.onDestroy() }
}

@Composable
private fun NexarApp(
    tracks: List<AudioTrack>, controller: MediaController?, favorites: SnapshotStateList<Long>,
    playlists: SnapshotStateList<String>, audioPermissionGranted: Boolean, onRequestAudioAccess: () -> Unit,
    onSavePlayback: () -> Unit, onSaveFavorites: (List<Long>) -> Unit,
    onSavePlaylist: (String, Set<Long>) -> Unit, onSavePlaylistNames: (List<String>) -> Unit,
    onLoadPlaylist: (String) -> Set<Long>, onRescan: () -> Unit,
    themeMode: ThemeMode, onThemeModeChange: (ThemeMode) -> Unit
) {
    var page by remember { mutableStateOf("home") }
    var query by remember { mutableStateOf("") }
    var playing by remember { mutableStateOf(false) }
    var currentTitle by remember { mutableStateOf("") }
    var currentArtist by remember { mutableStateOf("") }
    var currentTrackId by remember { mutableStateOf<Long?>(null) }
    var currentArtwork by remember { mutableStateOf<android.net.Uri?>(null) }
    var currentIndex by remember { mutableIntStateOf(-1) }
    var position by remember { mutableLongStateOf(0L) }
    var duration by remember { mutableLongStateOf(0L) }
    var shuffle by remember { mutableStateOf(false) }
    var repeatMode by remember { mutableIntStateOf(Player.REPEAT_MODE_OFF) }
    var showPlaylistDialog by remember { mutableStateOf(false) }
    var playlistName by remember { mutableStateOf("") }
    val playlistTracks = remember { mutableStateMapOf<String, SnapshotStateList<Long>>() }
    LaunchedEffect(playlists.toList(), tracks.size) { playlists.forEach { name -> if (playlistTracks[name] == null) playlistTracks[name] = mutableStateListOf<Long>().also { it.addAll(onLoadPlaylist(name)) } } }
    var selectedPlaylist by remember { mutableStateOf<String?>(null) }
    var selectedAlbum by remember { mutableStateOf<String?>(null) }
    var selectedArtist by remember { mutableStateOf<String?>(null) }
    val queueItems = remember { mutableStateListOf<MediaItem>() }

    // Sleep timer: purely client-side (same lightweight pattern already used for
    // position polling below). endAt resets the effect, null cancels it.
    var sleepTimerEndAt by remember { mutableStateOf<Long?>(null) }
    var showSleepTimerDialog by remember { mutableStateOf(false) }
    var sleepRemainingMs by remember { mutableLongStateOf(0L) }
    LaunchedEffect(sleepTimerEndAt) {
        val endAt = sleepTimerEndAt ?: return@LaunchedEffect
        while (true) {
            val remaining = endAt - System.currentTimeMillis()
            if (remaining <= 0) {
                controller?.pause()
                sleepTimerEndAt = null
                break
            }
            sleepRemainingMs = remaining
            delay(1000)
        }
    }

    fun toggleFavorite(trackId: Long) {
        if (favorites.contains(trackId)) favorites.remove(trackId) else favorites.add(trackId)
        onSaveFavorites(favorites.toList())
    }
    DisposableEffect(controller) {
        if (controller == null) return@DisposableEffect onDispose { }
        fun syncQueue() {
            queueItems.clear()
            for (i in 0 until controller.mediaItemCount) queueItems.add(controller.getMediaItemAt(i))
        }
        fun sync() {
            playing = controller.isPlaying
            currentTitle = controller.mediaMetadata.title?.toString().orEmpty()
            currentArtist = controller.mediaMetadata.artist?.toString().orEmpty()
            currentTrackId = controller.currentMediaItem?.mediaId?.toLongOrNull()
            currentArtwork = controller.mediaMetadata.artworkUri
            currentIndex = controller.currentMediaItemIndex
            position = controller.currentPosition.coerceAtLeast(0L)
            duration = controller.duration.takeIf { it > 0 } ?: 0L
            shuffle = controller.shuffleModeEnabled
            repeatMode = controller.repeatMode
            syncQueue()
        }
        val listener = object : Player.Listener {
            override fun onIsPlayingChanged(isPlaying: Boolean) = sync()
            override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) = sync()
            override fun onPlaybackStateChanged(playbackState: Int) = sync()
            override fun onShuffleModeEnabledChanged(shuffleModeEnabled: Boolean) = sync()
            override fun onRepeatModeChanged(repeatModeValue: Int) = sync()
            override fun onMediaMetadataChanged(mediaMetadata: MediaMetadata) = sync()
            override fun onTimelineChanged(timeline: Timeline, reason: Int) = sync()
        }
        controller.addListener(listener); sync()
        onDispose { controller.removeListener(listener) }
    }
    LaunchedEffect(controller) {
        while (true) {
            if (controller != null) {
                position = controller.currentPosition.coerceAtLeast(0L)
                duration = controller.duration.takeIf { it > 0 } ?: 0L
            }
            delay(500)
        }
    }

    fun playTrack(queue: List<AudioTrack>, index: Int) {
        val c = controller ?: return
        if (index !in queue.indices) return
        c.setMediaItems(queue.map { track ->
            MediaItem.Builder().setMediaId(track.id.toString()).setUri(track.uri)
                .setMediaMetadata(MediaMetadata.Builder().setTitle(track.title).setArtist(track.artist)
                    .setAlbumTitle(track.album).setArtworkUri(track.artworkUri).build()).build()
        }, index, 0L)
        c.prepare(); c.play(); page = "player"
    }

    Scaffold(containerColor = Night, bottomBar = {
        if (audioPermissionGranted) {
            Column {
                if (currentTrackId != null && page != "player") {
                    MiniPlayer(currentTitle, currentArtist, playing, currentArtwork,
                        onClick = { page = "player" }, onToggle = { if (controller?.isPlaying == true) controller.pause() else controller?.play() },
                        onNext = { controller?.seekToNextMediaItem() })
                }
                NavigationBar(containerColor = NavBarBg, contentColor = Muted) {
                    listOf("home" to "HOME", "library" to "LIBRARY", "favorites" to "SAVED", "player" to "PLAYER").forEach { (key, label) ->
                        NavigationBarItem(selected = page == key, onClick = { page = key },
                            icon = { Icon(when (key) { "home" -> Icons.Default.Home; "library" -> Icons.Default.Search; "favorites" -> Icons.Default.Favorite; else -> Icons.Default.LibraryMusic }, null) },
                            label = { Text(label, fontSize = 9.sp) })
                    }
                }
            }
        }
    }) { padding ->
        Column(Modifier.fillMaxSize().background(Night).padding(padding)) {
            if (!audioPermissionGranted) {
                PermissionScreen(onRequestAudioAccess)
                return@Column
            }
            when (page) {
                "library" -> LibraryScreen(tracks, query, { query = it }, ::playTrack, favorites, ::toggleFavorite, onRescan,
                    onOpenAlbum = { selectedAlbum = it; page = "album" }, onOpenArtist = { selectedArtist = it; page = "artist" })
                "favorites" -> SavedScreen(tracks, favorites, playlists, ::playTrack, ::toggleFavorite,
                    onCreatePlaylist = { showPlaylistDialog = true }, onOpenPlaylist = { selectedPlaylist = it; page = "playlist" })
                "playlist" -> {
                    val name = selectedPlaylist
                    PlaylistScreen(
                        name = name ?: "Playlist",
                        allTracks = tracks,
                        memberIds = if (name == null) emptySet() else playlistTracks[name]?.toSet().orEmpty(),
                        favorites = favorites,
                        onPlay = ::playTrack,
                        onFavorite = ::toggleFavorite,
                        onToggleMember = { track ->
                            val state = playlistTracks[name] ?: mutableStateListOf<Long>().also { if (name != null) playlistTracks[name] = it }
                            if (track.id in state) state.remove(track.id) else state.add(track.id)
                            if (name != null) onSavePlaylist(name, state.toSet())
                        }
                    )
                }
                "album" -> {
                    val albumName = selectedAlbum ?: ""
                    val albumTracks = tracks.filter { it.album == albumName }.sortedWith(compareBy({ it.trackNumber.takeIf { n -> n > 0 } ?: Int.MAX_VALUE }, { it.title }))
                    TrackCollection("ALBUM", albumName.ifBlank { "Unknown album" }, albumTracks, ::playTrack, favorites, ::toggleFavorite)
                }
                "artist" -> {
                    val artistName = selectedArtist ?: ""
                    val artistTracks = tracks.filter { it.artist == artistName }.sortedBy { it.title }
                    TrackCollection("ARTIST", artistName.ifBlank { "Unknown artist" }, artistTracks, ::playTrack, favorites, ::toggleFavorite)
                }
                "settings" -> SettingsScreen(themeMode = themeMode, onThemeModeChange = onThemeModeChange, onBack = { page = "home" })
                "queue" -> QueueScreen(
                    items = queueItems, currentIndex = currentIndex,
                    onJumpTo = { i -> controller?.seekTo(i, 0L); controller?.play() },
                    onMove = { from, to -> controller?.moveMediaItem(from, to) },
                    onRemove = { i -> controller?.removeMediaItem(i) },
                    onBack = { page = "player" }
                )
                "player" -> PlayerScreen(currentTitle, currentArtist, playing, position, duration, shuffle, repeatMode, currentArtwork,
                    queueSize = queueItems.size,
                    sleepActive = sleepTimerEndAt != null, sleepRemainingMs = sleepRemainingMs,
                    onPlayPause = { if (controller?.isPlaying == true) controller.pause() else controller?.play() },
                    onPrevious = { controller?.seekToPreviousMediaItem() }, onNext = { controller?.seekToNextMediaItem() },
                    onShuffle = { controller?.let { it.shuffleModeEnabled = !it.shuffleModeEnabled } },
                    onRepeat = { controller?.let { it.repeatMode = when (it.repeatMode) { Player.REPEAT_MODE_OFF -> Player.REPEAT_MODE_ALL; Player.REPEAT_MODE_ALL -> Player.REPEAT_MODE_ONE; else -> Player.REPEAT_MODE_OFF } } },
                    onSeek = { controller?.seekTo(it) },
                    onOpenQueue = { page = "queue" },
                    onOpenSleepTimer = { showSleepTimerDialog = true }
                )
                else -> HomeScreen(tracks, currentArtwork, ::playTrack, onOpenLibrary = { page = "library" },
                    favoritesCount = favorites.size, onOpenSettings = { page = "settings" }, onThemeModeChange = onThemeModeChange)
            }
        }
    }
    if (showPlaylistDialog) {
        AlertDialog(onDismissRequest = { showPlaylistDialog = false }, title = { Text("New playlist") },
            text = { OutlinedTextField(value = playlistName, onValueChange = { playlistName = it }, label = { Text("Playlist name") }, singleLine = true) },
            confirmButton = { TextButton(onClick = {
                val name = playlistName.trim()
                if (name.isNotEmpty() && name !in playlists) {
                    playlists.add(name); playlistTracks[name] = mutableStateListOf()
                    onSavePlaylistNames(playlists.toList()); selectedPlaylist = name; page = "playlist"
                }
                showPlaylistDialog = false; playlistName = ""
            }) { Text("Create") } }, dismissButton = { TextButton(onClick = { showPlaylistDialog = false }) { Text("Cancel") } })
    }
    if (showSleepTimerDialog) {
        AlertDialog(
            onDismissRequest = { showSleepTimerDialog = false },
            title = { Text("Sleep timer") },
            text = {
                Column {
                    if (sleepTimerEndAt != null) {
                        Text("Pausing in ${formatTime(sleepRemainingMs)}", color = Teal, fontWeight = FontWeight.Bold)
                        Spacer(Modifier.height(10.dp))
                    }
                    listOf(15, 30, 45, 60).forEach { minutes ->
                        TextButton(onClick = {
                            sleepTimerEndAt = System.currentTimeMillis() + minutes * 60_000L
                            showSleepTimerDialog = false
                        }) { Text("$minutes minutes") }
                    }
                    if (sleepTimerEndAt != null) {
                        TextButton(onClick = { sleepTimerEndAt = null; showSleepTimerDialog = false }) { Text("Turn off timer", color = Color(0xFFE57373)) }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { showSleepTimerDialog = false }) { Text("Close") } }
        )
    }
}

@Composable
private fun PermissionScreen(onRequestAudioAccess: () -> Unit) {
    Column(
        Modifier.fillMaxSize().padding(horizontal = 32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        NexarMark(Modifier.size(72.dp))
        Spacer(Modifier.height(24.dp))
        Text("Access to your music is needed", color = White, fontSize = 20.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
        Spacer(Modifier.height(10.dp))
        Text(
            "Nexar Music reads your device's audio files to build your library. " +
                "Grant access to see your songs here.",
            color = Muted, fontSize = 13.sp, textAlign = TextAlign.Center
        )
        Spacer(Modifier.height(24.dp))
        Button(
            onClick = onRequestAudioAccess,
            colors = ButtonDefaults.buttonColors(containerColor = Teal, contentColor = Night)
        ) { Text("GRANT ACCESS") }
    }
}

@Composable
private fun HomeScreen(tracks: List<AudioTrack>, art: android.net.Uri?, onPlay: (List<AudioTrack>, Int) -> Unit,
                       onOpenLibrary: () -> Unit, favoritesCount: Int,
                       onOpenSettings: () -> Unit, onThemeModeChange: (ThemeMode) -> Unit) {
    val isDark = LocalPalette.current.isDark
    val listState = rememberLazyListState()
    // Collapses the hero card into a slim bar once the list has scrolled past a
    // small threshold, and expands it back near the top — driven by the list's
    // own scroll state so it tracks the user's finger instead of a fixed trigger.
    val collapsed by remember {
        derivedStateOf { listState.firstVisibleItemIndex > 0 || listState.firstVisibleItemScrollOffset > 60 }
    }
    Column(Modifier.fillMaxSize().padding(horizontal = 22.dp)) {
        Spacer(Modifier.height(24.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            NexarMark(Modifier.size(40.dp)); Spacer(Modifier.width(10.dp))
            Text("Nexar Music", color = Teal, fontSize = 18.sp, fontWeight = FontWeight.ExtraBold)
            Spacer(Modifier.weight(1f))
            IconButton(onClick = { onThemeModeChange(if (isDark) ThemeMode.LIGHT else ThemeMode.DARK) }) {
                Icon(if (isDark) Icons.Default.LightMode else Icons.Default.DarkMode, contentDescription = "Toggle theme", tint = Muted)
            }
            IconButton(onClick = onOpenSettings) {
                Icon(Icons.Default.Settings, contentDescription = "Settings", tint = Muted)
            }
        }
        Column(Modifier.animateContentSize(animationSpec = tween(260))) {
            if (!collapsed) {
                Spacer(Modifier.height(22.dp))
                Text("Feel every beat.", color = White, fontSize = 30.sp, fontWeight = FontWeight.Bold)
                Text("Your music. Your space.", color = Muted, fontSize = 13.sp)
                Spacer(Modifier.height(22.dp))
                Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp)).background(Brush.linearGradient(listOf(HeroStart, HeroEnd))).padding(18.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("YOUR LOCAL LIBRARY", color = Teal, fontSize = 9.sp, fontWeight = FontWeight.Bold)
                        Text("${tracks.size} songs", color = White, fontSize = 23.sp, fontWeight = FontWeight.Bold)
                        Text("$favoritesCount favorites saved", color = Muted, fontSize = 12.sp)
                        Spacer(Modifier.height(12.dp))
                        Button(onClick = { if (tracks.isNotEmpty()) onPlay(tracks, 0) }, colors = ButtonDefaults.buttonColors(containerColor = Teal, contentColor = Night)) { Text("PLAY ALL") }
                    }
                    AlbumArt(tracks.firstOrNull()?.artworkUri, Modifier.size(92.dp))
                }
                Spacer(Modifier.height(16.dp))
            } else {
                Spacer(Modifier.height(10.dp))
                Row(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp))
                        .background(Brush.linearGradient(listOf(HeroStart, HeroEnd)))
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(Modifier.weight(1f)) {
                        Text("${tracks.size} songs", color = White, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                        Text("$favoritesCount favorites saved", color = Muted, fontSize = 11.sp)
                    }
                    IconButton(onClick = { if (tracks.isNotEmpty()) onPlay(tracks, 0) }) {
                        Icon(Icons.Default.PlayArrow, "Play all", tint = Teal)
                    }
                }
                Spacer(Modifier.height(10.dp))
            }
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text("Recently added", color = White, fontSize = 19.sp, fontWeight = FontWeight.Bold)
            TextButton(onClick = onOpenLibrary) { Text("VIEW ALL", color = Teal) }
        }
        LazyColumn(state = listState, verticalArrangement = Arrangement.spacedBy(2.dp)) {
            items(tracks.take(30), key = { it.id }) { track -> TrackRow(track, false, { onPlay(tracks, tracks.indexOf(track)) }, {}) }
        }
    }
}

private enum class LibraryTab { SONGS, ALBUMS, ARTISTS }

@Composable
private fun LibraryScreen(tracks: List<AudioTrack>, query: String, onQuery: (String) -> Unit, onPlay: (List<AudioTrack>, Int) -> Unit,
                          favorites: List<Long>, onFavorite: (Long) -> Unit, onRescan: () -> Unit,
                          onOpenAlbum: (String) -> Unit, onOpenArtist: (String) -> Unit) {
    var tab by remember { mutableStateOf(LibraryTab.SONGS) }
    val filtered = tracks.filter { it.title.contains(query, true) || it.artist.contains(query, true) || it.album.contains(query, true) }
    Column(Modifier.fillMaxSize().padding(horizontal = 20.dp)) {
        Spacer(Modifier.height(20.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Column { Text("YOUR MUSIC", color = Teal, fontSize = 10.sp, fontWeight = FontWeight.Bold); Text("Find your sound.", color = White, fontSize = 28.sp, fontWeight = FontWeight.Bold) }
            IconButton(onClick = onRescan) { Icon(Icons.Default.Refresh, "Rescan", tint = Teal) }
        }
        OutlinedTextField(value = query, onValueChange = onQuery, modifier = Modifier.fillMaxWidth(), placeholder = { Text("Search songs, artists, albums…", color = Muted) },
            singleLine = true, shape = RoundedCornerShape(16.dp), colors = OutlinedTextFieldDefaults.colors(focusedContainerColor = Panel, unfocusedContainerColor = Panel, focusedBorderColor = Teal, unfocusedBorderColor = Panel, focusedTextColor = White, unfocusedTextColor = White))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(vertical = 10.dp)) {
            listOf(LibraryTab.SONGS to "Songs", LibraryTab.ALBUMS to "Albums", LibraryTab.ARTISTS to "Artists").forEach { (t, label) ->
                FilterChip(selected = tab == t, onClick = { tab = t }, label = { Text(label) })
            }
        }
        if (tab == LibraryTab.SONGS) {
            Text("${filtered.size} songs", color = Muted, fontSize = 12.sp, modifier = Modifier.padding(bottom = 6.dp))
            LazyColumn { items(filtered, key = { it.id }) { track -> TrackRow(track, track.id in favorites, { onPlay(filtered, filtered.indexOf(track)) }, { onFavorite(track.id) }) } }
        } else if (tab == LibraryTab.ALBUMS) {
            val albums = filtered.filter { it.album.isNotBlank() }.groupBy { it.album }
                .map { (name, list) -> Triple(name, list.first().artist, list.firstOrNull { t -> t.artworkUri != null }?.artworkUri ?: list.first().artworkUri) }
                .sortedBy { it.first }
            LazyVerticalGrid(columns = GridCells.Fixed(2), verticalArrangement = Arrangement.spacedBy(14.dp), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                gridItems(albums, key = { it.first }) { (name, artist, art) ->
                    Column(Modifier.clickable { onOpenAlbum(name) }) {
                        AlbumArt(art, Modifier.fillMaxWidth().aspectRatio(1f))
                        Spacer(Modifier.height(6.dp))
                        Text(name, color = White, fontWeight = FontWeight.SemiBold, maxLines = 1, fontSize = 13.sp)
                        Text(artist, color = Muted, fontSize = 11.sp, maxLines = 1)
                    }
                }
            }
        } else {
            val artists = filtered.filter { it.artist.isNotBlank() }.groupBy { it.artist }
                .map { (name, list) -> name to list.size }.sortedBy { it.first }
            LazyColumn {
                items(artists, key = { it.first }) { (name, count) ->
                    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).clickable { onOpenArtist(name) }.padding(vertical = 10.dp, horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.size(48.dp).clip(CircleShape).background(Brush.linearGradient(listOf(Color(0xFF1C6C70), Color(0xFF41336F)))), contentAlignment = Alignment.Center) {
                            Icon(Icons.Default.Person, null, tint = White)
                        }
                        Spacer(Modifier.width(12.dp))
                        Column { Text(name, color = White, fontWeight = FontWeight.SemiBold); Text("$count songs", color = Muted, fontSize = 12.sp) }
                    }
                }
            }
        }
    }
}

@Composable
private fun PlaylistScreen(
    name: String, allTracks: List<AudioTrack>, memberIds: Set<Long>, favorites: List<Long>,
    onPlay: (List<AudioTrack>, Int) -> Unit, onFavorite: (Long) -> Unit, onToggleMember: (AudioTrack) -> Unit
) {
    var addQuery by remember { mutableStateOf("") }
    val memberTracks = allTracks.filter { it.id in memberIds }
    val addCandidates = allTracks.filter {
        it.id !in memberIds && (addQuery.isBlank() || it.title.contains(addQuery, true) || it.artist.contains(addQuery, true))
    }
    Column(Modifier.fillMaxSize().padding(horizontal = 20.dp)) {
        Spacer(Modifier.height(20.dp)); Text("PLAYLIST", color = Teal, fontSize = 10.sp, fontWeight = FontWeight.Bold)
        Text(name, color = White, fontSize = 28.sp, fontWeight = FontWeight.Bold)
        Text("${memberTracks.size} songs in this playlist", color = Muted, fontSize = 12.sp)
        Spacer(Modifier.height(8.dp))
        LazyColumn(Modifier.weight(1f, fill = false)) {
            if (memberTracks.isEmpty()) {
                item { Text("No songs here yet — add some below.", color = Muted, fontSize = 12.sp, modifier = Modifier.padding(vertical = 12.dp)) }
            }
            items(memberTracks, key = { it.id }) { track ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.weight(1f)) { TrackRow(track, track.id in favorites, { onPlay(memberTracks, memberTracks.indexOf(track)) }, { onFavorite(track.id) }) }
                    TextButton(onClick = { onToggleMember(track) }) { Text("REMOVE", color = Muted, fontSize = 10.sp) }
                }
            }
        }
        Spacer(Modifier.height(16.dp))
        Text("ADD SONGS", color = Teal, fontSize = 10.sp, fontWeight = FontWeight.Bold)
        OutlinedTextField(
            value = addQuery, onValueChange = { addQuery = it }, modifier = Modifier.fillMaxWidth(),
            placeholder = { Text("Search your library…", color = Muted) }, singleLine = true, shape = RoundedCornerShape(16.dp),
            colors = OutlinedTextFieldDefaults.colors(focusedContainerColor = Panel, unfocusedContainerColor = Panel, focusedBorderColor = Teal, unfocusedBorderColor = Panel, focusedTextColor = White, unfocusedTextColor = White)
        )
        LazyColumn(Modifier.weight(1f, fill = false)) {
            items(addCandidates, key = { it.id }) { track ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.weight(1f)) { TrackRow(track, track.id in favorites, { onPlay(allTracks, allTracks.indexOf(track)) }, { onFavorite(track.id) }) }
                    TextButton(onClick = { onToggleMember(track) }) { Text("+ ADD", color = Teal, fontSize = 10.sp) }
                }
            }
        }
    }
}

@Composable
private fun SettingsScreen(themeMode: ThemeMode, onThemeModeChange: (ThemeMode) -> Unit, onBack: () -> Unit) {
    Column(Modifier.fillMaxSize().padding(horizontal = 22.dp)) {
        Spacer(Modifier.height(24.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) { Icon(Icons.Default.ArrowBack, contentDescription = "Back", tint = White) }
            Spacer(Modifier.width(6.dp))
            Text("Settings", color = White, fontSize = 20.sp, fontWeight = FontWeight.Bold)
        }
        Spacer(Modifier.height(26.dp))
        Text("APPEARANCE", color = Teal, fontSize = 11.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(6.dp))
        Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(Panel)) {
            val options = listOf(
                Triple(ThemeMode.SYSTEM, "System default", "Follows your device setting"),
                Triple(ThemeMode.LIGHT, "Light", "Always use the light theme"),
                Triple(ThemeMode.DARK, "Dark", "Always use the dark theme")
            )
            options.forEachIndexed { index, (mode, label, desc) ->
                Row(
                    Modifier.fillMaxWidth().clickable { onThemeModeChange(mode) }.padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    RadioButton(
                        selected = themeMode == mode,
                        onClick = { onThemeModeChange(mode) },
                        colors = RadioButtonDefaults.colors(selectedColor = Teal, unselectedColor = Muted)
                    )
                    Spacer(Modifier.width(8.dp))
                    Column(Modifier.weight(1f)) {
                        Text(label, color = White, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                        Text(desc, color = Muted, fontSize = 12.sp)
                    }
                }
                if (index != options.lastIndex) Divider(color = Night, thickness = 1.dp)
            }
        }
        Spacer(Modifier.height(26.dp))
        Text("ABOUT", color = Teal, fontSize = 11.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(6.dp))
        val context = LocalContext.current
        val versionLabel = remember {
            try {
                val info = context.packageManager.getPackageInfo(context.packageName, 0)
                "Version ${info.versionName}"
            } catch (_: Exception) { "Version —" }
        }
        Row(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(Panel).padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(Modifier.weight(1f)) {
                Text("Nexar Music", color = White, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                Text(versionLabel, color = Muted, fontSize = 12.sp)
            }
        }
    }
}

@Composable
private fun QueueScreen(
    items: List<MediaItem>, currentIndex: Int,
    onJumpTo: (Int) -> Unit, onMove: (Int, Int) -> Unit, onRemove: (Int) -> Unit, onBack: () -> Unit
) {
    Column(Modifier.fillMaxSize().padding(horizontal = 20.dp)) {
        Spacer(Modifier.height(20.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) { Icon(Icons.Default.KeyboardArrowDown, "Back to player", tint = White) }
            Column { Text("UP NEXT", color = Teal, fontSize = 10.sp, fontWeight = FontWeight.Bold); Text("Queue", color = White, fontSize = 24.sp, fontWeight = FontWeight.Bold) }
        }
        Text("${items.size} songs queued", color = Muted, fontSize = 12.sp, modifier = Modifier.padding(start = 48.dp))
        Spacer(Modifier.height(8.dp))
        if (items.isEmpty()) {
            Text("Nothing queued yet.", color = Muted, fontSize = 13.sp, modifier = Modifier.padding(16.dp))
        }
        LazyColumn {
            itemsIndexed(items) { index, item ->
                val playingNow = index == currentIndex
                Row(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp))
                        .background(if (playingNow) Panel else Color.Transparent)
                        .clickable { onJumpTo(index) }
                        .padding(vertical = 8.dp, horizontal = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    AlbumArt(item.mediaMetadata.artworkUri, Modifier.size(44.dp))
                    Spacer(Modifier.width(10.dp))
                    Column(Modifier.weight(1f)) {
                        Text(item.mediaMetadata.title?.toString().orEmpty(), color = if (playingNow) Teal else White, fontWeight = FontWeight.SemiBold, maxLines = 1)
                        Text(item.mediaMetadata.artist?.toString().orEmpty(), color = Muted, fontSize = 12.sp, maxLines = 1)
                    }
                    IconButton(onClick = { if (index > 0) onMove(index, index - 1) }, enabled = index > 0) { Icon(Icons.Default.KeyboardArrowUp, "Move up", tint = if (index > 0) White else Muted.copy(alpha = 0.3f)) }
                    IconButton(onClick = { if (index < items.lastIndex) onMove(index, index + 1) }, enabled = index < items.lastIndex) { Icon(Icons.Default.KeyboardArrowDown, "Move down", tint = if (index < items.lastIndex) White else Muted.copy(alpha = 0.3f)) }
                    IconButton(onClick = { onRemove(index) }) { Icon(Icons.Default.Close, "Remove from queue", tint = Muted) }
                }
            }
        }
    }
}

@Composable
private fun SavedScreen(
    tracks: List<AudioTrack>, favorites: List<Long>, playlists: List<String>,
    onPlay: (List<AudioTrack>, Int) -> Unit, onFavorite: (Long) -> Unit,
    onCreatePlaylist: () -> Unit, onOpenPlaylist: (String) -> Unit
) {
    val favoriteTracks = tracks.filter { favorites.contains(it.id) }
    Column(Modifier.fillMaxSize().padding(horizontal = 20.dp)) {
        Spacer(Modifier.height(24.dp))
        Text("SAVED", color = Teal, fontSize = 10.sp, fontWeight = FontWeight.Bold)
        Text("Playlists & favorites", color = White, fontSize = 27.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(18.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text("PLAYLISTS", color = Muted, fontSize = 11.sp, fontWeight = FontWeight.Bold)
            TextButton(onClick = onCreatePlaylist) { Text("+ PLAYLIST", color = Teal) }
        }
        Spacer(Modifier.height(6.dp))
        if (playlists.isEmpty()) {
            Text("Hali playlist yo'q. + PLAYLIST tugmasini bosib yangi yarating.", color = Muted, fontSize = 12.sp)
        } else {
            Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                playlists.forEach { name -> AssistChip(onClick = { onOpenPlaylist(name) }, label = { Text(name) }) }
            }
        }
        Spacer(Modifier.height(22.dp))
        Text("FAVORITES", color = Muted, fontSize = 11.sp, fontWeight = FontWeight.Bold)
        Text("${favoriteTracks.size} songs", color = Muted, fontSize = 12.sp)
        Spacer(Modifier.height(6.dp))
        LazyColumn {
            items(favoriteTracks, key = { it.id }) { track ->
                TrackRow(track, track.id in favorites, { onPlay(favoriteTracks, favoriteTracks.indexOf(track)) }, { onFavorite(track.id) })
            }
        }
    }
}

@Composable
private fun TrackCollection(kicker: String, heading: String, list: List<AudioTrack>, onPlay: (List<AudioTrack>, Int) -> Unit,
                            favorites: List<Long>, onFavorite: (Long) -> Unit) {
    Column(Modifier.fillMaxSize().padding(horizontal = 20.dp)) {
        Spacer(Modifier.height(24.dp)); Text(kicker, color = Teal, fontSize = 10.sp, fontWeight = FontWeight.Bold)
        Text(heading, color = White, fontSize = 28.sp, fontWeight = FontWeight.Bold)
        Text("${list.size} songs", color = Muted, fontSize = 12.sp)
        LazyColumn { items(list, key = { it.id }) { track -> TrackRow(track, track.id in favorites, { onPlay(list, list.indexOf(track)) }, { onFavorite(track.id) }) } }
    }
}

@Composable
private fun TrackRow(track: AudioTrack, favorite: Boolean, onClick: () -> Unit, onFavorite: () -> Unit) {
    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).clickable(onClick = onClick).padding(vertical = 8.dp, horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        AlbumArt(track.artworkUri, Modifier.size(50.dp))
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) { Text(track.title, color = White, fontWeight = FontWeight.SemiBold, maxLines = 1); Text(track.artist, color = Muted, fontSize = 12.sp, maxLines = 1) }
        Text(formatTime(track.duration), color = Muted, fontSize = 11.sp)
        IconButton(onClick = onFavorite) { Icon(if (favorite) Icons.Default.Favorite else Icons.Default.FavoriteBorder, "Favorite", tint = if (favorite) Teal else Muted) }
    }
}

@Composable
private fun MiniPlayer(title: String, artist: String, playing: Boolean, art: android.net.Uri?, onClick: () -> Unit, onToggle: () -> Unit, onNext: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 8.dp)
            .clip(RoundedCornerShape(percent = 50)).background(MiniPlayerBg)
            .clickable(onClick = onClick).padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        AlbumArt(art, Modifier.size(54.dp).clip(CircleShape)); Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) { Text(title.ifBlank { "Nothing playing" }, color = White, fontWeight = FontWeight.SemiBold, maxLines = 1); Text(artist, color = Muted, fontSize = 12.sp, maxLines = 1) }
        IconButton(onClick = onToggle) { Icon(if (playing) Icons.Default.Pause else Icons.Default.PlayArrow, null, tint = Teal, modifier = Modifier.size(28.dp)) }
        IconButton(onClick = onNext) { Icon(Icons.Default.SkipNext, null, tint = White, modifier = Modifier.size(26.dp)) }
    }
}

@Composable
private fun PlayerScreen(title: String, artist: String, playing: Boolean, position: Long, duration: Long, shuffle: Boolean, repeatMode: Int,
                         art: android.net.Uri?, queueSize: Int, sleepActive: Boolean, sleepRemainingMs: Long,
                         onPlayPause: () -> Unit, onPrevious: () -> Unit, onNext: () -> Unit,
                         onShuffle: () -> Unit, onRepeat: () -> Unit, onSeek: (Long) -> Unit,
                         onOpenQueue: () -> Unit, onOpenSleepTimer: () -> Unit) {
    var dragging by remember { mutableStateOf(false) }; var dragPosition by remember { mutableFloatStateOf(0f) }
    Column(Modifier.fillMaxSize().padding(horizontal = 26.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Spacer(Modifier.height(20.dp))
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("NOW PLAYING", color = Teal, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                Text("Your sound, your space", color = White, fontSize = 20.sp, fontWeight = FontWeight.Bold)
            }
            Box {
                IconButton(onClick = onOpenSleepTimer) { Icon(Icons.Default.Bedtime, "Sleep timer", tint = if (sleepActive) Teal else Muted) }
            }
            IconButton(onClick = onOpenQueue) { Icon(Icons.Default.QueueMusic, "Queue ($queueSize)", tint = Muted) }
        }
        if (sleepActive) Text("Sleep in ${formatTime(sleepRemainingMs)}", color = Teal, fontSize = 11.sp)
        Spacer(Modifier.height(16.dp)); AlbumArt(art, Modifier.fillMaxWidth().aspectRatio(1f).clip(RoundedCornerShape(28.dp)))
        Spacer(Modifier.height(22.dp)); Text(title.ifBlank { "Choose a song" }, color = White, fontSize = 22.sp, fontWeight = FontWeight.Bold, maxLines = 1)
        Text(artist.ifBlank { "Your local music library" }, color = Muted, fontSize = 13.sp, maxLines = 1)
        Spacer(Modifier.height(18.dp))
        Slider(value = if (dragging) dragPosition else position.toFloat().coerceIn(0f, duration.toFloat().coerceAtLeast(1f)),
            onValueChange = { dragging = true; dragPosition = it }, onValueChangeFinished = { onSeek(dragPosition.toLong()); dragging = false },
            valueRange = 0f..duration.toFloat().coerceAtLeast(1f), enabled = duration > 0,
            colors = SliderDefaults.colors(thumbColor = Teal, activeTrackColor = Teal, inactiveTrackColor = Panel))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) { Text(formatTime(if (dragging) dragPosition.toLong() else position), color = Muted, fontSize = 11.sp); Text(formatTime(duration), color = Muted, fontSize = 11.sp) }
        Spacer(Modifier.height(8.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly, verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onShuffle) { Icon(Icons.Default.Shuffle, null, tint = if (shuffle) Teal else Muted) }
            IconButton(onClick = onPrevious) { Icon(Icons.Default.SkipPrevious, null, tint = White, modifier = Modifier.size(32.dp)) }
            FilledIconButton(onClick = onPlayPause, modifier = Modifier.size(68.dp), colors = IconButtonDefaults.filledIconButtonColors(containerColor = Teal, contentColor = Night)) { Icon(if (playing) Icons.Default.Pause else Icons.Default.PlayArrow, null, modifier = Modifier.size(38.dp)) }
            IconButton(onClick = onNext) { Icon(Icons.Default.SkipNext, null, tint = White, modifier = Modifier.size(32.dp)) }
            IconButton(onClick = onRepeat) { Icon(Icons.Default.Repeat, null, tint = if (repeatMode == Player.REPEAT_MODE_OFF) Muted else Teal) }
        }
        Text(when (repeatMode) { Player.REPEAT_MODE_ONE -> "Repeat one"; Player.REPEAT_MODE_ALL -> "Repeat all"; else -> "Repeat off" }, color = Muted, fontSize = 10.sp)
    }
}

@Composable
private fun AlbumArt(uri: android.net.Uri?, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val bitmap by produceState<android.graphics.Bitmap?>(initialValue = null, uri, context) {
        value = withContext(Dispatchers.IO) {
            if (uri == null) null else try { uri.let { contextUri ->
                // Album art access is provided by Android's MediaStore content provider.
                context.contentResolver.openInputStream(contextUri)?.use { stream -> BitmapFactory.decodeStream(stream) }
            } } catch (_: Exception) { null }
        }
    }
    Box(modifier.clip(RoundedCornerShape(14.dp)).background(Brush.linearGradient(listOf(Color(0xFF1C6C70), Color(0xFF41336F)))), contentAlignment = Alignment.Center) {
        if (bitmap != null) Image(bitmap!!.asImageBitmap(), contentDescription = "Album cover", modifier = Modifier.fillMaxSize())
        else Text("♫", color = Teal, fontSize = 32.sp, fontWeight = FontWeight.Bold)
    }
}


private fun formatTime(ms: Long): String { val total = (ms.coerceAtLeast(0L) / 1000L).toInt(); return String.format(Locale.getDefault(), "%d:%02d", total / 60, total % 60) }

@Composable
private fun NexarMark(modifier: Modifier = Modifier) {
    Box(modifier.clip(CircleShape).background(Brush.radialGradient(listOf(Color(0xFF214B58), Color(0xFF11192B)))), contentAlignment = Alignment.Center) {
        Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
            listOf(0.35f, 0.65f, 1f, 0.65f, 0.35f).forEach { factor ->
                Box(
                    Modifier
                        .width(6.dp)
                        .fillMaxHeight(factor * 0.6f)
                        .clip(RoundedCornerShape(3.dp))
                        .background(Teal)
                )
            }
        }
    }
}
