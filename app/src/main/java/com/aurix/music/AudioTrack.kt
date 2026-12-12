package com.aurix.music

import android.net.Uri

data class AudioTrack(
    val id: Long,
    val title: String,
    val artist: String,
    val album: String,
    val duration: Long,
    val uri: Uri,
    val albumId: Long
) {
    // albumId <= 0 means MediaStore has no album association for this track,
    // so there is no artwork row to query — return null instead of a URI
    // that is guaranteed to fail on every open attempt.
    val artworkUri: Uri?
        get() = if (albumId > 0) Uri.parse("content://media/external/audio/albumart/$albumId") else null
}
