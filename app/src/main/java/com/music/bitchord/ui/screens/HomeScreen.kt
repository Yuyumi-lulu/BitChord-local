package com.music.bitchord.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.QueueMusic
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Equalizer
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.pulltorefresh.PullToRefreshState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import com.music.bitchord.R
import com.music.bitchord.data.LocalGroup
import com.music.bitchord.data.OfflinePlaylists
import com.music.bitchord.data.model.BrowseType
import com.music.bitchord.data.model.CARD_ART_PX
import com.music.bitchord.data.model.ROW_ART_PX
import com.music.bitchord.data.model.Song
import com.music.bitchord.data.model.artworkAt
import com.music.bitchord.data.model.playingRowMatcher
import com.music.bitchord.data.stats.ReplaySummary
import com.music.bitchord.ui.components.CoverPlaceholder
import com.music.bitchord.ui.components.PAGE_GUTTER
import com.music.bitchord.ui.components.PullToRefresh
import com.music.bitchord.ui.components.ROW_DIVIDER_INSET
import com.music.bitchord.ui.components.SHELF_CARD_WIDTH
import com.music.bitchord.ui.components.SearchPlayingBars
import com.music.bitchord.ui.components.ShelfRow
import com.music.bitchord.ui.components.SongRow
import com.music.bitchord.ui.components.feedSkeleton
import com.music.bitchord.ui.components.longPressMenuClickable
import com.music.bitchord.ui.components.thumbnailBorder
import com.music.bitchord.ui.components.trackColumnWidth
import com.music.bitchord.ui.player.MeshGradientBackground
import com.music.bitchord.ui.player.WelcomeMeshPalettes
import com.music.bitchord.ui.theme.AccentRed
import com.music.bitchord.ui.theme.rememberArtworkPalette
import java.util.Calendar
import java.util.Locale
import kotlin.random.Random

private val HERO_CARD_WIDTH = 236.dp
private val HERO_CARD_HEIGHT = 306.dp
private val ARTIST_AVATAR_SIZE = 112.dp
private val FOLDER_CARD_WIDTH = 148.dp

private data class HomeHeroPick(
    val id: String,
    val eyebrow: String,
    val title: String,
    val subtitle: String,
    val thumbnailUrl: String?,
    val paletteIndex: Int,
    val songs: List<Song>,
    val shuffleOnPlay: Boolean = false,
    val targetGroup: LocalGroup? = null,
    val isLikedMix: Boolean = false,
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LocalHomeScreen(
    localSongs: List<Song>,
    loading: Boolean,
    hasPermission: Boolean,
    recentSongs: List<Song>,
    recentlyAddedAlbums: List<LocalGroup>,
    recentlyAddedSongs: List<Song>,
    playlists: List<LocalGroup>,
    artists: List<LocalGroup>,
    folders: List<LocalGroup>,
    likedCount: Int,
    replaySummary: ReplaySummary?,
    currentSong: Song?,
    isPlaying: Boolean,
    listState: LazyListState,
    refreshing: Boolean,
    onRefresh: () -> Unit,
    pullState: PullToRefreshState,
    contentPadding: PaddingValues,
    onGrantPermission: () -> Unit,
    onChooseFolder: () -> Unit,
    onPlaySongs: (List<Song>, Int) -> Unit,
    onShuffleSongs: (List<Song>) -> Unit,
    onSongLongPress: (Song) -> Unit,
    onSongSwipe: (Song) -> Unit,
    onOpenGroup: (LocalGroup) -> Unit,
    onGroupLongPress: (LocalGroup) -> Unit,
    onOpenLiked: () -> Unit,
    onCreatePlaylist: () -> Unit,
    onOpenHistory: () -> Unit,
    onOpenEqualizer: () -> Unit,
    onOpenReplay: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var seed by rememberSaveable { mutableIntStateOf(Random.nextInt()) }
    val handleRefresh = {
        seed = Random.nextInt()
        onRefresh()
    }

    val greeting = remember { timeOfDayGreeting() }
    val albumCount = recentlyAddedAlbums.size
    val likedPlaylist = remember(playlists) {
        playlists.firstOrNull { OfflinePlaylists.isLikedPage(it.browseId) }
    }

    val heroPicks = remember(
        localSongs,
        recentSongs,
        recentlyAddedAlbums,
        artists,
        likedPlaylist,
        seed,
    ) {
        buildHeroPicks(
            localSongs = localSongs,
            recentSongs = recentSongs,
            recentlyAddedAlbums = recentlyAddedAlbums,
            artists = artists,
            likedPlaylist = likedPlaylist,
            seed = seed,
        )
    }

    val quickPickColumns = remember(localSongs, seed) {
        if (localSongs.isEmpty()) {
            emptyList()
        } else {
            val ordered = if (localSongs.size > 16) {
                localSongs.shuffled(Random(seed)).take(16)
            } else {
                localSongs
            }
            ordered.chunked(4)
        }
    }

    val isCurrentRecent = remember(recentSongs, currentSong) {
        playingRowMatcher(recentSongs, currentSong)
    }
    val isCurrentLibrary = remember(localSongs, currentSong) {
        playingRowMatcher(localSongs, currentSong)
    }

    PullToRefresh(
        refreshing = refreshing,
        onRefresh = handleRefresh,
        state = pullState,
        modifier = modifier,
    ) {
        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(
                top = contentPadding.calculateTopPadding(),
                bottom = contentPadding.calculateBottomPadding(),
            ),
        ) {
            // 1. Apple Music large header + summary subtitle + quick-action pills
            item(key = "home:header") {
                Column(modifier = Modifier.fillMaxWidth()) {
                    Text(
                        text = stringResource(R.string.home),
                        style = MaterialTheme.typography.displayLarge,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onBackground,
                        modifier = Modifier.padding(horizontal = PAGE_GUTTER),
                    )
                    val subtitle = if (hasPermission && localSongs.isNotEmpty()) {
                        val songsLabel = pluralStringResource(R.plurals.song_count_plural, localSongs.size, localSongs.size)
                        if (albumCount > 0) {
                            val albumsLabel = pluralStringResource(R.plurals.album_count, albumCount, albumCount)
                            "$greeting · $songsLabel · $albumsLabel"
                        } else {
                            "$greeting · $songsLabel"
                        }
                    } else {
                        greeting
                    }
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(
                            start = PAGE_GUTTER,
                            end = PAGE_GUTTER,
                            top = 2.dp,
                            bottom = 14.dp,
                        ),
                    )
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = PAGE_GUTTER),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.padding(bottom = 22.dp),
                    ) {
                        if (localSongs.isNotEmpty()) {
                            item(key = "pill:shuffle") {
                                QuickActionPill(
                                    label = stringResource(R.string.shuffle),
                                    icon = Icons.Rounded.Shuffle,
                                    containerColor = AccentRed,
                                    contentColor = Color.White,
                                    onClick = { onShuffleSongs(localSongs) },
                                )
                            }
                        }
                        if (likedCount > 0) {
                            item(key = "pill:favorites") {
                                QuickActionPill(
                                    label = stringResource(R.string.auto_liked),
                                    icon = Icons.Rounded.Favorite,
                                    iconTint = AccentRed,
                                    onClick = {
                                        val songs = likedPlaylist?.songs.orEmpty()
                                        if (songs.isNotEmpty()) onOpenLiked()
                                    },
                                )
                            }
                        }
                        item(key = "pill:eq") {
                            QuickActionPill(
                                label = stringResource(R.string.equalizer),
                                icon = Icons.Rounded.Equalizer,
                                onClick = onOpenEqualizer,
                            )
                        }
                        item(key = "pill:replay") {
                            QuickActionPill(
                                label = stringResource(R.string.replay),
                                icon = Icons.Rounded.BarChart,
                                onClick = onOpenReplay,
                            )
                        }
                    }
                }
            }

            // 2. Permission / Loading / Empty states
            if (!hasPermission) {
                item(key = "home:permission") {
                    HomeNoticeCard(
                        icon = Icons.Rounded.LibraryMusic,
                        title = stringResource(R.string.local_music),
                        body = "Allow access to audio files stored on this device to fill your Home screen.",
                        primaryLabel = "Grant permission",
                        onPrimary = onGrantPermission,
                        secondaryLabel = stringResource(R.string.local_music_folder),
                        onSecondary = onChooseFolder,
                    )
                }
                return@LazyColumn
            }

            if (loading && localSongs.isEmpty()) {
                feedSkeleton(shelves = 3)
                return@LazyColumn
            }

            if (localSongs.isEmpty()) {
                item(key = "home:empty") {
                    HomeNoticeCard(
                        icon = Icons.Rounded.MusicNote,
                        title = "No music found on this device",
                        body = "Add audio files or choose the folder where your music is stored.",
                        primaryLabel = stringResource(R.string.local_music_folder),
                        onPrimary = onChooseFolder,
                        secondaryLabel = "Rescan",
                        onSecondary = onRefresh,
                        secondaryIcon = Icons.Rounded.Refresh,
                    )
                }
                return@LazyColumn
            }

            // 3. Top Picks for You (Apple Music editorial hero cards)
            if (heroPicks.isNotEmpty()) {
                item(key = "home:top_picks") {
                    Column(modifier = Modifier.padding(bottom = 26.dp)) {
                        HomeSectionHeader(title = "Top Picks for You")
                        ShelfRow(
                            contentPadding = PaddingValues(horizontal = PAGE_GUTTER),
                            horizontalArrangement = Arrangement.spacedBy(14.dp),
                        ) {
                            items(heroPicks, key = { it.id }) { pick ->
                                HeroEditorialCard(
                                    pick = pick,
                                    onClick = {
                                        when {
                                            pick.isLikedMix -> onOpenLiked()
                                            pick.targetGroup != null -> onOpenGroup(pick.targetGroup)
                                            pick.shuffleOnPlay -> onShuffleSongs(pick.songs)
                                            pick.songs.isNotEmpty() -> onPlaySongs(pick.songs, 0)
                                        }
                                    },
                                    onPlayClick = {
                                        if (pick.songs.isNotEmpty()) {
                                            if (pick.shuffleOnPlay) onShuffleSongs(pick.songs)
                                            else onPlaySongs(pick.songs, 0)
                                        }
                                    },
                                    onLongPress = {
                                        val group = pick.targetGroup ?: LocalGroup(
                                            browseId = pick.id,
                                            title = pick.title,
                                            subtitle = pick.subtitle,
                                            thumbnailUrl = pick.thumbnailUrl,
                                            type = BrowseType.PLAYLIST,
                                            songs = pick.songs,
                                        )
                                        onGroupLongPress(group)
                                    },
                                )
                            }
                        }
                    }
                }
            }

            // 4. Recently Played
            if (recentSongs.isNotEmpty()) {
                item(key = "home:recently_played") {
                    Column(modifier = Modifier.padding(bottom = 26.dp)) {
                        HomeSectionHeader(
                            title = "Recently Played",
                            onAction = onOpenHistory,
                        )
                        ShelfRow(
                            contentPadding = PaddingValues(horizontal = PAGE_GUTTER),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            itemsIndexed(
                                items = recentSongs.take(18),
                                key = { index, song -> "recent:${song.videoId}:$index" },
                            ) { index, song ->
                                val current = isCurrentRecent(song)
                                SquareMediaCard(
                                    title = song.title,
                                    subtitle = song.artist,
                                    artworkUrl = song.thumbnailUrl,
                                    fallbackIcon = Icons.Rounded.MusicNote,
                                    isCurrent = current,
                                    isPlaying = current && isPlaying,
                                    onClick = { onPlaySongs(recentSongs, index) },
                                    onLongPress = { onSongLongPress(song) },
                                )
                            }
                        }
                    }
                }
            }

            // 5. Quick Picks (4-row snapping columns)
            if (quickPickColumns.isNotEmpty()) {
                item(key = "home:quick_picks") {
                    Column(modifier = Modifier.padding(bottom = 26.dp)) {
                        HomeSectionHeader(title = "Quick Picks")
                        BoxWithConstraints {
                            val columnWidth = trackColumnWidth(maxWidth)
                            ShelfRow(
                                contentPadding = PaddingValues(horizontal = PAGE_GUTTER),
                                horizontalArrangement = Arrangement.spacedBy(14.dp),
                            ) {
                                itemsIndexed(
                                    items = quickPickColumns,
                                    key = { index, col -> "qp:$index:${col.firstOrNull()?.videoId.orEmpty()}" },
                                ) { _, columnSongs ->
                                    Column(modifier = Modifier.width(columnWidth)) {
                                        columnSongs.forEachIndexed { rowIndex, song ->
                                            val songIndex = localSongs.indexOf(song).coerceAtLeast(0)
                                            val current = isCurrentLibrary(song)
                                            SongRow(
                                                song = song,
                                                onClick = { onPlaySongs(localSongs, songIndex) },
                                                onLongPress = { onSongLongPress(song) },
                                                onSwipeToQueue = { onSongSwipe(song) },
                                                isCurrent = current,
                                                isPlaying = current && isPlaying,
                                                searchPlayingStyle = true,
                                            )
                                            if (rowIndex < columnSongs.lastIndex) {
                                                HorizontalDivider(
                                                    modifier = Modifier.padding(start = ROW_DIVIDER_INSET),
                                                    thickness = 0.5.dp,
                                                    color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f),
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // 6. Recently Added (albums preferred, falling back to tracks)
            if (recentlyAddedAlbums.isNotEmpty()) {
                item(key = "home:recently_added_albums") {
                    Column(modifier = Modifier.padding(bottom = 26.dp)) {
                        HomeSectionHeader(title = "Recently Added")
                        ShelfRow(
                            contentPadding = PaddingValues(horizontal = PAGE_GUTTER),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            items(recentlyAddedAlbums, key = { it.browseId }) { album ->
                                SquareMediaCard(
                                    title = album.title,
                                    subtitle = album.subtitle.ifBlank {
                                        pluralStringResource(R.plurals.song_count_plural, album.songs.size, album.songs.size)
                                    },
                                    artworkUrl = album.thumbnailUrl,
                                    fallbackIcon = Icons.Rounded.LibraryMusic,
                                    onClick = { onOpenGroup(album) },
                                    onLongPress = { onGroupLongPress(album) },
                                )
                            }
                        }
                    }
                }
            } else if (recentlyAddedSongs.isNotEmpty()) {
                item(key = "home:recently_added_songs") {
                    Column(modifier = Modifier.padding(bottom = 26.dp)) {
                        HomeSectionHeader(title = "Recently Added")
                        ShelfRow(
                            contentPadding = PaddingValues(horizontal = PAGE_GUTTER),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            itemsIndexed(
                                items = recentlyAddedSongs.take(18),
                                key = { index, song -> "added:${song.videoId}:$index" },
                            ) { index, song ->
                                val current = isCurrentLibrary(song)
                                SquareMediaCard(
                                    title = song.title,
                                    subtitle = song.artist,
                                    artworkUrl = song.thumbnailUrl,
                                    fallbackIcon = Icons.Rounded.MusicNote,
                                    isCurrent = current,
                                    isPlaying = current && isPlaying,
                                    onClick = { onPlaySongs(recentlyAddedSongs, index) },
                                    onLongPress = { onSongLongPress(song) },
                                )
                            }
                        }
                    }
                }
            }

            // 7. Your Playlists
            item(key = "home:playlists") {
                Column(modifier = Modifier.padding(bottom = 26.dp)) {
                    HomeSectionHeader(title = stringResource(R.string.playlists))
                    ShelfRow(
                        contentPadding = PaddingValues(horizontal = PAGE_GUTTER),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        items(playlists, key = { it.browseId }) { playlist ->
                            val isLiked = OfflinePlaylists.isLikedPage(playlist.browseId)
                            val countText = pluralStringResource(
                                R.plurals.song_count_plural,
                                playlist.songs.size,
                                playlist.songs.size,
                            )
                            SquareMediaCard(
                                title = playlist.title,
                                subtitle = countText,
                                artworkUrl = if (isLiked) null else playlist.thumbnailUrl,
                                fallbackIcon = if (isLiked) Icons.Rounded.Favorite else Icons.AutoMirrored.Rounded.QueueMusic,
                                useLikedGradient = isLiked,
                                onClick = { if (isLiked) onOpenLiked() else onOpenGroup(playlist) },
                                onLongPress = { onGroupLongPress(playlist) },
                            )
                        }
                        item(key = "home:playlist_new") {
                            NewPlaylistCard(onClick = onCreatePlaylist)
                        }
                    }
                }
            }

            // 8. Your Artists
            if (artists.isNotEmpty()) {
                item(key = "home:artists") {
                    Column(modifier = Modifier.padding(bottom = 26.dp)) {
                        HomeSectionHeader(title = stringResource(R.string.artists))
                        ShelfRow(
                            contentPadding = PaddingValues(horizontal = PAGE_GUTTER),
                            horizontalArrangement = Arrangement.spacedBy(16.dp),
                        ) {
                            items(artists.take(20), key = { it.browseId }) { artist ->
                                ArtistCircleCard(
                                    group = artist,
                                    onClick = { onOpenGroup(artist) },
                                    onLongPress = { onGroupLongPress(artist) },
                                )
                            }
                        }
                    }
                }
            }

            // 9. Folders
            if (folders.size > 1) {
                item(key = "home:folders") {
                    Column(modifier = Modifier.padding(bottom = 26.dp)) {
                        HomeSectionHeader(title = stringResource(R.string.folders))
                        ShelfRow(
                            contentPadding = PaddingValues(horizontal = PAGE_GUTTER),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            items(folders, key = { it.browseId }) { folder ->
                                FolderCard(
                                    group = folder,
                                    onClick = { onOpenGroup(folder) },
                                    onLongPress = { onGroupLongPress(folder) },
                                )
                            }
                        }
                    }
                }
            }

            // 10. Replay summary banner
            if (replaySummary != null && replaySummary.minutes > 0L) {
                item(key = "home:replay_banner") {
                    ReplayBannerCard(
                        summary = replaySummary,
                        onClick = onOpenReplay,
                        modifier = Modifier
                            .padding(horizontal = PAGE_GUTTER)
                            .padding(bottom = 16.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun HomeSectionHeader(
    title: String,
    onAction: (() -> Unit)? = null,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .then(
                if (onAction != null) {
                    Modifier.clickable(onClick = onAction)
                } else {
                    Modifier
                },
            )
            .padding(horizontal = PAGE_GUTTER, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.headlineMedium,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onBackground,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        if (onAction != null) {
            Spacer(Modifier.width(4.dp))
            Icon(
                imageVector = Icons.Rounded.ChevronRight,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(22.dp),
            )
        }
    }
}

@Composable
private fun QuickActionPill(
    label: String,
    icon: ImageVector,
    onClick: () -> Unit,
    containerColor: Color = MaterialTheme.colorScheme.surfaceVariant,
    contentColor: Color = MaterialTheme.colorScheme.onSurface,
    iconTint: Color = contentColor,
) {
    Row(
        modifier = Modifier
            .clip(CircleShape)
            .background(containerColor)
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(7.dp),
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = iconTint,
            modifier = Modifier.size(18.dp),
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.SemiBold,
            color = contentColor,
            maxLines = 1,
        )
    }
}

@Composable
private fun HeroEditorialCard(
    pick: HomeHeroPick,
    onClick: () -> Unit,
    onPlayClick: () -> Unit,
    onLongPress: () -> Unit,
) {
    val shape = RoundedCornerShape(16.dp)
    val palette = rememberArtworkPalette(pick.thumbnailUrl)
    val meshPalette = WelcomeMeshPalettes[pick.paletteIndex % WelcomeMeshPalettes.size]
    val bottomTint = if (pick.thumbnailUrl != null) {
        palette.accent.copy(alpha = 0.85f)
    } else {
        Color.Black.copy(alpha = 0.45f)
    }

    Box(
        modifier = Modifier
            .width(HERO_CARD_WIDTH)
            .height(HERO_CARD_HEIGHT)
            .clip(shape)
            .thumbnailBorder(shape)
            .longPressMenuClickable(onClick = onClick, onLongClick = onLongPress),
    ) {
        if (pick.thumbnailUrl != null) {
            AsyncImage(
                model = pick.thumbnailUrl.artworkAt(CARD_ART_PX),
                contentDescription = pick.title,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
        } else {
            MeshGradientBackground(
                palette = meshPalette,
                trackKey = pick.id,
                continuous = false,
                blurRadius = 36.dp,
                modifier = Modifier.fillMaxSize(),
            )
        }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        0.0f to Color.Black.copy(alpha = 0.25f),
                        0.42f to Color.Transparent,
                        0.72f to bottomTint.copy(alpha = 0.60f),
                        1.0f to Color.Black.copy(alpha = 0.88f),
                    ),
                ),
        )

        Text(
            text = pick.eyebrow.uppercase(Locale.ROOT),
            style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 1.0.sp),
            fontWeight = FontWeight.Bold,
            color = Color.White.copy(alpha = 0.88f),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier
                .align(Alignment.TopStart)
                .padding(16.dp),
        )

        Row(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .fillMaxWidth()
                .padding(16.dp),
            verticalAlignment = Alignment.Bottom,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = pick.title,
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = Color.White,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = pick.subtitle,
                    style = MaterialTheme.typography.bodyMedium,
                    color = Color.White.copy(alpha = 0.82f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(Color.White.copy(alpha = 0.22f))
                    .border(0.75.dp, Color.White.copy(alpha = 0.35f), CircleShape)
                    .clickable(onClick = onPlayClick),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Rounded.PlayArrow,
                    contentDescription = stringResource(R.string.play),
                    tint = Color.White,
                    modifier = Modifier.size(24.dp),
                )
            }
        }
    }
}

@Composable
private fun SquareMediaCard(
    title: String,
    subtitle: String,
    artworkUrl: String?,
    fallbackIcon: ImageVector,
    onClick: () -> Unit,
    onLongPress: (() -> Unit)? = null,
    isCurrent: Boolean = false,
    isPlaying: Boolean = false,
    useLikedGradient: Boolean = false,
) {
    val shape = RoundedCornerShape(10.dp)
    Column(
        modifier = Modifier
            .width(SHELF_CARD_WIDTH)
            .clip(shape)
            .longPressMenuClickable(onClick = onClick, onLongClick = onLongPress),
    ) {
        Box(
            modifier = Modifier
                .size(SHELF_CARD_WIDTH)
                .clip(shape)
                .thumbnailBorder(shape),
        ) {
            when {
                useLikedGradient -> Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.linearGradient(
                                listOf(Color(0xFFFF2D55), Color(0xFFFF6B4A)),
                            ),
                        ),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Favorite,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(56.dp),
                    )
                }
                artworkUrl != null -> AsyncImage(
                    model = artworkUrl.artworkAt(CARD_ART_PX),
                    contentDescription = title,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
                else -> CoverPlaceholder(
                    icon = fallbackIcon,
                    modifier = Modifier.fillMaxSize(),
                )
            }
            if (isCurrent) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color.Black.copy(alpha = 0.35f)),
                    contentAlignment = Alignment.Center,
                ) {
                    if (isPlaying) {
                        SearchPlayingBars()
                    } else {
                        Icon(
                            imageVector = Icons.Rounded.PlayArrow,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(30.dp),
                        )
                    }
                }
            }
        }
        Spacer(Modifier.height(7.dp))
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium.copy(fontSize = 14.sp),
            fontWeight = FontWeight.Medium,
            color = if (isCurrent) AccentRed else MaterialTheme.colorScheme.onBackground,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Text(
            text = subtitle,
            style = MaterialTheme.typography.bodyMedium.copy(fontSize = 12.sp),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun NewPlaylistCard(onClick: () -> Unit) {
    val shape = RoundedCornerShape(10.dp)
    Column(
        modifier = Modifier
            .width(SHELF_CARD_WIDTH)
            .clip(shape)
            .clickable(onClick = onClick),
    ) {
        Box(
            modifier = Modifier
                .size(SHELF_CARD_WIDTH)
                .clip(shape)
                .background(MaterialTheme.colorScheme.surfaceVariant)
                .border(0.75.dp, MaterialTheme.colorScheme.outline, shape),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = Icons.Rounded.Add,
                contentDescription = "New playlist",
                tint = AccentRed,
                modifier = Modifier.size(44.dp),
            )
        }
        Spacer(Modifier.height(7.dp))
        Text(
            text = "New playlist",
            style = MaterialTheme.typography.titleMedium.copy(fontSize = 14.sp),
            fontWeight = FontWeight.Medium,
            color = MaterialTheme.colorScheme.onBackground,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Text(
            text = "Local offline",
            style = MaterialTheme.typography.bodyMedium.copy(fontSize = 12.sp),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun ArtistCircleCard(
    group: LocalGroup,
    onClick: () -> Unit,
    onLongPress: () -> Unit,
) {
    Column(
        modifier = Modifier
            .width(ARTIST_AVATAR_SIZE)
            .clip(RoundedCornerShape(12.dp))
            .longPressMenuClickable(onClick = onClick, onLongClick = onLongPress),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            modifier = Modifier
                .size(ARTIST_AVATAR_SIZE)
                .clip(CircleShape)
                .border(0.5.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.6f), CircleShape),
        ) {
            if (group.thumbnailUrl != null) {
                AsyncImage(
                    model = group.thumbnailUrl.artworkAt(ROW_ART_PX),
                    contentDescription = group.title,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
            } else {
                CoverPlaceholder(
                    icon = Icons.Rounded.Person,
                    modifier = Modifier.fillMaxSize(),
                )
            }
        }
        Spacer(Modifier.height(8.dp))
        Text(
            text = group.title,
            style = MaterialTheme.typography.titleMedium.copy(fontSize = 14.sp),
            fontWeight = FontWeight.Medium,
            color = MaterialTheme.colorScheme.onBackground,
            textAlign = TextAlign.Center,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Text(
            text = pluralStringResource(R.plurals.song_count_plural, group.songs.size, group.songs.size),
            style = MaterialTheme.typography.bodyMedium.copy(fontSize = 12.sp),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun FolderCard(
    group: LocalGroup,
    onClick: () -> Unit,
    onLongPress: () -> Unit,
) {
    val shape = RoundedCornerShape(12.dp)
    Column(
        modifier = Modifier
            .width(FOLDER_CARD_WIDTH)
            .clip(shape)
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .border(0.5.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.6f), shape)
            .longPressMenuClickable(onClick = onClick, onLongClick = onLongPress)
            .padding(12.dp),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(1.45f)
                .clip(RoundedCornerShape(8.dp)),
        ) {
            if (group.thumbnailUrl != null) {
                AsyncImage(
                    model = group.thumbnailUrl.artworkAt(CARD_ART_PX),
                    contentDescription = group.title,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color.Black.copy(alpha = 0.25f)),
                )
            } else {
                CoverPlaceholder(
                    icon = Icons.Rounded.Folder,
                    modifier = Modifier.fillMaxSize(),
                )
            }
            Icon(
                imageVector = Icons.Rounded.Folder,
                contentDescription = null,
                tint = Color.White,
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(8.dp)
                    .size(20.dp),
            )
        }
        Spacer(Modifier.height(8.dp))
        Text(
            text = group.title,
            style = MaterialTheme.typography.titleMedium.copy(fontSize = 14.sp),
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onBackground,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Text(
            text = pluralStringResource(R.plurals.song_count_plural, group.songs.size, group.songs.size),
            style = MaterialTheme.typography.bodyMedium.copy(fontSize = 12.sp),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun ReplayBannerCard(
    summary: ReplaySummary,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val shape = RoundedCornerShape(18.dp)
    Box(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .background(
                Brush.linearGradient(
                    listOf(Color(0xFFFA2D48), Color(0xFF9C1D6A), Color(0xFF2B1B54)),
                ),
            )
            .clickable(onClick = onClick)
            .padding(20.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = stringResource(R.string.replay).uppercase(Locale.ROOT),
                    style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 1.1.sp),
                    fontWeight = FontWeight.Bold,
                    color = Color.White.copy(alpha = 0.85f),
                )
                Spacer(Modifier.height(4.dp))
                val minutesText = pluralStringResource(
                    R.plurals.minute_count,
                    summary.minutes.coerceAtMost(Int.MAX_VALUE.toLong()).toInt(),
                    summary.minutes.coerceAtMost(Int.MAX_VALUE.toLong()).toInt(),
                )
                Text(
                    text = "$minutesText listened",
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.Bold,
                    color = Color.White,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                val highlight = summary.artists.firstOrNull()?.title
                    ?: summary.songs.firstOrNull()?.song?.title
                if (!highlight.isNullOrBlank()) {
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = "Top pick · $highlight",
                        style = MaterialTheme.typography.bodyMedium,
                        color = Color.White.copy(alpha = 0.82f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(CircleShape)
                    .background(Color.White.copy(alpha = 0.2f)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Rounded.BarChart,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(24.dp),
                )
            }
        }
    }
}

@Composable
private fun HomeNoticeCard(
    icon: ImageVector,
    title: String,
    body: String,
    primaryLabel: String,
    onPrimary: () -> Unit,
    secondaryLabel: String? = null,
    onSecondary: (() -> Unit)? = null,
    secondaryIcon: ImageVector? = null,
) {
    val shape = RoundedCornerShape(18.dp)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = PAGE_GUTTER, vertical = 12.dp)
            .clip(shape)
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = AccentRed,
            modifier = Modifier.size(42.dp),
        )
        Text(
            text = title,
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onBackground,
            textAlign = TextAlign.Center,
        )
        Text(
            text = body,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
        Button(
            onClick = onPrimary,
            colors = ButtonDefaults.buttonColors(containerColor = AccentRed, contentColor = Color.White),
        ) {
            Text(primaryLabel)
        }
        if (secondaryLabel != null && onSecondary != null) {
            TextButton(onClick = onSecondary) {
                if (secondaryIcon != null) {
                    Icon(secondaryIcon, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                }
                Text(secondaryLabel)
            }
        }
    }
}

private fun buildHeroPicks(
    localSongs: List<Song>,
    recentSongs: List<Song>,
    recentlyAddedAlbums: List<LocalGroup>,
    artists: List<LocalGroup>,
    likedPlaylist: LocalGroup?,
    seed: Int,
): List<HomeHeroPick> {
    if (localSongs.isEmpty()) return emptyList()
    val picks = ArrayList<HomeHeroPick>(5)
    val rng = Random(seed)

    // 1. Favorites Mix or Quick Mix
    val likedSongs = likedPlaylist?.songs.orEmpty()
    if (likedSongs.isNotEmpty()) {
        picks += HomeHeroPick(
            id = "hero:favorites",
            eyebrow = "Made for you",
            title = "Favorites Mix",
            subtitle = "${likedSongs.size} liked songs",
            thumbnailUrl = likedSongs.firstNotNullOfOrNull { it.thumbnailUrl },
            paletteIndex = 0,
            songs = likedSongs,
            shuffleOnPlay = true,
            isLikedMix = true,
        )
    } else {
        val mixSongs = localSongs.shuffled(rng).take(40)
        picks += HomeHeroPick(
            id = "hero:quick_mix",
            eyebrow = "Made for you",
            title = "Quick Mix",
            subtitle = "${mixSongs.size} local tracks",
            thumbnailUrl = mixSongs.firstNotNullOfOrNull { it.thumbnailUrl },
            paletteIndex = 0,
            songs = mixSongs,
            shuffleOnPlay = true,
        )
    }

    // 2. Heavy Rotation (when recent plays exist)
    if (recentSongs.size >= 3) {
        picks += HomeHeroPick(
            id = "hero:heavy_rotation",
            eyebrow = "Heavy rotation",
            title = "On Repeat",
            subtitle = "Your recent favorites",
            thumbnailUrl = recentSongs.firstNotNullOfOrNull { it.thumbnailUrl },
            paletteIndex = 1,
            songs = recentSongs.take(25),
        )
    }

    // 3. Newest Album
    recentlyAddedAlbums.firstOrNull()?.let { album ->
        picks += HomeHeroPick(
            id = "hero:album:${album.browseId}",
            eyebrow = "Recently added",
            title = album.title,
            subtitle = album.subtitle.ifBlank { "${album.songs.size} tracks" },
            thumbnailUrl = album.thumbnailUrl,
            paletteIndex = 2,
            songs = album.songs,
            targetGroup = album,
        )
    }

    // 4. Artist Spotlight
    artists.maxByOrNull { it.songs.size }?.let { artist ->
        picks += HomeHeroPick(
            id = "hero:artist:${artist.browseId}",
            eyebrow = "Artist spotlight",
            title = artist.title,
            subtitle = "${artist.songs.size} tracks in library",
            thumbnailUrl = artist.thumbnailUrl,
            paletteIndex = 3,
            songs = artist.songs,
            targetGroup = artist,
        )
    }

    // 5. Rediscover (tracks not in recent plays)
    if (localSongs.size >= 8) {
        val recentIds = recentSongs.mapTo(HashSet()) { it.localUri ?: it.videoId }
        val unplayed = localSongs.filterNot { (it.localUri ?: it.videoId) in recentIds }
        if (unplayed.size >= 3) {
            val rediscoverSongs = unplayed.shuffled(rng).take(30)
            picks += HomeHeroPick(
                id = "hero:rediscover",
                eyebrow = "Rediscover",
                title = "Deep Cuts",
                subtitle = "${unplayed.size} tracks to revisit",
                thumbnailUrl = rediscoverSongs.firstNotNullOfOrNull { it.thumbnailUrl },
                paletteIndex = 4 % WelcomeMeshPalettes.size,
                songs = rediscoverSongs,
                shuffleOnPlay = true,
            )
        }
    }

    return picks
}

private fun timeOfDayGreeting(): String {
    val hour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
    return when (hour) {
        in 5..11 -> "Good morning"
        in 12..17 -> "Good afternoon"
        else -> "Good evening"
    }
}
