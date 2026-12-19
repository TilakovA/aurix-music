package com.aurix.music

import android.Manifest
import android.content.ComponentName
import android.content.ContentUris
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.database.ContentObserver
import android.os.Handler
import android.os.Looper
import android.graphics.BitmapFactory
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.MediaStore
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.app.ActivityCompat
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.grid.items as gridItems
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowForward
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
import androidx.compose.material.icons.automirrored.filled.QueueMusic
import androidx.compose.material.icons.filled.Repeat
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.WbSunny
import androidx.compose.material.icons.filled.NightlightRound
import androidx.compose.material.icons.filled.RepeatOne
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Vibration
import androidx.compose.material.icons.automirrored.filled.PlaylistAdd
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.snapshots.SnapshotStateList
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.Player
import androidx.media3.common.Timeline
import androidx.media3.common.util.UnstableApi
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import com.google.common.util.concurrent.ListenableFuture
import kotlin.math.roundToInt
import kotlin.math.sqrt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Locale
import java.util.concurrent.ExecutionException

enum class ThemeMode { SYSTEM, LIGHT, DARK }

/** One place holding every color the UI uses, so switching day/night mode
 *  re-themes the whole app instead of just the system chrome. */
private data class AppPalette(
    val background: Color, val panel: Color, val accent: Color, val accent2: Color, val muted: Color,
    val onBackground: Color, val navBar: Color, val miniPlayerBg: Color,
    val heroStart: Color, val heroEnd: Color, val isDark: Boolean
)

// Blue/purple, matching the app logo's gradient "pick" mark (NexarMark) -
// `accent` is the logo's blue lobe, `accent2` its purple lobe, used together
// wherever the UI wants a brand gradient (the hero card, the splash screen).
private val DarkPalette = AppPalette(
    background = Color(0xFF070B14), panel = Color(0xFF141C2B), accent = Color(0xFF4FACFE), accent2 = Color(0xFF9B6BFF),
    muted = Color(0xFF91A0BA), onBackground = Color(0xFFF4F7FF), navBar = Color(0xFF0D1421),
    miniPlayerBg = Color(0xFF182333), heroStart = Color(0xFF163A66), heroEnd = Color(0xFF2E1F5E),
    isDark = true
)
private val LightPalette = AppPalette(
    background = Color(0xFFF6F8FC), panel = Color(0xFFE7ECF4), accent = Color(0xFF2F6FED), accent2 = Color(0xFF8B5CF6),
    muted = Color(0xFF5C6B82), onBackground = Color(0xFF10131C), navBar = Color(0xFFFFFFFF),
    miniPlayerBg = Color(0xFFEAF0F7), heroStart = Color(0xFFCFE2FF), heroEnd = Color(0xFFE2D9F9),
    isDark = false
)
private val LocalPalette = staticCompositionLocalOf { DarkPalette }

// Existing code throughout this file references these five names directly;
// giving them @Composable getters that read the current palette means every
// call site re-themes automatically without needing to be touched.
private val Night: Color @Composable get() = LocalPalette.current.background
private val Panel: Color @Composable get() = LocalPalette.current.panel
private val Teal: Color @Composable get() = LocalPalette.current.accent
private val Accent2: Color @Composable get() = LocalPalette.current.accent2
private val Muted: Color @Composable get() = LocalPalette.current.muted
private val White: Color @Composable get() = LocalPalette.current.onBackground
private val NavBarBg: Color @Composable get() = LocalPalette.current.navBar
private val MiniPlayerBg: Color @Composable get() = LocalPalette.current.miniPlayerBg
private val HeroStart: Color @Composable get() = LocalPalette.current.heroStart
private val HeroEnd: Color @Composable get() = LocalPalette.current.heroEnd

enum class AppLanguage { SYSTEM, EN, UZ }

/** Every static label the UI shows, so switching language re-labels the
 *  whole app the same way switching theme re-colors it (see AppPalette). */
private data class Strings(
    val navHome: String, val navLibrary: String, val navSaved: String, val navPlayer: String,
    val feelEveryBeat: String, val yourMusicYourSpace: String, val yourLocalLibrary: String,
    val songsSuffix: String, val favoritesSavedSuffix: String, val playAll: String,
    val recentlyAdded: String, val viewAll: String,
    val yourMusic: String, val findYourSound: String, val searchPlaceholder: String, val rescan: String,
    val tabSongs: String, val tabAlbums: String, val tabArtists: String, val songsCount: String,
    val unknownAlbum: String, val unknownArtist: String, val albumKicker: String, val artistKicker: String,
    val saved: String, val playlistsAndFavorites: String, val playlistsKicker: String, val addPlaylist: String,
    val noPlaylistsYet: String, val favoritesKicker: String,
    val newPlaylist: String, val playlistNameLabel: String, val create: String, val cancel: String,
    val playlistKicker: String, val noSongsHereYet: String, val remove: String, val addSongsKicker: String,
    val searchYourLibrary: String, val add: String, val songsInPlaylistSuffix: String,
    val settings: String, val appearance: String, val systemDefault: String, val systemDefaultDesc: String,
    val light: String, val lightDesc: String, val dark: String, val darkDesc: String,
    val about: String, val language: String, val langSystem: String, val langEnglish: String, val langUzbek: String,
    val notifications: String, val notificationsGranted: String, val notificationsNotGranted: String, val openSettingsBtn: String,
    val playback: String, val shakeToSkip: String, val shakeToSkipDesc: String,
    val upNext: String, val queueTitle: String, val nothingQueuedYet: String, val songsQueuedSuffix: String,
    val nowPlaying: String, val yourSoundYourSpace: String, val chooseASong: String, val yourLocalMusicLibrary: String,
    val sleepTimer: String, val turnOffTimer: String, val close: String, val sleepIn: String,
    val pausingIn: String, val minutesSuffix: String,
    val accessNeeded: String, val accessNeededBody: String, val grantAccess: String,
    val version: String,
    val addToPlaylist: String, val deleteSong: String, val developedBy: String
)

private val EnglishStrings = Strings(
    navHome = "HOME", navLibrary = "LIBRARY", navSaved = "SAVED", navPlayer = "PLAYER",
    feelEveryBeat = "Feel every beat.", yourMusicYourSpace = "Your music. Your space.", yourLocalLibrary = "YOUR LOCAL LIBRARY",
    songsSuffix = "songs", favoritesSavedSuffix = "favorites saved", playAll = "PLAY ALL",
    recentlyAdded = "Recently added", viewAll = "VIEW ALL",
    yourMusic = "YOUR MUSIC", findYourSound = "Find your sound.", searchPlaceholder = "Search songs, artists, albums…", rescan = "Rescan",
    tabSongs = "Songs", tabAlbums = "Albums", tabArtists = "Artists", songsCount = "songs",
    unknownAlbum = "Unknown album", unknownArtist = "Unknown artist", albumKicker = "ALBUM", artistKicker = "ARTIST",
    saved = "SAVED", playlistsAndFavorites = "Playlists & favorites", playlistsKicker = "PLAYLISTS", addPlaylist = "+ PLAYLIST",
    noPlaylistsYet = "No playlists yet. Tap + PLAYLIST to create one.", favoritesKicker = "FAVORITES",
    newPlaylist = "New playlist", playlistNameLabel = "Playlist name", create = "Create", cancel = "Cancel",
    playlistKicker = "PLAYLIST", noSongsHereYet = "No songs here yet — add some below.", remove = "REMOVE", addSongsKicker = "ADD SONGS",
    searchYourLibrary = "Search your library…", add = "+ ADD", songsInPlaylistSuffix = "songs in this playlist",
    settings = "Settings", appearance = "APPEARANCE", systemDefault = "System default", systemDefaultDesc = "Follows your device setting",
    light = "Light", lightDesc = "Always use the light theme", dark = "Dark", darkDesc = "Always use the dark theme",
    about = "ABOUT", language = "LANGUAGE", langSystem = "System default", langEnglish = "English", langUzbek = "O'zbek",
    notifications = "NOTIFICATIONS", notificationsGranted = "Playback controls can show in your notifications",
    notificationsNotGranted = "Turn this on to see playback controls in your notifications", openSettingsBtn = "GRANT",
    playback = "PLAYBACK", shakeToSkip = "Shake to skip", shakeToSkipDesc = "Shake your phone to jump to the next song",
    upNext = "UP NEXT", queueTitle = "Queue", nothingQueuedYet = "Nothing queued yet.", songsQueuedSuffix = "songs queued",
    nowPlaying = "NOW PLAYING", yourSoundYourSpace = "Your sound, your space", chooseASong = "Choose a song", yourLocalMusicLibrary = "Your local music library",
    sleepTimer = "Sleep timer", turnOffTimer = "Turn off timer", close = "Close", sleepIn = "Sleep in",
    pausingIn = "Pausing in", minutesSuffix = "minutes",
    accessNeeded = "Access to your music is needed",
    accessNeededBody = "Nexar Music reads your device's audio files to build your library. Grant access to see your songs here.",
    grantAccess = "GRANT ACCESS",
    version = "Version",
    addToPlaylist = "Add to playlist", deleteSong = "Delete from device", developedBy = "Developed by"
)

private val UzbekStrings = Strings(
    navHome = "BOSH", navLibrary = "KUTUBXONA", navSaved = "SAQLANGAN", navPlayer = "PLEYER",
    feelEveryBeat = "Har zarbni his et.", yourMusicYourSpace = "Musiqang. Makoning.", yourLocalLibrary = "SIZNING KUTUBXONANGIZ",
    songsSuffix = "ta qo'shiq", favoritesSavedSuffix = "ta sevimli saqlangan", playAll = "HAMMASINI IJRO ET",
    recentlyAdded = "Yaqinda qo'shilgan", viewAll = "HAMMASI",
    yourMusic = "MUSIQANGIZ", findYourSound = "Ohangingizni toping.", searchPlaceholder = "Qo'shiq, ijrochi, albom qidirish…", rescan = "Qayta skan qilish",
    tabSongs = "Qo'shiqlar", tabAlbums = "Albomlar", tabArtists = "Ijrochilar", songsCount = "ta qo'shiq",
    unknownAlbum = "Noma'lum albom", unknownArtist = "Noma'lum ijrochi", albumKicker = "ALBOM", artistKicker = "IJROCHI",
    saved = "SAQLANGAN", playlistsAndFavorites = "Pleylistlar va sevimlilar", playlistsKicker = "PLEYLISTLAR", addPlaylist = "+ PLEYLIST",
    noPlaylistsYet = "Hali pleylist yo'q. Yaratish uchun + PLEYLIST tugmasini bosing.", favoritesKicker = "SEVIMLILAR",
    newPlaylist = "Yangi pleylist", playlistNameLabel = "Pleylist nomi", create = "Yaratish", cancel = "Bekor qilish",
    playlistKicker = "PLEYLIST", noSongsHereYet = "Hali qo'shiq yo'q — pastdan qo'shing.", remove = "OLIB TASHLASH", addSongsKicker = "QO'SHIQ QO'SHISH",
    searchYourLibrary = "Kutubxonangizdan qidiring…", add = "+ QO'SHISH", songsInPlaylistSuffix = "ta qo'shiq shu pleylistda",
    settings = "Sozlamalar", appearance = "KO'RINISH", systemDefault = "Tizim bo'yicha", systemDefaultDesc = "Qurilma sozlamasiga mos",
    light = "Kunduzgi", lightDesc = "Doim yorug' rejimda bo'lsin", dark = "Tungi", darkDesc = "Doim qorong'i rejimda bo'lsin",
    about = "ILOVA HAQIDA", language = "TIL", langSystem = "Tizim bo'yicha", langEnglish = "Inglizcha", langUzbek = "O'zbekcha",
    notifications = "BILDIRISHNOMALAR", notificationsGranted = "Musiqa boshqaruvi bildirishnomada ko'rinadi",
    notificationsNotGranted = "Bildirishnomada musiqa boshqaruvini ko'rish uchun yoqing", openSettingsBtn = "YOQISH",
    playback = "IJRO ETISH", shakeToSkip = "Silkitib o'tkazish", shakeToSkipDesc = "Telefonni silkitsangiz keyingi qo'shiqqa o'tadi",
    upNext = "NAVBATDAGILAR", queueTitle = "Navbat", nothingQueuedYet = "Navbatda hali hech narsa yo'q.", songsQueuedSuffix = "ta qo'shiq navbatda",
    nowPlaying = "HOZIR IJRO ETILMOQDA", yourSoundYourSpace = "Ovozing, makoning", chooseASong = "Qo'shiq tanlang", yourLocalMusicLibrary = "Qurilmangizdagi musiqalar",
    sleepTimer = "Uyqu taymeri", turnOffTimer = "Taymerni o'chirish", close = "Yopish", sleepIn = "Taymer tugashiga",
    pausingIn = "To'xtashiga", minutesSuffix = "daqiqa",
    accessNeeded = "Musiqalaringizga ruxsat kerak",
    accessNeededBody = "Nexar Music kutubxonangizni yaratish uchun qurilmangizdagi audio fayllarni o'qiydi. Qo'shiqlaringizni ko'rish uchun ruxsat bering.",
    grantAccess = "RUXSAT BERISH",
    version = "Versiya",
    addToPlaylist = "Pleylistga qo'shish", deleteSong = "Qurilmadan o'chirish", developedBy = "Dasturchi"
)

private val LocalStrings = staticCompositionLocalOf { EnglishStrings }
private val S: Strings @Composable get() = LocalStrings.current

// Shake-to-skip tuning, pulled out of the sensor listener so it's a plain
// function the logic can be unit-tested without an actual accelerometer.
internal const val SHAKE_THRESHOLD_G = 2.7
internal const val SHAKE_COOLDOWN_MS = 1000L

/** Converts a raw accelerometer reading into g-force (multiples of Earth's
 *  gravity), the same way every shake-detection implementation does. */
internal fun gForce(x: Float, y: Float, z: Float): Double =
    sqrt((x * x + y * y + z * z).toDouble()) / SensorManager.GRAVITY_EARTH

// Media3's SessionToken/MediaController APIs used in connectController() are
// part of its unstable surface (same reasoning as MusicPlaybackService) -
// annotating the whole class, rather than just that one function, means any
// caller inside MainActivity (onCreate, onNewIntent, ...) doesn't also need
// its own opt-in just to call it.
@UnstableApi
class MainActivity : ComponentActivity() {
    private val tracks = mutableStateListOf<AudioTrack>()
    private val mediaRefreshHandler = Handler(Looper.getMainLooper())

private val mediaRefreshRunnable = Runnable {
    if (audioPermissionGranted) loadTracks()
}

private val mediaObserver = object : ContentObserver(mediaRefreshHandler) {
    override fun onChange(selfChange: Boolean, uri: Uri?) {
        mediaRefreshHandler.removeCallbacks(mediaRefreshRunnable)
        mediaRefreshHandler.postDelayed(mediaRefreshRunnable, 700)
    }
}

private var mediaObserverRegistered = false

private fun startWatchingMediaStore() {
    if (!mediaObserverRegistered && audioPermissionGranted) {
        contentResolver.registerContentObserver(
            MediaStore.Audio.Media.EXTERNAL_CONTENT_URI,
            true,
            mediaObserver
        )
        mediaObserverRegistered = true
    }
}

private fun stopWatchingMediaStore() {
    if (mediaObserverRegistered) {
        contentResolver.unregisterContentObserver(mediaObserver)
        mediaObserverRegistered = false
    }
    mediaRefreshHandler.removeCallbacks(mediaRefreshRunnable)
}
    private var mediaController by mutableStateOf<MediaController?>(null)
    private var controllerFuture: ListenableFuture<MediaController>? = null
    private val prefs by lazy { getSharedPreferences("aurix_player", MODE_PRIVATE) }
    private var restorePending = true
    private var audioPermissionGranted by mutableStateOf(false)
    // true once the system dialog has been answered at least once with "deny" —
    // lets us tell a "ask again" denial apart from a permanent one.
    private var audioPermissionDeniedOnce by mutableStateOf(false)
    private var themeMode by mutableStateOf(ThemeMode.SYSTEM)
    private var appLanguage by mutableStateOf(AppLanguage.SYSTEM)
    private var notificationPermissionGranted by mutableStateOf(true)
    private var notificationPermissionDeniedOnce by mutableStateOf(false)
    private var shakeToSkipEnabled by mutableStateOf(false)
    // Bumped whenever the activity is (re)launched by tapping the media
    // notification, so the UI can jump straight to the Player screen.
    private var openPlayerSignal by mutableIntStateOf(0)

    private val deleteRequestLauncher = registerForActivityResult(ActivityResultContracts.StartIntentSenderForResult()) { result ->
        if (result.resultCode == RESULT_OK) loadTracks()
    }

    /** Deletes a track from the device. On Android 11+ this goes through the
     *  system's own confirmation dialog (MediaStore.createDeleteRequest), the
     *  only way to delete another app's media file under scoped storage; on
     *  older versions a direct delete is attempted and quietly ignored if the
     *  OS refuses it. */
    private fun deleteTrack(track: AudioTrack) {
        if (Build.VERSION.SDK_INT >= 30) {
            val pendingIntent = MediaStore.createDeleteRequest(contentResolver, listOf(track.uri))
            deleteRequestLauncher.launch(IntentSenderRequest.Builder(pendingIntent.intentSender).build())
        } else {
            try {
                contentResolver.delete(track.uri, null, null)
                loadTracks()
            } catch (_: SecurityException) { }
        }
    }

    private val sensorManager by lazy { getSystemService(Context.SENSOR_SERVICE) as SensorManager }
    private var lastShakeAt = 0L
    private val shakeListener = object : SensorEventListener {
        override fun onSensorChanged(event: SensorEvent) {
            val gForce = gForce(event.values[0], event.values[1], event.values[2])
            val now = System.currentTimeMillis()
            // 2.7g is firm enough to not trigger from normal handling, and the
            // 1s cooldown stops one shake from skipping several songs at once.
            if (gForce > SHAKE_THRESHOLD_G && now - lastShakeAt > SHAKE_COOLDOWN_MS) {
                lastShakeAt = now
                mediaController?.seekToNext()
            }
        }
        override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) {}
    }

    private fun applyShakeToSkip(enabled: Boolean) {
        shakeToSkipEnabled = enabled
        prefs.edit().putBoolean("shake_to_skip", enabled).apply()
        updateShakeListener()
    }

    private fun updateShakeListener() {
        sensorManager.unregisterListener(shakeListener)
        if (shakeToSkipEnabled) {
            sensorManager.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)?.let {
                sensorManager.registerListener(shakeListener, it, SensorManager.SENSOR_DELAY_GAME)
            }
        }
    }

    private fun applyThemeMode(mode: ThemeMode) {
        themeMode = mode
        prefs.edit().putString("theme_mode", mode.name).apply()
    }

    private fun applyLanguage(language: AppLanguage) {
        appLanguage = language
        prefs.edit().putString("app_language", language.name).apply()
    }

    private val audioPermission = registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        audioPermissionGranted = granted
        if (granted) {
    loadTracks()
    startWatchingMediaStore()
    requestNotificationPermission()
        } else {
            audioPermissionDeniedOnce = true
        }
    }
    private val notificationPermission = registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        notificationPermissionGranted = granted
        if (!granted) notificationPermissionDeniedOnce = true
    }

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
                startWatchingMediaStore()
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
        appLanguage = runCatching { AppLanguage.valueOf(prefs.getString("app_language", AppLanguage.SYSTEM.name)!!) }.getOrDefault(AppLanguage.SYSTEM)
        notificationPermissionGranted = Build.VERSION.SDK_INT < 33 ||
            ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
        shakeToSkipEnabled = prefs.getBoolean("shake_to_skip", false)
        if (intent?.getBooleanExtra(EXTRA_OPEN_PLAYER, false) == true) openPlayerSignal++

        setContent {
            val systemDark = isSystemInDarkTheme()
            val isDark = when (themeMode) { ThemeMode.DARK -> true; ThemeMode.LIGHT -> false; ThemeMode.SYSTEM -> systemDark }
            val palette = if (isDark) DarkPalette else LightPalette
            // The status bar's own clock/battery icons default to light
            // (white) - fine over our dark background, invisible over the
            // light one. Flip them to dark icons whenever the light theme
            // is active.
            val view = LocalView.current
            SideEffect {
                val controller = WindowCompat.getInsetsController(window, view)
                controller.isAppearanceLightStatusBars = !isDark
                controller.isAppearanceLightNavigationBars = !isDark
            }
            val colorScheme = if (isDark) {
                darkColorScheme(background = palette.background, surface = palette.panel, primary = palette.accent, onBackground = palette.onBackground, onSurface = palette.onBackground)
            } else {
                lightColorScheme(background = palette.background, surface = palette.panel, primary = palette.accent, onBackground = palette.onBackground, onSurface = palette.onBackground)
            }
            val strings = when (appLanguage) {
                AppLanguage.UZ -> UzbekStrings
                AppLanguage.EN -> EnglishStrings
                AppLanguage.SYSTEM -> if (Locale.getDefault().language == "uz") UzbekStrings else EnglishStrings
            }
            MaterialTheme(colorScheme = colorScheme) {
                CompositionLocalProvider(LocalPalette provides palette, LocalStrings provides strings) {
                  // The app underneath is composed immediately (so it's ready
                  // the instant the splash fades), with the splash's own
                  // entrance animation playing on top of it.
                  var showSplash by remember { mutableStateOf(true) }
                  Box(Modifier.fillMaxSize()) {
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
                        onThemeModeChange = { applyThemeMode(it) },
                        appLanguage = appLanguage,
                        onLanguageChange = { applyLanguage(it) },
                        notificationPermissionGranted = notificationPermissionGranted,
                        onRequestNotificationAccess = { requestNotificationAccess() },
                        shakeToSkipEnabled = shakeToSkipEnabled,
                        onShakeToSkipChange = { applyShakeToSkip(it) },
                        openPlayerSignal = openPlayerSignal,
                        onDeleteTrack = { deleteTrack(it) }
                    )
                    androidx.compose.animation.AnimatedVisibility(
                        visible = showSplash,
                        exit = fadeOut(tween(420))
                    ) {
                        SplashScreen(onFinished = { showSplash = false })
                    }
                  }
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        // The service launches the activity with FLAG_ACTIVITY_SINGLE_TOP, so
        // tapping the notification while the app is already running comes
        // through here instead of a fresh onCreate.
        if (intent.getBooleanExtra(EXTRA_OPEN_PLAYER, false)) openPlayerSignal++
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
        if (Build.VERSION.SDK_INT >= 33) {
            notificationPermissionGranted = ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
        }
        updateShakeListener()
        if (audioPermissionGranted) {
    loadTracks()
    startWatchingMediaStore()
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

    /** Called automatically once audio access is granted - every cold start
     *  for a returning user who already granted audio access before. Must
     *  NOT just re-launch the system dialog unconditionally: previously it
     *  did, so a user who denied notification access once kept getting the
     *  prompt again on every single app open instead of only once.
     *  shouldShowRequestPermissionRationale survives process death (it's
     *  tracked by the OS, not this app), so it's what reliably tells us
     *  "already asked, already said no" across cold starts. */
    private fun requestNotificationPermission() {
        if (Build.VERSION.SDK_INT < 33) { notificationPermissionGranted = true; return }
        val permission = Manifest.permission.POST_NOTIFICATIONS
        when {
            ContextCompat.checkSelfPermission(this, permission) == PackageManager.PERMISSION_GRANTED ->
                notificationPermissionGranted = true
            ActivityCompat.shouldShowRequestPermissionRationale(this, permission) || notificationPermissionDeniedOnce ->
                notificationPermissionGranted = false
            else -> {
                notificationPermissionGranted = false
                notificationPermission.launch(permission)
            }
        }
    }

    /** Settings-screen entry point: re-asks for the notification permission, or —
     *  if it was already permanently denied — sends the user to this app's system
     *  notification settings, since the dialog alone won't come back a second time. */
    private fun requestNotificationAccess() {
        if (Build.VERSION.SDK_INT < 33) return
        val permission = Manifest.permission.POST_NOTIFICATIONS
        when {
            ContextCompat.checkSelfPermission(this, permission) == PackageManager.PERMISSION_GRANTED -> notificationPermissionGranted = true
            notificationPermissionDeniedOnce && !ActivityCompat.shouldShowRequestPermissionRationale(this, permission) -> {
                startActivity(
                    Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", packageName, null))
                )
            }
            else -> notificationPermission.launch(permission)
        }
    }

    // Scans the whole MediaStore audio table, which can be slow on a phone
    // with a large library - doing that query on the main thread risked an
    // ANR (app freezing/"not responding") while it ran. The query itself now
    // runs on Dispatchers.IO, and only the quick state-list update and the
    // playback-restore check happen back on the main thread.
    private fun loadTracks() {
    lifecycleScope.launch {
        val found = withContext(Dispatchers.IO) {
            queryTracksFromMediaStore()
        }

        val foundIds = found.mapTo(HashSet()) { it.id }

        tracks.removeAll { it.id !in foundIds }

        found.forEach { newTrack ->
            val index = tracks.indexOfFirst { it.id == newTrack.id }

            if (index == -1) {
                val insertIndex = tracks.indexOfFirst {
                    it.title.compareTo(newTrack.title, ignoreCase = true) > 0
                }.let { if (it == -1) tracks.size else it }

                tracks.add(insertIndex, newTrack)

            } else if (tracks[index] != newTrack) {
                if (tracks[index].title.equals(newTrack.title, ignoreCase = true)) {
                    tracks[index] = newTrack
                } else {
                    tracks.removeAt(index)

                    val insertIndex = tracks.indexOfFirst {
                        it.title.compareTo(newTrack.title, ignoreCase = true) > 0
                    }.let { if (it == -1) tracks.size else it }

                    tracks.add(insertIndex, newTrack)
                }
            }
        }

                restorePlaybackIfReady()
    }
}

private fun queryTracksFromMediaStore(): List<AudioTrack> {
        val collection = MediaStore.Audio.Media.EXTERNAL_CONTENT_URI
        val projection = arrayOf(MediaStore.Audio.Media._ID, MediaStore.Audio.Media.TITLE, MediaStore.Audio.Media.ARTIST,
            MediaStore.Audio.Media.ALBUM, MediaStore.Audio.Media.DURATION, MediaStore.Audio.Media.ALBUM_ID,
            MediaStore.Audio.Media.TRACK, MediaStore.Audio.Media.DATE_ADDED)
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
            val dateAddedCol = cursor.getColumnIndex(MediaStore.Audio.Media.DATE_ADDED)
            while (cursor.moveToNext()) {
                val id = cursor.getLong(idCol)
                found += AudioTrack(id,
                    cursor.getString(titleCol)?.takeIf(String::isNotBlank) ?: "Unknown title",
                    cursor.getString(artistCol)?.takeIf(String::isNotBlank) ?: "Unknown artist",
                    cursor.getString(albumCol).orEmpty(), cursor.getLong(durationCol),
                    ContentUris.withAppendedId(collection, id), cursor.getLong(albumIdCol),
                    if (trackCol >= 0) cursor.getInt(trackCol) else 0,
                    if (dateAddedCol >= 0) cursor.getLong(dateAddedCol) else 0L)
            }
        }
        return found
    }

    private fun restorePlaybackIfReady() {
        val c = mediaController ?: return
        if (!restorePending) return
        // The playback service may already be alive with a queue loaded —
        // e.g. the activity was simply recreated (notification tap, task
        // switch) while music kept playing in the background. Restoring the
        // saved queue in that case would tear down what's already playing
        // and restart it from a stale saved position, instead of just
        // reconnecting to it.
        if (c.mediaItemCount > 0) { restorePending = false; return }
        if (tracks.isEmpty()) return
        restorePending = false

        val savedId = prefs.getLong("last_track_id", -1L)
        val byId = tracks.associateBy { it.id }
        // Prefer restoring the exact queue the user had (an album, a
        // playlist, a shuffled subset, a manually reordered queue) rather
        // than always falling back to the full library in alphabetical
        // order, which silently discarded whatever context they were
        // actually playing from. Falls back to that full-library behavior
        // if nothing was saved yet, or the saved queue no longer resolves
        // (e.g. its tracks were deleted from the device since).
        val savedQueueIds = prefs.getString("last_queue_ids", null)
            ?.split(",")?.mapNotNull { it.toLongOrNull() }.orEmpty()
        val restoredQueue = savedQueueIds.mapNotNull { byId[it] }

        val (queueTracks, index) =
            if (restoredQueue.isNotEmpty() && restoredQueue.any { it.id == savedId }) {
                restoredQueue to restoredQueue.indexOfFirst { it.id == savedId }
            } else {
                tracks to tracks.indexOfFirst { it.id == savedId }
            }
        if (index < 0) return

        val queue = queueTracks.map(::toMediaItem)
        c.setMediaItems(queue, index, prefs.getLong("last_position", 0L).coerceAtLeast(0L))
        c.shuffleModeEnabled = prefs.getBoolean("shuffle", false)
        c.repeatMode = prefs.getInt("repeat", Player.REPEAT_MODE_OFF).coerceIn(Player.REPEAT_MODE_OFF, Player.REPEAT_MODE_ALL)
        c.prepare()
    }

    private fun toMediaItem(track: AudioTrack): MediaItem = MediaItem.Builder()
        .setMediaId(track.id.toString()).setUri(track.uri)
        .setMediaMetadata(MediaMetadata.Builder().setTitle(track.title).setArtist(track.artist)
            .setAlbumTitle(track.album).setArtworkUri(track.artworkUri).build()).build()

    private fun savePlayback() {
        val c = mediaController ?: return
        val id = c.currentMediaItem?.mediaId?.toLongOrNull() ?: return
        val queueIds = (0 until c.mediaItemCount).mapNotNull { c.getMediaItemAt(it).mediaId.toLongOrNull() }
        prefs.edit().putLong("last_track_id", id).putLong("last_position", c.currentPosition.coerceAtLeast(0L))
            .putBoolean("shuffle", c.shuffleModeEnabled).putInt("repeat", c.repeatMode)
            .putString("last_queue_ids", queueIds.joinToString(","))
            .apply()
    }

    override fun onPause() {
    stopWatchingMediaStore()
    savePlayback()
    sensorManager.unregisterListener(shakeListener)
    super.onPause()
    }
    override fun onDestroy() { savePlayback(); controllerFuture?.let { MediaController.releaseFuture(it) }; mediaController = null; super.onDestroy() }
}

@Composable
private fun NexarApp(
    tracks: List<AudioTrack>, controller: MediaController?, favorites: SnapshotStateList<Long>,
    playlists: SnapshotStateList<String>, audioPermissionGranted: Boolean, onRequestAudioAccess: () -> Unit,
    onSavePlayback: () -> Unit, onSaveFavorites: (List<Long>) -> Unit,
    onSavePlaylist: (String, Set<Long>) -> Unit, onSavePlaylistNames: (List<String>) -> Unit,
    onLoadPlaylist: (String) -> Set<Long>, onRescan: () -> Unit,
    themeMode: ThemeMode, onThemeModeChange: (ThemeMode) -> Unit,
    appLanguage: AppLanguage, onLanguageChange: (AppLanguage) -> Unit,
    notificationPermissionGranted: Boolean, onRequestNotificationAccess: () -> Unit,
    shakeToSkipEnabled: Boolean, onShakeToSkipChange: (Boolean) -> Unit,
    openPlayerSignal: Int, onDeleteTrack: (AudioTrack) -> Unit
) {
    var page by remember { mutableStateOf("home") }
    // Jumps to the Player screen whenever the activity was (re)launched from
    // the media notification, without touching playback itself.
    LaunchedEffect(openPlayerSignal) { if (openPlayerSignal > 0) page = "player" }
    var query by remember { mutableStateOf("") }
    var playing by remember { mutableStateOf(false) }
    var currentTitle by remember { mutableStateOf("") }
    var currentArtist by remember { mutableStateOf("") }
    var currentTrackId by remember { mutableStateOf<Long?>(null) }
    var currentArtwork by remember { mutableStateOf<android.net.Uri?>(null) }
    // The current track's own playable file uri, kept alongside currentArtwork
    // so AlbumArt can fall back to the song's embedded cover art when
    // MediaStore's legacy albumart thumbnail (what currentArtwork points at)
    // doesn't exist for this file.
    var currentArtworkFallback by remember { mutableStateOf<android.net.Uri?>(null) }
    var currentIndex by remember { mutableIntStateOf(-1) }
    var position by remember { mutableLongStateOf(0L) }
    var duration by remember { mutableLongStateOf(0L) }
    var shuffle by remember { mutableStateOf(false) }
    var repeatMode by remember { mutableIntStateOf(Player.REPEAT_MODE_OFF) }
    var showPlaylistDialog by remember { mutableStateOf(false) }
    var playlistName by remember { mutableStateOf("") }
    var addToPlaylistTrack by remember { mutableStateOf<AudioTrack?>(null) }
    val playlistTracks = remember { mutableStateMapOf<String, SnapshotStateList<Long>>() }
    LaunchedEffect(playlists.toList(), tracks.size) { playlists.forEach { name -> if (playlistTracks[name] == null) playlistTracks[name] = mutableStateListOf<Long>().also { it.addAll(onLoadPlaylist(name)) } } }
    var selectedPlaylist by remember { mutableStateOf<String?>(null) }
    var selectedAlbum by remember { mutableStateOf<String?>(null) }
    var selectedArtist by remember { mutableStateOf<String?>(null) }
    val queueItems = remember { mutableStateListOf<MediaItem>() }

    // Sleep timer: purely client-side (same lightweight pattern already used for
    // position polling below). endAt resets the effect, null cancels it.
    // rememberSaveable (not just remember) so a pending sleep timer survives
    // a config change or the OS killing/restoring the process in the
    // background, instead of silently vanishing and leaving music playing
    // all night.
    var sleepTimerEndAt by rememberSaveable { mutableStateOf<Long?>(null) }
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
            currentArtworkFallback = controller.currentMediaItem?.localConfiguration?.uri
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
        if (audioPermissionGranted) FloatingNavBar(page = page, onSelect = { page = it })
    }) { padding ->
        // The content fills the whole area above the nav bar (so a screen's
        // own scrolling list can use all of it), and the mini player floats
        // over the bottom of that content as an overlay, rather than being
        // stacked in a column that would shrink the content's viewport.
        Box(Modifier.fillMaxSize().background(Night).padding(padding)) {
            Column(Modifier.fillMaxSize()) {
                if (!audioPermissionGranted) {
                    PermissionScreen(onRequestAudioAccess)
                    return@Column
                }
                when (page) {
                "library" -> LibraryScreen(tracks, query, { query = it }, ::playTrack, favorites, ::toggleFavorite, onRescan,
                    onOpenAlbum = { selectedAlbum = it; page = "album" }, onOpenArtist = { selectedArtist = it; page = "artist" },
                    onAddToPlaylist = { addToPlaylistTrack = it }, onDeleteTrack = onDeleteTrack)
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
                    TrackCollection(S.albumKicker, albumName.ifBlank { S.unknownAlbum }, albumTracks, ::playTrack, favorites, ::toggleFavorite)
                }
                "artist" -> {
                    val artistName = selectedArtist ?: ""
                    val artistTracks = tracks.filter { it.artist == artistName }.sortedBy { it.title }
                    TrackCollection(S.artistKicker, artistName.ifBlank { S.unknownArtist }, artistTracks, ::playTrack, favorites, ::toggleFavorite)
                }
                "settings" -> SettingsScreen(themeMode = themeMode, onThemeModeChange = onThemeModeChange,
                    appLanguage = appLanguage, onLanguageChange = onLanguageChange,
                    notificationPermissionGranted = notificationPermissionGranted, onRequestNotificationAccess = onRequestNotificationAccess,
                    shakeToSkipEnabled = shakeToSkipEnabled, onShakeToSkipChange = onShakeToSkipChange,
                    onBack = { page = "home" })
                "queue" -> QueueScreen(
                    items = queueItems, currentIndex = currentIndex, isPlaying = playing,
                    onJumpTo = { i -> controller?.seekTo(i, 0L); controller?.play() },
                    onMove = { from, to -> controller?.moveMediaItem(from, to) },
                    onRemove = { i -> controller?.removeMediaItem(i) },
                    onBack = { page = "player" }
                )
                "player" -> PlayerScreen(currentTitle, currentArtist, playing, position, duration, shuffle, repeatMode, currentArtwork, currentArtworkFallback,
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
                    favoritesCount = favorites.size, favorites = favorites, onFavorite = ::toggleFavorite,
                    onOpenSettings = { page = "settings" }, onThemeModeChange = onThemeModeChange)
                }
            }
            if (audioPermissionGranted && currentTrackId != null && page != "player" && page != "settings") {
                MiniPlayer(
                    currentTitle, currentArtist, playing, currentArtwork,
                    onClick = { page = "player" }, onToggle = { if (controller?.isPlaying == true) controller.pause() else controller?.play() },
                    onNext = { controller?.seekToNextMediaItem() },
                    modifier = Modifier.align(Alignment.BottomCenter),
                    artFallback = currentArtworkFallback
                )
            }
        }
    }
    if (showPlaylistDialog) {
        AlertDialog(onDismissRequest = { showPlaylistDialog = false }, title = { Text(S.newPlaylist) },
            text = { OutlinedTextField(value = playlistName, onValueChange = { playlistName = it }, label = { Text(S.playlistNameLabel) }, singleLine = true) },
            confirmButton = { TextButton(onClick = {
                val name = playlistName.trim()
                if (name.isNotEmpty() && name !in playlists) {
                    playlists.add(name); playlistTracks[name] = mutableStateListOf()
                    onSavePlaylistNames(playlists.toList()); selectedPlaylist = name; page = "playlist"
                }
                showPlaylistDialog = false; playlistName = ""
            }) { Text(S.create) } }, dismissButton = { TextButton(onClick = { showPlaylistDialog = false }) { Text(S.cancel) } })
    }
    if (addToPlaylistTrack != null) {
        val track = addToPlaylistTrack!!
        AlertDialog(
            onDismissRequest = { addToPlaylistTrack = null },
            title = { Text(S.addToPlaylist) },
            text = {
                if (playlists.isEmpty()) {
                    Text(S.noPlaylistsYet, color = Muted, fontSize = 13.sp)
                } else {
                    Column {
                        playlists.forEach { name ->
                            val state = playlistTracks[name] ?: mutableStateListOf<Long>().also { playlistTracks[name] = it }
                            val isMember = track.id in state
                            Row(
                                Modifier.fillMaxWidth().clickable {
                                    if (isMember) state.remove(track.id) else state.add(track.id)
                                    onSavePlaylist(name, state.toSet())
                                }.padding(vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Checkbox(checked = isMember, onCheckedChange = null, colors = CheckboxDefaults.colors(checkedColor = Teal))
                                Spacer(Modifier.width(8.dp))
                                Text(name, color = White)
                            }
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { addToPlaylistTrack = null }) { Text(S.close) } }
        )
    }
    if (showSleepTimerDialog) {
        AlertDialog(
            onDismissRequest = { showSleepTimerDialog = false },
            title = { Text(S.sleepTimer) },
            text = {
                Column {
                    if (sleepTimerEndAt != null) {
                        Text("${S.pausingIn} ${formatTime(sleepRemainingMs)}", color = Teal, fontWeight = FontWeight.Bold)
                        Spacer(Modifier.height(10.dp))
                    }
                    listOf(15, 30, 45, 60).forEach { minutes ->
                        TextButton(onClick = {
                            sleepTimerEndAt = System.currentTimeMillis() + minutes * 60_000L
                            showSleepTimerDialog = false
                        }) { Text("$minutes ${S.minutesSuffix}") }
                    }
                    if (sleepTimerEndAt != null) {
                        TextButton(onClick = { sleepTimerEndAt = null; showSleepTimerDialog = false }) { Text(S.turnOffTimer, color = Color(0xFFE57373)) }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { showSleepTimerDialog = false }) { Text(S.close) } }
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
        Text(S.accessNeeded, color = White, fontSize = 20.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
        Spacer(Modifier.height(10.dp))
        Text(S.accessNeededBody, color = Muted, fontSize = 13.sp, textAlign = TextAlign.Center)
        Spacer(Modifier.height(24.dp))
        Button(
            onClick = onRequestAudioAccess,
            colors = ButtonDefaults.buttonColors(containerColor = Teal, contentColor = Night)
        ) { Text(S.grantAccess) }
    }
}

@Composable
private fun HomeScreen(tracks: List<AudioTrack>, art: android.net.Uri?, onPlay: (List<AudioTrack>, Int) -> Unit,
                       onOpenLibrary: () -> Unit, favoritesCount: Int, favorites: List<Long>, onFavorite: (Long) -> Unit,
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
            IconButton(
                onClick = { onThemeModeChange(if (isDark) ThemeMode.LIGHT else ThemeMode.DARK) },
                modifier = Modifier.size(38.dp).clip(CircleShape).background(Panel)
            ) {
                Icon(
                    if (isDark) Icons.Default.WbSunny else Icons.Default.NightlightRound,
                    contentDescription = "Toggle theme",
                    tint = if (isDark) Color(0xFFFFC857) else Teal,
                    modifier = Modifier.size(20.dp)
                )
            }
            Spacer(Modifier.width(16.dp))
            IconButton(onClick = onOpenSettings, modifier = Modifier.size(38.dp).clip(CircleShape).background(Panel)) {
                Icon(Icons.Default.Settings, contentDescription = "Settings", tint = Muted, modifier = Modifier.size(20.dp))
            }
        }
        Column(Modifier.animateContentSize(animationSpec = tween(260))) {
            if (!collapsed) {
                Spacer(Modifier.height(22.dp))
                Text(S.feelEveryBeat, color = White, fontSize = 30.sp, fontWeight = FontWeight.Bold)
                Text(S.yourMusicYourSpace, color = Muted, fontSize = 13.sp)
                Spacer(Modifier.height(22.dp))
                Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp)).background(Brush.linearGradient(listOf(HeroStart, HeroEnd))).padding(18.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(S.yourLocalLibrary, color = Teal, fontSize = 9.sp, fontWeight = FontWeight.Bold)
                        Text("${tracks.size} ${S.songsSuffix}", color = White, fontSize = 23.sp, fontWeight = FontWeight.Bold)
                        Text("$favoritesCount ${S.favoritesSavedSuffix}", color = Muted, fontSize = 12.sp)
                        Spacer(Modifier.height(12.dp))
                        Button(onClick = { if (tracks.isNotEmpty()) onPlay(tracks, 0) }, colors = ButtonDefaults.buttonColors(containerColor = Teal, contentColor = Night)) { Text(S.playAll) }
                    }
                    AlbumArt(tracks.firstOrNull()?.artworkUri, Modifier.size(92.dp), fallbackAudioUri = tracks.firstOrNull()?.uri)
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
                        Text("${tracks.size} ${S.songsSuffix}", color = White, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                        Text("$favoritesCount ${S.favoritesSavedSuffix}", color = Muted, fontSize = 11.sp)
                    }
                    IconButton(onClick = { if (tracks.isNotEmpty()) onPlay(tracks, 0) }) {
                        Icon(Icons.Default.PlayArrow, "Play all", tint = Teal)
                    }
                }
                Spacer(Modifier.height(10.dp))
            }
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text(S.recentlyAdded, color = White, fontSize = 19.sp, fontWeight = FontWeight.Bold)
            TextButton(onClick = onOpenLibrary) { Text(S.viewAll, color = Teal) }
        }
        // "Recently added" means by date added to the device, not
        // alphabetically — the master `tracks` list stays title-sorted for
        // browsing, so this view is sorted separately just for this section.
        //
        // IMPORTANT: this used to be wrapped in `remember(tracks) { ... }`,
        // keyed on the `tracks` SnapshotStateList itself. Since `tracks` is
        // the SAME mutable list instance on every recomposition (never a new
        // List reference), that remember() key never actually changes from
        // Compose's point of view, so the memo never recalculated — `recent`
        // silently froze at whatever it was the first time HomeScreen
        // composed. That's what caused the "jump": the stale `recent` list
        // kept the OLD item order/positions while the live `tracks.size` and
        // hero card (which read `tracks` directly, not through that broken
        // memo) kept updating, so the two fell out of sync and the layout
        // visibly snapped into place once something finally forced a full
        // recomposition. Computing it directly (no remember) keeps it
        // trivially correct and in sync - sorting ~a few thousand items is
        // microseconds, and this only re-runs when HomeScreen itself
        // recomposes anyway (i.e. exactly when something it reads changed).
        val recent = tracks.sortedByDescending { it.dateAdded }.take(30)
        Box(Modifier.fillMaxWidth()) {
            LazyColumn(
                state = listState,
                verticalArrangement = Arrangement.spacedBy(2.dp),
                contentPadding = PaddingValues(end = 20.dp, bottom = 90.dp)
            ) {
                items(
                    items = recent,
                    key = { it.id },
                    contentType = { "track" }
                ) { track ->
                    // animateItem() smoothly slides/fades existing rows into their
                    // new position (and fades the new row in) instead of the list
                    // hard-snapping into place when a newly-added track changes
                    // the sort order.
                    TrackRow(
                        track, track.id in favorites,
                        { onPlay(tracks, tracks.indexOf(track)) }, { onFavorite(track.id) },
                        modifier = Modifier.animateItem()
                    )
                }
            }
            FastScrollHandle(listState, recent.size, Modifier.align(Alignment.CenterEnd))
        }
    }
}

private enum class LibraryTab { SONGS, ALBUMS, ARTISTS }

/** One album's summary row for the Library grid: its art (possibly null,
 *  when nothing in the album has a MediaStore artwork row) plus a
 *  representative track's own file uri, so AlbumArt can still fall back to
 *  that track's embedded cover art. */
private data class AlbumSummary(val name: String, val artist: String, val art: android.net.Uri?, val audioUri: android.net.Uri?)

@Composable
private fun LibraryScreen(tracks: List<AudioTrack>, query: String, onQuery: (String) -> Unit, onPlay: (List<AudioTrack>, Int) -> Unit,
                          favorites: List<Long>, onFavorite: (Long) -> Unit, onRescan: () -> Unit,
                          onOpenAlbum: (String) -> Unit, onOpenArtist: (String) -> Unit,
                          onAddToPlaylist: (AudioTrack) -> Unit, onDeleteTrack: (AudioTrack) -> Unit) {
    var tab by remember { mutableStateOf(LibraryTab.SONGS) }
    val filtered = tracks.filter { it.title.contains(query, true) || it.artist.contains(query, true) || it.album.contains(query, true) }
    val songsListState = rememberLazyListState()
    val albumsGridState = rememberLazyGridState()
    val artistsListState = rememberLazyListState()
    // Same collapsing-header idea as HomeScreen: shrink the title/kicker once the
    // active list (whichever tab is showing) has scrolled past a small threshold,
    // so the song/album/artist list gets the full screen to work with.
    val collapsed by remember {
        derivedStateOf {
            when (tab) {
                LibraryTab.SONGS -> songsListState.firstVisibleItemIndex > 0 || songsListState.firstVisibleItemScrollOffset > 60
                LibraryTab.ALBUMS -> albumsGridState.firstVisibleItemIndex > 0 || albumsGridState.firstVisibleItemScrollOffset > 60
                LibraryTab.ARTISTS -> artistsListState.firstVisibleItemIndex > 0 || artistsListState.firstVisibleItemScrollOffset > 60
            }
        }
    }
    Column(Modifier.fillMaxSize().padding(horizontal = 20.dp)) {
        Spacer(Modifier.height(20.dp))
        // Both the title/kicker AND the search field live inside this one
        // animateContentSize block, so the search box itself visibly shrinks
        // on scroll too, not just the title above it.
        Column(Modifier.animateContentSize(animationSpec = tween(260))) {
            if (!collapsed) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Column { Text(S.yourMusic, color = Teal, fontSize = 10.sp, fontWeight = FontWeight.Bold); Text(S.findYourSound, color = White, fontSize = 28.sp, fontWeight = FontWeight.Bold) }
                    IconButton(onClick = onRescan) { Icon(Icons.Default.Refresh, S.rescan, tint = Teal) }
                }
                Spacer(Modifier.height(12.dp))
                LibrarySearchField(query, onQuery, height = 46.dp, fontSize = 14.sp, iconSize = 18.dp)
                Spacer(Modifier.height(4.dp))
            } else {
                Spacer(Modifier.height(2.dp))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text(S.findYourSound, color = White, fontSize = 17.sp, fontWeight = FontWeight.Bold)
                    IconButton(onClick = onRescan, modifier = Modifier.size(32.dp)) { Icon(Icons.Default.Refresh, S.rescan, tint = Teal, modifier = Modifier.size(18.dp)) }
                }
                Spacer(Modifier.height(6.dp))
                LibrarySearchField(query, onQuery, height = 36.dp, fontSize = 13.sp, iconSize = 15.dp)
                Spacer(Modifier.height(4.dp))
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(vertical = 10.dp)) {
            listOf(LibraryTab.SONGS to S.tabSongs, LibraryTab.ALBUMS to S.tabAlbums, LibraryTab.ARTISTS to S.tabArtists).forEach { (t, label) ->
                FilterChip(selected = tab == t, onClick = { tab = t }, label = { Text(label) })
            }
        }
        if (tab == LibraryTab.SONGS) {
            if (!collapsed) Text("${filtered.size} ${S.songsCount}", color = Muted, fontSize = 12.sp, modifier = Modifier.padding(bottom = 6.dp))
            Box(Modifier.fillMaxWidth()) {
                LazyColumn(state = songsListState, contentPadding = PaddingValues(end = 20.dp, bottom = 90.dp)) {
                    items(filtered, key = { it.id }) { track ->
                        SwipeableLibraryRow(
                            track = track, favorite = track.id in favorites,
                            onClick = { onPlay(filtered, filtered.indexOf(track)) }, onFavorite = { onFavorite(track.id) },
                            onAddToPlaylist = { onAddToPlaylist(track) }, onDelete = { onDeleteTrack(track) }
                        )
                    }
                }
                FastScrollHandle(songsListState, filtered.size, Modifier.align(Alignment.CenterEnd))
            }
        } else if (tab == LibraryTab.ALBUMS) {
            val albums = filtered.filter { it.album.isNotBlank() }.groupBy { it.album }
                .map { (name, list) ->
                    val representative = list.firstOrNull { t -> t.artworkUri != null } ?: list.first()
                    AlbumSummary(name, list.first().artist, representative.artworkUri, representative.uri)
                }
                .sortedBy { it.name }
            LazyVerticalGrid(
                state = albumsGridState,
                columns = GridCells.Fixed(2), verticalArrangement = Arrangement.spacedBy(14.dp),
                horizontalArrangement = Arrangement.spacedBy(14.dp),
                contentPadding = PaddingValues(bottom = 90.dp)
            ) {
                gridItems(albums, key = { it.name }) { album ->
                    Column(Modifier.clickable { onOpenAlbum(album.name) }) {
                        AlbumArt(album.art, Modifier.fillMaxWidth().aspectRatio(1f), fallbackAudioUri = album.audioUri)
                        Spacer(Modifier.height(6.dp))
                        Text(album.name, color = White, fontWeight = FontWeight.SemiBold, maxLines = 1, fontSize = 13.sp)
                        Text(album.artist, color = Muted, fontSize = 11.sp, maxLines = 1)
                    }
                }
            }
        } else {
            val artists = filtered.filter { it.artist.isNotBlank() }.groupBy { it.artist }
                .map { (name, list) -> name to list.size }.sortedBy { it.first }
            LazyColumn(state = artistsListState, contentPadding = PaddingValues(bottom = 90.dp)) {
                items(artists, key = { it.first }) { (name, count) ->
                    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).clickable { onOpenArtist(name) }.padding(vertical = 10.dp, horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.size(48.dp).clip(CircleShape).background(Brush.linearGradient(listOf(Color(0xFF1C6C70), Color(0xFF41336F)))), contentAlignment = Alignment.Center) {
                            Icon(Icons.Default.Person, null, tint = White)
                        }
                        Spacer(Modifier.width(12.dp))
                        Column { Text(name, color = White, fontWeight = FontWeight.SemiBold); Text("$count ${S.songsCount}", color = Muted, fontSize = 12.sp) }
                    }
                }
            }
        }
    }
}

/**
 * A deliberately compact search field (BasicTextField rather than
 * OutlinedTextField, which can't be shrunk below Material's ~56dp minimum
 * height) so it can sit inside LibraryScreen's collapsing header and
 * actually shrink with it, instead of staying stuck at one large size.
 */
@Composable
private fun LibrarySearchField(
    query: String, onQuery: (String) -> Unit,
    height: androidx.compose.ui.unit.Dp, fontSize: androidx.compose.ui.unit.TextUnit, iconSize: androidx.compose.ui.unit.Dp
) {
    Row(
        Modifier.fillMaxWidth().height(height).clip(RoundedCornerShape(50)).background(Panel).padding(horizontal = 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(Icons.Default.Search, null, tint = Teal, modifier = Modifier.size(iconSize))
        Spacer(Modifier.width(8.dp))
        Box(Modifier.weight(1f)) {
            if (query.isEmpty()) {
                Text(S.searchPlaceholder, color = Muted, fontSize = fontSize, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            BasicTextField(
                value = query, onValueChange = onQuery, singleLine = true,
                textStyle = LocalTextStyle.current.copy(color = White, fontSize = fontSize),
                cursorBrush = SolidColor(Teal),
                modifier = Modifier.fillMaxWidth()
            )
        }
        if (query.isNotEmpty()) {
            IconButton(onClick = { onQuery("") }, modifier = Modifier.size(22.dp)) {
                Icon(Icons.Default.Close, null, tint = Muted, modifier = Modifier.size(iconSize - 3.dp))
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
        Spacer(Modifier.height(20.dp)); Text(S.playlistKicker, color = Teal, fontSize = 10.sp, fontWeight = FontWeight.Bold)
        Text(name, color = White, fontSize = 28.sp, fontWeight = FontWeight.Bold)
        Text("${memberTracks.size} ${S.songsInPlaylistSuffix}", color = Muted, fontSize = 12.sp)
        Spacer(Modifier.height(8.dp))
        // Capped (rather than wrap-content) so it can't eat into the add-
        // songs list below; it scrolls on its own if the playlist grows.
        LazyColumn(Modifier.weight(0.35f)) {
            if (memberTracks.isEmpty()) {
                item { Text(S.noSongsHereYet, color = Muted, fontSize = 12.sp, modifier = Modifier.padding(vertical = 12.dp)) }
            }
            items(memberTracks, key = { it.id }) { track ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.weight(1f)) { TrackRow(track, track.id in favorites, { onPlay(memberTracks, memberTracks.indexOf(track)) }, { onFavorite(track.id) }) }
                    TextButton(onClick = { onToggleMember(track) }) { Text(S.remove, color = Muted, fontSize = 10.sp) }
                }
            }
        }
        Spacer(Modifier.height(16.dp))
        Text(S.addSongsKicker, color = Teal, fontSize = 10.sp, fontWeight = FontWeight.Bold)
        OutlinedTextField(
            value = addQuery, onValueChange = { addQuery = it }, modifier = Modifier.fillMaxWidth(),
            placeholder = { Text(S.searchYourLibrary, color = Muted) }, singleLine = true, shape = RoundedCornerShape(16.dp),
            colors = OutlinedTextFieldDefaults.colors(focusedContainerColor = Panel, unfocusedContainerColor = Panel, focusedBorderColor = Teal, unfocusedBorderColor = Panel, focusedTextColor = White, unfocusedTextColor = White)
        )
        // Takes up the rest of the screen (not just wrap-content), so the
        // browsing/adding view is as big as possible; bottom padding keeps
        // the last rows from sitting directly under the floating mini player.
        LazyColumn(Modifier.weight(1f), contentPadding = PaddingValues(top = 4.dp, bottom = 90.dp)) {
            items(addCandidates, key = { it.id }) { track ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.weight(1f)) { TrackRow(track, track.id in favorites, { onPlay(allTracks, allTracks.indexOf(track)) }, { onFavorite(track.id) }) }
                    TextButton(onClick = { onToggleMember(track) }) { Text(S.add, color = Teal, fontSize = 10.sp) }
                }
            }
        }
    }
}

@Composable
private fun SettingsSection(icon: ImageVector, title: String, content: @Composable ColumnScope.() -> Unit) {
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(Panel)) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 14.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(28.dp).clip(RoundedCornerShape(9.dp)).background(Night), contentAlignment = Alignment.Center) {
                Icon(icon, null, tint = Teal, modifier = Modifier.size(15.dp))
            }
            Spacer(Modifier.width(10.dp))
            Text(title, color = White, fontSize = 13.sp, fontWeight = FontWeight.Bold, letterSpacing = 0.3.sp)
        }
        HorizontalDivider(color = Night, thickness = 1.dp)
        Column(content = content)
    }
}

@Composable
private fun SettingsScreen(
    themeMode: ThemeMode, onThemeModeChange: (ThemeMode) -> Unit,
    appLanguage: AppLanguage, onLanguageChange: (AppLanguage) -> Unit,
    notificationPermissionGranted: Boolean, onRequestNotificationAccess: () -> Unit,
    shakeToSkipEnabled: Boolean, onShakeToSkipChange: (Boolean) -> Unit,
    onBack: () -> Unit
) {
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 22.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp)
    ) {
        Spacer(Modifier.height(10.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = White) }
            Spacer(Modifier.width(6.dp))
            Text(S.settings, color = White, fontSize = 20.sp, fontWeight = FontWeight.Bold)
        }
        Spacer(Modifier.height(2.dp))

        SettingsSection(Icons.Default.Notifications, S.notifications) {
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    if (notificationPermissionGranted) S.notificationsGranted else S.notificationsNotGranted,
                    color = if (notificationPermissionGranted) Muted else White,
                    fontSize = 13.sp,
                    modifier = Modifier.weight(1f)
                )
                if (!notificationPermissionGranted) {
                    Spacer(Modifier.width(10.dp))
                    Button(onClick = onRequestNotificationAccess, colors = ButtonDefaults.buttonColors(containerColor = Teal, contentColor = Night)) {
                        Text(S.openSettingsBtn, fontSize = 12.sp)
                    }
                }
            }
        }

        SettingsSection(Icons.Default.Palette, S.appearance) {
            val options = listOf(
                Triple(ThemeMode.SYSTEM, S.systemDefault, S.systemDefaultDesc),
                Triple(ThemeMode.LIGHT, S.light, S.lightDesc),
                Triple(ThemeMode.DARK, S.dark, S.darkDesc)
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
                if (index != options.lastIndex) HorizontalDivider(color = Night, thickness = 1.dp)
            }
        }

        SettingsSection(Icons.Default.Language, S.language) {
            val langOptions = listOf(
                AppLanguage.SYSTEM to S.langSystem,
                AppLanguage.EN to S.langEnglish,
                AppLanguage.UZ to S.langUzbek
            )
            langOptions.forEachIndexed { index, (lang, label) ->
                Row(
                    Modifier.fillMaxWidth().clickable { onLanguageChange(lang) }.padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    RadioButton(
                        selected = appLanguage == lang,
                        onClick = { onLanguageChange(lang) },
                        colors = RadioButtonDefaults.colors(selectedColor = Teal, unselectedColor = Muted)
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(label, color = White, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                }
                if (index != langOptions.lastIndex) HorizontalDivider(color = Night, thickness = 1.dp)
            }
        }

        SettingsSection(Icons.Default.Vibration, S.playback) {
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(Modifier.weight(1f)) {
                    Text(S.shakeToSkip, color = White, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                    Text(S.shakeToSkipDesc, color = Muted, fontSize = 12.sp)
                }
                Spacer(Modifier.width(10.dp))
                Switch(
                    checked = shakeToSkipEnabled,
                    onCheckedChange = onShakeToSkipChange,
                    colors = SwitchDefaults.colors(checkedThumbColor = Night, checkedTrackColor = Teal, uncheckedTrackColor = Night, uncheckedThumbColor = Muted)
                )
            }
        }

        SettingsSection(Icons.Default.Info, S.about) {
            val context = LocalContext.current
            val versionPrefix = S.version
            val versionLabel = remember(versionPrefix) {
                try {
                    val info = context.packageManager.getPackageInfo(context.packageName, 0)
                    "$versionPrefix ${info.versionName}"
                } catch (_: Exception) { "$versionPrefix —" }
            }
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(Modifier.weight(1f)) {
                    Text("Nexar Music", color = White, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                    Text(versionLabel, color = Muted, fontSize = 12.sp)
                    Text("${S.developedBy} Anvarbek Tilakov", color = Muted, fontSize = 12.sp)
                }
            }
        }
        Spacer(Modifier.height(24.dp))
    }
}

@Composable
private fun QueueScreen(
    items: List<MediaItem>, currentIndex: Int, isPlaying: Boolean,
    onJumpTo: (Int) -> Unit, onMove: (Int, Int) -> Unit, onRemove: (Int) -> Unit, onBack: () -> Unit
) {
    val listState = rememberLazyListState()
    // Jumps straight to the currently playing song when the queue opens,
    // instead of always starting scrolled to the top of the list.
    LaunchedEffect(items.size) {
        if (currentIndex in items.indices) listState.scrollToItem(currentIndex)
    }
    Column(Modifier.fillMaxSize().padding(horizontal = 20.dp)) {
        Spacer(Modifier.height(20.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) { Icon(Icons.Default.KeyboardArrowDown, "Back to player", tint = White) }
            Column { Text(S.upNext, color = Teal, fontSize = 10.sp, fontWeight = FontWeight.Bold); Text(S.queueTitle, color = White, fontSize = 24.sp, fontWeight = FontWeight.Bold) }
        }
        Text("${items.size} ${S.songsQueuedSuffix}", color = Muted, fontSize = 12.sp, modifier = Modifier.padding(start = 48.dp))
        Spacer(Modifier.height(8.dp))
        if (items.isEmpty()) {
            Text(S.nothingQueuedYet, color = Muted, fontSize = 13.sp, modifier = Modifier.padding(16.dp))
        }
        LazyColumn(state = listState, contentPadding = PaddingValues(bottom = 90.dp)) {
            itemsIndexed(items) { index, item ->
                val playingNow = index == currentIndex
                Row(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp))
                        .background(if (playingNow) Panel else Color.Transparent)
                        .clickable { onJumpTo(index) }
                        .padding(vertical = 8.dp, horizontal = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    AlbumArt(item.mediaMetadata.artworkUri, Modifier.size(44.dp), fallbackAudioUri = item.localConfiguration?.uri)
                    Spacer(Modifier.width(10.dp))
                    Column(Modifier.weight(1f)) {
                        Text(item.mediaMetadata.title?.toString().orEmpty(), color = if (playingNow) Teal else White, fontWeight = FontWeight.SemiBold, maxLines = 1)
                        Text(item.mediaMetadata.artist?.toString().orEmpty(), color = Muted, fontSize = 12.sp, maxLines = 1)
                    }
                    // Which song is currently playing wasn't obvious at a
                    // glance before - a small animated equalizer-bar icon
                    // next to the active row makes it unambiguous, the way
                    // Spotify/Apple Music mark the now-playing queue item.
                    if (playingNow) {
                        Spacer(Modifier.width(6.dp))
                        NowPlayingEqualizer(animating = isPlaying)
                        Spacer(Modifier.width(6.dp))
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
        Text(S.saved, color = Teal, fontSize = 10.sp, fontWeight = FontWeight.Bold)
        Text(S.playlistsAndFavorites, color = White, fontSize = 27.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(18.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text(S.playlistsKicker, color = Muted, fontSize = 11.sp, fontWeight = FontWeight.Bold)
            TextButton(onClick = onCreatePlaylist) { Text(S.addPlaylist, color = Teal) }
        }
        Spacer(Modifier.height(6.dp))
        if (playlists.isEmpty()) {
            Text(S.noPlaylistsYet, color = Muted, fontSize = 12.sp)
        } else {
            Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                playlists.forEach { name -> AssistChip(onClick = { onOpenPlaylist(name) }, label = { Text(name) }) }
            }
        }
        Spacer(Modifier.height(22.dp))
        Text(S.favoritesKicker, color = Muted, fontSize = 11.sp, fontWeight = FontWeight.Bold)
        Text("${favoriteTracks.size} ${S.songsCount}", color = Muted, fontSize = 12.sp)
        Spacer(Modifier.height(6.dp))
        LazyColumn(contentPadding = PaddingValues(bottom = 90.dp)) {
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
        Text("${list.size} ${S.songsCount}", color = Muted, fontSize = 12.sp)
        LazyColumn(contentPadding = PaddingValues(bottom = 90.dp)) { items(list, key = { it.id }) { track -> TrackRow(track, track.id in favorites, { onPlay(list, list.indexOf(track)) }, { onFavorite(track.id) }) } }
    }
}

@Composable
private fun TrackRow(track: AudioTrack, favorite: Boolean, onClick: () -> Unit, onFavorite: () -> Unit, modifier: Modifier = Modifier) {
    Row(modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).clickable(onClick = onClick).padding(vertical = 8.dp, horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        AlbumArt(track.artworkUri, Modifier.size(50.dp), fallbackAudioUri = track.uri)
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) { Text(track.title, color = White, fontWeight = FontWeight.SemiBold, maxLines = 1); Text(track.artist, color = Muted, fontSize = 12.sp, maxLines = 1) }
        Text(formatTime(track.duration), color = Muted, fontSize = 11.sp)
        IconButton(onClick = onFavorite) { Icon(if (favorite) Icons.Default.Favorite else Icons.Default.FavoriteBorder, "Favorite", tint = if (favorite) Teal else Muted) }
    }
}

/** A Library row that reveals "add to playlist" and "delete" actions when
 *  swiped left, instead of needing a separate menu button for them. */
@Composable
private fun SwipeableLibraryRow(
    track: AudioTrack, favorite: Boolean,
    onClick: () -> Unit, onFavorite: () -> Unit,
    onAddToPlaylist: () -> Unit, onDelete: () -> Unit
) {
    val scope = rememberCoroutineScope()
    val actionWidthPx = with(LocalDensity.current) { 112.dp.toPx() }
    val offsetX = remember { Animatable(0f) }

    Box(Modifier.fillMaxWidth()) {
        Row(
            Modifier.matchParentSize(),
            horizontalArrangement = Arrangement.End,
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = {
                scope.launch { offsetX.animateTo(0f) }
                onAddToPlaylist()
            }, modifier = Modifier.size(52.dp)) {
                Icon(Icons.AutoMirrored.Filled.PlaylistAdd, S.addToPlaylist, tint = Teal)
            }
            IconButton(onClick = {
                scope.launch { offsetX.animateTo(0f) }
                onDelete()
            }, modifier = Modifier.size(52.dp)) {
                Icon(Icons.Default.Delete, S.deleteSong, tint = Color(0xFFE5556F))
            }
            Spacer(Modifier.width(8.dp))
        }
        Box(
            Modifier
                .offset { IntOffset(offsetX.value.roundToInt(), 0) }
                .background(Night)
                .draggable(
                    orientation = Orientation.Horizontal,
                    state = rememberDraggableState { delta ->
                        scope.launch { offsetX.snapTo((offsetX.value + delta).coerceIn(-actionWidthPx, 0f)) }
                    },
                    onDragStopped = {
                        val target = if (offsetX.value < -actionWidthPx / 2) -actionWidthPx else 0f
                        scope.launch { offsetX.animateTo(target) }
                    }
                )
        ) {
            TrackRow(track, favorite, onClick, onFavorite)
        }
    }
}

/**
 * A floating, fully-rounded pill nav bar (instead of Material3's flush,
 * rectangular NavigationBar) so the bottom of the screen matches the same
 * "floating over content" look the mini player already has. The selected
 * tab gets a Teal→Accent2 gradient capsule - the same two accent colors the
 * hero card/CTA button already use - so it reads as part of the same visual
 * language rather than a generic Material tab bar.
 */
@Composable
private fun FloatingNavBar(page: String, onSelect: (String) -> Unit) {
    val items = listOf(
        Triple("home", S.navHome, Icons.Default.Home),
        Triple("library", S.navLibrary, Icons.Default.Search),
        Triple("favorites", S.navSaved, Icons.Default.Favorite),
        Triple("player", S.navPlayer, Icons.Default.LibraryMusic)
    )
    val selectedIndex = items.indexOfFirst { it.first == page }.coerceAtLeast(0)
    BoxWithConstraints(
        // navigationBarsPadding() lifts the whole pill above the phone's own
        // system gesture bar/indicator instead of floating on top of (and
        // hiding) it - without this it sat flush with the physical bottom
        // edge and covered the system's own nav gesture hint.
        Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = 14.dp, vertical = 4.dp)
            .shadow(elevation = 10.dp, shape = RoundedCornerShape(percent = 50))
            .clip(RoundedCornerShape(percent = 50)).background(NavBarBg)
            .height(58.dp)
            .padding(horizontal = 4.dp, vertical = 4.dp)
    ) {
        // Every tab gets the same fixed-width slot, and a single indicator
        // slides between slots as the selection changes - instead of each
        // tab drawing its own content-sized highlight, which is what made
        // Home's (short label) highlight look like a squashed oval next to
        // Library's (longer label) rounder one. One shape, same size, always
        // round, animated into place the way an iOS segmented control does.
        val slotWidth = maxWidth / items.size
        val indicatorOffset by animateDpAsState(targetValue = slotWidth * selectedIndex, label = "navIndicator")
        Box(
            Modifier
                .offset(x = indicatorOffset)
                .width(slotWidth)
                .fillMaxHeight()
                .padding(horizontal = 6.dp)
                .clip(RoundedCornerShape(percent = 50))
                .background(Brush.linearGradient(listOf(Teal, Accent2)))
        )
        Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.SpaceEvenly, verticalAlignment = Alignment.CenterVertically) {
            items.forEach { (key, label, icon) ->
                val selected = page == key
                Column(
                    Modifier
                        .width(slotWidth)
                        .fillMaxHeight()
                        .clip(RoundedCornerShape(percent = 50))
                        .clickable { onSelect(key) },
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Icon(icon, null, tint = if (selected) Night else Muted, modifier = Modifier.size(17.dp))
                    Spacer(Modifier.height(1.dp))
                    Text(label, color = if (selected) Night else Muted, fontSize = 8.sp, fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal, maxLines = 1)
                }
            }
        }
    }
}

@Composable
private fun MiniPlayer(title: String, artist: String, playing: Boolean, art: android.net.Uri?, onClick: () -> Unit, onToggle: () -> Unit, onNext: () -> Unit, modifier: Modifier = Modifier, artFallback: android.net.Uri? = null) {
    Row(
        modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 8.dp)
            .shadow(elevation = 12.dp, shape = RoundedCornerShape(percent = 50))
            .clip(RoundedCornerShape(percent = 50)).background(MiniPlayerBg)
            .clickable(onClick = onClick).padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        AlbumArt(art, Modifier.size(54.dp).clip(CircleShape), fallbackAudioUri = artFallback); Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) { Text(title.ifBlank { "Nothing playing" }, color = White, fontWeight = FontWeight.SemiBold, maxLines = 1); Text(artist, color = Muted, fontSize = 12.sp, maxLines = 1) }
        IconButton(onClick = onToggle) { Icon(if (playing) Icons.Default.Pause else Icons.Default.PlayArrow, null, tint = Teal, modifier = Modifier.size(28.dp)) }
        IconButton(onClick = onNext) { Icon(Icons.Default.SkipNext, null, tint = White, modifier = Modifier.size(26.dp)) }
    }
}

@Composable
private fun PlayerScreen(title: String, artist: String, playing: Boolean, position: Long, duration: Long, shuffle: Boolean, repeatMode: Int,
                         art: android.net.Uri?, artFallback: android.net.Uri?, queueSize: Int, sleepActive: Boolean, sleepRemainingMs: Long,
                         onPlayPause: () -> Unit, onPrevious: () -> Unit, onNext: () -> Unit,
                         onShuffle: () -> Unit, onRepeat: () -> Unit, onSeek: (Long) -> Unit,
                         onOpenQueue: () -> Unit, onOpenSleepTimer: () -> Unit) {
    var dragging by remember { mutableStateOf(false) }; var dragPosition by remember { mutableFloatStateOf(0f) }
    Column(Modifier.fillMaxSize().padding(horizontal = 26.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Spacer(Modifier.height(20.dp))
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(S.nowPlaying, color = Teal, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                Text(S.yourSoundYourSpace, color = White, fontSize = 20.sp, fontWeight = FontWeight.Bold)
            }
            Box {
                IconButton(onClick = onOpenSleepTimer) { Icon(Icons.Default.Bedtime, "Sleep timer", tint = if (sleepActive) Teal else Muted) }
            }
            IconButton(onClick = onOpenQueue) { Icon(Icons.AutoMirrored.Filled.QueueMusic, "Queue ($queueSize)", tint = Muted) }
        }
        if (sleepActive) Text("${S.sleepIn} ${formatTime(sleepRemainingMs)}", color = Teal, fontSize = 11.sp)
        Spacer(Modifier.height(16.dp))
        // A small, deliberate "breathe out" when paused (and back to full
        // size the instant playback resumes) - the same cue Spotify/Apple
        // Music use so pausing reads as a state change at a glance, not just
        // a frozen frame of whatever was already on screen.
        // 0.92 read as barely-there, almost the same size whether playing or
        // not - a much bigger drop reads as an unmistakable "paused" cue at a
        // glance instead of something you have to look closely to notice.
        val artScale by animateFloatAsState(targetValue = if (playing) 1f else 0.72f, animationSpec = tween(220), label = "artScale")
        AlbumArt(
            art,
            Modifier.fillMaxWidth().aspectRatio(1f).graphicsLayer { scaleX = artScale; scaleY = artScale }.clip(RoundedCornerShape(28.dp)),
            fallbackAudioUri = artFallback
        )
        Spacer(Modifier.height(22.dp)); Text(title.ifBlank { S.chooseASong }, color = White, fontSize = 22.sp, fontWeight = FontWeight.Bold, maxLines = 1)
        Text(artist.ifBlank { S.yourLocalMusicLibrary }, color = Muted, fontSize = 13.sp, maxLines = 1)
        Spacer(Modifier.height(18.dp))
        Slider(value = if (dragging) dragPosition else position.toFloat().coerceIn(0f, duration.toFloat().coerceAtLeast(1f)),
            onValueChange = { dragging = true; dragPosition = it }, onValueChangeFinished = { onSeek(dragPosition.toLong()); dragging = false },
            valueRange = 0f..duration.toFloat().coerceAtLeast(1f), enabled = duration > 0,
            colors = SliderDefaults.colors(thumbColor = Teal, activeTrackColor = Teal, inactiveTrackColor = Panel))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) { Text(formatTime(if (dragging) dragPosition.toLong() else position), color = Muted, fontSize = 11.sp); Text(formatTime(duration), color = Muted, fontSize = 11.sp) }
        Spacer(Modifier.height(8.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly, verticalAlignment = Alignment.CenterVertically) {
            // AnimatedContent pops the new icon in (scale + fade) and the old
            // one out, instead of the icon just silently swapping the instant
            // shuffle/repeat is toggled - so turning it on or off reads as a
            // deliberate state change, not something you have to double-check
            // happened at all.
            IconButton(onClick = onShuffle) {
                AnimatedContent(
                    targetState = shuffle,
                    transitionSpec = { (scaleIn(initialScale = 0.5f) + fadeIn()) togetherWith (scaleOut(targetScale = 0.5f) + fadeOut()) },
                    label = "shuffleIcon"
                ) { on -> Icon(Icons.Default.Shuffle, null, tint = if (on) Teal else Muted) }
            }
            IconButton(onClick = onPrevious) { Icon(Icons.Default.SkipPrevious, null, tint = White, modifier = Modifier.size(32.dp)) }
            FilledIconButton(onClick = onPlayPause, modifier = Modifier.size(68.dp), colors = IconButtonDefaults.filledIconButtonColors(containerColor = Teal, contentColor = Night)) { Icon(if (playing) Icons.Default.Pause else Icons.Default.PlayArrow, null, modifier = Modifier.size(38.dp)) }
            IconButton(onClick = onNext) { Icon(Icons.Default.SkipNext, null, tint = White, modifier = Modifier.size(32.dp)) }
            IconButton(onClick = onRepeat) {
                AnimatedContent(
                    targetState = repeatMode,
                    transitionSpec = { (scaleIn(initialScale = 0.5f) + fadeIn()) togetherWith (scaleOut(targetScale = 0.5f) + fadeOut()) },
                    label = "repeatIcon"
                ) { mode ->
                    // Three genuinely different silhouettes (plain arrow /
                    // loop / loop+"1") instead of one shape in three tints -
                    // the way Apple Music and most other players show repeat
                    // state, and the same scheme the notification icons use,
                    // so both read identically and neither depends on a tint
                    // color to be told apart.
                    val icon = when (mode) {
                        Player.REPEAT_MODE_ONE -> Icons.Default.RepeatOne
                        Player.REPEAT_MODE_ALL -> Icons.Default.Repeat
                        else -> Icons.Default.ArrowForward
                    }
                    Icon(icon, null, tint = if (mode == Player.REPEAT_MODE_OFF) Muted else Teal)
                }
            }
        }
    }
}

/** A small "now playing" equalizer-bar icon for the Queue screen, so the
 *  active track doesn't need to be guessed from its (fairly subtle) teal
 *  title color alone. Three bars each bounce between a short and tall
 *  height on their own looping, phase-offset animation - [animating] just
 *  freezes them mid-bounce (rather than hiding the icon) when playback is
 *  actually paused, so "this is the loaded track" still reads at a glance. */
@Composable
private fun NowPlayingEqualizer(animating: Boolean, modifier: Modifier = Modifier) {
    val transition = rememberInfiniteTransition(label = "equalizer")
    val bars = listOf(420 to 0, 520 to 120, 380 to 60)
    Row(modifier.height(16.dp).width(18.dp), horizontalArrangement = Arrangement.spacedBy(2.dp), verticalAlignment = Alignment.Bottom) {
        bars.forEach { (durationMs, delayMs) ->
            val height by transition.animateFloat(
                initialValue = 0.3f, targetValue = 1f,
                animationSpec = infiniteRepeatable(
                    animation = tween(durationMillis = durationMs, delayMillis = delayMs, easing = FastOutSlowInEasing),
                    repeatMode = RepeatMode.Reverse
                ), label = "bar"
            )
            val fraction = if (animating) height else 0.55f
            Box(
                Modifier
                    .width(3.dp)
                    .fillMaxHeight(fraction)
                    .clip(RoundedCornerShape(1.dp))
                    .background(Teal)
            )
        }
    }
}

@Suppress("ProduceStateDoesNotAssignValue") // false positive: value is assigned via withContext's return
@Composable
private fun AlbumArt(uri: android.net.Uri?, modifier: Modifier = Modifier, fallbackAudioUri: android.net.Uri? = null) {
    val context = LocalContext.current
    val bitmap by produceState<android.graphics.Bitmap?>(initialValue = null, uri, fallbackAudioUri, context) {
        value = withContext(Dispatchers.IO) {
            // Decoding some embedded album-art images at full resolution (a
            // few megapixels isn't unusual) could blow past the app's heap
            // and crash with an OutOfMemoryError - decode downsampled to
            // roughly what the UI actually shows instead, and treat any
            // failure (including OOM) as "no artwork" rather than a crash.
            val fromMediaStore = if (uri == null) null else try {
                decodeSampledBitmap(context, uri, reqSize = 512)
            } catch (_: Throwable) { null }
            // The legacy content://media/external/audio/albumart/$id MediaStore
            // thumbnail used above is frequently empty on modern Android for
            // files that didn't come in through the system's own media
            // scanner cache (e.g. songs copied in via Telegram) - when it has
            // nothing, fall back to reading the cover art embedded directly
            // in the audio file itself (ID3/MP4 tag), which works regardless
            // of how the file got onto the device.
            fromMediaStore ?: if (fallbackAudioUri == null) null else try {
                decodeEmbeddedArt(context, fallbackAudioUri, reqSize = 512)
            } catch (_: Throwable) { null }
        }
    }
    Box(modifier.clip(RoundedCornerShape(14.dp)).background(Brush.linearGradient(listOf(Color(0xFF1C6C70), Color(0xFF41336F)))), contentAlignment = Alignment.Center) {
        if (bitmap != null) Image(bitmap!!.asImageBitmap(), contentDescription = "Album cover", modifier = Modifier.fillMaxSize())
        else Text("♫", color = Teal, fontSize = 32.sp, fontWeight = FontWeight.Bold)
    }
}

/** Reads an image's dimensions first (inJustDecodeBounds), then decodes it
 *  downsampled to roughly [reqSize]px, instead of allocating a full-size
 *  bitmap for art the UI only ever shows small - the actual fix for the
 *  OutOfMemoryError risk a large embedded cover image posed. */
private fun decodeSampledBitmap(context: android.content.Context, uri: android.net.Uri, reqSize: Int): android.graphics.Bitmap? {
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

/** Reads the cover art embedded in an audio file's own tag (ID3/MP4) via
 *  MediaMetadataRetriever, instead of relying on MediaStore's legacy
 *  albumart cache - the cache is frequently never populated for files that
 *  arrived through a third-party app rather than the system's own media
 *  scanner, which is why their artwork was missing everywhere. Downsamples
 *  the same way decodeSampledBitmap does, to avoid an OutOfMemoryError on a
 *  large embedded cover. */
private fun decodeEmbeddedArt(context: android.content.Context, audioUri: android.net.Uri, reqSize: Int): android.graphics.Bitmap? {
    val retriever = android.media.MediaMetadataRetriever()
    return try {
        retriever.setDataSource(context, audioUri)
        val bytes = retriever.embeddedPicture ?: return null
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
        var sampleSize = 1
        var w = bounds.outWidth
        var h = bounds.outHeight
        while (w / 2 >= reqSize && h / 2 >= reqSize) { w /= 2; h /= 2; sampleSize *= 2 }
        val options = BitmapFactory.Options().apply { inSampleSize = sampleSize }
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, options)
    } catch (_: Throwable) {
        null
    } finally {
        try { retriever.release() } catch (_: Throwable) { }
    }
}


/**
 * A draggable fast-scroll handle for a long song list - a small rounded rod
 * on the right edge that tracks the list's scroll position, and that can be
 * grabbed and dragged to jump straight to any point in the list (including
 * its very start or end) instead of flinging/swiping repeatedly. It grows
 * slightly while actively being dragged, as the only feedback that a touch
 * landed on it rather than the list underneath.
 */
@Composable
private fun FastScrollHandle(listState: LazyListState, itemCount: Int, modifier: Modifier = Modifier) {
    if (itemCount <= 1) return
    val scope = rememberCoroutineScope()
    var dragging by remember { mutableStateOf(false) }
    var trackHeightPx by remember { mutableFloatStateOf(0f) }
    var dragProgress by remember { mutableFloatStateOf(0f) }
    val thumbHeight = 36.dp
    val thumbHeightPx = with(LocalDensity.current) { thumbHeight.toPx() }
    val lastIndex = itemCount - 1

    // While dragging, the handle's own position follows the finger directly
    // (dragProgress); once released, it goes back to reflecting the list's
    // real scroll position like a normal scrollbar.
    val progress = if (dragging) dragProgress else {
        (listState.firstVisibleItemIndex.toFloat() / lastIndex.coerceAtLeast(1)).coerceIn(0f, 1f)
    }
    val scale by animateFloatAsState(targetValue = if (dragging) 1.3f else 1f, label = "fastScrollScale")

    // Only the thumb itself (below) has a drag gesture attached to it - this
    // outer Box is just a transparent layout slot used to measure the
    // available track height, with no gesture/click handler of its own, so
    // it never steals taps meant for whatever sits underneath it (this was
    // the exact bug that made song rows stop responding to taps: the drag
    // gesture used to span the FULL list height, not just the visible rod).
    Box(
        modifier
            .fillMaxHeight()
            .width(28.dp)
            .onSizeChanged { trackHeightPx = it.height.toFloat() }
    ) {
        val usable = (trackHeightPx - thumbHeightPx).coerceAtLeast(0f)
        Box(
            Modifier
                .align(Alignment.TopCenter)
                .offset { IntOffset(0, (progress * usable).roundToInt()) }
                // A roomier invisible touch target than the thin visible rod
                // itself, but still only near the rod's own current position
                // - not the whole track - so it stays easy to grab without
                // blocking the rows around it.
                .size(width = 24.dp, height = thumbHeight)
                .draggable(
                    orientation = Orientation.Vertical,
                    state = rememberDraggableState { delta ->
                        val u = (trackHeightPx - thumbHeightPx).coerceAtLeast(1f)
                        dragProgress = (dragProgress + delta / u).coerceIn(0f, 1f)
                        val index = (dragProgress * lastIndex).roundToInt().coerceIn(0, lastIndex)
                        scope.launch { listState.scrollToItem(index) }
                    },
                    onDragStarted = {
                        dragging = true
                        dragProgress = (listState.firstVisibleItemIndex.toFloat() / lastIndex.coerceAtLeast(1)).coerceIn(0f, 1f)
                    },
                    onDragStopped = { dragging = false }
                ),
            contentAlignment = Alignment.Center
        ) {
            Box(
                Modifier
                    .graphicsLayer { scaleX = scale; scaleY = scale }
                    .width(5.dp).height(thumbHeight)
                    .clip(RoundedCornerShape(percent = 50))
                    .background(if (dragging) Teal else Muted.copy(alpha = 0.45f))
            )
        }
    }
}

private fun formatTime(ms: Long): String { val total = (ms.coerceAtLeast(0L) / 1000L).toInt(); return String.format(Locale.getDefault(), "%d:%02d", total / 60, total % 60) }

// The exact rounded-triangle silhouette used both here and in the launcher
// icon (nexar_launcher_foreground.xml) - two copies of it, rotated 180°
// apart, overlapping to form the six-lobed "pick" mark. Coordinates are in a
// 108-unit design space (matching the adaptive-icon canvas) and scaled to
// whatever size this is drawn at.
private fun nexarMarkPath(scale: Float): Path = Path().apply {
    moveTo(49f * scale, 30.66f * scale)
    quadraticBezierTo(54f * scale, 22f * scale, 59f * scale, 30.66f * scale)
    lineTo(76.71f * scale, 61.34f * scale)
    quadraticBezierTo(81.71f * scale, 70f * scale, 71.71f * scale, 70f * scale)
    lineTo(36.29f * scale, 70f * scale)
    quadraticBezierTo(26.29f * scale, 70f * scale, 31.29f * scale, 61.34f * scale)
    close()
}

@Composable
private fun NexarMark(modifier: Modifier = Modifier) {
    Box(modifier, contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            val scale = size.minDimension / 108f
            val mark = nexarMarkPath(scale)
            val pivot = Offset(54f * scale, 54f * scale)
            val gradientStart = Offset(26f * scale, 22f * scale)
            val gradientEnd = Offset(82f * scale, 70f * scale)
            rotate(-12f, pivot) {
                drawPath(
                    mark,
                    brush = Brush.linearGradient(
                        listOf(Color(0xFF9B6BFF), Color(0xFF6C3CE9)),
                        start = gradientStart, end = gradientEnd
                    )
                )
            }
            rotate(168f, pivot) {
                drawPath(
                    mark,
                    brush = Brush.linearGradient(
                        listOf(Color(0xFF5CD6FF), Color(0xFF2F7BFF)),
                        start = gradientStart, end = gradientEnd
                    )
                )
            }
        }
        Icon(Icons.Filled.MusicNote, null, tint = Color.White, modifier = Modifier.fillMaxSize(0.4f))
    }
}

/** The animated entrance screen shown for a moment on every cold start,
 *  before the Home screen takes over. Rather than just fading/scaling the
 *  finished mark in, the two brand-color lobes spin in from opposite
 *  directions and converge into the final "pick" shape, then the white
 *  note glyph pops in on top - a bigger, more distinctive motion than a
 *  plain fade. The screen then fades out to reveal the app underneath
 *  (already composed, so there's no pop-in once it does). The backdrop is
 *  a soft radial blend of the app's own blue/purple accents so the
 *  entrance reads as part of the app rather than a separate splash
 *  graphic. */
@Composable
private fun SplashScreen(onFinished: () -> Unit) {
    val accent = Teal
    val accent2 = Accent2
    val bg = Night
    val lobes = remember { Animatable(0f) }
    val note = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        lobes.animateTo(1f, tween(620, easing = FastOutSlowInEasing))
        note.animateTo(1f, tween(280, easing = FastOutSlowInEasing))
        delay(420)
        onFinished()
    }
    Box(
        Modifier
            .fillMaxSize()
            .background(
                Brush.radialGradient(
                    listOf(lerp(bg, accent2, 0.26f), lerp(bg, accent, 0.12f), bg),
                    radius = 1100f
                )
            ),
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Box(Modifier.size(220.dp), contentAlignment = Alignment.Center) {
                Canvas(Modifier.fillMaxSize()) {
                    val p = lobes.value
                    val canvasScale = size.minDimension / 108f
                    val mark = nexarMarkPath(canvasScale)
                    val pivot = Offset(54f * canvasScale, 54f * canvasScale)
                    val gradientStart = Offset(26f * canvasScale, 22f * canvasScale)
                    val gradientEnd = Offset(82f * canvasScale, 70f * canvasScale)
                    val lobeAlpha = p
                    val lobeScale = 0.55f + 0.45f * p
                    // Each lobe spins in from 220° away and settles into its
                    // final resting rotation (-12° / 168°, same as NexarMark).
                    val angle1 = -12f - 220f * (1f - p)
                    val angle2 = 168f + 220f * (1f - p)
                    scale(lobeScale, lobeScale, pivot) {
                        rotate(angle1, pivot) {
                            drawPath(
                                mark,
                                brush = Brush.linearGradient(
                                    listOf(Color(0xFF9B6BFF).copy(alpha = lobeAlpha), Color(0xFF6C3CE9).copy(alpha = lobeAlpha)),
                                    start = gradientStart, end = gradientEnd
                                )
                            )
                        }
                        rotate(angle2, pivot) {
                            drawPath(
                                mark,
                                brush = Brush.linearGradient(
                                    listOf(Color(0xFF5CD6FF).copy(alpha = lobeAlpha), Color(0xFF2F7BFF).copy(alpha = lobeAlpha)),
                                    start = gradientStart, end = gradientEnd
                                )
                            )
                        }
                    }
                }
                Icon(
                    Icons.Filled.MusicNote, null, tint = Color.White,
                    modifier = Modifier
                        .fillMaxSize(0.4f)
                        .graphicsLayer { scaleX = note.value; scaleY = note.value; alpha = note.value }
                )
            }
            Spacer(Modifier.height(22.dp))
            Text(
                "Nexar Music", color = Teal, fontSize = 28.sp, fontWeight = FontWeight.ExtraBold,
                modifier = Modifier.graphicsLayer { this.alpha = note.value }
            )
        }
    }
}
