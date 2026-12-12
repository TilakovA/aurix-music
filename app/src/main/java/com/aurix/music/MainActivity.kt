package com.aurix.music

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.provider.MediaStore
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.LibraryMusic
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material.icons.filled.Repeat
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import java.util.Locale

private val Night = Color(0xFF060911)
private val Panel = Color(0xFF131826)
private val Teal = Color(0xFF52E0C7)
private val Muted = Color(0xFF8796B5)
private val White = Color(0xFFF2F7FF)

class MainActivity : ComponentActivity() {
    private val tracks = mutableStateListOf<AudioTrack>()
    private var selectedTrack by mutableStateOf<AudioTrack?>(null)
    private var currentPage by mutableStateOf("home")

    private val permissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted -> if (granted) loadTracks() }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        requestAudioPermission()
        setContent {
            MaterialTheme(colorScheme = darkColorScheme(
                background = Night, surface = Panel, primary = Teal,
                onBackground = White, onSurface = White
            )) {
                AurixApp(
                    page = currentPage,
                    tracks = tracks,
                    selected = selectedTrack,
                    onNavigate = { currentPage = it },
                    onPlay = { track ->
                        selectedTrack = track
                        val intent = Intent(this, MusicPlaybackService::class.java).apply {
                            action = MusicPlaybackService.ACTION_PLAY
                            data = track.uri
                            putExtra(MusicPlaybackService.EXTRA_TITLE, track.title)
                            putExtra(MusicPlaybackService.EXTRA_ARTIST, track.artist)
                        }
                        ContextCompat.startForegroundService(this, intent)
                        currentPage = "player"
                    },
                    onControl = { action ->
                        val intent = Intent(this, MusicPlaybackService::class.java).setAction(action)
                        startService(intent)
                    }
                )
            }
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
                    id, cursor.getString(titleCol) ?: "Unknown",
                    cursor.getString(artistCol) ?: "Unknown artist",
                    cursor.getString(albumCol) ?: "",
                    cursor.getLong(durationCol),
                    android.content.ContentUris.withAppendedId(collection, id)
                )
            }
        }
        tracks.clear()
        tracks.addAll(found)
    }
}

@Composable
private fun AurixApp(
    page: String,
    tracks: List<AudioTrack>,
    selected: AudioTrack?,
    onNavigate: (String) -> Unit,
    onPlay: (AudioTrack) -> Unit,
    onControl: (String) -> Unit
) {
    var query by remember { mutableStateOf("") }
    var isPlaying by remember { mutableStateOf(false) }
    Scaffold(
        containerColor = Night,
        bottomBar = {
            NavigationBar(containerColor = Color(0xF20B0F1A), contentColor = Muted) {
                NavigationBarItem(page == "home", { onNavigate("home") },
                    icon = { Icon(Icons.Default.Home, null) }, label = { Text("HOME", fontSize = 9.sp) })
                NavigationBarItem(page == "search", { onNavigate("search") },
                    icon = { Icon(Icons.Default.Search, null) }, label = { Text("SEARCH", fontSize = 9.sp) })
                NavigationBarItem(page == "player", { onNavigate("player") },
                    icon = { Icon(Icons.Default.LibraryMusic, null) }, label = { Text("PLAYER", fontSize = 9.sp) })
            }
        }
    ) { padding ->
        Column(Modifier.fillMaxSize().background(Night).padding(padding)) {
            when (page) {
                "search" -> SearchScreen(tracks, query, { query = it }, onPlay)
                "player" -> PlayerScreen(selected, isPlaying,
                    { isPlaying = !isPlaying; onControl(MusicPlaybackService.ACTION_TOGGLE) },
                    { onControl(MusicPlaybackService.ACTION_PREVIOUS) },
                    { onControl(MusicPlaybackService.ACTION_NEXT) },
                    { onControl(MusicPlaybackService.ACTION_SHUFFLE) },
                    { onControl(MusicPlaybackService.ACTION_REPEAT) })
                else -> HomeScreen(tracks, onPlay)
            }
        }
    }
}

@Composable
private fun HomeScreen(tracks: List<AudioTrack>, onPlay: (AudioTrack) -> Unit) {
    Column(Modifier.fillMaxSize().padding(horizontal = 22.dp)) {
        Spacer(Modifier.height(24.dp))
        Text("AURIX", color = Teal, fontSize = 12.sp, fontWeight = FontWeight.Bold)
        Text("Feel every beat.", color = White, fontSize = 29.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(22.dp))
        Box(Modifier.fillMaxWidth().height(190.dp).clip(RoundedCornerShape(24.dp))
            .background(Brush.linearGradient(listOf(Color(0xFF1F2645), Color(0xFF123D48), Color(0xFF28204A))))
            .padding(20.dp)) {
            OrbArtwork(Modifier.align(Alignment.CenterEnd).size(150.dp))
            Column(Modifier.align(Alignment.CenterStart)) {
                Text("MADE FOR YOUR MOMENT", color = Teal, fontSize = 9.sp, fontWeight = FontWeight.Bold)
                Text("Deep Focus", color = White, fontSize = 28.sp, fontWeight = FontWeight.Bold)
                Text("A calmer space to think", color = Color(0xFFC7D1E8), fontSize = 12.sp)
                Spacer(Modifier.height(16.dp))
                Button(onClick = { tracks.firstOrNull()?.let(onPlay) },
                    colors = ButtonDefaults.buttonColors(containerColor = Teal, contentColor = Night),
                    contentPadding = PaddingValues(horizontal = 18.dp, vertical = 8.dp)) {
                    Text("▶  PLAY MIX", fontSize = 10.sp, fontWeight = FontWeight.Bold)
                }
            }
        }
        Spacer(Modifier.height(24.dp))
        Text("Jump back in", color = White, fontSize = 19.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(12.dp))
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            listOf("After Hours", "Neon Dreams", "Soft Motion").forEachIndexed { index, name ->
                Column(Modifier.width(120.dp).clip(RoundedCornerShape(16.dp))
                    .background(Panel).clickable { tracks.getOrNull(index)?.let(onPlay) }.padding(10.dp)) {
                    OrbArtwork(Modifier.fillMaxWidth().height(82.dp), index)
                    Spacer(Modifier.height(8.dp))
                    Text(name, color = White, fontSize = 10.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
                }
            }
        }
        Spacer(Modifier.height(22.dp))
        Text("Made for you", color = White, fontSize = 19.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(10.dp))
        listOf("Night Drive", "Daily Flow").forEach { name ->
            Row(Modifier.fillMaxWidth().padding(vertical = 5.dp).clip(RoundedCornerShape(15.dp))
                .background(Panel).clickable { tracks.firstOrNull()?.let(onPlay) }.padding(12.dp),
                verticalAlignment = Alignment.CenterVertically) {
                OrbArtwork(Modifier.size(52.dp))
                Spacer(Modifier.width(14.dp))
                Column {
                    Text(name, color = White, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                    Text("${tracks.size} tracks  ·  Local library", color = Muted, fontSize = 10.sp)
                }
            }
        }
    }
}

@Composable
private fun SearchScreen(
    tracks: List<AudioTrack>, query: String, onQuery: (String) -> Unit, onPlay: (AudioTrack) -> Unit
) {
    Column(Modifier.fillMaxSize().padding(horizontal = 22.dp)) {
        Spacer(Modifier.height(24.dp))
        Text("DISCOVER SOMETHING NEW", color = Teal, fontSize = 9.sp, fontWeight = FontWeight.Bold)
        Text("Find your sound.", color = White, fontSize = 29.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(18.dp))
        OutlinedTextField(
            value = query, onValueChange = onQuery, modifier = Modifier.fillMaxWidth(),
            placeholder = { Text("Artists, songs, albums…", color = Muted) },
            leadingIcon = { Icon(Icons.Default.Search, null, tint = Muted) },
            singleLine = true, shape = RoundedCornerShape(18.dp),
            colors = OutlinedTextFieldDefaults.colors(
                focusedContainerColor = Panel, unfocusedContainerColor = Panel,
                focusedBorderColor = Teal, unfocusedBorderColor = Panel,
                focusedTextColor = White, unfocusedTextColor = White
            )
        )
        Spacer(Modifier.height(22.dp))
        Text("Browse by mood", color = White, fontSize = 19.sp, fontWeight = FontWeight.Bold)
        val moods = listOf("Chill", "Electronic", "Focus", "Energy", "Ambient", "Indie")
        moods.chunked(2).forEachIndexed { rowIndex, pair ->
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.padding(top = 10.dp)) {
                pair.forEachIndexed { col, mood ->
                    Box(Modifier.weight(1f).height(78.dp).clip(RoundedCornerShape(18.dp))
                        .background(listOf(Teal, Color(0xFF7A59E8), Color(0xFF478CE8), Color(0xFFF066AB))[((rowIndex*2+col)%4)])
                        .clickable { tracks.firstOrNull()?.let(onPlay) }.padding(14.dp), contentAlignment = Alignment.CenterStart) {
                        Text(mood, color = White, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
        Spacer(Modifier.height(20.dp))
        Text("Your music", color = White, fontSize = 19.sp, fontWeight = FontWeight.Bold)
        val filtered = tracks.filter {
            it.title.contains(query, true) || it.artist.contains(query, true) || it.album.contains(query, true)
        }
        if (filtered.isEmpty()) Text("No tracks found. Allow audio access or add music to your phone.",
            color = Muted, modifier = Modifier.padding(top = 16.dp))
        else LazyColumn {
            items(filtered, key = { it.id }) { track ->
                Row(Modifier.fillMaxWidth().clickable { onPlay(track) }.padding(vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically) {
                    OrbArtwork(Modifier.size(48.dp))
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text(track.title, color = White, fontWeight = FontWeight.SemiBold, maxLines = 1)
                        Text(track.artist, color = Muted, fontSize = 12.sp, maxLines = 1)
                    }
                    Text("▶", color = Teal)
                }
            }
        }
    }
}

@Composable
private fun PlayerScreen(
    track: AudioTrack?, playing: Boolean, onToggle: () -> Unit,
    onPrevious: () -> Unit, onNext: () -> Unit, onShuffle: () -> Unit, onRepeat: () -> Unit
) {
    Column(Modifier.fillMaxSize().padding(horizontal = 26.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Spacer(Modifier.height(30.dp))
        Text("NOW PLAYING", color = Muted, fontSize = 10.sp, fontWeight = FontWeight.Bold)
        Text("Your sound, your space", color = White, fontSize = 19.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(24.dp))
        OrbArtwork(Modifier.fillMaxWidth().aspectRatio(1f).padding(12.dp), 2)
        Spacer(Modifier.height(18.dp))
        Text(track?.title ?: "Choose a song", color = White, fontSize = 25.sp, fontWeight = FontWeight.Bold)
        Text(track?.artist ?: "Your local music library", color = Muted, fontSize = 12.sp)
        Spacer(Modifier.height(26.dp))
        LinearProgressIndicator(progress = { 0f }, modifier = Modifier.fillMaxWidth(),
            color = Teal, trackColor = Color(0xFF333B4F))
        Spacer(Modifier.height(24.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onShuffle) { Icon(Icons.Default.Shuffle, null, tint = Teal) }
            IconButton(onClick = onPrevious) { Icon(Icons.Default.SkipPrevious, null, tint = White) }
            FilledIconButton(onClick = onToggle, modifier = Modifier.size(68.dp),
                colors = IconButtonDefaults.filledIconButtonColors(containerColor = Teal, contentColor = Night)) {
                Icon(if (playing) Icons.Default.Pause else Icons.Default.PlayArrow, null, modifier = Modifier.size(38.dp))
            }
            IconButton(onClick = onNext) { Icon(Icons.Default.SkipNext, null, tint = White) }
            IconButton(onClick = onRepeat) { Icon(Icons.Default.Repeat, null, tint = Muted) }
        }
        Spacer(Modifier.height(26.dp))
        Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(17.dp)).background(Panel).padding(16.dp),
            verticalAlignment = Alignment.CenterVertically) {
            Text("♫", color = Teal, fontSize = 22.sp)
            Spacer(Modifier.width(14.dp))
            Column {
                Text("PLAYING ON", color = Muted, fontSize = 8.sp, fontWeight = FontWeight.Bold)
                Text("This phone  ·  High quality", color = White, fontSize = 11.sp)
            }
        }
    }
}

@Composable
private fun OrbArtwork(modifier: Modifier = Modifier, variant: Int = 0) {
    val colors = when (variant % 3) {
        1 -> listOf(Color(0xFF9B5DE5), Color(0xFF52E0C7), Color(0xFF17233D))
        2 -> listOf(Color(0xFF478CE8), Color(0xFF7A59E8), Color(0xFF10182A))
        else -> listOf(Color(0xFF52E0C7), Color(0xFF7A59E8), Color(0xFF10182A))
    }
    Canvas(modifier) {
        val c = Offset(size.width / 2f, size.height / 2f)
        val radius = size.minDimension * .36f
        drawCircle(Brush.radialGradient(listOf(colors[0].copy(alpha=.55f), Color.Transparent), c, radius*2.2f), radius*2.2f, c)
        for (i in 0..3) {
            drawCircle(colors[i % colors.size].copy(alpha=.25f + i*.08f), radius + i*size.minDimension*.075f, c,
                style = androidx.compose.ui.graphics.drawscope.Stroke(width = size.minDimension*.008f))
        }
        drawCircle(Brush.radialGradient(listOf(Color(0xFFE5FFFF), colors[0], colors[1], colors[2]), c, radius), radius*.55f, c)
        drawCircle(Color.White.copy(alpha=.55f), radius*.10f, Offset(c.x-radius*.22f, c.y-radius*.25f))
        drawCircle(colors[0], radius*.07f, Offset(c.x+radius*1.15f, c.y-radius*.75f))
    }
}
