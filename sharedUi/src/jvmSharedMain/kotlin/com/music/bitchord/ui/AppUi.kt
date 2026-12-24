package com.music.bitchord.ui

import androidx.compose.runtime.staticCompositionLocalOf
import com.music.bitchord.data.settings.LibrarySort
import kotlinx.coroutines.flow.StateFlow

/**
 * What shared pages need from the host application (local-files-only).
 */
interface AppUiHost {
    /** A swipe on a track row plays it next rather than adding it to the end of the queue. */
    val swipeToPlayNext: StateFlow<Boolean>

    /** Playlist browse ids pinned to the front of playlists, in pin order. */
    val pinnedPlaylists: StateFlow<List<String>>

    /** How a Library grid is ordered. */
    val librarySort: StateFlow<LibrarySort>
}

object AppUi {
    @Volatile
    private var installed: AppUiHost? = null

    fun install(host: AppUiHost) {
        installed = host
    }

    val host: AppUiHost
        get() = checkNotNull(installed) { "AppUi.install was not called" }
}

val LocalPullToRefreshEnabled = staticCompositionLocalOf { true }
