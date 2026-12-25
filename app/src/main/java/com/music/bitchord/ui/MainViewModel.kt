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
import com.music.bitchord.data.stats.TrackEntry
import com.music.bitchord.data.toGroup
import com.music.bitchord.ui.navigation.AppNavigator
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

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

    val localAlbums: StateFlow<List<LocalGroup>> = _localSongs
        .map { songs -> LocalGroups.albumsOf(LOCAL_MUSIC_ID, songs) }
        .flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val localArtists: StateFlow<List<LocalGroup>> = _localSongs
        .map { songs -> LocalGroups.artistsOf(LOCAL_MUSIC_ID, songs) }
        .flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val localFolders: StateFlow<List<LocalGroup>> = _localSongs
        .map { songs -> LocalGroups.foldersOf(LOCAL_MUSIC_ID, songs) }
        .flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val recentlyAddedAlbums: StateFlow<List<LocalGroup>> = localAlbums
        .map { albums ->
            albums.sortedByDescending { group ->
                group.songs.maxOfOrNull { it.localDateAddedSeconds ?: it.localDateModifiedSeconds ?: 0L } ?: 0L
            }.take(20)
        }
        .flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val recentlyAddedSongs: StateFlow<List<Song>> = _localSongs
        .map { songs ->
            songs.sortedByDescending { it.localDateAddedSeconds ?: it.localDateModifiedSeconds ?: 0L }
                .take(30)
        }
        .flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    private val _recentSongs = MutableStateFlow<List<Song>>(emptyList())
    val recentSongs: StateFlow<List<Song>> = _recentSongs.asStateFlow()

    private var scanJob: Job? = null
    private var searchJob: Job? = null
    private var recentJob: Job? = null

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
                refreshRecentSongs()
            } finally {
                _localSongsLoading.value = false
            }
        }
    }

    fun refreshRecentSongs() {
        recentJob?.cancel()
        recentJob = viewModelScope.launch {
            val resolved = runCatching {
                val entries = ListeningStats.recentTracks(60)
                withContext(Dispatchers.Default) {
                    resolveRecentSongs(entries, _localSongs.value)
                }
            }.getOrDefault(emptyList())
            _recentSongs.value = resolved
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
        runLocalSearch(newQuery, immediate = false)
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
        runLocalSearch(q, immediate = true)
    }

    fun searchFor(query: String) {
        submitSearch(query)
    }

    fun removeSearchHistoryItem(id: String) = SearchHistory.remove(id)

    fun clearSearchHistory() = SearchHistory.clear()

    private fun runLocalSearch(rawQuery: String, immediate: Boolean) {
        searchJob?.cancel()
        val q = rawQuery.trim()
        if (q.isEmpty()) {
            _results.value = UiState.Success(emptyList())
            return
        }
        searchJob = viewModelScope.launch {
            if (!immediate) delay(80L)
            val songs = _localSongs.value
            val albums = localAlbums.value
            val artists = localArtists.value
            val playlists = OfflinePlaylists.playlists.value
            val computed = withContext(Dispatchers.Default) {
                val items = ArrayList<SearchResult>()
                albums
                    .filter { it.title.contains(q, ignoreCase = true) || it.subtitle.contains(q, ignoreCase = true) }
                    .take(8)
                    .forEach { group ->
                        items += SearchResult.Browse(group.toBrowseItem())
                    }
                artists
                    .filter { it.title.contains(q, ignoreCase = true) }
                    .take(8)
                    .forEach { group ->
                        items += SearchResult.Browse(group.toBrowseItem())
                    }
                playlists
                    .filter { it.title.contains(q, ignoreCase = true) }
                    .take(8)
                    .forEach { pl ->
                        items += SearchResult.Browse(pl.toGroup().toBrowseItem())
                    }
                songs.filter { it.matchesSearch(q) }
                    .forEach { song -> items += SearchResult.Track(song) }
                items
            }
            _results.value = UiState.Success(computed)
        }
    }

    // ── Local Playback History ─────────────────────────────────────────────

    private val _history = MutableStateFlow<UiState<List<Song>>>(UiState.Success(emptyList()))
    val history: StateFlow<UiState<List<Song>>> = _history.asStateFlow()

    fun loadHistory() {
        viewModelScope.launch {
            _history.value = UiState.Loading
            runCatching {
                val entries = ListeningStats.recentTracks(100)
                withContext(Dispatchers.Default) {
                    resolveRecentSongs(entries, _localSongs.value)
                }
            }.fold(
                onSuccess = { resolved ->
                    _recentSongs.value = resolved.take(60)
                    _history.value = UiState.Success(resolved)
                },
                onFailure = { _history.value = UiState.Success(emptyList()) },
            )
        }
    }

    private fun resolveRecentSongs(entries: List<TrackEntry>, library: List<Song>): List<Song> {
        if (entries.isEmpty()) return emptyList()
        val byId = HashMap<String, Song>(library.size * 2)
        val byName = HashMap<Pair<String, String>, Song>(library.size)
        library.forEach { song ->
            byId.putIfAbsent(song.videoId, song)
            song.localUri?.let { byId.putIfAbsent(it, song) }
            byName.putIfAbsent(
                song.title.trim().lowercase() to song.artist.trim().lowercase(),
                song,
            )
        }
        val seen = HashSet<String>()
        val result = ArrayList<Song>(entries.size)
        entries.forEach { entry ->
            val matched = byId[entry.id]
                ?: byName[entry.title.trim().lowercase() to entry.artist.trim().lowercase()]
            val song = matched ?: entry.takeIf {
                it.id.startsWith("content://") || it.id.startsWith("file://")
            }?.let {
                Song(
                    videoId = it.id,
                    title = it.title,
                    artist = it.artist,
                    thumbnailUrl = it.art,
                    albumName = it.album,
                    albumId = it.albumId,
                    artistId = it.artistId,
                    localUri = it.id,
                )
            }
            if (song != null && seen.add(song.localUri ?: song.videoId)) {
                result.add(song)
            }
        }
        return result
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
