package com.music.bitchord.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.music.bitchord.R
import com.music.bitchord.data.LocalGroup
import com.music.bitchord.data.LocalGroups
import com.music.bitchord.data.LocalMediaRepository
import com.music.bitchord.data.OfflinePlaylists
import com.music.bitchord.data.lyrics.EmbeddedLyrics
import com.music.bitchord.data.lyrics.LyricLine
import com.music.bitchord.data.matchesSearch
import com.music.bitchord.data.model.BrowseItem
import com.music.bitchord.data.model.BrowseType
import com.music.bitchord.data.model.DetailPage
import com.music.bitchord.data.model.LikeStatus
import com.music.bitchord.data.model.SearchHistoryEntity
import com.music.bitchord.data.model.SearchResult
import com.music.bitchord.data.model.Song
import com.music.bitchord.data.model.UiState
import com.music.bitchord.data.model.UserPlaylist
import com.music.bitchord.data.settings.AppSettings
import com.music.bitchord.data.settings.SearchHistory
import com.music.bitchord.data.stats.ListeningStats
import com.music.bitchord.data.stats.ReplayPeriod
import com.music.bitchord.data.toGroup
import com.music.bitchord.ui.navigation.AppNavigator
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * Local-files-only ViewModel for BitChord.
 *
 * Manages the on-device music library (songs, albums, artists, folders, local
 * playlists), offline search/filtering, embedded/.lrc lyrics, local favorites,
 * local playback history, and the detail navigation stack.
 */
class MainViewModel(application: Application) : AndroidViewModel(application) {

    // ── Local Library ──────────────────────────────────────────────────────

    private val _localSongs = MutableStateFlow<List<Song>>(emptyList())
    val localSongs: StateFlow<List<Song>> = _localSongs.asStateFlow()

    private val _localSongsLoading = MutableStateFlow(false)
    val localSongsLoading: StateFlow<Boolean> = _localSongsLoading.asStateFlow()

    private var scanJob: Job? = null

    fun hasStoragePermission(): Boolean = LocalMediaRepository.hasStoragePermission(getApplication())

    fun reloadLocalSongs() {
        if (scanJob?.isActive == true) return
        scanJob = viewModelScope.launch {
            _localSongsLoading.value = true
            try {
                val scanned = LocalMediaRepository.getLocalMusic(getApplication())
                _localSongs.value = scanned
                // Keep any open local detail pages refreshed after a rescan.
                refreshOpenLocalDetails(scanned)
            } finally {
                _localSongsLoading.value = false
            }
        }
    }

    // ── Local Playlists & Favorites ────────────────────────────────────────

    val playlists: StateFlow<List<UserPlaylist>> = OfflinePlaylists.playlists
        .map { list ->
            val app = getApplication<Application>()
            list.map { pl ->
                UserPlaylist(
                    playlistId = OfflinePlaylists.PREFIX + pl.id,
                    title = pl.title,
                    subtitle = app.resources.getQuantityString(
                        R.plurals.song_count_plural, pl.songs.size, pl.songs.size,
                    ),
                    thumbnailUrl = pl.songs.firstNotNullOfOrNull { it.thumbnailUrl }
                        .takeUnless { pl.isLiked },
                )
            }
        }
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val playlistsLoading: StateFlow<Boolean> = MutableStateFlow(false).asStateFlow()

    val likeStatuses: StateFlow<Map<String, LikeStatus>> = OfflinePlaylists.liked
        .map { likedUris -> likedUris.associateWith { LikeStatus.LIKE } }
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyMap())

    fun loadPlaylists() {
        // OfflinePlaylists is already initialized and reactive in memory.
    }

    fun isLiked(song: Song): Boolean = OfflinePlaylists.isLiked(song)

    fun likeStatusFor(song: Song): LikeStatus =
        if (OfflinePlaylists.isLiked(song)) LikeStatus.LIKE else LikeStatus.INDIFFERENT

    fun toggleLike(song: Song) {
        OfflinePlaylists.toggleLike(song)
    }

    fun createPlaylist(
        title: String,
        privacy: String = "PRIVATE",
        songs: List<Song> = emptyList(),
        onResult: ((Int, Int, Int) -> Unit)? = null,
    ) {
        if (title.isBlank()) {
            onResult?.invoke(0, 0, songs.size)
            return
        }
        val created = runCatching { OfflinePlaylists.create(title, songs) }.isSuccess
        val distinct = songs.distinctBy { it.localUri ?: it.videoId }.size
        if (created) {
            onResult?.invoke(distinct, songs.size - distinct, 0)
        } else {
            onResult?.invoke(0, 0, songs.size)
        }
    }

    fun renamePlaylist(browseId: String, title: String) {
        OfflinePlaylists.rename(browseId, title)
        retitleDetail(browseId, title)
    }

    fun deletePlaylist(browseId: String) {
        OfflinePlaylists.delete(browseId)
        _detailStack.update { stack -> stack.filterNot { it.browseId == browseId } }
        navigator.onDetailStackShrunk(_detailStack.value.size)
    }

    fun addToPlaylists(playlistIds: List<String>, song: Song) {
        addSongsToPlaylists(playlistIds, listOf(song)) { _, _, _ -> }
    }

    fun addSongsToPlaylists(
        playlistIds: List<String>,
        songs: List<Song>,
        onResult: (added: Int, alreadyThere: Int, failed: Int) -> Unit,
    ) {
        val rawIds = playlistIds.map { it.removePrefix(OfflinePlaylists.PREFIX) }
        val result = OfflinePlaylists.add(rawIds, songs)
        onResult(result.added, result.alreadyThere, 0)
    }

    fun removeFromPlaylist(browseId: String, song: Song) {
        OfflinePlaylists.remove(browseId, song)
        reloadLocalDetail(browseId)
    }

    // ── Local Search ───────────────────────────────────────────────────────

    private val _query = MutableStateFlow("")
    val query: StateFlow<String> = _query.asStateFlow()

    private val _results = MutableStateFlow<UiState<List<SearchResult>>>(UiState.Success(emptyList()))
    val results: StateFlow<UiState<List<SearchResult>>> = _results.asStateFlow()

    private val _searchScrollReset = MutableStateFlow(0)
    val searchScrollReset: StateFlow<Int> = _searchScrollReset.asStateFlow()

    val searchHistory: StateFlow<List<SearchHistoryEntity>> = SearchHistory.recent

    fun onQueryChange(newQuery: String) {
        _query.value = newQuery
        runLocalSearch(newQuery)
    }

    fun submitSearch(rawQuery: String = _query.value) {
        val q = rawQuery.trim()
        _query.value = q
        if (q.isNotEmpty()) {
            SearchHistory.record(
                SearchHistoryEntity(
                    id = "query:${q.lowercase()}",
                    title = q,
                    subtitle = "",
                    artworkUrl = null,
                    entityType = com.music.bitchord.data.model.EntityType.OTHER,
                ),
            )
            _searchScrollReset.update { it + 1 }
        }
        runLocalSearch(q)
    }

    fun searchFor(query: String) {
        submitSearch(query)
    }

    fun removeSearchHistoryItem(id: String) = SearchHistory.remove(id)

    fun clearSearchHistory() = SearchHistory.clear()

    private fun runLocalSearch(rawQuery: String) {
        val q = rawQuery.trim()
        if (q.isEmpty()) {
            _results.value = UiState.Success(emptyList())
            return
        }
        val songs = _localSongs.value
        val items = ArrayList<SearchResult>()

        // Matching albums, artists, folders, and playlists
        LocalGroups.albumsOf(LOCAL_MUSIC_ID, songs)
            .filter { it.title.contains(q, ignoreCase = true) || it.subtitle.contains(q, ignoreCase = true) }
            .take(8)
            .forEach { group ->
                items += SearchResult.Browse(group.toBrowseItem())
            }
        LocalGroups.artistsOf(LOCAL_MUSIC_ID, songs)
            .filter { it.title.contains(q, ignoreCase = true) }
            .take(8)
            .forEach { group ->
                items += SearchResult.Browse(group.toBrowseItem())
            }
        OfflinePlaylists.playlists.value
            .filter { it.title.contains(q, ignoreCase = true) }
            .take(8)
            .forEach { pl ->
                items += SearchResult.Browse(pl.toGroup().toBrowseItem())
            }
        songs.filter { it.matchesSearch(q) }
            .forEach { song -> items += SearchResult.Track(song) }

        _results.value = UiState.Success(items)
    }

    // ── Local Playback History ─────────────────────────────────────────────

    private val _history = MutableStateFlow<UiState<List<Song>>>(UiState.Success(emptyList()))
    val history: StateFlow<UiState<List<Song>>> = _history.asStateFlow()

    fun loadHistory() {
        viewModelScope.launch {
            _history.value = UiState.Loading
            runCatching {
                val summary = ListeningStats.summary(ReplayPeriod.ALL_TIME)
                summary.songs.map { it.song }
            }.fold(
                onSuccess = { _history.value = UiState.Success(it) },
                onFailure = { _history.value = UiState.Success(emptyList()) },
            )
        }
    }

    // ── Embedded / Sidecar Lyrics ──────────────────────────────────────────

    private val _lyrics = MutableStateFlow<UiState<List<LyricLine>>>(UiState.Success(emptyList()))
    val lyrics: StateFlow<UiState<List<LyricLine>>> = _lyrics.asStateFlow()

    private val _lyricsChecked = MutableStateFlow<String?>(null)
    val lyricsChecked: StateFlow<String?> = _lyricsChecked.asStateFlow()

    private var lyricsJob: Job? = null

    fun loadLyrics(song: Song, force: Boolean = false) {
        val uri = song.localUri ?: song.videoId
        if (!force && _lyricsChecked.value == uri && _lyrics.value is UiState.Success) return
        lyricsJob?.cancel()
        _lyrics.value = UiState.Loading
        _lyricsChecked.value = uri
        lyricsJob = viewModelScope.launch {
            val lines = runCatching {
                EmbeddedLyrics.forUri(getApplication(), uri)
            }.getOrNull().orEmpty()
            _lyrics.value = UiState.Success(lines)
        }
    }

    // ── Navigation & Detail Stack ──────────────────────────────────────────

    private val _detailStack = MutableStateFlow<List<DetailPage>>(emptyList())
    val detailStack: StateFlow<List<DetailPage>> = _detailStack.asStateFlow()

    val navigator = AppNavigator(
        detailDepth = { _detailStack.value.size },
        popDetail = ::popDetail,
        clearDetails = ::clearDetails,
    )

    fun openDetail(
        browseId: String,
        title: String,
        subtitle: String = "",
        thumbnailUrl: String? = null,
        type: BrowseType = BrowseType.OTHER,
    ) {
        val songs = resolveLocalSongs(browseId)
        val page = DetailPage(
            browseId = browseId,
            title = title,
            subtitle = subtitle,
            thumbnailUrl = thumbnailUrl ?: songs.firstNotNullOfOrNull { it.thumbnailUrl },
            type = type,
            songs = UiState.Success(songs),
        )
        _detailStack.update { it + page }
    }

    fun openLocalGroup(group: LocalGroup) {
        val page = DetailPage(
            browseId = group.browseId,
            title = group.title,
            subtitle = group.subtitle,
            thumbnailUrl = group.thumbnailUrl ?: group.songs.firstNotNullOfOrNull { it.thumbnailUrl },
            type = group.type,
            songs = UiState.Success(group.songs),
        )
        _detailStack.update { it + page }
    }

    fun popDetail(): Boolean {
        val current = _detailStack.value
        if (current.isEmpty()) return false
        _detailStack.value = current.dropLast(1)
        return true
    }

    fun clearDetails() {
        _detailStack.value = emptyList()
    }

    fun retitleDetail(browseId: String, title: String) {
        _detailStack.update { stack ->
            stack.map { if (it.browseId == browseId) it.copy(title = title) else it }
        }
    }

    fun reloadLocalDetail(browseId: String) {
        val songs = resolveLocalSongs(browseId)
        _detailStack.update { stack ->
            stack.map { page ->
                if (page.browseId == browseId) {
                    page.copy(
                        songs = UiState.Success(songs),
                        thumbnailUrl = page.thumbnailUrl ?: songs.firstNotNullOfOrNull { it.thumbnailUrl },
                    )
                } else {
                    page
                }
            }
        }
    }

    private fun refreshOpenLocalDetails(allSongs: List<Song>) {
        _detailStack.update { stack ->
            stack.map { page ->
                if (page.browseId.startsWith("local:")) {
                    val refreshed = resolveLocalSongs(page.browseId, allSongs)
                    page.copy(songs = UiState.Success(refreshed))
                } else {
                    page
                }
            }
        }
    }

    private fun resolveLocalSongs(browseId: String, allSongs: List<Song> = _localSongs.value): List<Song> {
        if (OfflinePlaylists.isOfflinePlaylist(browseId)) {
            return OfflinePlaylists.get(browseId)?.songs.orEmpty()
        }
        return when {
            browseId == LOCAL_MUSIC_ID -> allSongs
            browseId.startsWith("local:") -> LocalGroups.songsOf(browseId, allSongs)
            else -> emptyList()
        }
    }

    // ── Playback Context Hook (no-op for local-only playback) ──────────────

    private var pendingPlaybackContext: String? = null

    fun takePlaybackContext(): String? = pendingPlaybackContext.also { pendingPlaybackContext = null }

    // ── Combined Local Library Groups ──────────────────────────────────────

    val localPlaylistsGroups: StateFlow<List<LocalGroup>> = OfflinePlaylists.playlists
        .map { list -> list.map { it.toGroup() } }
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    companion object {
        const val LOCAL_MUSIC_ID = "local:device"
    }
}

private fun LocalGroup.toBrowseItem(): BrowseItem = BrowseItem(
    browseId = browseId,
    title = title,
    subtitle = subtitle,
    thumbnailUrl = thumbnailUrl ?: songs.firstNotNullOfOrNull { it.thumbnailUrl },
    type = type,
)
