package com.music.bitchord.ui.tv.screens

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.media3.session.MediaController
import com.music.bitchord.data.LocalGroup
import com.music.bitchord.data.LocalGroups
import com.music.bitchord.data.model.BrowseType
import com.music.bitchord.data.model.LikeStatus
import com.music.bitchord.data.model.Song
import com.music.bitchord.data.model.UiState
import com.music.bitchord.playback.PlayerState
import com.music.bitchord.playback.playSongs
import com.music.bitchord.ui.MainViewModel
import com.music.bitchord.ui.tv.components.TvActivityIndicator
import com.music.bitchord.ui.tv.components.TvButton
import com.music.bitchord.ui.tv.components.TvChromePinned
import com.music.bitchord.ui.tv.components.TvEmptyState
import com.music.bitchord.ui.tv.components.TvErrorState
import com.music.bitchord.ui.tv.components.TvListRow
import com.music.bitchord.ui.tv.components.TvLockup
import com.music.bitchord.ui.tv.components.TvSongRow
import com.music.bitchord.ui.tv.dialogs.TvSongMenu
import com.music.bitchord.ui.tv.theme.TvDimensions
import kotlinx.coroutines.launch

/** One entry in the local Library sidebar. */
private enum class LibraryCategory(val key: String, val title: String) {
    Songs("songs", "Songs"),
    Albums("albums", "Albums"),
    Artists("artists", "Artists"),
    Folders("folders", "Folders"),
    Playlists("playlists", "Playlists"),
    Liked("liked", "Liked Songs"),
    RecentlyPlayed("recent", "Recently Played"),
}

/**
 * Local Library on TV: categories down the left (Songs, Albums, Artists,
 * Folders, Playlists, Liked Songs, Recently Played) and the focused one's
 * contents on the right.
 */
@Composable
fun TvLibraryScreen(
    viewModel: MainViewModel,
    mediaController: MediaController?,
    playerState: PlayerState,
    onNavigateToDetail: (browseId: String, title: String, subtitle: String, thumbnailUrl: String?, type: BrowseType) -> Unit,
    onNavigateToNowPlaying: () -> Unit,
    modifier: Modifier = Modifier,
) {
    TvChromePinned()
    val localSongs by viewModel.localSongs.collectAsState()
    val loading by viewModel.localSongsLoading.collectAsState()
    val likeStatuses by viewModel.likeStatuses.collectAsState()
    val playlists by viewModel.localPlaylistsGroups.collectAsState()
    val scope = rememberCoroutineScope()
    var menuSong by remember { mutableStateOf<Song?>(null) }

    var hasPermission by remember { mutableStateOf(viewModel.hasStoragePermission()) }
    val permissions = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        arrayOf(Manifest.permission.READ_MEDIA_AUDIO)
    } else {
        arrayOf(Manifest.permission.READ_EXTERNAL_STORAGE)
    }
    val permissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
        hasPermission = viewModel.hasStoragePermission()
        if (hasPermission) viewModel.reloadLocalSongs()
    }

    LaunchedEffect(hasPermission) {
        if (hasPermission && localSongs.isEmpty()) viewModel.reloadLocalSongs()
    }

    val albums = remember(localSongs) { LocalGroups.albumsOf("local:all", localSongs) }
    val artists = remember(localSongs) { LocalGroups.artistsOf("local:all", localSongs) }
    val folders = remember(localSongs) { LocalGroups.foldersOf("local:all", localSongs) }
    val likedSongs = remember(localSongs, likeStatuses) {
        localSongs.filter { likeStatuses[it.localUri ?: it.videoId] == LikeStatus.LIKE }
    }

    var selectedKey by rememberSaveable { mutableStateOf(LibraryCategory.Songs.key) }
    val selected = LibraryCategory.entries.firstOrNull { it.key == selectedKey } ?: LibraryCategory.Songs

    val play: (List<Song>, Int) -> Unit = { songs, index ->
        scope.launch { mediaController?.playSongs(songs, index) }
        onNavigateToNowPlaying()
    }
    val openGroup: (LocalGroup, BrowseType) -> Unit = { group, type ->
        viewModel.openLocalGroup(group)
        onNavigateToDetail(group.browseId, group.title, group.subtitle, group.thumbnailUrl, type)
    }

    Row(
        modifier = modifier
            .fillMaxSize()
            .padding(top = TvDimensions.ContentTop),
    ) {
        LazyColumn(
            modifier = Modifier
                .width(240.dp)
                .fillMaxHeight(),
            contentPadding = PaddingValues(start = TvDimensions.SafeMarginHorizontal - 10.dp, end = 6.dp, bottom = 32.dp, top = 5.dp),
            verticalArrangement = Arrangement.spacedBy(3.dp),
        ) {
            items(LibraryCategory.entries, key = { it.key }) { category ->
                TvListRow(
                    title = category.title,
                    resting = if (category == selected) Color.White.copy(alpha = 0.12f) else Color.Transparent,
                    onFocused = { selectedKey = category.key },
                    onClick = { selectedKey = category.key },
                )
            }
        }

        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxHeight(),
        ) {
            when {
                !hasPermission && selected != LibraryCategory.RecentlyPlayed && selected != LibraryCategory.Playlists -> {
                    TvEmptyState(
                        title = "Allow Access to Music",
                        message = "BitChord needs permission to read music on this TV and on connected USB drives.",
                        action = { TvButton(text = "Allow Access", onClick = { permissionLauncher.launch(permissions) }) },
                    )
                }
                loading && localSongs.isEmpty() && selected != LibraryCategory.RecentlyPlayed && selected != LibraryCategory.Playlists -> {
                    TvPaneLoading()
                }
                else -> when (selected) {
                    LibraryCategory.Songs -> TvLibrarySongs(
                        songs = localSongs,
                        playingId = playerState.song?.videoId,
                        isPlaying = playerState.isPlaying,
                        onPlay = play,
                        onSongMenu = { menuSong = it },
                    )
                    LibraryCategory.Albums -> TvLocalGroupGrid(
                        groups = albums,
                        emptyTitle = "No Albums",
                        circle = false,
                        onOpen = { openGroup(it, BrowseType.ALBUM) },
                    )
                    LibraryCategory.Artists -> TvLocalGroupGrid(
                        groups = artists,
                        emptyTitle = "No Artists",
                        circle = true,
                        onOpen = { openGroup(it, BrowseType.ARTIST) },
                    )
                    LibraryCategory.Folders -> TvLocalGroupGrid(
                        groups = folders,
                        emptyTitle = "No Folders",
                        circle = false,
                        onOpen = { openGroup(it, BrowseType.PLAYLIST) },
                    )
                    LibraryCategory.Playlists -> TvLocalGroupGrid(
                        groups = playlists,
                        emptyTitle = "No Playlists",
                        circle = false,
                        onOpen = { openGroup(it, BrowseType.PLAYLIST) },
                    )
                    LibraryCategory.Liked -> TvLibrarySongs(
                        songs = likedSongs,
                        playingId = playerState.song?.videoId,
                        isPlaying = playerState.isPlaying,
                        onPlay = play,
                        onSongMenu = { menuSong = it },
                    )
                    LibraryCategory.RecentlyPlayed -> TvRecentlyPlayed(
                        viewModel = viewModel,
                        playingId = playerState.song?.videoId,
                        isPlaying = playerState.isPlaying,
                        onPlay = play,
                        onSongMenu = { menuSong = it },
                    )
                }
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

@Composable
private fun TvRecentlyPlayed(
    viewModel: MainViewModel,
    playingId: String?,
    isPlaying: Boolean,
    onPlay: (List<Song>, Int) -> Unit,
    onSongMenu: (Song) -> Unit,
) {
    LaunchedEffect(Unit) { viewModel.loadHistory() }
    val history by viewModel.history.collectAsState()
    when (val state = history) {
        UiState.Loading -> TvPaneLoading()
        is UiState.Error -> TvErrorState(message = state.message, onRetry = { viewModel.loadHistory() })
        is UiState.Success -> if (state.data.isEmpty()) {
            TvEmptyState(title = "Nothing Played Yet", message = "Songs you play show up here.")
        } else {
            TvLibrarySongs(state.data, playingId, isPlaying, onPlay, onSongMenu)
        }
    }
}

@Composable
private fun TvLibrarySongs(
    songs: List<Song>,
    playingId: String?,
    isPlaying: Boolean,
    onPlay: (List<Song>, Int) -> Unit,
    onSongMenu: (Song) -> Unit,
) {
    if (songs.isEmpty()) {
        TvEmptyState(title = "No Songs", message = "There's nothing here yet.")
        return
    }
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = TvDimensions.SafeMarginHorizontal, top = 5.dp, bottom = 38.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        itemsIndexed(songs, key = { index, song -> "${song.videoId}#$index" }) { index, song ->
            TvSongRow(
                song = song,
                isCurrent = song.videoId == playingId,
                isPlaying = isPlaying,
                showArtwork = true,
                onClick = { onPlay(songs, index) },
                onLongClick = { onSongMenu(song) },
            )
        }
    }
}

@Composable
private fun TvLocalGroupGrid(
    groups: List<LocalGroup>,
    emptyTitle: String,
    circle: Boolean,
    onOpen: (LocalGroup) -> Unit,
) {
    if (groups.isEmpty()) {
        TvEmptyState(title = emptyTitle, message = "There's nothing here yet.")
        return
    }
    LazyVerticalGrid(
        columns = GridCells.Adaptive(120.dp),
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 22.dp, end = TvDimensions.SafeMarginHorizontal, top = 11.dp, bottom = 38.dp),
        horizontalArrangement = Arrangement.spacedBy(TvDimensions.CardSpacing),
        verticalArrangement = Arrangement.spacedBy(18.dp),
    ) {
        items(groups, key = { it.browseId }) { group ->
            TvLockup(
                title = group.title,
                subtitle = if (circle) null else group.subtitle,
                artworkUrl = group.thumbnailUrl,
                circle = circle,
                width = 120.dp,
                onClick = { onOpen(group) },
            )
        }
    }
}

@Composable
private fun TvPaneLoading() {
    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        TvActivityIndicator()
    }
}
