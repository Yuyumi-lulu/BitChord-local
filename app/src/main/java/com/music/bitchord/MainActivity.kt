package com.music.bitchord

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.view.KeyEvent
import android.view.View
import android.widget.Toast
import androidx.core.content.ContextCompat
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.LocalOverscrollFactory
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.animateScrollBy
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Equalizer
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.ModalBottomSheetProperties
import androidx.compose.material3.SheetState
import androidx.compose.material3.SheetValue
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.pulltorefresh.rememberPullToRefreshState
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawscope.ContentDrawScope
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogWindowProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.media3.common.Player
import com.music.bitchord.data.LocalMediaRepository
import com.music.bitchord.data.OfflinePlaylists
import com.music.bitchord.data.model.BrowseType
import com.music.bitchord.data.model.DetailPage
import com.music.bitchord.data.model.LikeStatus
import com.music.bitchord.data.model.SearchFilter
import com.music.bitchord.data.model.SearchResult
import com.music.bitchord.data.model.Song
import com.music.bitchord.data.model.UiState
import com.music.bitchord.data.settings.AppSettings
import com.music.bitchord.data.settings.BitPerfectMode
import com.music.bitchord.data.settings.ThemeMode
import com.music.bitchord.playback.LinkRequest
import com.music.bitchord.playback.MusicLink
import com.music.bitchord.playback.PlayerDeepLink
import com.music.bitchord.playback.QueueShuffle
import com.music.bitchord.playback.playSongs
import com.music.bitchord.playback.rememberMediaController
import com.music.bitchord.playback.rememberPlayerState
import com.music.bitchord.playback.toggleShuffle
import com.music.bitchord.playback.toMediaItem
import com.music.bitchord.ui.MainViewModel
import com.music.bitchord.ui.components.AppLanguageDialog
import com.music.bitchord.ui.components.BottomFadeScrim
import com.music.bitchord.ui.components.BottomTab
import com.music.bitchord.ui.components.BrowseActionsMenu
import com.music.bitchord.ui.components.BrowseTarget
import com.music.bitchord.ui.components.DacVolumeKeys
import com.music.bitchord.ui.components.FLOATING_BAR_MAX_WIDTH
import com.music.bitchord.ui.components.FloatingBottomBar
import com.music.bitchord.ui.components.FrostedTopBar
import com.music.bitchord.ui.components.GlassNavBar
import com.music.bitchord.ui.components.LocalAppBackdrop
import com.music.bitchord.ui.components.LocalLiquidGlassEnabled
import com.music.bitchord.ui.components.MiniPlayer
import com.music.bitchord.ui.components.PlaylistPickerSheet
import com.music.bitchord.ui.components.QueuePlaylistPicker
import com.music.bitchord.ui.components.SearchField
import com.music.bitchord.ui.components.SongActionsMenu
import com.music.bitchord.ui.components.TopFadeBlur
import com.music.bitchord.ui.components.VolumeHud
import com.music.bitchord.ui.components.backdrop.backdrops.LayerBackdrop
import com.music.bitchord.ui.components.backdrop.backdrops.layerBackdrop
import com.music.bitchord.ui.components.backdrop.backdrops.rememberLayerBackdrop
import com.music.bitchord.ui.components.floatingtabbar.rememberFloatingTabBarScrollConnection
import com.music.bitchord.ui.components.handleDacVolumeKey
import com.music.bitchord.ui.components.isGlassSupported
import com.music.bitchord.ui.components.topBarContentPadding
import com.music.bitchord.ui.icons.BitChordIcons
import com.music.bitchord.ui.navigation.AppDestination
import com.music.bitchord.ui.navigation.AppRoute
import com.music.bitchord.ui.performance.resolvePerformanceRefreshRate
import com.music.bitchord.ui.player.LocalPlayerDock
import com.music.bitchord.ui.player.NowPlayingScreen
import com.music.bitchord.ui.player.PlayerDock
import com.music.bitchord.ui.player.PlayerSheetMotion
import com.music.bitchord.ui.replay.ReplayScreen
import com.music.bitchord.ui.replay.rememberReplayState
import com.music.bitchord.ui.screens.DetailScreen
import com.music.bitchord.ui.screens.EqualizerPresetPage
import com.music.bitchord.ui.screens.EqualizerScreen
import com.music.bitchord.ui.screens.HistoryScreen
import com.music.bitchord.ui.screens.LocalFolder
import com.music.bitchord.ui.screens.LocalFolderState
import com.music.bitchord.ui.screens.LocalFolderTab
import com.music.bitchord.ui.screens.LocalHomeScreen
import com.music.bitchord.ui.screens.SearchScreen
import com.music.bitchord.ui.screens.SettingsChoicePage
import com.music.bitchord.ui.screens.SettingsScreen
import com.music.bitchord.ui.theme.BitChordTheme
import com.music.bitchord.ui.theme.SystemBarIcons
import com.music.bitchord.ui.utils.guardSheetFromContentTouches
import com.music.bitchord.ui.utils.rememberIosOverscrollFactory
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.hazeSource
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Local-files-only MainActivity for Letos.
 *
 * Lands on an Apple Music-inspired offline Home tab with Library (Songs,
 * Artists, Albums, Playlists, Folders), chronological History, offline Search
 * (Songs, Artists, Albums, Playlists), Settings accessible from every tab,
 * Liquid Glass navigation, spring-motion NowPlayingScreen sheet, and
 * high-refresh-rate preference support.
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
            val highPerformanceMode by AppSettings.highPerformanceMode.collectAsStateWithLifecycle()
            val performanceRefreshRate by AppSettings.performanceRefreshRate.collectAsStateWithLifecycle()
            val iosOverscrollFactory = rememberIosOverscrollFactory()
            val composeView = LocalView.current

            LaunchedEffect(highPerformanceMode, performanceRefreshRate, composeView) {
                applyPerformanceMode(highPerformanceMode, performanceRefreshRate, composeView)
            }

            val darkTheme = when (theme) {
                ThemeMode.SYSTEM -> isSystemInDarkTheme()
                ThemeMode.LIGHT -> false
                ThemeMode.DARK -> true
            }

            BitChordTheme(darkTheme = darkTheme, font = appFont) {
                SystemBarIcons(dark = !darkTheme)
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

    override fun dispatchKeyEvent(event: KeyEvent): Boolean =
        handleDacVolumeKey(event) || super.dispatchKeyEvent(event)

    private fun applyPerformanceMode(enabled: Boolean, refreshRate: Int, composeView: View) {
        val supportedRefreshRate = composeView.display.resolvePerformanceRefreshRate(refreshRate)
        window.attributes = window.attributes.apply {
            preferredRefreshRate = if (enabled) supportedRefreshRate.toFloat() else 0f
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        PlayerDeepLink.consume(intent)
        MusicLink.consume(intent)
    }
}

private const val TAB_HOME = 0
private const val TAB_LIBRARY = 1
private const val TAB_HISTORY = 2
private const val TAB_SEARCH = 3

private val PLAYER_PULL_FLING_VELOCITY = 400.dp
private const val PLAYER_SCRIM_ALPHA = 0.32f
private const val FAR_LIST_THRESHOLD = 40
private const val SCROLL_TO_TOP_DURATION_MS = 320

private object PlayerSheetShape : Shape {
    override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density): Outline =
        Outline.Rectangle(Rect(0f, -size.height, size.width, size.height))
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun BitChordLocalApp(
    windowWidth: Dp,
    windowHeight: Dp,
    appBackdrop: LayerBackdrop,
    viewModel: MainViewModel = viewModel(),
) {
    val context = LocalContext.current
    val density = LocalDensity.current
    val scope = rememberCoroutineScope()
    val hazeState = remember { HazeState() }
    val controller = rememberMediaController()
    val playerState = rememberPlayerState(controller)

    val localSongs by viewModel.localSongs.collectAsStateWithLifecycle()
    val localSongsLoading by viewModel.localSongsLoading.collectAsStateWithLifecycle()
    val localAlbums by viewModel.localAlbums.collectAsStateWithLifecycle()
    val localArtists by viewModel.localArtists.collectAsStateWithLifecycle()
    val localFolders by viewModel.localFolders.collectAsStateWithLifecycle()
    val recentlyAddedAlbums by viewModel.recentlyAddedAlbums.collectAsStateWithLifecycle()
    val recentlyAddedSongs by viewModel.recentlyAddedSongs.collectAsStateWithLifecycle()
    val recentSongs by viewModel.recentSongs.collectAsStateWithLifecycle()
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
    val localMusicFolderUri by AppSettings.localMusicFolderUri.collectAsStateWithLifecycle()
    val shuffleEnabled by QueueShuffle.enabled.collectAsStateWithLifecycle()
    val liquidGlassEnabled = LocalLiquidGlassEnabled.current
    val reduceDynamicBlur by AppSettings.reduceDynamicBlur.collectAsStateWithLifecycle()
    val reducePlayerMotion by AppSettings.reduceAnimation.collectAsStateWithLifecycle()
    val keepScreenOn by AppSettings.keepScreenOn.collectAsStateWithLifecycle()

    val glassActive = liquidGlassEnabled && isGlassSupported()
    val navBarScroll = rememberFloatingTabBarScrollConnection()

    var selectedTab by rememberSaveable { mutableIntStateOf(TAB_HOME) }
    var searchFilter by rememberSaveable { mutableStateOf(SearchFilter.ALL) }
    var playerExpanded by rememberSaveable { mutableStateOf(false) }
    var searchFocusRequested by remember { mutableStateOf(false) }
    val searchFieldFocus = remember { FocusRequester() }
    var songMenuTarget by remember { mutableStateOf<Song?>(null) }
    var browseMenuTarget by remember { mutableStateOf<BrowseTarget?>(null) }
    var playlistPickerSong by remember { mutableStateOf<Song?>(null) }
    var queuePlaylistSongs by remember { mutableStateOf<List<Song>?>(null) }
    var showLanguageDialog by remember { mutableStateOf(false) }
    var showCreatePlaylistDialog by remember { mutableStateOf(false) }
    var lyricsOffsetOpen by remember { mutableStateOf(false) }
    var pendingBitPerfectMode by remember { mutableStateOf<BitPerfectMode?>(null) }
    var hasPermission by remember { mutableStateOf(LocalMediaRepository.hasStoragePermission(context)) }
    var floatingBarsHeightPx by remember { mutableIntStateOf(0) }
    var lastFolderUri by remember { mutableStateOf<String?>(null) }

    SideEffect { VolumeHud.suppressed = playerExpanded }

    val playerDock = remember { PlayerDock() }
    val playerSheetScope = rememberCoroutineScope()
    val playerSheetMotion = remember {
        PlayerSheetMotion(
            scope = playerSheetScope,
            dock = playerDock,
            shown = { playerExpanded },
            setShown = { playerExpanded = it },
        )
    }
    playerSheetMotion.windowInfo = LocalWindowInfo.current
    playerSheetMotion.flingVelocity = with(density) { PLAYER_PULL_FLING_VELOCITY.toPx() }
    val activeDock = playerDock.takeIf { !reducePlayerMotion }

    val expandPlayer: () -> Unit = {
        if (reducePlayerMotion) playerExpanded = true else playerSheetMotion.open()
    }
    val dismissPlayer: () -> Unit = {
        if (reducePlayerMotion) playerExpanded = false else playerSheetMotion.close()
    }

    val homeListState = rememberLazyListState()
    val libraryListState = rememberLazyListState()
    val historyListState = rememberLazyListState()
    val searchListState = rememberLazyListState()
    val libraryFolderState = remember { LocalFolderState() }
    val homePullState = rememberPullToRefreshState()

    var askedNotificationPermission by rememberSaveable { mutableStateOf(false) }
    val notifyPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { /* Playback proceeds regardless; notifications enable media card / Dynamic Island surfaces. */ }

    val requestNotificationPermissionIfNeeded: () -> Unit = {
        if (!askedNotificationPermission &&
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS,
            ) != PackageManager.PERMISSION_GRANTED
        ) {
            askedNotificationPermission = true
            notifyPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { granted ->
        hasPermission = granted || LocalMediaRepository.hasStoragePermission(context)
        if (hasPermission) viewModel.reloadLocalSongs()
        requestNotificationPermissionIfNeeded()
    }

    val requestAudioPermission: () -> Unit = {
        val permission = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            Manifest.permission.READ_MEDIA_AUDIO
        } else {
            Manifest.permission.READ_EXTERNAL_STORAGE
        }
        permissionLauncher.launch(permission)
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
            requestNotificationPermissionIfNeeded()
        } else {
            requestAudioPermission()
        }
    }

    // Rescan immediately when folder selection changes inside Settings
    LaunchedEffect(localMusicFolderUri) {
        if (lastFolderUri != null && lastFolderUri != localMusicFolderUri && hasPermission) {
            viewModel.reloadLocalSongs()
        }
        lastFolderUri = localMusicFolderUri
    }

    // Surface playback errors cleanly instead of silent failure
    LaunchedEffect(playerState.error) {
        val err = playerState.error ?: return@LaunchedEffect
        Toast.makeText(context, err, Toast.LENGTH_LONG).show()
    }

    val playSongsList: (List<Song>, Int) -> Unit = { songs, index ->
        if (songs.isNotEmpty()) {
            controller?.let { c ->
                scope.launch {
                    try {
                        c.playSongs(songs, index.coerceIn(0, songs.lastIndex))
                    } catch (cancelled: CancellationException) {
                        throw cancelled
                    } catch (error: Throwable) {
                        Toast.makeText(
                            context,
                            error.message ?: "Unable to start playback",
                            Toast.LENGTH_SHORT,
                        ).show()
                    }
                }
            }
        }
    }

    val shuffleSongsList: (List<Song>) -> Unit = { songs ->
        if (songs.isNotEmpty()) {
            controller?.let { c ->
                scope.launch {
                    try {
                        c.playSongs(songs.shuffled(), 0)
                    } catch (cancelled: CancellationException) {
                        throw cancelled
                    } catch (error: Throwable) {
                        Toast.makeText(
                            context,
                            error.message ?: "Unable to start playback",
                            Toast.LENGTH_SHORT,
                        ).show()
                    }
                }
            }
        }
    }

    val handlePlayNext: (Song) -> Unit = { song ->
        controller?.let { c ->
            scope.launch {
                try {
                    val insertAt = (c.currentMediaItemIndex + 1).coerceIn(0, c.mediaItemCount)
                    c.addMediaItem(insertAt, song.toMediaItem())
                    Toast.makeText(context, R.string.play_next, Toast.LENGTH_SHORT).show()
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (error: Throwable) {
                    Toast.makeText(
                        context,
                        error.message ?: "Unable to queue track",
                        Toast.LENGTH_SHORT,
                    ).show()
                }
            }
        }
    }

    val handleAddToQueue: (Song) -> Unit = { song ->
        controller?.let { c ->
            scope.launch {
                try {
                    c.addMediaItem(song.toMediaItem())
                    Toast.makeText(context, R.string.add_to_queue, Toast.LENGTH_SHORT).show()
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (error: Throwable) {
                    Toast.makeText(
                        context,
                        error.message ?: "Unable to queue track",
                        Toast.LENGTH_SHORT,
                    ).show()
                }
            }
        }
    }

    // Handle local file / search / resume intents
    val pendingLink by MusicLink.pending.collectAsStateWithLifecycle()
    LaunchedEffect(pendingLink, controller) {
        val link = pendingLink ?: return@LaunchedEffect
        val c = controller ?: return@LaunchedEffect
        try {
            when (link) {
                is LinkRequest.LocalFile -> {
                    val song = LocalMediaRepository.songFromUri(context, link.uri)
                    c.playSongs(listOf(song), 0)
                    expandPlayer()
                }
                is LinkRequest.Search -> {
                    selectedTab = TAB_SEARCH
                    viewModel.searchFor(link.query)
                }
                LinkRequest.Resume -> {
                    c.prepare()
                    c.play()
                    expandPlayer()
                }
            }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (error: Throwable) {
            Toast.makeText(context, error.message ?: "Unable to open audio", Toast.LENGTH_SHORT).show()
        }
        MusicLink.handled()
    }

    val deepLink by PlayerDeepLink.pending.collectAsStateWithLifecycle()
    LaunchedEffect(deepLink) {
        if (deepLink) {
            expandPlayer()
            PlayerDeepLink.handled()
        }
    }

    // Keep recent songs / history fresh on tab change and track transitions
    LaunchedEffect(selectedTab) {
        when (selectedTab) {
            TAB_HOME -> viewModel.refreshRecentSongs()
            TAB_HISTORY -> viewModel.loadHistory()
        }
    }
    LaunchedEffect(playerState.song?.videoId) {
        if (playerState.song != null) {
            delay(1_500L)
            viewModel.refreshRecentSongs()
        }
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

    BackHandler(enabled = playerExpanded || currentRoute != null || currentDetail != null || selectedTab != TAB_HOME) {
        when {
            playerExpanded -> dismissPlayer()
            viewModel.navigator.pop() -> Unit
            selectedTab != TAB_HOME -> selectedTab = TAB_HOME
        }
    }

    val topPadding = topBarContentPadding()
    val fallbackBottomChrome = if (playerState.song != null) 156.dp else 88.dp
    val bottomChrome = remember(floatingBarsHeightPx, density, fallbackBottomChrome) {
        if (floatingBarsHeightPx > 0) {
            with(density) { floatingBarsHeightPx.toDp() } + 12.dp
        } else {
            fallbackBottomChrome
        }
    }

    val homeTitle = stringResource(R.string.home)
    val libraryTitle = stringResource(R.string.local_music)
    val historyTitle = stringResource(R.string.history)
    val searchTitle = stringResource(R.string.search)
    val searchHint = stringResource(R.string.search_empty)

    val tabs = remember(homeTitle, libraryTitle, historyTitle, searchTitle) {
        listOf(
            BottomTab(homeTitle, BitChordIcons.Home),
            BottomTab(libraryTitle, BitChordIcons.TabLibrary),
            BottomTab(historyTitle, Icons.Rounded.History),
            BottomTab(searchTitle, BitChordIcons.TabSearch),
        )
    }

    val currentListState = when (selectedTab) {
        TAB_HOME -> homeListState
        TAB_LIBRARY -> libraryListState
        TAB_HISTORY -> historyListState
        else -> searchListState
    }

    val topBarScrolled by remember(currentListState, currentRoute, currentDetail, selectedTab) {
        derivedStateOf {
            currentRoute != null ||
                currentDetail != null ||
                selectedTab == TAB_SEARCH ||
                currentListState.firstVisibleItemIndex > 0 ||
                currentListState.firstVisibleItemScrollOffset > 8
        }
    }

    val openLocalAlbum: (String) -> Unit = { albumId ->
        val group = localAlbums.firstOrNull { it.browseId == albumId || it.title == albumId }
        if (group != null) viewModel.openLocalGroup(group)
    }

    val openLocalArtist: (String?, String) -> Unit = { artistId, artistName ->
        val group = localArtists.firstOrNull {
            it.browseId == artistId || it.title.equals(artistName, ignoreCase = true)
        }
        if (group != null) viewModel.openLocalGroup(group)
    }

    val openLikedPlaylist: () -> Unit = {
        val likedGroup = localPlaylists.firstOrNull { OfflinePlaylists.isLikedPage(it.browseId) }
        if (likedGroup != null) viewModel.openLocalGroup(likedGroup)
    }

    val libraryPage = remember(localSongs, localSongsLoading, libraryTitle) {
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

    val filteredSearchResults: UiState<List<SearchResult>>? = remember(query, results, searchFilter) {
        if (query.isBlank()) {
            null
        } else {
            when (results) {
                is UiState.Success -> {
                    val data = (results as UiState.Success<List<SearchResult>>).data
                    val filtered = when (searchFilter) {
                        SearchFilter.ALL, SearchFilter.LIBRARY -> data
                        SearchFilter.SONGS -> data.filterIsInstance<SearchResult.Track>()
                        SearchFilter.ALBUMS -> data.filter {
                            it is SearchResult.Browse && it.item.type == BrowseType.ALBUM
                        }
                        SearchFilter.ARTISTS -> data.filter {
                            it is SearchResult.Browse && it.item.type == BrowseType.ARTIST
                        }
                        SearchFilter.PLAYLISTS -> data.filter {
                            it is SearchResult.Browse && it.item.type == BrowseType.PLAYLIST
                        }
                        SearchFilter.VIDEOS -> emptyList()
                    }
                    UiState.Success(filtered)
                }
                else -> results
            }
        }
    }

    val replayActive = selectedTab == TAB_HOME || currentRoute == AppRoute.Replay
    val (replayState, setReplayPeriod) = rememberReplayState(
        active = replayActive,
        pageOpen = currentRoute == AppRoute.Replay,
    )

    var scrollJob by remember { mutableStateOf<Job?>(null) }
    val onActiveTabTap: () -> Unit = {
        if (currentRoute == null && currentDetail == null && selectedTab != TAB_SEARCH) {
            scrollJob?.cancel()
            scrollJob = scope.launch {
                currentListState.scrollToTopEased()
            }
        }
    }

    val onTabSelected: (Int) -> Unit = { index ->
        if (index == selectedTab && currentRoute == null && currentDetail == null) {
            onActiveTabTap()
        } else {
            viewModel.navigator.clear()
            selectedTab = index
            if (index == TAB_SEARCH) searchFocusRequested = true
        }
    }

    val togglePlayPause: () -> Unit = {
        controller?.let { c ->
            if (c.isPlaying) c.pause() else {
                if (c.playbackState == Player.STATE_IDLE) c.prepare()
                c.play()
            }
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .nestedScroll(navBarScroll)
                .layerBackdrop(appBackdrop)
                .hazeSource(state = hazeState),
        ) {
            AnimatedContent(
                targetState = activeDestination,
                transitionSpec = { fadeIn(tween(180)) togetherWith fadeOut(tween(140)) },
                label = "mainDestination",
            ) { dest ->
                val contentPadding = PaddingValues(
                    top = topPadding,
                    bottom = bottomChrome,
                )
                when (dest) {
                    is AppDestination.Tab -> when (dest.index) {
                        TAB_HOME -> LocalHomeScreen(
                            localSongs = localSongs,
                            loading = localSongsLoading,
                            hasPermission = hasPermission,
                            recentSongs = recentSongs,
                            recentlyAddedAlbums = recentlyAddedAlbums,
                            recentlyAddedSongs = recentlyAddedSongs,
                            playlists = localPlaylists,
                            artists = localArtists,
                            folders = localFolders,
                            likedCount = likedUris.size,
                            replaySummary = replayState.summary,
                            currentSong = playerState.song,
                            isPlaying = playerState.isPlaying,
                            listState = homeListState,
                            refreshing = localSongsLoading && localSongs.isNotEmpty(),
                            onRefresh = { viewModel.reloadLocalSongs() },
                            pullState = homePullState,
                            contentPadding = contentPadding,
                            onGrantPermission = requestAudioPermission,
                            onChooseFolder = { folderPicker.launch(null) },
                            onPlaySongs = playSongsList,
                            onShuffleSongs = shuffleSongsList,
                            onSongLongPress = { songMenuTarget = it },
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
                            onOpenLiked = openLikedPlaylist,
                            onCreatePlaylist = { showCreatePlaylistDialog = true },
                            onOpenHistory = {
                                selectedTab = TAB_HISTORY
                                viewModel.loadHistory()
                            },
                            onOpenEqualizer = { viewModel.navigator.push(AppRoute.Equalizer) },
                            onOpenReplay = { viewModel.navigator.push(AppRoute.Replay) },
                        )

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
                                        Button(onClick = requestAudioPermission) {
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
                            filter = searchFilter,
                            currentSong = playerState.song,
                            isPlaying = playerState.isPlaying,
                            onFilterChange = { searchFilter = it },
                            results = filteredSearchResults,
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
                            contentPadding = PaddingValues(bottom = bottomChrome),
                            topPadding = topPadding,
                            showField = false,
                            searchingLibrary = false,
                        )
                    }

                    is AppDestination.Release -> {
                        val page = detailStack.firstOrNull { it.browseId == dest.browseId }
                        if (page != null) {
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

        // Progressive top edge blur
        if (!reduceDynamicBlur) {
            TopFadeBlur(
                hazeState = hazeState,
                pageColor = MaterialTheme.colorScheme.background,
                modifier = Modifier.align(Alignment.TopCenter),
            )
        }

        // Floating Apple Music Top Bar — mounted on ALL tabs, with Settings always reachable
        val onSearchRoot = currentRoute == null && currentDetail == null && selectedTab == TAB_SEARCH
        val onLibraryRoot = currentRoute == null && currentDetail == null && selectedTab == TAB_LIBRARY
        FrostedTopBar(
            title = when (currentRoute) {
                AppRoute.Equalizer -> stringResource(R.string.equalizer)
                AppRoute.Settings -> stringResource(R.string.settings)
                is AppRoute.SettingsSection -> stringResource(currentRoute.category.title)
                is AppRoute.SettingsChoice -> stringResource(currentRoute.choice.title)
                AppRoute.EqualizerPresets -> stringResource(R.string.equalizer_preset)
                AppRoute.Replay -> stringResource(R.string.replay)
                AppRoute.History -> historyTitle
                null -> currentDetail?.title ?: tabs[selectedTab].label
            },
            scrolled = { topBarScrolled },
            transparentBackdrop = true,
            artworkPageChrome = true,
            backButtonHazeState = hazeState,
            onBack = if (currentRoute != null || currentDetail != null) {
                { viewModel.navigator.pop() }
            } else null,
            accessory = if (onSearchRoot) {
                {
                    val keyboard = LocalSoftwareKeyboardController.current
                    LaunchedEffect(searchFocusRequested) {
                        if (searchFocusRequested) {
                            searchFieldFocus.requestFocus()
                            keyboard?.show()
                            searchFocusRequested = false
                        }
                    }
                    SearchField(
                        query = query,
                        onQueryChange = viewModel::onQueryChange,
                        onSubmit = { viewModel.submitSearch() },
                        focusRequester = searchFieldFocus,
                        placeholder = searchHint,
                    )
                }
            } else null,
            actions = {
                if (onLibraryRoot) {
                    IconButton(onClick = { viewModel.navigator.push(AppRoute.Equalizer) }) {
                        Icon(
                            Icons.Rounded.Equalizer,
                            contentDescription = stringResource(R.string.equalizer),
                            tint = MaterialTheme.colorScheme.onSurface,
                        )
                    }
                }
                if (AppRoute.Settings !in viewModel.navigator) {
                    IconButton(onClick = { viewModel.navigator.push(AppRoute.Settings) }) {
                        Icon(
                            Icons.Rounded.Settings,
                            contentDescription = stringResource(R.string.settings),
                            tint = MaterialTheme.colorScheme.onSurface,
                        )
                    }
                }
            },
            modifier = Modifier.align(Alignment.TopCenter),
        )

        // Bottom floor scrim behind floating chrome
        BottomFadeScrim(
            withMiniPlayer = playerState.song != null,
            modifier = Modifier.align(Alignment.BottomCenter),
        )

        // Bottom Chrome: Liquid Glass NavBar or classic MiniPlayer + FloatingBottomBar
        if (glassActive) {
            Column(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .widthIn(max = FLOATING_BAR_MAX_WIDTH)
                    .fillMaxWidth()
                    .onSizeChanged { floatingBarsHeightPx = it.height },
            ) {
                GlassNavBar(
                    tabs = tabs,
                    selectedIndex = selectedTab,
                    onTabSelected = onTabSelected,
                    scrollConnection = navBarScroll,
                    song = playerState.song,
                    isPlaying = playerState.isPlaying,
                    isLoading = playerState.isLoading,
                    animationsActive = !playerExpanded,
                    onPlayPause = togglePlayPause,
                    onNext = { controller?.seekToNextMediaItem() },
                    onPrevious = { controller?.seekToPrevious() },
                    onExpand = expandPlayer,
                    dock = activeDock,
                    pull = playerSheetMotion.takeIf { !reducePlayerMotion },
                    onActiveTabTap = onActiveTabTap,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        } else {
            Column(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .widthIn(max = FLOATING_BAR_MAX_WIDTH)
                    .fillMaxWidth()
                    .onSizeChanged { floatingBarsHeightPx = it.height },
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                playerState.song?.let { song ->
                    MiniPlayer(
                        song = song,
                        isPlaying = playerState.isPlaying,
                        isLoading = playerState.isLoading,
                        animationsActive = !playerExpanded,
                        hazeState = hazeState,
                        onPlayPause = togglePlayPause,
                        onNext = { controller?.seekToNextMediaItem() },
                        onPrevious = { controller?.seekToPrevious() },
                        onExpand = expandPlayer,
                        dock = activeDock,
                        pull = playerSheetMotion.takeIf { !reducePlayerMotion },
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Spacer(Modifier.height(8.dp))
                }
                FloatingBottomBar(
                    tabs = tabs,
                    selectedIndex = selectedTab,
                    onTabSelected = onTabSelected,
                    hazeState = hazeState,
                    onActiveTabTap = onActiveTabTap,
                )
            }
        }

        // Spring-driven Fullscreen Now Playing Sheet with flying artwork docking
        val currentSong = playerState.song
        if (playerExpanded && currentSong != null) {
            val confirmSheetValue: (SheetValue) -> Boolean = { value ->
                if (value == SheetValue.Hidden && !reducePlayerMotion) {
                    playerSheetMotion.close()
                    false
                } else {
                    true
                }
            }
            val nowPlayingSheetState = rememberSaveable(
                saver = SheetState.Saver(
                    skipPartiallyExpanded = true,
                    confirmValueChange = confirmSheetValue,
                    density = density,
                    skipHiddenState = false,
                ),
            ) {
                SheetState(
                    skipPartiallyExpanded = true,
                    density = density,
                    initialValue = if (playerSheetMotion.holding) SheetValue.Expanded else SheetValue.Hidden,
                    confirmValueChange = confirmSheetValue,
                )
            }
            DisposableEffect(nowPlayingSheetState) {
                playerSheetMotion.sheet = nowPlayingSheetState
                playerDock.sheetOffset = playerSheetMotion::position
                onDispose {
                    playerDock.sheetOffset = null
                    playerSheetMotion.onSheetGone()
                }
            }
            ModalBottomSheet(
                onDismissRequest = { playerExpanded = false },
                sheetState = nowPlayingSheetState,
                scrimColor = if (reducePlayerMotion) BottomSheetDefaults.ScrimColor else Color.Transparent,
                shape = PlayerSheetShape,
                containerColor = Color.Transparent,
                dragHandle = null,
                contentWindowInsets = { WindowInsets(0, 0, 0, 0) },
                sheetMaxWidth = Dp.Unspecified,
                properties = ModalBottomSheetProperties(shouldDismissOnBackPress = reducePlayerMotion),
            ) {
                val playerView = LocalView.current
                DisposableEffect(playerView, keepScreenOn) {
                    playerView.keepScreenOn = keepScreenOn
                    onDispose { playerView.keepScreenOn = false }
                }
                BackHandler(enabled = !reducePlayerMotion) { playerSheetMotion.close() }
                val sheetWindow = (playerView.parent as? DialogWindowProvider)?.window
                DacVolumeKeys()
                DisposableEffect(sheetWindow, reducePlayerMotion) {
                    if (!reducePlayerMotion) playerSheetMotion.attachWindow(sheetWindow)
                    onDispose { }
                }
                val liked = currentSong.localUri?.let { it in likedUris } == true
                val lyricsLines = (lyricsState as? UiState.Success)?.data
                val lyricsUnavailable = lyricsLines != null &&
                    lyricsLines.isEmpty() &&
                    lyricsChecked == (currentSong.localUri ?: currentSong.videoId)

                Box(
                    Modifier
                        .offset { IntOffset(0, playerSheetMotion.contentOffsetPx()) }
                        .drawBehind {
                            val open = playerDock.openFraction()
                            if (!reducePlayerMotion && open > 0f && !(open >= 1f && playerDock.attached)) {
                                val top = playerSheetMotion.position().takeUnless { it.isNaN() } ?: 0f
                                drawRect(
                                    color = Color.Black.copy(alpha = PLAYER_SCRIM_ALPHA * open),
                                    topLeft = Offset(0f, -top.toInt().toFloat()),
                                    size = Size(size.width, size.height),
                                )
                            }
                        }
                        .guardSheetFromContentTouches(nowPlayingSheetState)
                        .onSizeChanged {
                            playerDock.sheetTravel = it.height.toFloat()
                            playerSheetMotion.laidOut = true
                        },
                ) {
                    CompositionLocalProvider(LocalPlayerDock provides activeDock) {
                        NowPlayingScreen(
                            song = currentSong,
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
                            onToggleLike = { viewModel.toggleLike(currentSong) },
                            onPlayPause = togglePlayPause,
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
                            onToggleShuffle = { controller?.toggleShuffle() },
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
                            showAutoplayButton = false,
                            onJumpTo = { idx -> controller?.seekToDefaultPosition(idx) },
                            onRemoveFromQueue = { idx -> controller?.removeMediaItem(idx) },
                            onMoveInQueue = { from, to -> controller?.moveMediaItem(from, to) },
                            onClearQueue = { controller?.clearMediaItems() },
                            onQueueSongMenu = { _, rowSong -> songMenuTarget = rowSong },
                            onQueueAddAllToPlaylist = { queuePlaylistSongs = it },
                            onOpenMenu = { songMenuTarget = currentSong },
                            onOpenAlbum = { id ->
                                dismissPlayer()
                                openLocalAlbum(id)
                            },
                            onOpenArtist = { id, name ->
                                dismissPlayer()
                                openLocalArtist(id, name)
                            },
                            onOpenPlaybackSource = { dismissPlayer() },
                            onListenTogether = {},
                            lyrics = lyricsLines,
                            lyricsUnavailable = lyricsUnavailable,
                            lyricsOffsetOpen = lyricsOffsetOpen,
                            onDismissLyricsOffset = { lyricsOffsetOpen = false },
                            windowWidth = windowWidth,
                            windowHeight = windowHeight,
                        )
                    }
                }
            }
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
                        dismissPlayer()
                        openLocalAlbum(id)
                    },
                    onOpenArtist = { artists ->
                        songMenuTarget = null
                        dismissPlayer()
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
            val isOfflinePlaylist = target.browseId?.let {
                OfflinePlaylists.isOfflinePlaylist(it) && !OfflinePlaylists.isLikedPage(it)
            } == true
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

        pendingBitPerfectMode?.let { mode ->
            AlertDialog(
                onDismissRequest = { pendingBitPerfectMode = null },
                title = { Text(stringResource(R.string.bit_perfect_confirm_title)) },
                text = { Text(stringResource(R.string.bit_perfect_confirm_message)) },
                confirmButton = {
                    TextButton(
                        onClick = {
                            AppSettings.setBitPerfectMode(mode)
                            pendingBitPerfectMode = null
                        },
                    ) {
                        Text(stringResource(R.string.bit_perfect_output))
                    }
                },
                dismissButton = {
                    TextButton(onClick = { pendingBitPerfectMode = null }) {
                        Text(stringResource(R.string.cancel))
                    }
                },
            )
        }
    }
}

private suspend fun LazyListState.scrollToTopEased() {
    val firstIndex = this.firstVisibleItemIndex
    val scrollOffset = this.firstVisibleItemScrollOffset
    if (firstIndex == 0 && scrollOffset == 0) return

    val visibleItems = this.layoutInfo.visibleItemsInfo
    if (visibleItems.isEmpty()) return

    val avgHeight = visibleItems.sumOf { it.size }.toFloat() / visibleItems.size
    val estimatedDistance = avgHeight * firstIndex + scrollOffset

    if (firstIndex > FAR_LIST_THRESHOLD) {
        val targetIndex = firstIndex - FAR_LIST_THRESHOLD.coerceAtMost(firstIndex)
        this.scrollToItem(targetIndex)
        delay(16L)
        val remainingOffset = this.firstVisibleItemScrollOffset.toFloat() +
            (visibleItems.firstOrNull()?.size?.toFloat() ?: 0f)
        if (remainingOffset > 0f) {
            this.animateScrollBy(
                value = -remainingOffset,
                animationSpec = tween(SCROLL_TO_TOP_DURATION_MS, easing = FastOutSlowInEasing),
            )
        }
    } else if (estimatedDistance > 0f) {
        this.animateScrollBy(
            value = -estimatedDistance,
            animationSpec = tween(SCROLL_TO_TOP_DURATION_MS, easing = FastOutSlowInEasing),
        )
    }

    if (this.firstVisibleItemIndex != 0 || this.firstVisibleItemScrollOffset != 0) {
        this.animateScrollToItem(0)
    }
}
