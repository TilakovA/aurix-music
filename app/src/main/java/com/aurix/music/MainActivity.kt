package com.aurix.music

import android.Manifest
import android.content.ComponentName
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.provider.MediaStore
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.LibraryMusic
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Repeat
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import com.google.common.util.concurrent.ListenableFuture
import kotlinx.coroutines.delay
import java.util.Locale
import java.util.concurrent.ExecutionException

private val Night = Color(0xFF070B14)
private val Panel = Color(0xFF141C2B)
private val Teal = Color(0xFF55E5CE)
private val Muted = Color(0xFF91A0BA)
private val White = Color(0xFFF4F7FF)

class MainActivity : ComponentActivity() {
    private val tracks = mutableStateListOf<AudioTrack>()
    private var mediaController by mutableStateOf<MediaController?>(null)
    private var controllerFuture: ListenableFuture<MediaController>? = null

    private val permissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted -> if (granted) loadTracks() }

    private val notificationPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        connectController()
        requestAudioPermission()
        if (Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
        setContent {
            MaterialTheme(colorScheme = darkColorScheme(
                background = Night, surface = Panel, primary = Teal,
                onBackground = White, onSurface = White
            )) {
                AurixApp(tracks = tracks, controller = mediaController)
            }
        }
    }

    private fun connectController() {
        val token = SessionToken(this, ComponentName(this, MusicPlaybackService::class.java))
        controllerFuture = MediaController.Builder(this, token).buildAsync().also { future ->
            future.addListener({
                try {
                    mediaController = future.get()
                } catch (_: ExecutionException) {
                    mediaController = null
                } catch (_: InterruptedException) {
                    Thread.currentThread().interrupt()
                }
            }, ContextCompat.getMainExecutor(this))
        }
    }

    private fun requestAudioPermission() {
        val permission = if (Build.VERSION.SDK_INT >= 33)
            Manifest.permission.READ_MEDIA_AUDIO else Manifest.permission.READ_EXTERNAL_STORAGE
        if (ContextCompat.checkSelfPermission(this, permission) == PackageManager.PERMISSION_GRANTED) {
            loadTracks()
        } else permissionLauncher.launch(permission)
    }

    private fun loadTracks() {
        val collection = MediaStore.Audio.Media.EXTERNAL_CONTENT_URI
        val projection = arrayOf(
            MediaStore.Audio.Media._ID, MediaStore.Audio.Media.TITLE,
            MediaStore.Audio.Media.ARTIST, MediaStore.Audio.Media.ALBUM,
            MediaStore.Audio.Media.DURATION
        )
        val selection = "${MediaStore.Audio.Media.IS_MUSIC} != 0"
        val found = mutableListOf<AudioTrack>()
        contentResolver.query(collection, projection, selection, null,
            "${MediaStore.Audio.Media.TITLE} COLLATE NOCASE ASC")?.use { cursor ->
            val idCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media._ID)
            val titleCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.TITLE)
            val artistCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ARTIST)
            val albumCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ALBUM)
            val durationCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.DURATION)
            while (cursor.moveToNext()) {
                val id = cursor.getLong(idCol)
                found += AudioTrack(
                    id,
                    cursor.getString(titleCol)?.takeIf { it.isNotBlank() } ?: "Unknown title",
                    cursor.getString(artistCol)?.takeIf { it.isNotBlank() } ?: "Unknown artist",
                    cursor.getString(albumCol) ?: "",
                    cursor.getLong(durationCol),
                    android.content.ContentUris.withAppendedId(collection, id)
                )
            }
        }
        tracks.clear()
        tracks.addAll(found)
    }

    override fun onDestroy() {
        controllerFuture?.let { MediaController.releaseFuture(it) }
        mediaController = null
        super.onDestroy()
    }
}

@Composable
private fun AurixApp(tracks: List<AudioTrack>, controller: MediaController?) {
    var page by remember { mutableStateOf("home") }
    var query by remember { mutableStateOf("") }
    var playing by remember { mutableStateOf(false) }
    var currentTitle by remember { mutableStateOf("") }
    var currentArtist by remember { mutableStateOf("") }
    var position by remember { mutableLongStateOf(0L) }
    var duration by remember { mutableLongStateOf(0L) }
    var shuffle by remember { mutableStateOf(false) }
    var repeatMode by remember { mutableIntStateOf(Player.REPEAT_MODE_OFF) }
    var currentIndex by remember { mutableIntStateOf(-1) }

    DisposableEffect(controller) {
        if (controller == null) return@DisposableEffect onDispose { }
        fun sync() {
            playing = controller.isPlaying
            currentTitle = controller.mediaMetadata.title?.toString().orEmpty()
            currentArtist = controller.mediaMetadata.artist?.toString().orEmpty()
            position = controller.currentPosition.coerceAtLeast(0L)
            duration = controller.duration.takeIf { it > 0 } ?: 0L
            shuffle = controller.shuffleModeEnabled
            repeatMode = controller.repeatMode
            currentIndex = controller.currentMediaItemIndex
        }
        val listener = object : Player.Listener {
            override fun onIsPlayingChanged(isPlaying: Boolean) = sync()
            override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) = sync()
            override fun onPlaybackStateChanged(playbackState: Int) = sync()
            override fun onShuffleModeEnabledChanged(shuffleModeEnabled: Boolean) = sync()
            override fun onRepeatModeChanged(repeatModeValue: Int) = sync()
            override fun onMediaMetadataChanged(mediaMetadata: MediaMetadata) = sync()
        }
        controller.addListener(listener)
        sync()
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

    fun playTrack(index: Int) {
        val c = controller ?: return
        if (tracks.isEmpty() || index !in tracks.indices) return
        val queue = tracks.map { track ->
            MediaItem.Builder()
                .setMediaId(track.id.toString())
                .setUri(track.uri)
                .setMediaMetadata(MediaMetadata.Builder()
                    .setTitle(track.title)
                    .setArtist(track.artist)
                    .setAlbumTitle(track.album)
                    .build())
                .build()
        }
        c.setMediaItems(queue, index, 0L)
        c.prepare()
        c.play()
        page = "player"
    }

    Scaffold(
        containerColor = Night,
        bottomBar = {
            NavigationBar(containerColor = Color(0xFF0D1421), contentColor = Muted) {
                NavigationBarItem(selected = page == "home", onClick = { page = "home" },
                    icon = { Icon(Icons.Default.Home, null) }, label = { Text("HOME", fontSize = 9.sp) })
                NavigationBarItem(selected = page == "search", onClick = { page = "search" },
                    icon = { Icon(Icons.Default.Search, null) }, label = { Text("LIBRARY", fontSize = 9.sp) })
                NavigationBarItem(selected = page == "player", onClick = { page = "player" },
                    icon = { Icon(Icons.Default.LibraryMusic, null) }, label = { Text("PLAYER", fontSize = 9.sp) })
            }
        }
    ) { padding ->
        Column(Modifier.fillMaxSize().background(Night).padding(padding)) {
            when (page) {
                "search" -> LibraryScreen(tracks, query, { query = it }, ::playTrack)
                "player" -> PlayerScreen(
                    title = currentTitle, artist = currentArtist, playing = playing,
                    position = position, duration = duration, shuffle = shuffle, repeatMode = repeatMode,
                    onPlayPause = { controller?.let { if (it.isPlaying) it.pause() else it.play() } },
                    onPrevious = { controller?.seekToPreviousMediaItem() },
                    onNext = { controller?.seekToNextMediaItem() },
                    onShuffle = { controller?.let { it.shuffleModeEnabled = !it.shuffleModeEnabled } },
                    onRepeat = { controller?.let { it.repeatMode = when (it.repeatMode) {
                        Player.REPEAT_MODE_OFF -> Player.REPEAT_MODE_ALL
                        Player.REPEAT_MODE_ALL -> Player.REPEAT_MODE_ONE
                        else -> Player.REPEAT_MODE_OFF
                    } } },
                    onSeek = { controller?.seekTo(it) }
                )
                else -> HomeScreen(tracks, currentTitle, playing, { playTrack(it) }, {
                    if (controller?.isPlaying == true) controller.pause() else controller?.play()
                })
            }
        }
    }
}

@Composable
private fun HomeScreen(
    tracks: List<AudioTrack>, currentTitle: String, playing: Boolean,
    onPlay: (Int) -> Unit, onToggle: () -> Unit
) {
    Column(Modifier.fillMaxSize().padding(horizontal = 22.dp)) {
        Spacer(Modifier.height(26.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            AurixMark(Modifier.size(38.dp))
            Spacer(Modifier.width(10.dp))
            Text("AURIX MUSIC", color = Teal, fontSize = 17.sp, fontWeight = FontWeight.ExtraBold)
        }
        Spacer(Modifier.height(18.dp))
        Text("Feel every beat.", color = White, fontSize = 30.sp, fontWeight = FontWeight.Bold)
        Text("Your music. Your space.", color = Muted, fontSize = 13.sp)
        Spacer(Modifier.height(22.dp))
        Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp))
            .background(Brush.linearGradient(listOf(Color(0xFF173B48), Color(0xFF25264A))))
            .padding(20.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("YOUR LOCAL LIBRARY", color = Teal, fontSize = 9.sp, fontWeight = FontWeight.Bold)
                Text("Ready when you are", color = White, fontSize = 21.sp, fontWeight = FontWeight.Bold)
                Text("${tracks.size} songs on this device", color = Muted, fontSize = 12.sp)
                Spacer(Modifier.height(12.dp))
                Button(onClick = { if (tracks.isNotEmpty()) onPlay(0) },
                    colors = ButtonDefaults.buttonColors(containerColor = Teal, contentColor = Night)) {
                    Text("PLAY ALL")
                }
            }
            AurixMark(Modifier.size(92.dp))
        }
        Spacer(Modifier.height(22.dp))
        Text("All songs", color = White, fontSize = 20.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(8.dp))
        if (tracks.isEmpty()) {
            Text("No music found. Add audio files to your phone and grant music access.",
                color = Muted, modifier = Modifier.padding(top = 12.dp))
        } else {
            LazyColumn(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                items(tracks, key = { it.id }) { track ->
                    TrackRow(track, onClick = { onPlay(tracks.indexOf(track)) })
                }
            }
        }
    }
}

@Composable
private fun LibraryScreen(tracks: List<AudioTrack>, query: String, onQuery: (String) -> Unit, onPlay: (Int) -> Unit) {
    Column(Modifier.fillMaxSize().padding(horizontal = 20.dp)) {
        Spacer(Modifier.height(24.dp))
        Text("YOUR MUSIC", color = Teal, fontSize = 10.sp, fontWeight = FontWeight.Bold)
        Text("Find your sound.", color = White, fontSize = 29.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(16.dp))
        OutlinedTextField(value = query, onValueChange = onQuery, modifier = Modifier.fillMaxWidth(),
            placeholder = { Text("Search songs, artists, albums…", color = Muted) },
            singleLine = true, shape = RoundedCornerShape(16.dp),
            colors = OutlinedTextFieldDefaults.colors(
                focusedContainerColor = Panel, unfocusedContainerColor = Panel,
                focusedBorderColor = Teal, unfocusedBorderColor = Panel,
                focusedTextColor = White, unfocusedTextColor = White
            ))
        Spacer(Modifier.height(12.dp))
        val filtered = tracks.filter {
            it.title.contains(query, true) || it.artist.contains(query, true) || it.album.contains(query, true)
        }
        Text("${filtered.size} songs", color = Muted, fontSize = 12.sp)
        LazyColumn { items(filtered, key = { it.id }) { track ->
            TrackRow(track, onClick = { onPlay(tracks.indexOf(track)) })
        } }
    }
}

@Composable
private fun TrackRow(track: AudioTrack, onClick: () -> Unit) {
    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).clickable(onClick = onClick)
        .padding(vertical = 10.dp, horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(48.dp).clip(RoundedCornerShape(12.dp)).background(
            Brush.linearGradient(listOf(Color(0xFF1C6C70), Color(0xFF41336F)))), contentAlignment = Alignment.Center) {
            Text("♫", color = Teal, fontSize = 24.sp)
        }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(track.title, color = White, fontWeight = FontWeight.SemiBold, maxLines = 1)
            Text(track.artist, color = Muted, fontSize = 12.sp, maxLines = 1)
        }
        Text(formatTime(track.duration), color = Muted, fontSize = 11.sp)
    }
}

@Composable
private fun PlayerScreen(
    title: String, artist: String, playing: Boolean, position: Long, duration: Long,
    shuffle: Boolean, repeatMode: Int,
    onPlayPause: () -> Unit, onPrevious: () -> Unit, onNext: () -> Unit,
    onShuffle: () -> Unit, onRepeat: () -> Unit, onSeek: (Long) -> Unit
) {
    var dragging by remember { mutableStateOf(false) }
    var dragPosition by remember { mutableFloatStateOf(0f) }
    Column(Modifier.fillMaxSize().padding(horizontal = 26.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Spacer(Modifier.height(28.dp))
        Text("NOW PLAYING", color = Teal, fontSize = 10.sp, fontWeight = FontWeight.Bold)
        Text("Your sound, your space", color = White, fontSize = 20.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(28.dp))
        Box(Modifier.fillMaxWidth().aspectRatio(1f).clip(RoundedCornerShape(30.dp))
            .background(Brush.radialGradient(listOf(Color(0xFF215E68), Color(0xFF28264E), Night))),
            contentAlignment = Alignment.Center) { AurixMark(Modifier.fillMaxSize(.58f)) }
        Spacer(Modifier.height(26.dp))
        Text(title.ifBlank { "Choose a song" }, color = White, fontSize = 23.sp,
            fontWeight = FontWeight.Bold, maxLines = 1)
        Text(artist.ifBlank { "Your local music library" }, color = Muted, fontSize = 13.sp, maxLines = 1)
        Spacer(Modifier.height(22.dp))
        Slider(value = if (dragging) dragPosition else position.toFloat().coerceAtMost(duration.toFloat().coerceAtLeast(0f)),
            onValueChange = { dragging = true; dragPosition = it },
            onValueChangeFinished = { onSeek(dragPosition.toLong()); dragging = false },
            valueRange = 0f..duration.toFloat().coerceAtLeast(1f), enabled = duration > 0,
            colors = SliderDefaults.colors(thumbColor = Teal, activeTrackColor = Teal, inactiveTrackColor = Panel))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(formatTime(if (dragging) dragPosition.toLong() else position), color = Muted, fontSize = 11.sp)
            Text(formatTime(duration), color = Muted, fontSize = 11.sp)
        }
        Spacer(Modifier.height(12.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly, verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onShuffle) { Icon(Icons.Default.Shuffle, null, tint = if (shuffle) Teal else Muted) }
            IconButton(onClick = onPrevious) { Icon(Icons.Default.SkipPrevious, null, tint = White, modifier = Modifier.size(32.dp)) }
            FilledIconButton(onClick = onPlayPause, modifier = Modifier.size(70.dp),
                colors = IconButtonDefaults.filledIconButtonColors(containerColor = Teal, contentColor = Night)) {
                Icon(if (playing) Icons.Default.Pause else Icons.Default.PlayArrow, null, modifier = Modifier.size(40.dp))
            }
            IconButton(onClick = onNext) { Icon(Icons.Default.SkipNext, null, tint = White, modifier = Modifier.size(32.dp)) }
            IconButton(onClick = onRepeat) { Icon(Icons.Default.Repeat, null,
                tint = if (repeatMode == Player.REPEAT_MODE_OFF) Muted else Teal) }
        }
        Text(when (repeatMode) { Player.REPEAT_MODE_ONE -> "Repeat one"; Player.REPEAT_MODE_ALL -> "Repeat all"; else -> "Repeat off" },
            color = Muted, fontSize = 10.sp)
    }
}

@Composable
private fun AurixMark(modifier: Modifier = Modifier) {
    Box(modifier.clip(CircleShape).background(Brush.radialGradient(listOf(Color(0xFF214B58), Color(0xFF11192B)))),
        contentAlignment = Alignment.Center) {
        Text("A", color = Teal, fontSize = 64.sp, fontWeight = FontWeight.Black)
        Row(Modifier.align(Alignment.BottomCenter).padding(bottom = 12.dp), horizontalArrangement = Arrangement.spacedBy(3.dp),
            verticalAlignment = Alignment.CenterVertically) {
            listOf(9, 17, 25, 17, 9).forEach { h ->
                Box(Modifier.width(3.dp).height(h.dp).clip(CircleShape).background(White.copy(alpha = .8f)))
            }
        }
    }
}

private fun formatTime(ms: Long): String {
    val total = (ms.coerceAtLeast(0L) / 1000L).toInt()
    return String.format(Locale.getDefault(), "%d:%02d", total / 60, total % 60)
}
