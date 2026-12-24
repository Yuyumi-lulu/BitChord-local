package com.music.bitchord

import android.Manifest
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.provider.DocumentsContract
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.LocalOverscrollFactory
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Equalizer
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.drawscope.ContentDrawScope
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.media3.common.Player
import com.music.bitchord.data.LocalGroup
import com.music.bitchord.data.LocalGroups
import com.music.bitchord.data.LocalMediaRepository
import com.music.bitchord.data.OfflinePlaylists
import com.music.bitchord.data.lyrics.EmbeddedLyrics
import com.music.bitchord.data.model.BrowseItem
import com.music.bitchord.data.model.BrowseType
import com.music.bitchord.data.model.DetailPage
import com.music.bitchord.data.model.LikeStatus
import com.music.bitchord.data.model.SearchFilter
import com.music.bitchord.data.model.Song
import com.music.bitchord.data.model.UiState
import com.music.bitchord.data.settings.AppSettings
import com.music.bitchord.data.settings.BitPerfectMode
import com.music.bitchord.data.settings.LocalMusicSort
import com.music.bitchord.data.settings.ThemeMode
import com.music.bitchord.playback.PlaybackPosition
import com.music.bitchord.playback.MusicLink
import com.music.bitchord.playback.PlayerDeepLink
import com.music.bitchord.playback.QueueShuffle
import com.music.bitchord.playback.playSongs
import com.music.bitchord.playback.rememberMediaController
import com.music.bitchord.playback.rememberPlayerState
import com.music.bitchord.playback.toMediaItem
import com.music.bitchord.ui.AppUiHost
import com.music.bitchord.ui.AndroidAppUiHost
import com.music.bitchord.ui.MainViewModel
import com.music.bitchord.ui.components.AppLanguageDialog
import com.music.bitchord.ui.components.BottomTab
import com.music.bitchord.ui.components.BrowseActionsMenu
import com.music.bitchord.ui.components.BrowseTarget
import com.music.bitchord.ui.components.FloatingBottomBar
import com.music.bitchord.ui.components.FrostedTopBar
import com.music.bitchord.ui.components.LocalAppBackdrop
import com.music.bitchord.ui.components.LocalLiquidGlassEnabled
import com.music.bitchord.ui.components.MiniPlayer
import com.music.bitchord.ui.components.PlaylistPickerSheet
import com.music.bitchord.ui.components.QueuePlaylistPicker
import com.music.bitchord.ui.components.SongActionsMenu
import com.music.bitchord.ui.components.backdrop.backdrops.LayerBackdrop
import com.music.bitchord.ui.components.backdrop.backdrops.layerBackdrop
import com.music.bitchord.ui.components.backdrop.backdrops.rememberLayerBackdrop
import com.music.bitchord.ui.utils.rememberIosOverscrollFactory
import com.music.bitchord.ui.navigation.AppDestination
import com.music.bitchord.ui.navigation.AppRoute
import com.music.bitchord.ui.player.AndroidPlayerHost
import com.music.bitchord.ui.player.NowPlayingScreen
import com.music.bitchord.ui.player.PlayerHost
import com.music.bitchord.ui.player.PlayerPlatform
import com.music.bitchord.ui.replay.ReplayScreen
import com.music.bitchord.ui.replay.rememberReplayState
import com.music.bitchord.ui.screens.DetailScreen
import com.music.bitchord.ui.screens.EqualizerPresetPage
import com.music.bitchord.ui.screens.EqualizerScreen
import com.music.bitchord.ui.screens.HistoryScreen
import com.music.bitchord.ui.screens.LocalFolder
import com.music.bitchord.ui.screens.LocalFolderState
import com.music.bitchord.ui.screens.LocalFolderTab
import com.music.bitchord.ui.screens.SearchScreen
import com.music.bitchord.ui.screens.SettingsChoicePage
import com.music.bitchord.ui.screens.SettingsScreen
import com.music.bitchord.ui.theme.BitChordTheme
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.hazeSource
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Local-files-only MainActivity for BitChord.
 *
 * Lands directly on the device's Local Library (Songs, Artists, Albums,
 * Playlists, Folders), with offline Search, History, Replay, Equalizer,
 * Settings, MiniPlayer, and full NowPlayingScreen.
 */
class MainActivity : AppCompatActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        PlayerDeepLink.consume(intent)
        MusicLink.consume(intent)

        setContent {
            val theme by AppSettings.themeMode.collectAsStateWithLifecycle()
            val appFont by AppSettings.appFont.collectAsStateWithLifecycle()
            val liquidGlassEnabled by AppSettings.liquidGlass.collectAsStateWithLifecycle()
            val iosOverscrollFactory = rememberIosOverscrollFactory()

            val darkTheme = when (theme) {
                ThemeMode.SYSTEM -> isSystemInDarkTheme()
                ThemeMode.LIGHT -> false
                ThemeMode.DARK -> true
            }

            BitChordTheme(darkTheme = darkTheme, font = appFont) {
                val windowBackground = MaterialTheme.colorScheme.background
                val paintBackdrop: ContentDrawScope.() -> Unit = remember(windowBackground) {
                    {
                        drawRect(windowBackground)
                        drawContent()
                    }
                }
                val appBackdrop = rememberLayerBackdrop(onDraw = paintBackdrop)
                CompositionLocalProvider(
                    LocalOverscrollFactory provides iosOverscrollFactory,
                    LocalLiquidGlassEnabled provides liquidGlassEnabled,
                    LocalAppBackdrop provides appBackdrop,
                ) {
                    BoxWithConstraints(Modifier.fillMaxSize()) {
                        BitChordLocalApp(
                            windowWidth = maxWidth,
                            windowHeight = maxHeight,
                            appBackdrop = appBackdrop,
                        )
                    }
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        PlayerDeepLink.consume(intent)
        MusicLink.consume(intent)
    }
}

private const val TAB_LIBRARY = 0
private const val TAB_HISTORY = 1
private const val TAB_SEARCH = 2

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun BitChordLocalApp(
    windowWidth: Dp,
    windowHeight: Dp,
    appBackdrop: LayerBackdrop,
    viewModel: MainViewModel = viewModel(),
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val hazeState = remember { HazeState() }
    val controller = rememberMediaController()
    val playerState = rememberPlayerState(controller)
    val playerHost: PlayerHost = remember(context) { AndroidPlayerHost(context).also { PlayerPlatform.install(it) } }
    val appUiHost: AppUiHost = AndroidAppUiHost

    val localSongs by viewModel.localSongs.collectAsStateWithLifecycle()
    val localSongsLoading by viewModel.localSongsLoading.collectAsStateWithLifecycle()
    val localPlaylists by viewModel.localPlaylistsGroups.collectAsStateWithLifecycle()
    val detailStack by viewModel.detailStack.collectAsStateWithLifecycle()
    val historyState by viewModel.history.collectAsStateWithLifecycle()
    val query by viewModel.query.collectAsStateWithLifecycle()
    val results by viewModel.results.collectAsStateWithLifecycle()
    val searchHistory by viewModel.searchHistory.collectAsStateWithLifecycle()
    val searchScrollReset by viewModel.searchScrollReset.collectAsStateWithLifecycle()
    val lyricsState by viewModel.lyrics.collectAsStateWithLifecycle()
    val lyricsChecked by viewModel.lyricsChecked.collectAsStateWithLifecycle()
    val likedUris by OfflinePlaylists.liked.collectAsStateWithLifecycle()
    val localSort by AppSettings.localMusicSort.collectAsStateWithLifecycle()
    val localViewType by AppSettings.localMusicViewType.collectAsStateWithLifecycle()
    val shuffleEnabled by QueueShuffle.enabled.collectAsStateWithLifecycle()

    var selectedTab by rememberSaveable { mutableIntStateOf(TAB_LIBRARY) }
    var playerExpanded by rememberSaveable { mutableStateOf(false) }
    var searchFocusRequested by remember { mutableStateOf(false) }
    var songMenuTarget by remember { mutableStateOf<Song?>(null) }
    var browseMenuTarget by remember { mutableStateOf<BrowseTarget?>(null) }
    var playlistPickerSong by remember { mutableStateOf<Song?>(null) }
    var queuePlaylistSongs by remember { mutableStateOf<List<Song>?>(null) }
    var showLanguageDialog by remember { mutableStateOf(false) }
    var showCreatePlaylistDialog by remember { mutableStateOf(false) }
    var lyricsOffsetOpen by remember { mutableStateOf(false) }
    var pendingBitPerfectMode by remember { mutableStateOf<BitPerfectMode?>(null) }
    var hasPermission by remember { mutableStateOf(LocalMediaRepository.hasStoragePermission(context)) }

    val libraryListState = rememberLazyListState()
    val historyListState = rememberLazyListState()
    val searchListState = rememberLazyListState()
    val libraryFolderState = remember { LocalFolderState() }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { granted ->
        hasPermission = granted || LocalMediaRepository.hasStoragePermission(context)
        if (hasPermission) viewModel.reloadLocalSongs()
    }

    val folderPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocumentTree(),
    ) { uri ->
        if (uri != null) {
            runCatching {
                context.contentResolver.takePersistableUriPermission(
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION,
                )
            }
            AppSettings.setLocalMusicFolderUri(uri.toString())
            viewModel.reloadLocalSongs()
        }
    }

    // Initial local library scan
    LaunchedEffect(hasPermission) {
        if (hasPermission) {
            viewModel.reloadLocalSongs()
        } else {
            val permission = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                Manifest.permission.READ_MEDIA_AUDIO
            } else {
                Manifest.permission.READ_EXTERNAL_STORAGE
            }
            permissionLauncher.launch(permission)
        }
    }

    // Handle local file / search / resume intents
    val pendingLink by MusicLink.pending.collectAsStateWithLifecycle()
    LaunchedEffect(pendingLink, controller) {
        val link = pendingLink ?: return@LaunchedEffect
        val c = controller ?: return@LaunchedEffect
        when (link) {
            is com.music.bitchord.playback.LinkRequest.LocalFile -> {
                val song = LocalMediaRepository.songFromUri(context, link.uri)
                c.playSongs(listOf(song), 0)
                playerExpanded = true
            }
            is com.music.bitchord.playback.LinkRequest.Search -> {
                selectedTab = TAB_SEARCH
                viewModel.searchFor(link.query)
            }
            com.music.bitchord.playback.LinkRequest.Resume -> {
                c.prepare()
                c.play()
                playerExpanded = true
            }
        }
        MusicLink.handled()
    }

    val deepLink by PlayerDeepLink.pending.collectAsStateWithLifecycle()
    LaunchedEffect(deepLink) {
        if (deepLink) {
            playerExpanded = true
            PlayerDeepLink.handled()
        }
    }

    // Load history when tab or route opens
    LaunchedEffect(selectedTab) {
        if (selectedTab == TAB_HISTORY) viewModel.loadHistory()
    }

    // Load embedded / sidecar lyrics when current song changes
    LaunchedEffect(playerState.song?.videoId, playerExpanded) {
        val song = playerState.song ?: return@LaunchedEffect
        if (playerExpanded) viewModel.loadLyrics(song)
    }

    val position = playerState.position

    val currentRoute = viewModel.navigator.visibleRoute()
    val currentDetail = detailStack.lastOrNull()
    val activeDestination = when {
        currentRoute != null -> AppDestination.Route(viewModel.navigator.visibleEntry()!!)
        currentDetail != null -> AppDestination.Release(currentDetail.browseId)
        else -> AppDestination.Tab(selectedTab)
    }

    BackHandler(enabled = playerExpanded || currentRoute != null || currentDetail != null || selectedTab != TAB_LIBRARY) {
        when {
            playerExpanded -> playerExpanded = false
            viewModel.navigator.pop() -> Unit
            selectedTab != TAB_LIBRARY -> selectedTab = TAB_LIBRARY
        }
    }

    val statusBarTop = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val navBarBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val topBarHeight = 56.dp
    val bottomChrome = if (playerState.song != null) 156.dp else 88.dp

    val libraryTitle = stringResource(R.string.local_music)
    val historyTitle = stringResource(R.string.history)
    val searchTitle = stringResource(R.string.search)

    val tabs = remember(libraryTitle, historyTitle, searchTitle) {
        listOf(
            BottomTab(libraryTitle, Icons.Rounded.LibraryMusic),
            BottomTab(historyTitle, Icons.Rounded.History),
            BottomTab(searchTitle, Icons.Rounded.Search),
        )
    }

    val playSongsList: (List<Song>, Int) -> Unit = { songs, index ->
        controller?.let { c ->
            scope.launch { c.playSongs(songs, index) }
        }
    }

    val shuffleSongsList: (List<Song>) -> Unit = { songs ->
        if (songs.isNotEmpty()) {
            controller?.let { c ->
                scope.launch {
                    val shuffled = songs.shuffled()
                    c.playSongs(shuffled, 0)
                }
            }
        }
    }

    val handlePlayNext: (Song) -> Unit = { song ->
        controller?.let { c ->
            scope.launch {
                val insertAt = (c.currentMediaItemIndex + 1).coerceAtMost(c.mediaItemCount)
                c.addMediaItem(insertAt, song.toMediaItem())
                Toast.makeText(context, R.string.play_next, Toast.LENGTH_SHORT).show()
            }
        }
    }

    val handleAddToQueue: (Song) -> Unit = { song ->
        controller?.let { c ->
            scope.launch {
                c.addMediaItem(song.toMediaItem())
                Toast.makeText(context, R.string.add_to_queue, Toast.LENGTH_SHORT).show()
            }
        }
    }

    val openLocalAlbum: (String) -> Unit = { albumId ->
        val group = LocalGroups.albumsOf(MainViewModel.LOCAL_MUSIC_ID, localSongs)
            .firstOrNull { it.browseId == albumId || it.title == albumId }
        if (group != null) viewModel.openLocalGroup(group)
    }

    val openLocalArtist: (String?, String) -> Unit = { artistId, artistName ->
        val group = LocalGroups.artistsOf(MainViewModel.LOCAL_MUSIC_ID, localSongs)
            .firstOrNull { it.browseId == artistId || it.title.equals(artistName, ignoreCase = true) }
        if (group != null) viewModel.openLocalGroup(group)
    }

    val showTopBar = currentRoute == null && currentDetail == null && selectedTab != TAB_SEARCH

    val libraryPage = remember(localSongs, localSongsLoading) {
        DetailPage(
            browseId = MainViewModel.LOCAL_MUSIC_ID,
            title = libraryTitle,
            subtitle = "",
            thumbnailUrl = localSongs.firstNotNullOfOrNull { it.thumbnailUrl },
            type = BrowseType.OTHER,
            songs = if (localSongsLoading && localSongs.isEmpty()) UiState.Loading else UiState.Success(localSongs),
        )
    }

    val localFolder = remember(libraryFolderState, localSort, localViewType, localPlaylists) {
        LocalFolder(
            state = libraryFolderState,
            sort = localSort,
            viewType = localViewType,
            onOpenGroup = { viewModel.openLocalGroup(it) },
            onGroupLongPress = { group ->
                browseMenuTarget = BrowseTarget(
                    browseId = group.browseId,
                    title = group.title,
                    subtitle = group.subtitle,
                    thumbnailUrl = group.thumbnailUrl,
                    type = group.type,
                    songs = group.songs,
                )
            },
            tabs = LocalFolderTab.DEVICE,
            playlists = localPlaylists,
            onCreatePlaylist = { showCreatePlaylistDialog = true },
        )
    }

    val replayActive = currentRoute == AppRoute.Replay
    val (replayState, setReplayPeriod) = rememberReplayState(active = true, pageOpen = replayActive)

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .layerBackdrop(appBackdrop)
                .hazeSource(state = hazeState),
        ) {
            AnimatedContent(
                targetState = activeDestination,
                transitionSpec = { fadeIn(tween(180)) togetherWith fadeOut(tween(140)) },
                label = "mainDestination",
            ) { dest ->
                val contentPadding = PaddingValues(
                    top = statusBarTop + if (dest is AppDestination.Tab && selectedTab == TAB_SEARCH) 0.dp else topBarHeight,
                    bottom = navBarBottom + bottomChrome,
                )
                when (dest) {
                    is AppDestination.Tab -> when (dest.index) {
                        TAB_LIBRARY -> {
                            if (!hasPermission) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .padding(contentPadding)
                                        .padding(24.dp),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Column(
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.spacedBy(12.dp),
                                    ) {
                                        Text(
                                            text = stringResource(R.string.local_music),
                                            style = MaterialTheme.typography.headlineSmall,
                                        )
                                        Text(
                                            text = "Allow access to audio files stored on this device.",
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                        Button(
                                            onClick = {
                                                val permission = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                                    Manifest.permission.READ_MEDIA_AUDIO
                                                } else {
                                                    Manifest.permission.READ_EXTERNAL_STORAGE
                                                }
                                                permissionLauncher.launch(permission)
                                            },
                                        ) {
                                            Text("Grant permission")
                                        }
                                        TextButton(onClick = { folderPicker.launch(null) }) {
                                            Text(stringResource(R.string.local_music_folder))
                                        }
                                    }
                                }
                            } else {
                                DetailScreen(
                                    page = libraryPage,
                                    currentSong = playerState.song,
                                    isPlaying = playerState.isPlaying,
                                    onSongClick = playSongsList,
                                    onSongLongPress = { songMenuTarget = it },
                                    onSongSwipe = handlePlayNext,
                                    onShuffle = shuffleSongsList,
                                    onPlay = { playSongsList(it, 0) },
                                    onSectionItemClick = {},
                                    onArtistClick = { id, name -> openLocalArtist(id, name) },
                                    onAddSuggested = {},
                                    contentPadding = contentPadding,
                                    listState = libraryListState,
                                    folder = localFolder,
                                )
                            }
                        }

                        TAB_HISTORY -> HistoryScreen(
                            state = historyState,
                            listState = historyListState,
                            onSongClick = playSongsList,
                            onSongLongPress = { songMenuTarget = it },
                            onSongSwipe = handlePlayNext,
                            onRetry = { viewModel.loadHistory() },
                            contentPadding = contentPadding,
                            currentSong = playerState.song,
                            isPlaying = playerState.isPlaying,
                        )

                        else -> SearchScreen(
                            query = query,
                            onQueryChange = viewModel::onQueryChange,
                            filter = SearchFilter.ALL,
                            currentSong = playerState.song,
                            isPlaying = playerState.isPlaying,
                            onFilterChange = {},
                            results = results,
                            loadingMore = false,
                            onLoadMore = {},
                            listState = searchListState,
                            scrollResetTrigger = searchScrollReset,
                            focusRequested = searchFocusRequested,
                            onFocusHandled = { searchFocusRequested = false },
                            onSongClick = playSongsList,
                            onSongLongPress = { songMenuTarget = it },
                            onSongSwipe = handlePlayNext,
                            onTopResultPlay = { playSongsList(listOf(it), 0) },
                            onTopResultPlaylist = { playlistPickerSong = it },
                            onBrowseClick = { item ->
                                viewModel.openDetail(
                                    browseId = item.browseId,
                                    title = item.title,
                                    subtitle = item.subtitle,
                                    thumbnailUrl = item.thumbnailUrl,
                                    type = item.type,
                                )
                            },
                            history = searchHistory,
                            suggestions = emptyList(),
                            typeaheadResults = emptyList(),
                            onSubmit = { viewModel.submitSearch() },
                            onSuggestionClick = { viewModel.searchFor(it) },
                            onHistoryClick = { viewModel.searchFor(it.title) },
                            onHistoryRemove = viewModel::removeSearchHistoryItem,
                            onHistoryClear = viewModel::clearSearchHistory,
                            contentPadding = contentPadding,
                            topPadding = statusBarTop + 12.dp,
                            searchingLibrary = true,
                        )
                    }

                    is AppDestination.Release -> {
                        val page = detailStack.firstOrNull { it.browseId == dest.browseId }
                        if (page != null) {
                            val isOfflinePlaylist = OfflinePlaylists.isOfflinePlaylist(page.browseId)
                            DetailScreen(
                                page = page,
                                currentSong = playerState.song,
                                isPlaying = playerState.isPlaying,
                                onSongClick = playSongsList,
                                onSongLongPress = { songMenuTarget = it },
                                onSongSwipe = handlePlayNext,
                                onShuffle = shuffleSongsList,
                                onPlay = { playSongsList(it, 0) },
                                onSectionItemClick = {},
                                onArtistClick = { id, name -> openLocalArtist(id, name) },
                                onAddSuggested = {},
                                contentPadding = contentPadding,

                            )
                        }
                    }

                    is AppDestination.Route -> when (val route = dest.entry.route) {
                        AppRoute.Settings -> SettingsScreen(
                            windowWidth = windowWidth,
                            onEqualizer = { viewModel.navigator.push(AppRoute.Equalizer) },
                            onOpenReplay = { viewModel.navigator.push(AppRoute.Replay) },
                            onAppLanguage = { showLanguageDialog = true },
                            onConfirmBitPerfect = { mode -> pendingBitPerfectMode = mode },
                            onConfirmFixedVolume = {},
                            onOpenSection = { category -> viewModel.navigator.push(AppRoute.SettingsSection(category)) },
                            onOpenChoice = { choice -> viewModel.navigator.push(AppRoute.SettingsChoice(choice)) },
                            contentPadding = contentPadding,
                        )

                        is AppRoute.SettingsSection -> SettingsScreen(
                            windowWidth = windowWidth,
                            onEqualizer = { viewModel.navigator.push(AppRoute.Equalizer) },
                            onOpenReplay = { viewModel.navigator.push(AppRoute.Replay) },
                            onAppLanguage = { showLanguageDialog = true },
                            onConfirmBitPerfect = { mode -> pendingBitPerfectMode = mode },
                            onConfirmFixedVolume = {},
                            onOpenSection = { category -> viewModel.navigator.push(AppRoute.SettingsSection(category)) },
                            onOpenChoice = { choice -> viewModel.navigator.push(AppRoute.SettingsChoice(choice)) },
                            section = route.category,
                            contentPadding = contentPadding,
                        )

                        is AppRoute.SettingsChoice -> SettingsChoicePage(
                            choice = route.choice,
                            onChosen = { viewModel.navigator.pop() },
                            onConfirmBitPerfect = { mode -> pendingBitPerfectMode = mode },
                            contentPadding = contentPadding,
                        )

                        AppRoute.Equalizer -> EqualizerScreen(
                            contentPadding = contentPadding,
                            onOpenPresets = { viewModel.navigator.push(AppRoute.EqualizerPresets) },
                        )

                        AppRoute.EqualizerPresets -> EqualizerPresetPage(
                            onChosen = { viewModel.navigator.pop() },
                            contentPadding = contentPadding,
                        )

                        AppRoute.History -> HistoryScreen(
                            state = historyState,
                            listState = historyListState,
                            onSongClick = playSongsList,
                            onSongLongPress = { songMenuTarget = it },
                            onSongSwipe = handlePlayNext,
                            onRetry = { viewModel.loadHistory() },
                            contentPadding = contentPadding,
                            currentSong = playerState.song,
                            isPlaying = playerState.isPlaying,
                        )

                        AppRoute.Replay -> ReplayScreen(
                            state = replayState,
                            holder = stringResource(R.string.app_name),
                            onPeriodChange = setReplayPeriod,
                            onOpenStory = {},
                            onPlaySong = { playSongsList(listOf(it), 0) },
                            onOpenArtist = { id, name -> openLocalArtist(id, name) },
                            onOpenAlbum = { id, title, _, _ -> openLocalAlbum(id ?: title) },
                            onShare = {},
                            contentPadding = contentPadding,
                        )
                    }
                }
            }
        }

        // Top Bar (Library / History / Routes)
        if (showTopBar) {
            FrostedTopBar(
                scrolled = { false },
                title = when (selectedTab) {
                    TAB_HISTORY -> historyTitle
                    else -> libraryTitle
                },
                actions = {
                    IconButton(onClick = { viewModel.navigator.push(AppRoute.Replay) }) {
                        Icon(Icons.Rounded.BarChart, contentDescription = stringResource(R.string.replay))
                    }
                    IconButton(onClick = { viewModel.navigator.push(AppRoute.Equalizer) }) {
                        Icon(Icons.Rounded.Equalizer, contentDescription = stringResource(R.string.equalizer))
                    }
                    IconButton(onClick = { viewModel.navigator.push(AppRoute.Settings) }) {
                        Icon(Icons.Rounded.Settings, contentDescription = stringResource(R.string.settings))
                    }
                },
                modifier = Modifier.align(Alignment.TopCenter),
            )
        }

        // Bottom Chrome: MiniPlayer + Glass Bottom Tab Bar
        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .padding(bottom = navBarBottom + 8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            playerState.song?.let { song ->
                MiniPlayer(
                    song = song,
                    isPlaying = playerState.isPlaying,
                    isLoading = playerState.isLoading,
                    hazeState = hazeState,
                    onPlayPause = {
                        controller?.let { c ->
                            if (c.isPlaying) c.pause() else {
                                if (c.playbackState == Player.STATE_IDLE) c.prepare()
                                c.play()
                            }
                        }
                    },
                    onNext = { controller?.seekToNextMediaItem() },
                    onPrevious = { controller?.seekToPrevious() },
                    onExpand = { playerExpanded = true },
                    modifier = Modifier.padding(horizontal = 12.dp),
                )
            }
            FloatingBottomBar(
                tabs = tabs,
                selectedIndex = selectedTab,
                onTabSelected = { index ->
                    viewModel.navigator.clear()
                    selectedTab = index
                    if (index == TAB_SEARCH) searchFocusRequested = true
                },
                hazeState = hazeState,
                modifier = Modifier.padding(horizontal = 12.dp),
            )
        }

        // Fullscreen Now Playing Sheet
        AnimatedVisibility(
            visible = playerExpanded && playerState.song != null,
            enter = slideInVertically(tween(280)) { it } + fadeIn(tween(220)),
            exit = slideOutVertically(tween(240)) { it } + fadeOut(tween(180)),
        ) {
            val song = playerState.song ?: return@AnimatedVisibility
            val liked = song.localUri?.let { it in likedUris } == true
            val lyricsLines = (lyricsState as? UiState.Success)?.data
            val lyricsUnavailable = lyricsLines != null && lyricsLines.isEmpty() && lyricsChecked == (song.localUri ?: song.videoId)
            NowPlayingScreen(
                song = song,
                isPlaying = playerState.isPlaying,
                isLoading = playerState.isLoading,
                position = position,
                durationMs = playerState.durationMs,
                audioVersionSwitching = false,
                qualityUpgraded = false,
                queue = playerState.queue,
                queueIndex = playerState.queueIndex,
                hasPrevious = playerState.hasPrevious,
                hasNext = playerState.hasNext,
                repeatMode = playerState.repeatMode,
                shuffleEnabled = shuffleEnabled,
                autoplayEnabled = false,
                signedIn = false,
                accountName = null,
                likeStatus = if (liked) LikeStatus.LIKE else LikeStatus.INDIFFERENT,
                onToggleLike = { viewModel.toggleLike(song) },
                onPlayPause = {
                    controller?.let { c ->
                        if (c.isPlaying) c.pause() else {
                            if (c.playbackState == Player.STATE_IDLE) c.prepare()
                            c.play()
                        }
                    }
                },
                onNext = { controller?.seekToNextMediaItem() },
                onPrevious = { controller?.seekToPrevious() },
                previousRestarts = { (controller?.currentPosition ?: 0L) > 3_000L },
                currentPlaybackSong = { playerState.song },
                onBlockedControl = {},
                onSeek = { ms -> controller?.seekTo(ms) },
                onSeekFraction = { frac ->
                    val dur = controller?.duration?.takeIf { it > 0 } ?: return@NowPlayingScreen
                    controller.seekTo((dur * frac).toLong())
                },
                onToggleShuffle = { controller?.let { QueueShuffle.toggle(it) } },
                onCycleRepeat = {
                    val next = when (playerState.repeatMode) {
                        Player.REPEAT_MODE_OFF -> Player.REPEAT_MODE_ALL
                        Player.REPEAT_MODE_ALL -> Player.REPEAT_MODE_ONE
                        else -> Player.REPEAT_MODE_OFF
                    }
                    AppSettings.setRepeatMode(next)
                    controller?.repeatMode = next
                },
                onToggleAutoplay = {},
                onJumpTo = { idx -> controller?.seekToDefaultPosition(idx) },
                onRemoveFromQueue = { idx -> controller?.removeMediaItem(idx) },
                onMoveInQueue = { from, to -> controller?.moveMediaItem(from, to) },
                onClearQueue = { controller?.clearMediaItems() },
                onQueueSongMenu = { _, rowSong -> songMenuTarget = rowSong },
                onQueueAddAllToPlaylist = { queuePlaylistSongs = it },
                onOpenMenu = { songMenuTarget = song },
                onOpenAlbum = { id ->
                    playerExpanded = false
                    openLocalAlbum(id)
                },
                onOpenArtist = { id, name ->
                    playerExpanded = false
                    openLocalArtist(id, name)
                },
                onOpenPlaybackSource = { playerExpanded = false },
                onListenTogether = {},
                lyrics = lyricsLines,
                lyricsUnavailable = lyricsUnavailable,
                lyricsOffsetOpen = lyricsOffsetOpen,
                onDismissLyricsOffset = { lyricsOffsetOpen = false },
                windowWidth = windowWidth,
                windowHeight = windowHeight,
            )
        }

        // Song Actions Sheet
        songMenuTarget?.let { song ->
            val liked = song.localUri?.let { it in likedUris } == true
            ModalBottomSheet(
                onDismissRequest = { songMenuTarget = null },
                sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            ) {
                SongActionsMenu(
                    song = song,
                    signedIn = false,
                    likeStatus = if (liked) LikeStatus.LIKE else LikeStatus.INDIFFERENT,
                    onPlayNext = {
                        handlePlayNext(song)
                        songMenuTarget = null
                    },
                    onAddToQueue = {
                        handleAddToQueue(song)
                        songMenuTarget = null
                    },
                    onStartRadio = {
                        // Offline shuffle of library starting with this song
                        val rest = localSongs.filter { it.videoId != song.videoId }.shuffled()
                        playSongsList(listOf(song) + rest, 0)
                        songMenuTarget = null
                    },
                    onToggleLike = { viewModel.toggleLike(song) },
                    onToggleDislike = {},
                    onAddToPlaylist = {
                        playlistPickerSong = song
                        songMenuTarget = null
                    },
                    onOpenAlbum = { id ->
                        songMenuTarget = null
                        playerExpanded = false
                        openLocalAlbum(id)
                    },
                    onOpenArtist = { artists ->
                        songMenuTarget = null
                        playerExpanded = false
                        artists.firstOrNull()?.let { openLocalArtist(it.browseId, it.name) }
                    },
                    showSleepTimer = song.videoId == playerState.song?.videoId,
                    onLyricsOffset = if (song.videoId == playerState.song?.videoId) {
                        {
                            songMenuTarget = null
                            lyricsOffsetOpen = true
                        }
                    } else null,
                    onRemoveFromPlaylist = currentDetail?.takeIf { OfflinePlaylists.isOfflinePlaylist(it.browseId) }?.let { detail ->
                        {
                            viewModel.removeFromPlaylist(detail.browseId, song)
                            songMenuTarget = null
                        }
                    },
                )
            }
        }

        // Browse / Collection Actions Sheet
        browseMenuTarget?.let { target ->
            val isOfflinePlaylist = target.browseId?.let { OfflinePlaylists.isOfflinePlaylist(it) && !OfflinePlaylists.isLikedPage(it) } == true
            ModalBottomSheet(
                onDismissRequest = { browseMenuTarget = null },
                sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            ) {
                BrowseActionsMenu(
                    target = target,
                    onPlay = {
                        playSongsList(target.songs, 0)
                        browseMenuTarget = null
                    },
                    onShuffle = {
                        shuffleSongsList(target.songs)
                        browseMenuTarget = null
                    },
                    onPlayNext = {
                        target.songs.asReversed().forEach { handlePlayNext(it) }
                        browseMenuTarget = null
                    },
                    onAddToQueue = {
                        target.songs.forEach { handleAddToQueue(it) }
                        browseMenuTarget = null
                    },
                    onOpen = if (target.fromCard && target.browseId != null) {
                        {
                            viewModel.openDetail(
                                browseId = target.browseId,
                                title = target.title,
                                subtitle = target.subtitle,
                                thumbnailUrl = target.thumbnailUrl,
                                type = target.type,
                            )
                            browseMenuTarget = null
                        }
                    } else null,
                    onDelete = if (isOfflinePlaylist && target.browseId != null) {
                        {
                            viewModel.deletePlaylist(target.browseId)
                            browseMenuTarget = null
                        }
                    } else null,
                )
            }
        }

        // Playlist Picker for single song
        playlistPickerSong?.let { song ->
            val offlinePlaylists by OfflinePlaylists.playlists.collectAsStateWithLifecycle()
            val choices = remember(offlinePlaylists, context) {
                offlinePlaylists.map { pl ->
                    com.music.bitchord.data.model.UserPlaylist(
                        playlistId = pl.id,
                        title = pl.title,
                        subtitle = context.resources.getQuantityString(
                            R.plurals.song_count_plural, pl.songs.size, pl.songs.size,
                        ),
                        thumbnailUrl = pl.songs.firstNotNullOfOrNull { it.thumbnailUrl }.takeUnless { pl.isLiked },
                    )
                }
            }
            PlaylistPickerSheet(
                playlists = choices,
                loading = false,
                songs = listOf(song),
                offline = true,
                onDismiss = { playlistPickerSong = null },
                onAdd = { picked ->
                    OfflinePlaylists.add(picked.map { it.playlistId }, listOf(song))
                    playlistPickerSong = null
                },
                onCreate = { title, _ ->
                    OfflinePlaylists.create(title, listOf(song))
                    playlistPickerSong = null
                },
            )
        }

        // Playlist Picker for queue selection
        queuePlaylistSongs?.let { songs ->
            QueuePlaylistPicker(
                songs = songs,
                viewModel = viewModel,
                onNotice = { msg -> Toast.makeText(context, msg, Toast.LENGTH_SHORT).show() },
                onComplete = { queuePlaylistSongs = null },
                onDismiss = { queuePlaylistSongs = null },
            )
        }

        if (showCreatePlaylistDialog) {
            val offlinePlaylists by OfflinePlaylists.playlists.collectAsStateWithLifecycle()
            val choices = remember(offlinePlaylists) { emptyList<com.music.bitchord.data.model.UserPlaylist>() }
            PlaylistPickerSheet(
                playlists = choices,
                loading = false,
                songs = emptyList(),
                offline = true,
                onDismiss = { showCreatePlaylistDialog = false },
                onAdd = { showCreatePlaylistDialog = false },
                onCreate = { title, _ ->
                    if (title.isNotBlank()) OfflinePlaylists.create(title)
                    showCreatePlaylistDialog = false
                },
            )
        }

        if (showLanguageDialog) {
            AppLanguageDialog(
                hazeState = hazeState,
                onDismiss = { showLanguageDialog = false },
            )
        }
    }
}
