package com.music.bitchord.ui

import com.music.bitchord.data.settings.AppSettings
import com.music.bitchord.data.settings.LibrarySort
import kotlinx.coroutines.flow.StateFlow

/** The phone app's answers to [AppUiHost] (local-files-only). */
object AndroidAppUiHost : AppUiHost {
    override val swipeToPlayNext: StateFlow<Boolean> get() = AppSettings.swipeToPlayNext
    override val pinnedPlaylists: StateFlow<List<String>> get() = AppSettings.pinnedPlaylists
    override val librarySort: StateFlow<LibrarySort> get() = AppSettings.librarySort
}
