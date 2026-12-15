package com.aurix.music

import android.net.Uri

data class AudioTrack(
    val id: Long,
    val title: String,
    val artist: String,
    val album: String,
    val duration: Long,
    val uri: Uri,
    val albumId: Long,
    // MediaStore's CD/track number column (often encoded as discNumber*1000 + trackNumber).
    // Used to sort songs within an album the way the album was actually sequenced,
    // instead of falling back to alphabetical order.
    val trackNumber: Int = 0,
    // MediaStore.Audio.Media.DATE_ADDED, in seconds since epoch — used to show
    // "Recently added" in the order songs actually landed on the device,
    // instead of alphabetically.
    val dateAdded: Long = 0L
) {
    // albumId <= 0 means MediaStore has no album association for this track,
    // so there is no artwork row to query — return null instead of a URI
    // that is guaranteed to fail on every open attempt.
    val artworkUri: Uri?
        get() = if (albumId > 0) Uri.parse("content://media/external/audio/albumart/$albumId") else null
}
