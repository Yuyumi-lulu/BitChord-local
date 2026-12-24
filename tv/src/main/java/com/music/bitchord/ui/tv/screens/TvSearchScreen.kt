package com.music.bitchord.ui.tv.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Search
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.media3.session.MediaController
import com.music.bitchord.data.model.BrowseItem
import com.music.bitchord.data.model.BrowseType
import com.music.bitchord.data.model.EntityType
import com.music.bitchord.data.model.SearchHistoryEntity
import com.music.bitchord.data.model.SearchResult
import com.music.bitchord.data.model.Song
import com.music.bitchord.data.model.UiState
import com.music.bitchord.playback.playSongs
import com.music.bitchord.ui.MainViewModel
import com.music.bitchord.ui.tv.components.TvActivityIndicator
import com.music.bitchord.ui.tv.components.TvButton
import com.music.bitchord.ui.tv.components.TvChromeScrollEffect
import com.music.bitchord.ui.tv.components.TvEmptyState
import com.music.bitchord.ui.tv.components.TvErrorState
import com.music.bitchord.ui.tv.components.TvLockup
import com.music.bitchord.ui.tv.components.TvShelf
import com.music.bitchord.ui.tv.components.TvShelfTitle
import com.music.bitchord.ui.tv.components.TvSongRow
import com.music.bitchord.ui.tv.components.TvTextField
import com.music.bitchord.ui.tv.dialogs.TvSongMenu
import com.music.bitchord.ui.tv.theme.TvDimensions
import kotlinx.coroutines.launch

@Composable
fun TvSearchScreen(
    viewModel: MainViewModel,
    mediaController: MediaController?,
    onNavigateToDetail: (browseId: String, title: String, subtitle: String, thumbnailUrl: String?, type: BrowseType) -> Unit,
    onNavigateToNowPlaying: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val query by viewModel.query.collectAsState()
    val resultsState by viewModel.results.collectAsState()
    val history by viewModel.searchHistory.collectAsState()
    val keyboard = LocalSoftwareKeyboardController.current
    val scope = rememberCoroutineScope()
    var menuSong by remember { mutableStateOf<Song?>(null) }

    val listState = rememberLazyListState()
    TvChromeScrollEffect(listState)

    val playSong: (Song) -> Unit = { song ->
        scope.launch { mediaController?.playSongs(listOf(song), 0) }
        onNavigateToNowPlaying()
    }
    val openBrowse: (BrowseItem) -> Unit = { item ->
        onNavigateToDetail(item.browseId, item.title, item.subtitle, item.thumbnailUrl, item.type)
    }

    val results = (resultsState as? UiState.Success)?.data
    val deduped = remember(results) { results?.deduplicated().orEmpty() }

    LazyColumn(
        state = listState,
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(top = TvDimensions.ContentTop, bottom = 45.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        item(key = "field") {
            Column(
                modifier = Modifier.padding(horizontal = TvDimensions.SafeMarginHorizontal),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                TvTextField(
                    value = query,
                    onValueChange = viewModel::onQueryChange,
                    placeholder = "Search Local Songs, Albums & Artists",
                    leadingIcon = Icons.Rounded.Search,
                    imeAction = ImeAction.Search,
                    onImeAction = {
                        keyboard?.hide()
                        viewModel.submitSearch()
                    },
                    modifier = Modifier.widthIn(max = 576.dp),
                )
                Spacer(modifier = Modifier.height(11.dp))
            }
        }

        when (val state = resultsState) {
            null -> idleContent(
                history = history,
                onHistory = { entity ->
                    val type = when (entity.entityType) {
                        EntityType.ALBUM -> BrowseType.ALBUM
                        EntityType.ARTIST -> BrowseType.ARTIST
                        EntityType.PLAYLIST -> BrowseType.PLAYLIST
                        EntityType.TRACK -> null
                        else -> BrowseType.OTHER
                    }
                    when {
                        type != null -> onNavigateToDetail(entity.id, entity.title, entity.subtitle, entity.artworkUrl, type)
                        entity.id.startsWith("q:") || entity.id.isBlank() -> viewModel.searchFor(entity.title)
                        else -> playSong(
                            Song(
                                videoId = entity.id,
                                title = entity.title,
                                artist = entity.subtitle,
                                thumbnailUrl = entity.artworkUrl,
                            ),
                        )
                    }
                },
                onClearHistory = viewModel::clearSearchHistory,
            )
            UiState.Loading -> item(key = "loading") {
                Box(Modifier.fillMaxWidth().padding(top = 48.dp), contentAlignment = Alignment.Center) {
                    TvActivityIndicator()
                }
            }
            is UiState.Error -> item(key = "error") {
                TvErrorState(message = state.message, onRetry = viewModel::submitSearch, modifier = Modifier.height(256.dp))
            }
            is UiState.Success -> if (deduped.isEmpty()) {
                item(key = "empty") {
                    TvEmptyState(
                        title = "No Results",
                        message = "Nothing in your local library matched “$query”.",
                        modifier = Modifier.height(256.dp),
                    )
                }
            } else {
                groupedResults(deduped, playSong, openBrowse, onSongMenu = { menuSong = it })
            }
        }
    }

    menuSong?.let { song ->
        TvSongMenu(
            song = song,
            viewModel = viewModel,
            mediaController = mediaController,
            onNavigateToDetail = onNavigateToDetail,
            onDismiss = { menuSong = null },
        )
    }
}

private fun LazyListScope.idleContent(
    history: List<SearchHistoryEntity>,
    onHistory: (SearchHistoryEntity) -> Unit,
    onClearHistory: () -> Unit,
) {
    if (history.isEmpty()) {
        item(key = "idleEmpty") {
            TvEmptyState(
                title = "Search Your Library",
                message = "Find local songs, albums, artists and playlists.",
                modifier = Modifier.height(240.dp),
            )
        }
        return
    }
    item(key = "recentTitle") {
        TvShelfTitle(
            title = "Recent Searches",
            trailing = { TvButton(text = "Clear", onClick = onClearHistory) },
            modifier = Modifier.padding(top = 6.dp, bottom = 5.dp),
        )
    }
    items(history.chunked(GridColumns), key = { row -> "recent:" + row.first().let { "${it.entityType}:${it.id}:${it.title}" } }) { row ->
        TvGridRow(count = row.size) { index, cell ->
            val entity = row[index]
            TvLockup(
                title = entity.title,
                subtitle = entity.subtitle.takeIf { it.isNotBlank() },
                artworkUrl = entity.artworkUrl,
                circle = entity.entityType == EntityType.ARTIST,
                width = Dp.Unspecified,
                onClick = { onHistory(entity) },
                modifier = cell,
            )
        }
    }
}

private const val GridColumns = 5

@Composable
private fun TvGridRow(count: Int, cell: @Composable RowScope.(index: Int, cell: Modifier) -> Unit) {
    Row(
        modifier = Modifier.padding(horizontal = TvDimensions.SafeMarginHorizontal, vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(TvDimensions.CardSpacing),
    ) {
        repeat(count) { index -> cell(index, Modifier.weight(1f)) }
        repeat(GridColumns - count) { Spacer(Modifier.weight(1f)) }
    }
}

private fun LazyListScope.groupedResults(
    results: List<SearchResult>,
    onPlaySong: (Song) -> Unit,
    onOpen: (BrowseItem) -> Unit,
    onSongMenu: (Song) -> Unit,
) {
    val songs = results.mapNotNull { it.song() }
    val browse = results.filterIsInstance<SearchResult.Browse>().map { it.item }

    if (songs.isNotEmpty()) {
        item(key = "songsTitle") { TvShelfTitle(title = "Songs") }
        songGrid(songs, onPlaySong, onSongMenu, keyPrefix = "song")
    }
    listOf(
        BrowseType.ARTIST to "Artists",
        BrowseType.ALBUM to "Albums",
        BrowseType.PLAYLIST to "Playlists",
        BrowseType.OTHER to "More",
    ).forEach { (type, title) ->
        val group = browse.filter { it.type == type }
        if (group.isNotEmpty()) {
            item(key = "group:$type") {
                TvShelf(title = title, items = group, key = { it.browseId }) { item ->
                    TvLockup(
                        title = item.title,
                        subtitle = if (type == BrowseType.ARTIST) null else item.subtitle,
                        artworkUrl = item.thumbnailUrl,
                        circle = type == BrowseType.ARTIST,
                        width = if (type == BrowseType.ARTIST) 120.dp else 131.dp,
                        onClick = { onOpen(item) },
                    )
                }
            }
        }
    }
}

private fun LazyListScope.songGrid(
    songs: List<Song>,
    onPlaySong: (Song) -> Unit,
    onSongMenu: (Song) -> Unit,
    keyPrefix: String,
) {
    items(songs.chunked(3), key = { row -> "$keyPrefix:${row.first().videoId}" }) { row ->
        Row(
            modifier = Modifier.padding(horizontal = TvDimensions.SafeMarginHorizontal - 11.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            row.forEach { song ->
                TvSongRow(
                    song = song,
                    showArtwork = true,
                    onClick = { onPlaySong(song) },
                    onLongClick = { onSongMenu(song) },
                    modifier = Modifier.weight(1f),
                )
            }
            repeat(3 - row.size) { Spacer(Modifier.weight(1f)) }
        }
    }
}

private fun SearchResult.song(): Song? = when (this) {
    is SearchResult.TopTrack -> song
    is SearchResult.Track -> song
    is SearchResult.Browse -> null
}

private fun List<SearchResult>.deduplicated(): List<SearchResult> {
    val ids = HashSet<String>()
    val names = HashSet<String>()
    return filter { result ->
        when (result) {
            is SearchResult.Browse -> result.item.browseId.isBlank() || ids.add("b:" + result.item.browseId)
            else -> {
                val song = result.song() ?: return@filter true
                val name = song.title.trim().lowercase() + "|" + song.artist.trim().lowercase()
                (song.videoId.isBlank() || ids.add("t:" + song.videoId)) && names.add(name)
            }
        }
    }
}
