# Implementation notes

This is the first Android source baseline for AURIX MUSIC.

- Kotlin + Jetpack Compose UI
- Home, Search, and Player sections inspired by the supplied Figma layout
- Local audio discovery through MediaStore
- Media3 ExoPlayer + MediaSessionService for background playback and Android media notification/session integration
- Shuffle/repeat actions are routed to the playback service
- GitHub Actions workflow for a debug APK artifact

Important: this first baseline has not been built or run on a device in this environment. The Player progress display is a placeholder, and the initial playback service currently receives one selected track at a time; next/previous therefore require a queue implementation in a subsequent pass. Figma artwork SVGs could not be downloaded because the Figma MCP usage limit was reached, so the initial UI uses native Compose orbital artwork as a temporary visual approximation.
