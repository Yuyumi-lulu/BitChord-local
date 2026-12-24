package com.music.bitchord.ui.player

import android.graphics.Bitmap
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.IosShare
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.selection.toggleable
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.music.bitchord.R
import com.music.bitchord.data.settings.AppSettings
import com.music.bitchord.ui.components.IosSwitch
import com.music.bitchord.ui.haptics.Haptic
import com.music.bitchord.ui.haptics.rememberHaptics
import com.music.bitchord.ui.replay.ShareAction
import com.music.bitchord.ui.replay.cacheForSharing
import com.music.bitchord.ui.replay.saveToGallery
import com.music.bitchord.ui.replay.sendIntent
import com.music.bitchord.ui.screens.SegmentedControl
import dev.chrisbanes.haze.HazeState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Shares picked lyric lines as a still image card (offline local-only player;
 * no online Canvas video clips or remote audio fetching).
 */
@Composable
internal fun AndroidLyricsShareSheet(
    hazeState: HazeState,
    request: LyricsShareRequest,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val haptics = rememberHaptics()

    var image by remember(request) { mutableStateOf<Bitmap?>(null) }
    var failed by remember(request) { mutableStateOf(false) }
    var saved by remember(request) { mutableStateOf(false) }
    var story by remember(request) { mutableStateOf(true) }
    val showLogo by AppSettings.lyricsCardLogo.collectAsStateWithLifecycle()

    LaunchedEffect(request, story, showLogo) {
        image = null
        failed = false
        saved = false
        val rendered = withContext(Dispatchers.Default) {
            runCatching { renderLyricsShareCard(context, request, story = story, showLogo = showLogo) }.getOrNull()
        }
        if (rendered != null) image = rendered else failed = true
    }

    PlayerDrawer(
        title = stringResource(R.string.lyrics_share_title),
        hazeState = hazeState,
        onDismiss = onDismiss,
        modifier = modifier,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            SegmentedControl(
                options = listOf(
                    stringResource(R.string.lyrics_share_story),
                    stringResource(R.string.lyrics_share_story_revert),
                ),
                selectedIndex = if (story) 0 else 1,
                onSelect = { story = it == 0 },
                modifier = Modifier.fillMaxWidth(),
            )

            Box(
                modifier = Modifier
                    .fillMaxWidth(if (story) 0.56f else 0.9f)
                    .aspectRatio(if (story) 9f / 16f else 4f / 5f)
                    .clip(RoundedCornerShape(20.dp))
                    .background(Color.White.copy(alpha = 0.08f)),
                contentAlignment = Alignment.Center,
            ) {
                val bmp = image
                when {
                    bmp != null -> Image(
                        bitmap = bmp.asImageBitmap(),
                        contentDescription = null,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    failed -> Text(
                        text = stringResource(R.string.failed),
                        style = MaterialTheme.typography.bodyMedium,
                        color = Color.White.copy(alpha = 0.7f),
                    )
                    else -> CircularProgressIndicator(
                        color = Color.White,
                        modifier = Modifier.size(28.dp),
                        strokeWidth = 2.dp,
                    )
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .toggleable(
                        value = showLogo,
                        role = Role.Switch,
                        onValueChange = { AppSettings.setLyricsCardLogo(it) },
                    )
                    .padding(vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = stringResource(R.string.lyrics_share_show_logo),
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Medium,
                    color = Color.White,
                )
                IosSwitch(checked = showLogo, onCheckedChange = null)
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                ShareAction(
                    icon = Icons.Rounded.Download,
                    label = stringResource(if (saved) R.string.saved else R.string.save),
                    accent = false,
                    enabled = image != null && !saved,
                    onClick = {
                        val bmp = image ?: return@ShareAction
                        scope.launch {
                            if (saveToGallery(context, bmp, "bitchord-lyrics-${System.currentTimeMillis()}")) {
                                haptics.play(Haptic.Tap)
                                saved = true
                            }
                        }
                    },
                    modifier = Modifier.weight(1f),
                )
                ShareAction(
                    icon = Icons.Rounded.IosShare,
                    label = stringResource(R.string.share),
                    accent = true,
                    enabled = image != null,
                    onClick = {
                        val bmp = image ?: return@ShareAction
                        scope.launch {
                            val file = cacheForSharing(context, bmp, "lyrics_share.png") ?: return@launch
                            context.startActivity(sendIntent(file))
                        }
                    },
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}
