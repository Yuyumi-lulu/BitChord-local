package com.music.bitchord.playback

import android.app.SearchManager
import android.content.Intent
import android.net.Uri
import android.provider.MediaStore
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** What an intent from outside the app asked for (local files and voice requests only). */
sealed interface LinkRequest {
    /** Spoken/assistant search over local files. */
    data class Search(val query: String, val play: Boolean) : LinkRequest

    /** "Play music", with nothing said about what. */
    data object Resume : LinkRequest

    /** An audio file opened via `content://` or `file://` ("Open with"). */
    data class LocalFile(val uri: Uri) : LinkRequest
}

/**
 * Local file and voice playback intents handed to BitChord from elsewhere on the device.
 */
object MusicLink {

    private const val EXTRA_CONSUMED = "bitchord.linkConsumed"

    private val _pending = MutableStateFlow<LinkRequest?>(null)
    val pending: StateFlow<LinkRequest?> = _pending.asStateFlow()

    fun consume(intent: Intent?): Boolean {
        if (intent == null || intent.getBooleanExtra(EXTRA_CONSUMED, false)) return false
        val request = when (intent.action) {
            Intent.ACTION_VIEW -> intent.data?.let { uri ->
                if (uri.scheme == "content" || uri.scheme == "file") LinkRequest.LocalFile(uri) else null
            }
            MediaStore.INTENT_ACTION_MEDIA_PLAY_FROM_SEARCH -> {
                val query = intent.getStringExtra(SearchManager.QUERY).orEmpty().trim()
                if (query.isEmpty()) LinkRequest.Resume else LinkRequest.Search(query, play = true)
            }
            else -> null
        } ?: return false
        intent.putExtra(EXTRA_CONSUMED, true)
        _pending.value = request
        return true
    }

    fun handled() {
        _pending.value = null
    }
}
