package com.music.bitchord.ui.tv.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import com.music.bitchord.data.model.DetailPage
import com.music.bitchord.data.model.Song
import com.music.bitchord.data.model.UiState
import com.music.bitchord.ui.tv.components.ProvideTvComfortScrolling
import com.music.bitchord.ui.tv.components.TvActivityIndicator
import com.music.bitchord.ui.tv.components.TvChromeScrollEffect
import com.music.bitchord.ui.tv.components.TvErrorState
import com.music.bitchord.ui.tv.components.TvRow
import com.music.bitchord.ui.tv.components.TvShelfTitle
import com.music.bitchord.ui.tv.components.TvSongRow
import com.music.bitchord.ui.tv.theme.TvDimensions
import com.music.bitchord.ui.tv.theme.TvType
import kotlinx.coroutines.launch

/** Local songs per horizontal column on the artist screen. */
private const val SongsPerColumn = 4

@Composable
internal fun TvArtistContent(
    page: DetailPage?,
    title: String,
    artworkUrl: String?,
    playingId: String?,
    isPlaying: Boolean,
    onPlay: (List<Song>, Int) -> Unit,
    onShuffle: (List<Song>) -> Unit,
    onSongMenu: (Song) -> Unit,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val songs = (page?.songs as? UiState.Success)?.data.orEmpty()
    val listState = rememberLazyListState()
    val scope = rememberCoroutineScope()
    TvChromeScrollEffect(listState)

    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val heroHeight = maxHeight * 0.56f
        ProvideTvComfortScrolling(top = 38.dp, bottom = 77.dp) {
            LazyColumn(
                state = listState,
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(bottom = 45.dp),
                verticalArrangement = Arrangement.spacedBy(TvDimensions.ShelfSpacing - 11.dp),
            ) {
                item(key = "hero", contentType = "hero") {
                    TvArtistHero(
                        name = page?.title ?: title,
                        heroUrl = page?.thumbnailUrl ?: artworkUrl,
                        subtitle = if (songs.size == 1) "1 song" else "${songs.size} songs",
                        height = heroHeight,
                        canPlay = songs.isNotEmpty(),
                        onPlay = { onPlay(songs, 0) },
                        onShuffle = { onShuffle(songs) },
                        onActionsFocused = { scope.launch { listState.animateScrollToItem(0) } },
                    )
                }

                when (val state = page?.songs) {
                    null, UiState.Loading -> item(key = "loading") {
                        Box(Modifier.fillMaxWidth().padding(22.dp), contentAlignment = Alignment.Center) {
                            TvActivityIndicator()
                        }
                    }
                    is UiState.Error -> item(key = "error") {
                        TvErrorState(message = state.message, onRetry = onRetry, modifier = Modifier.height(208.dp))
                    }
                    is UiState.Success -> Unit
                }

                if (songs.isNotEmpty()) {
                    item(key = "songs", contentType = "songs") {
                        val columns = remember(songs) { songs.chunked(SongsPerColumn) }
                        Column {
                            TvShelfTitle(title = "Songs")
                            TvRow(
                                items = columns,
                                key = { it.first().videoId },
                                spacing = 19.dp,
                                top = 8.dp,
                                bottom = 8.dp,
                            ) { _, column ->
                                Column(modifier = Modifier.width(304.dp)) {
                                    column.forEach { song ->
                                        TvSongRow(
                                            song = song,
                                            showArtwork = true,
                                            isCurrent = song.videoId == playingId,
                                            isPlaying = isPlaying,
                                            onClick = { onPlay(songs, songs.indexOf(song)) },
                                            onLongClick = { onSongMenu(song) },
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
}

@Composable
private fun TvArtistHero(
    name: String,
    heroUrl: String?,
    subtitle: String,
    height: androidx.compose.ui.unit.Dp,
    canPlay: Boolean,
    onPlay: () -> Unit,
    onShuffle: () -> Unit,
    onActionsFocused: () -> Unit,
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(height),
    ) {
        if (!heroUrl.isNullOrBlank()) {
            AsyncImage(
                model = heroUrl,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                alignment = Alignment.TopCenter,
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
                    .drawWithContent {
                        drawContent()
                        drawRect(HeroSide)
                        drawRect(HeroFoot, blendMode = BlendMode.DstIn)
                    },
            )
        }
        Column(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .padding(start = TvDimensions.SafeMarginHorizontal, end = TvDimensions.SafeMarginHorizontal, bottom = 8.dp),
        ) {
            Text(
                text = name,
                style = TvType.LargeTitle.copy(fontSize = 39.sp, lineHeight = 44.sp, fontWeight = FontWeight.W800),
                color = Color.White,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            if (subtitle.isNotBlank()) {
                Spacer(Modifier.height(5.dp))
                Text(text = subtitle, style = TvType.Callout, color = Color.White.copy(alpha = 0.72f), maxLines = 1)
            }
            Spacer(Modifier.height(16.dp))
            TvActionRow(
                canPlay = canPlay,
                onPlay = onPlay,
                onShuffle = onShuffle,
                onFocused = onActionsFocused,
            )
        }
    }
}

private val HeroFoot = Brush.verticalGradient(
    0.45f to Color.Black,
    1f to Color.Transparent,
)

private val HeroSide = Brush.horizontalGradient(
    0f to Color.Black.copy(alpha = 0.45f),
    0.55f to Color.Transparent,
)
