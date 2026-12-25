package com.music.bitchord.playback

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.media.AudioDeviceCallback
import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.media.audiofx.AudioEffect
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import androidx.annotation.OptIn
import androidx.core.os.bundleOf
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.Format
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.MimeTypes
import androidx.media3.common.Player
import androidx.media3.common.audio.AudioProcessor
import androidx.media3.common.audio.SonicAudioProcessor
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DefaultDataSource
import androidx.media3.exoplayer.DefaultLoadControl
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.analytics.AnalyticsListener
import androidx.media3.exoplayer.audio.AudioSink
import androidx.media3.exoplayer.audio.DefaultAudioSink
import androidx.media3.exoplayer.audio.SilenceSkippingAudioProcessor
import androidx.media3.exoplayer.mediacodec.MediaCodecSelector
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.exoplayer.source.ShuffleOrder
import androidx.media3.session.CommandButton
import androidx.media3.session.DefaultMediaNotificationProvider
import androidx.media3.session.LibraryResult
import androidx.media3.session.MediaConstants
import androidx.media3.session.MediaLibraryService
import androidx.media3.session.MediaSession
import androidx.media3.session.SessionCommand
import androidx.media3.session.SessionResult
import com.google.common.collect.ImmutableList
import com.google.common.util.concurrent.Futures
import com.google.common.util.concurrent.ListenableFuture
import com.music.bitchord.MainActivity
import com.music.bitchord.R
import com.music.bitchord.data.DebugLog
import com.music.bitchord.data.LocalGroups
import com.music.bitchord.data.LocalMediaRepository
import com.music.bitchord.data.OfflinePlaylists
import com.music.bitchord.data.model.QueueTier
import com.music.bitchord.data.model.Song
import com.music.bitchord.data.settings.AppSettings
import com.music.bitchord.data.settings.EqualizerMode
import com.music.bitchord.data.settings.OutputPcmMode
import com.music.bitchord.data.stats.ListeningRecorder
import com.music.bitchord.data.stats.ListeningStats
import com.music.bitchord.data.NerdStats
import com.music.bitchord.playback.AudioOutputPolicy
import com.music.bitchord.playback.audio.DspChain
import com.music.bitchord.playback.audio.PcmEncoding
import com.music.bitchord.playback.audio.PrecisionAudioSink
import com.music.bitchord.playback.audio.bitperfect.AndroidIdleReleaseScheduler
import com.music.bitchord.playback.audio.bitperfect.BitPerfectAudioSink
import com.music.bitchord.playback.audio.bitperfect.BitPerfectOutput
import com.music.bitchord.playback.audio.bitperfect.BitPerfectRoutingSink
import com.music.bitchord.playback.audio.bluetooth.BluetoothAudioTracker
import com.music.bitchord.playback.dsd.DsdExtractorsFactory
import androidx.media3.decoder.ffmpeg.FfmpegAudioRenderer
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.Renderer
import androidx.media3.exoplayer.audio.AudioRendererEventListener
import com.music.bitchord.playback.audio.DirectAudioProbe
import com.music.bitchord.playback.audio.OutputNegotiator
import com.music.bitchord.playback.audio.SourceDescriptor
import com.music.bitchord.playback.karaoke.KaraokeMasks
import com.music.bitchord.playback.karaoke.TrackMasks
import com.music.bitchord.playback.smart.TrackAnalyzer
import com.music.bitchord.wear.WearBridge
import com.music.bitchord.widget.MediaWidget
import com.music.bitchord.widget.MediaWidgetSnapshot
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.merge
import kotlinx.coroutines.guava.future
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

// ── Public session actions & extras (kept for PlayerConnection, Wear, Widgets) ──

const val ACTION_TOGGLE_AUTOPLAY = "com.music.bitchord.action.TOGGLE_AUTOPLAY"
const val ACTION_START_BOUNDED_CONTEXT = "com.music.bitchord.action.START_BOUNDED_CONTEXT"
const val ACTION_CLEAR_BOUNDED_CONTEXT = "com.music.bitchord.action.CLEAR_BOUNDED_CONTEXT"
const val EXTRA_BOUNDED_CONTEXT_SONGS = "bitchord.boundedContext.songs"
const val EXTRA_BOUNDED_CONTEXT_START_INDEX = "bitchord.boundedContext.startIndex"
const val EXTRA_BOUNDED_CONTEXT_SOURCE_TITLE = "bitchord.boundedContext.sourceTitle"
const val EXTRA_BOUNDED_CONTEXT_SOURCE_TYPE = "bitchord.boundedContext.sourceType"
const val EXTRA_BOUNDED_CONTEXT_SOURCE_ID = "bitchord.boundedContext.sourceId"
const val EXTRA_BOUNDED_CONTEXT_CONTINUATION = "bitchord.boundedContext.continuation"
const val ACTION_SWAP_VERSION = "com.music.bitchord.action.SWAP_VERSION"
const val EXTRA_SWAP_MEDIA_ITEM = "bitchord.swap.media_item"
const val ACTION_TOGGLE_FAVORITE = "com.music.bitchord.action.TOGGLE_FAVORITE"
const val ACTION_TOGGLE_SHUFFLE = "com.music.bitchord.action.TOGGLE_SHUFFLE"
const val ACTION_START_STATION = "com.music.bitchord.action.START_STATION"
const val ACTION_REVERT_TO_ORIGINAL = "com.music.bitchord.action.REVERT_TO_ORIGINAL"
const val ACTION_SWAP_TO_VERSION = "com.music.bitchord.action.SWAP_TO_VERSION"
const val ACTION_BEGIN_RADIO_QUEUE = "com.music.bitchord.action.BEGIN_RADIO_QUEUE"
const val ACTION_COMMIT_RADIO_QUEUE = "com.music.bitchord.action.COMMIT_RADIO_QUEUE"
const val ACTION_UPGRADE_QUALITY = "com.music.bitchord.action.UPGRADE_QUALITY"
const val ACTION_QUEUE_DRAG = "com.music.bitchord.action.QUEUE_DRAG"
const val EXTRA_QUEUE_DRAG_ACTIVE = "bitchord.queueDrag.active"
const val ACTION_QUEUE_MOVE_TO_USER = "com.music.bitchord.action.QUEUE_MOVE_TO_USER"
const val EXTRA_QUEUE_MOVE_INDEX = "bitchord.queueMove.index"
const val EXTRA_QUEUE_MOVE_ENTRY = "bitchord.queueMove.entry"
const val EXTRA_QUEUE_MOVE_MEDIA = "bitchord.queueMove.media"
const val ACTION_QUEUE_REPLAY_HISTORY = "com.music.bitchord.action.QUEUE_REPLAY_HISTORY"

internal data class QueuePersistenceSnapshot(
    val songs: List<Song>,
    val index: Int,
    val positionMs: Long,
)

internal fun snapshotWindowForPersistence(
    count: Int,
    currentIndex: Int,
    positionMs: Long,
    itemAt: (Int) -> Song,
): QueuePersistenceSnapshot? {
    if (count <= 0) return null
    val safeIndex = currentIndex.coerceIn(0, count - 1)
    val bounds = LastPlayed.window(count, safeIndex)
    if (bounds.isEmpty()) return null
    val windowSongs = ArrayList<Song>(bounds.last - bounds.first + 1)
    for (i in bounds) windowSongs.add(itemAt(i))
    return QueuePersistenceSnapshot(
        songs = windowSongs,
        index = safeIndex - bounds.first,
        positionMs = positionMs.coerceAtLeast(0L),
    )
}

/**
 * Local-files-only [MediaLibraryService] for BitChord.
 *
 * Preserves the full on-device audio engine: ExoPlayer dual-player crossfade
 * and Automix, vendored FFmpeg decoder, DSD (DSF/DFF) extractor, bit-perfect
 * USB DAC output, EQ/Loudness/Spatial/Karaoke DSP chain, output negotiation,
 * sleep timer, offline listening stats, widgets, Wear OS Data Layer bridge,
 * and Android Auto local library browsing.
 */
@OptIn(UnstableApi::class)
class PlaybackService : MediaLibraryService() {

    private val scope = CoroutineScope(
        SupervisorJob() +
            Dispatchers.Main.immediate +
            CoroutineExceptionHandler { _, error ->
                DebugLog.e("PlaybackService", "Unhandled coroutine error", error)
            },
    )
    private val main = Handler(Looper.getMainLooper())

    private var audioManager: AudioManager? = null
    private val bluetoothTracker by lazy { BluetoothAudioTracker(this) }
    private var currentAudioInputFormat: Format? = null
    private var advertisedAudioEffectSessionId: Int = C.AUDIO_SESSION_ID_UNSET
    private var configuredFloatOutput = false

    private val spatialAudioProcessorA = SpatialAudioProcessor()
    private val spatialAudioProcessorB = SpatialAudioProcessor()
    private val equalizerProcessorA = EqualizerProcessor()
    private val equalizerProcessorB = EqualizerProcessor()
    private val transitionFilterA = TransitionFilterProcessor()
    private val transitionFilterB = TransitionFilterProcessor()
    private val loudnessA = LoudnessProcessor()
    private val loudnessB = LoudnessProcessor()
    private val karaokeA = KaraokeProcessor()
    private val karaokeB = KaraokeProcessor()
    private val karaokeMasks by lazy { KaraokeMasks(this) }
    private var karaokeTrack: TrackMasks? = null
    private var karaokeSongId: String? = null

    private var activeFilter: TransitionFilterProcessor = transitionFilterA
    private var spareFilter: TransitionFilterProcessor = transitionFilterB

    private val trackAnalyzer by lazy { TrackAnalyzer(this) }
    private var mediaSourceFactory: DefaultMediaSourceFactory? = null
    private var player: ExoPlayer? = null
    private var spare: ExoPlayer? = null
    private var crossfade: CrossfadeController? = null
    private var mediaLibrarySession: MediaLibrarySession? = null
    private var sessionFacade: StableSessionPlayer? = null
    private var publishedButtons: List<CommandButton>? = null
    private var publishedButtonsSession: MediaSession? = null
    private var publishedButtonsController: MediaSession.ControllerInfo? = null
    private val favoriteCommand = SessionCommand(ACTION_TOGGLE_FAVORITE, Bundle.EMPTY)
    private val shuffleCommand = SessionCommand(ACTION_TOGGLE_SHUFFLE, Bundle.EMPTY)
    private var statsTickJob: Job? = null
    private var activeTrackIsDolbyAtmos = false

    private val outputDeviceCallback = object : AudioDeviceCallback() {
        override fun onAudioDevicesAdded(addedDevices: Array<AudioDeviceInfo>) = applyOutputRoute()
        override fun onAudioDevicesRemoved(removedDevices: Array<AudioDeviceInfo>) = applyOutputRoute()
    }

    private fun eachPlayer(block: (ExoPlayer) -> Unit) {
        player?.let(block)
        spare?.let(block)
    }

    private fun activeKaraoke(): KaraokeProcessor =
        if (activeFilter === transitionFilterA) karaokeA else karaokeB

    private fun syncKaraoke() {
        val exoPlayer = player ?: return
        val on = AppSettings.karaokeEnabled.value
        val active = activeKaraoke()
        val other = if (active === karaokeA) karaokeB else karaokeA
        other.enabled = false
        other.setSources(null, null)
        active.enabled = on
        if (!on) {
            karaokeMasks.stop()
            karaokeTrack = null
            karaokeSongId = null
            active.setSources(null, null)
            return
        }
        val item = exoPlayer.currentMediaItem ?: return
        val uri = item.localConfiguration?.uri ?: return
        karaokeSongId = item.mediaId
        val durSec = exoPlayer.duration.takeIf { it > 0 }?.div(1000.0) ?: 0.0
        val (current, next) = karaokeMasks.follow(KaraokeMasks.Item(item.mediaId, uri, durSec), null)
        karaokeTrack = current
        active.setSources(current, next)
    }

    private val playbackListener = object : Player.Listener {
        override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
            onTrackBecameCurrent(mediaItem, previousEnded = reason == Player.MEDIA_ITEM_TRANSITION_REASON_AUTO)
        }

        override fun onIsPlayingChanged(isPlaying: Boolean) {
            player?.let { updateAudioEffectSession(it) }
            publishWidgetState()
            if (!isPlaying) ListeningRecorder.onStopped()
        }

        override fun onPlayWhenReadyChanged(playWhenReady: Boolean, reason: Int) {
            player?.let { updateAudioEffectSession(it) }
            publishWidgetState(playing = playWhenReady)
        }

        override fun onPlaybackStateChanged(playbackState: Int) {
            player?.let { updateAudioEffectSession(it) }
            if (playbackState == Player.STATE_ENDED && SleepTimer.afterTrack.value) {
                SleepTimer.cancel()
            }
            publishWidgetState()
        }

        override fun onRepeatModeChanged(repeatMode: Int) {
            AppSettings.setRepeatMode(repeatMode)
            player?.let { WearBridge.republish(this@PlaybackService, it) }
            publishWidgetState()
        }

        override fun onPositionDiscontinuity(
            oldPosition: Player.PositionInfo,
            newPosition: Player.PositionInfo,
            reason: Int,
        ) {
            player?.let { WearBridge.republish(this@PlaybackService, it) }
        }
    }

    private val formatListener = object : AnalyticsListener {
        override fun onAudioInputFormatChanged(
            eventTime: AnalyticsListener.EventTime,
            format: Format,
            decoderReuseEvaluation: androidx.media3.exoplayer.DecoderReuseEvaluation?,
        ) {
            currentAudioInputFormat = format
            activeTrackIsDolbyAtmos = NerdStats.isDolbyAtmosMime(format.sampleMimeType)
            applySpatialAudioEnabled()
            applyOutputRoute()
        }

        override fun onAudioDecoderInitialized(
            eventTime: AnalyticsListener.EventTime,
            decoderName: String,
            initializedTimestampMs: Long,
            initializationDurationMs: Long,
        ) {
            AudioOutputStatus.publishDecoder(decoderName)
        }

        override fun onAudioTrackInitialized(
            eventTime: AnalyticsListener.EventTime,
            audioTrackConfig: AudioSink.AudioTrackConfig,
        ) {
            AudioOutputStatus.publishAudioTrack(
                encoding = audioTrackConfig.encoding,
                sampleRateHz = audioTrackConfig.sampleRate,
                bufferSize = audioTrackConfig.bufferSize,
            )
        }
    }

    override fun onCreate() {
        super.onCreate()
        audioManager = getSystemService(AudioManager::class.java)
        audioManager?.registerAudioDeviceCallback(outputDeviceCallback, main)
        bluetoothTracker.start()
        BitPerfectOutput.watch(this)
        NerdStats.forgetLastSession()
        LastPlayed.init(this)

        setMediaNotificationProvider(
            DefaultMediaNotificationProvider.Builder(this)
                .setChannelId(CHANNEL_ID)
                .setChannelName(R.string.playback_channel_name)
                .build()
                .apply { setSmallIcon(R.drawable.ic_notification_logo) },
        )

        val dataSourceFactory = DefaultDataSource.Factory(this)
        mediaSourceFactory = DefaultMediaSourceFactory(dataSourceFactory, DsdExtractorsFactory())
        WearBridge.attachStreams(dataSourceFactory)

        configuredFloatOutput = shouldEnableFloatOutput()
        val exoPlayer = buildPlayer(
            spatialAudioProcessorA,
            equalizerProcessorA,
            transitionFilterA,
            loudnessA,
            karaokeA,
            ownsSession = true,
        )
        val sparePlayer = buildPlayer(
            spatialAudioProcessorB,
            equalizerProcessorB,
            transitionFilterB,
            loudnessB,
            karaokeB,
            ownsSession = false,
        )
        player = exoPlayer
        spare = sparePlayer
        sparePlayer.audioSessionId = exoPlayer.audioSessionId
        AppSettings.audioSessionId.value = exoPlayer.audioSessionId

        exoPlayer.addListener(playbackListener)
        exoPlayer.addAnalyticsListener(formatListener)
        applySettings(exoPlayer)
        applySettings(sparePlayer)
        applyEqualizer()
        applyOutputRoute()

        val controller = CrossfadeController(
            scope = scope,
            active = { requireNotNull(player) },
            standby = { requireNotNull(spare) },
            onHandoff = ::adoptPlayer,
            analysisFor = { item -> trackAnalyzer.analysisFor(item.mediaId) },
            requestAnalysis = { item, durationMs ->
                val uri = item.localConfiguration?.uri ?: return@CrossfadeController
                val durSec = if (durationMs > 0) durationMs / 1000.0 else 0.0
                trackAnalyzer.request(item.mediaId, uri, durSec)
            },
            filters = object : TransitionFilters {
                override fun incoming(lowPassHz: Float, highPassHz: Float) =
                    activeFilter.setCutoffs(lowPassHz, highPassHz)
                override fun outgoing(lowPassHz: Float, highPassHz: Float) =
                    spareFilter.setCutoffs(lowPassHz, highPassHz)
            },
        )
        crossfade = controller
        QueueShuffle.isCrossfadeTransitioning = { crossfade?.isTransitioning() == true }
        controller.start()

        val sessionCallback = LocalSessionCallback()
        val facade = StableSessionPlayer(exoPlayer)
        sessionFacade = facade
        StableSessionPlayer.running = facade
        mediaLibrarySession = MediaLibrarySession.Builder(this, facade, sessionCallback)
            .setId(SESSION_ID)
            .setSessionActivity(sessionActivity())
            .setSessionExtras(transportSlotReservations())
            .setBitmapLoader(LocalArtworkBitmapLoader(this, scope))
            .build()
        refreshCustomLayouts()

        // Restore last played local queue
        scope.launch {
            val saved = withContext(Dispatchers.IO) { LastPlayed.load() }
            if (saved != null && player === exoPlayer && exoPlayer.mediaItemCount == 0) {
                val items = saved.songs.map { it.toMediaItem() }
                if (items.isNotEmpty()) {
                    val idx = saved.index.coerceIn(0, items.lastIndex)
                    exoPlayer.setMediaItems(items, idx, saved.positionMs.coerceAtLeast(0L))
                    exoPlayer.prepare()
                }
            }
        }

        // Observe settings changes
        observeSettings()

        // Periodic local listening stats recorder
        statsTickJob = scope.launch {
            while (isActive) {
                delay(1_000L)
                val p = player ?: continue
                if (p.isPlaying) {
                    p.currentMediaItem?.let { item ->
                        ListeningRecorder.onSample(item.toSong(), p.duration.coerceAtLeast(0L))
                    }
                    if (SleepTimer.remainingMs() == 0L) {
                        p.pause()
                        SleepTimer.cancel()
                    }
                }
            }
        }

        // Clear stale widget if nothing loaded
        if (exoPlayer.mediaItemCount == 0) {
            MediaWidgetSnapshot.save(this, MediaWidgetSnapshot.EMPTY)
            MediaWidget.refresh(this)
        }
    }

    private fun observeSettings() {
        scope.launch {
            QueueShuffle.enabled.collect {
                refreshCustomLayouts()
                publishWidgetState()
            }
        }
        scope.launch {
            OfflinePlaylists.liked.collect {
                refreshCustomLayouts()
                publishWidgetState()
            }
        }
        scope.launch {
            AppSettings.skipSilence.collect { enabled -> eachPlayer { it.skipSilenceEnabled = enabled } }
        }
        scope.launch {
            AppSettings.playbackSpeed.collect { speed -> eachPlayer { it.setPlaybackSpeed(speed) } }
        }
        scope.launch {
            merge(
                AppSettings.equalizerEnabled.map { Unit },
                AppSettings.equalizerMode.map { Unit },
                AppSettings.equalizerToneX.map { Unit },
                AppSettings.equalizerToneY.map { Unit },
                AppSettings.equalizerFocused.map { Unit },
                AppSettings.equalizerBands.map { Unit },
                AppSettings.equalizerBalance.map { Unit },
            ).collect {
                applyEqualizer()
            }
        }
        scope.launch {
            AppSettings.spatialAudio.collect { applySpatialAudioEnabled() }
        }
        scope.launch {
            AppSettings.karaokeEnabled.collect { syncKaraoke() }
        }
        scope.launch {
            AppSettings.loudnessNormalization.collect {
                // Loudness gain is queried on demand
            }
        }
        scope.launch {
            AppSettings.preferUsbDac.collect { applyOutputRoute() }
        }
        scope.launch {
            AppSettings.outputPcmMode.collect { applyOutputRoute() }
        }
        scope.launch {
            AppSettings.bitPerfectMode.collect {
                BitPerfectOutput.refreshReady(this@PlaybackService)
            }
        }
    }

    private fun transportSlotReservations() = Bundle().apply {
        putBoolean(MediaConstants.EXTRAS_KEY_SLOT_RESERVATION_SEEK_TO_PREV, true)
        putBoolean(MediaConstants.EXTRAS_KEY_SLOT_RESERVATION_SEEK_TO_NEXT, true)
    }

    private fun notificationButtons(): List<CommandButton> {
        val currentSong = player?.currentMediaItem?.toSong()
        val canLike = currentSong?.localUri != null
        val liked = currentSong != null && OfflinePlaylists.isLiked(currentSong)
        val favorite = if (!canLike) null else CommandButton.Builder(
            if (liked) CommandButton.ICON_STAR_FILLED else CommandButton.ICON_STAR_UNFILLED,
        )
            .setCustomIconResId(if (liked) R.drawable.ic_notification_star_filled else R.drawable.ic_notification_star)
            .setSessionCommand(favoriteCommand)
            .setSlots(CommandButton.SLOT_OVERFLOW)
            .setDisplayName(getString(if (liked) R.string.remove_from_liked else R.string.like))
            .build()
        val shuffleEnabled = QueueShuffle.enabled.value
        val shuffle = CommandButton.Builder(
            if (shuffleEnabled) CommandButton.ICON_SHUFFLE_ON else CommandButton.ICON_SHUFFLE_OFF,
        )
            .setCustomIconResId(
                if (shuffleEnabled) R.drawable.ic_notification_shuffle else R.drawable.ic_notification_shuffle_off,
            )
            .setSessionCommand(shuffleCommand)
            .setSlots(CommandButton.SLOT_OVERFLOW)
            .setDisplayName(getString(if (shuffleEnabled) R.string.shuffle_off else R.string.shuffle_on))
            .build()
        return listOfNotNull(favorite, shuffle)
    }

    private fun refreshCustomLayouts() {
        val session = mediaLibrarySession ?: return
        val buttons = notificationButtons()
        val controller = session.getMediaNotificationControllerInfo()
        if (buttons == publishedButtons && session === publishedButtonsSession && controller === publishedButtonsController) {
            return
        }
        publishedButtons = buttons
        publishedButtonsSession = session
        publishedButtonsController = controller
        session.setMediaButtonPreferences(buttons)
        controller?.let { session.setMediaButtonPreferences(it, buttons) }
    }

    private fun applyEqualizer() {
        val enabled = AppSettings.equalizerEnabled.value
        val curve = when (AppSettings.equalizerMode.value) {
            EqualizerMode.DYNAMIC -> toneCurve(
                x = AppSettings.equalizerToneX.value,
                y = AppSettings.equalizerToneY.value,
                focused = AppSettings.equalizerFocused.value,
            )
            EqualizerMode.MANUAL -> manualCurve(AppSettings.equalizerBands.value)
        }
        val balance = AppSettings.equalizerBalance.value
        equalizerProcessorA.setTuning(enabled, curve, balance)
        equalizerProcessorB.setTuning(enabled, curve, balance)
    }

    private fun applySpatialAudioEnabled() {
        val enabled = AppSettings.spatialAudio.value && !activeTrackIsDolbyAtmos
        spatialAudioProcessorA.enabled = enabled
        spatialAudioProcessorB.enabled = enabled
    }

    private fun buildPlayer(
        spatial: SpatialAudioProcessor,
        equalizer: EqualizerProcessor,
        filter: TransitionFilterProcessor,
        loudness: LoudnessProcessor,
        karaoke: KaraokeProcessor,
        ownsSession: Boolean,
    ): ExoPlayer = ExoPlayer.Builder(this)
        .setRenderersFactory(silenceSkippingRenderers(spatial, equalizer, filter, loudness, karaoke))
        .setMediaSourceFactory(requireNotNull(mediaSourceFactory))
        .setLoadControl(farBufferingLoadControl())
        .setAudioAttributes(AUDIO_ATTRIBUTES, ownsSession)
        .setHandleAudioBecomingNoisy(ownsSession)
        .setWakeMode(C.WAKE_MODE_LOCAL)
        .setMaxSeekToPreviousPositionMs(BACK_RESTARTS_AFTER_MS)
        .build()

    private fun adoptPlayer(outgoing: ExoPlayer, incoming: ExoPlayer) {
        outgoing.setAudioAttributes(AUDIO_ATTRIBUTES, false)
        outgoing.setHandleAudioBecomingNoisy(false)
        incoming.setAudioAttributes(AUDIO_ATTRIBUTES, true)
        incoming.setHandleAudioBecomingNoisy(true)

        outgoing.removeListener(playbackListener)
        outgoing.removeAnalyticsListener(formatListener)
        player = incoming
        spare = outgoing
        AppSettings.audioSessionId.value = incoming.audioSessionId
        val heldFilter = activeFilter
        activeFilter = spareFilter
        spareFilter = heldFilter
        incoming.addListener(playbackListener)
        incoming.addAnalyticsListener(formatListener)
        val facade = sessionFacade
        if (facade != null) {
            facade.switchTo(incoming)
        } else {
            val replacement = StableSessionPlayer(incoming)
            sessionFacade = replacement
            StableSessionPlayer.running = replacement
            mediaLibrarySession?.player = replacement
        }
        onTrackBecameCurrent(incoming.currentMediaItem, previousEnded = true)
    }

    private fun onTrackBecameCurrent(mediaItem: MediaItem?, previousEnded: Boolean) {
        val exoPlayer = player ?: return
        if (AppSettings.karaokeEnabled.value && karaokeSongId != null && mediaItem?.mediaId != karaokeSongId) {
            AppSettings.karaokeEnabled.value = false
        }
        syncKaraoke()
        NerdStats.onTrackTransition(mediaItem?.mediaId)
        AudioOutputStatus.onTrackTransition()
        refreshCustomLayouts()
        publishWidgetState()
        WearBridge.republish(this, exoPlayer)

        val snapshot = snapshotWindowForPersistence(
            count = exoPlayer.mediaItemCount,
            currentIndex = exoPlayer.currentMediaItemIndex,
            positionMs = exoPlayer.currentPosition,
        ) { exoPlayer.getMediaItemAt(it).toSong() }
        if (snapshot != null) {
            scope.launch(Dispatchers.IO) {
                runCatching {
                    LastPlayed.saveQueueImmediately(snapshot.songs, snapshot.index, snapshot.positionMs)
                }
            }
        }
        if (previousEnded && SleepTimer.afterTrack.value) {
            exoPlayer.pause()
            SleepTimer.cancel()
        }
    }

    private fun farBufferingLoadControl() = DefaultLoadControl.Builder()
        .setBufferDurationsMs(
            DefaultLoadControl.DEFAULT_MIN_BUFFER_MS,
            FAR_BUFFER_MS,
            START_PLAYBACK_MS,
            RESUME_PLAYBACK_MS,
        )
        .setTargetBufferBytes(FAR_BUFFER_BYTES)
        .setBackBuffer(BACK_BUFFER_MS, true)
        .build()

    private fun silenceSkippingRenderers(
        spatial: SpatialAudioProcessor,
        equalizer: EqualizerProcessor,
        transition: TransitionFilterProcessor,
        loudness: LoudnessProcessor,
        karaoke: KaraokeProcessor,
    ) = object : FfmpegFallbackRenderersFactory(this) {
        init {
            setEnableAudioFloatOutput(configuredFloatOutput)
            setMediaCodecSelector { mimeType, requiresSecureDecoder, requiresTunnelingDecoder ->
                val selector = if (mimeType == MimeTypes.AUDIO_FLAC) {
                    MediaCodecSelector.PREFER_SOFTWARE
                } else {
                    MediaCodecSelector.DEFAULT
                }
                val candidates = selector.getDecoderInfos(mimeType, requiresSecureDecoder, requiresTunnelingDecoder)
                if (mimeType == MimeTypes.AUDIO_FLAC) {
                    candidates.filterNot { AudioOutputPolicy.isUnsafeFloatFlacDecoder(it.name) }
                } else {
                    candidates
                }
            }
        }

        override fun buildAudioSink(
            context: Context,
            enableFloatOutput: Boolean,
            enableAudioTrackPlaybackParams: Boolean,
        ): AudioSink {
            val defaultSink = DefaultAudioSink.Builder(context)
                .setEnableFloatOutput(enableFloatOutput)
                .setEnableAudioTrackPlaybackParams(enableAudioTrackPlaybackParams || enableFloatOutput)
                .setAudioProcessorChain(
                    DefaultAudioSink.DefaultAudioProcessorChain(
                        emptyArray<AudioProcessor>(),
                        SilenceSkippingAudioProcessor(
                            MIN_SILENCE_US,
                            SilenceSkippingAudioProcessor.DEFAULT_SILENCE_RETENTION_RATIO,
                            SilenceSkippingAudioProcessor.DEFAULT_MAX_SILENCE_TO_KEEP_DURATION_US,
                            SilenceSkippingAudioProcessor.DEFAULT_MIN_VOLUME_TO_KEEP_PERCENTAGE,
                            SilenceSkippingAudioProcessor.DEFAULT_SILENCE_THRESHOLD_LEVEL,
                        ),
                        SonicAudioProcessor(),
                    ),
                )
                .build()
            val dspChain = DspChain(spatial, equalizer, transition, loudness, karaoke)
            val precision = PrecisionAudioSink(
                delegate = defaultSink,
                dspChain = dspChain,
                enableFloatOutput = enableFloatOutput,
                preferredOutputEncodingProvider = { format -> resolvePreferredOutputEncoding(format) },
                isAudible = { transition === activeFilter },
            )
            return BitPerfectRoutingSink(
                precision,
                BitPerfectAudioSink(BitPerfectOutput.forContext(context), idleScheduler = AndroidIdleReleaseScheduler()),
            )
        }
    }

    private fun applySettings(target: ExoPlayer) {
        target.skipSilenceEnabled = AppSettings.skipSilence.value
        target.setPlaybackSpeed(AppSettings.playbackSpeed.value)
        QueueShuffle.setEnabled(AppSettings.shuffleEnabled.value)
        target.shuffleModeEnabled = false
        target.setShuffleOrder(ShuffleOrder.UnshuffledShuffleOrder(target.mediaItemCount))
        target.repeatMode = AppSettings.repeatMode.value
    }

    private fun shouldEnableFloatOutput(): Boolean =
        AppSettings.outputPcmMode.value != OutputPcmMode.PCM_16

    private fun applyOutputRoute() {
        val manager = audioManager ?: return
        val usb = manager.getDevices(AudioManager.GET_DEVICES_OUTPUTS)
            .firstOrNull { it.type == AudioDeviceInfo.TYPE_USB_DEVICE || it.type == AudioDeviceInfo.TYPE_USB_HEADSET }
        val chosen = AudioRouting.infoFor(manager, AudioRouting.selectedId.value)
        val preferred = chosen ?: usb.takeIf { AppSettings.preferUsbDac.value }
        eachPlayer { it.setPreferredAudioDevice(preferred) }

        val activeDevice = preferred ?: manager.getDevices(AudioManager.GET_DEVICES_OUTPUTS).firstOrNull()
        val routeKind = resolveActiveRouteKind(activeDevice)
        val format = currentAudioInputFormat
        val sampleRate = format?.sampleRate?.takeIf { it > 0 }
        val channels = format?.channelCount?.takeIf { it > 0 } ?: 2
        val directSupport = if (sampleRate != null) {
            DirectAudioProbe.probeDirectSupport(
                audioManager = manager,
                sampleRateHz = sampleRate,
                channelCount = channels,
                activeDevice = activeDevice,
            )
        } else {
            DirectAudioProbe.DirectSupport.NONE
        }
        val btTelemetry = if (routeKind == AudioRouting.Kind.BLUETOOTH) bluetoothTracker.telemetry.value else null
        AudioOutputStatus.publish(
            manager = manager,
            requestedPcmMode = AppSettings.outputPcmMode.value,
            preferred = activeDevice,
            floatEnabled = shouldEnableFloatOutput(),
            routeKind = routeKind,
            directSupport = directSupport,
            bluetoothTelemetry = btTelemetry,
            systemMixerRateHz = if (routeKind == AudioRouting.Kind.USB) 48000 else null,
        )
        if (format != null) resolvePreferredOutputEncoding(format)
    }

    private fun resolvePreferredOutputEncoding(format: Format): PcmEncoding? {
        val manager = audioManager ?: return null
        val activeDevice = manager.getDevices(AudioManager.GET_DEVICES_OUTPUTS).firstOrNull()
        val routeKind = resolveActiveRouteKind(activeDevice)
        if (routeKind == AudioRouting.Kind.PHONE) return PcmEncoding.PCM_16BIT
        val sampleRate = format.sampleRate.takeIf { it > 0 } ?: return null
        val channels = format.channelCount.takeIf { it > 0 } ?: 2
        val bitDepth = when (format.pcmEncoding) {
            C.ENCODING_PCM_32BIT, C.ENCODING_PCM_FLOAT -> 32
            C.ENCODING_PCM_24BIT -> 24
            else -> 16
        }
        val source = SourceDescriptor(
            encoding = format.sampleMimeType ?: "audio/raw",
            sampleRateHz = sampleRate,
            channelCount = channels,
            bitDepth = bitDepth,
        )
        val directSupport = DirectAudioProbe.probeDirectSupport(manager, sampleRate, channels, activeDevice)
        val btTelemetry = if (routeKind == AudioRouting.Kind.BLUETOOTH) bluetoothTracker.telemetry.value else null
        val negotiation = OutputNegotiator.negotiate(
            source = source,
            decoderName = AudioOutputStatus.current.value.decoderName,
            sampleRateHz = sampleRate,
            channelCount = channels,
            routeKind = routeKind,
            deviceName = activeDevice?.productName?.toString()?.ifBlank { null } ?: "System default",
            advertisedEncodings = activeDevice?.encodings?.toList() ?: emptyList(),
            advertisedSampleRates = activeDevice?.sampleRates?.toList() ?: emptyList(),
            requestedMode = AppSettings.outputPcmMode.value,
            directSupport = directSupport,
            bluetoothTelemetry = btTelemetry,
        )
        return negotiation.output.encoding
    }

    private fun resolveActiveRouteKind(device: AudioDeviceInfo?): AudioRouting.Kind {
        if (device == null) return AudioRouting.Kind.PHONE
        return when (device.type) {
            AudioDeviceInfo.TYPE_USB_DEVICE, AudioDeviceInfo.TYPE_USB_HEADSET -> AudioRouting.Kind.USB
            AudioDeviceInfo.TYPE_BLUETOOTH_A2DP, AudioDeviceInfo.TYPE_BLUETOOTH_SCO -> AudioRouting.Kind.BLUETOOTH
            AudioDeviceInfo.TYPE_WIRED_HEADPHONES, AudioDeviceInfo.TYPE_WIRED_HEADSET -> AudioRouting.Kind.WIRED
            else -> AudioRouting.Kind.PHONE
        }
    }

    private fun updateAudioEffectSession(activePlayer: ExoPlayer) {
        val sessionId = activePlayer.audioSessionId
        val advertise = activePlayer.playWhenReady &&
            (activePlayer.playbackState == Player.STATE_BUFFERING || activePlayer.playbackState == Player.STATE_READY) &&
            sessionId != C.AUDIO_SESSION_ID_UNSET && sessionId > 0
        if (!advertise) {
            closeAudioEffectSession()
            return
        }
        if (advertisedAudioEffectSessionId == sessionId) return
        closeAudioEffectSession()
        advertisedAudioEffectSessionId = sessionId
        sendBroadcast(
            Intent(AudioEffect.ACTION_OPEN_AUDIO_EFFECT_CONTROL_SESSION).apply {
                putExtra(AudioEffect.EXTRA_AUDIO_SESSION, sessionId)
                putExtra(AudioEffect.EXTRA_PACKAGE_NAME, packageName)
                putExtra(AudioEffect.EXTRA_CONTENT_TYPE, AudioEffect.CONTENT_TYPE_MUSIC)
            },
        )
    }

    private fun closeAudioEffectSession() {
        val sessionId = advertisedAudioEffectSessionId
        if (sessionId == C.AUDIO_SESSION_ID_UNSET) return
        advertisedAudioEffectSessionId = C.AUDIO_SESSION_ID_UNSET
        sendBroadcast(
            Intent(AudioEffect.ACTION_CLOSE_AUDIO_EFFECT_CONTROL_SESSION).apply {
                putExtra(AudioEffect.EXTRA_AUDIO_SESSION, sessionId)
                putExtra(AudioEffect.EXTRA_PACKAGE_NAME, packageName)
            },
        )
    }

    private fun publishWidgetState(playing: Boolean? = null) {
        val p = player ?: return
        val item = p.currentMediaItem
        val song = item?.toSong()
        val snapshot = if (song == null) {
            MediaWidgetSnapshot.EMPTY
        } else {
            MediaWidgetSnapshot(
                mediaId = song.videoId,
                title = song.title,
                artist = song.artist,
                artworkUrl = song.thumbnailUrl,
                isPlaying = playing ?: p.isPlaying,
                hasPrevious = p.hasPreviousMediaItem() || p.currentPosition > BACK_RESTARTS_AFTER_MS,
                hasNext = p.hasNextMediaItem(),
                isLiked = OfflinePlaylists.isLiked(song),
                canLike = song.localUri != null,
                shuffleEnabled = QueueShuffle.enabled.value,
            )
        }
        MediaWidgetSnapshot.save(this, snapshot)
        MediaWidget.refresh(this)
        WearBridge.publish(this, snapshot, p, playing)
    }

    private fun sessionActivity(): PendingIntent = PendingIntent.getActivity(
        this,
        0,
        Intent(this, MainActivity::class.java)
            .setAction(Intent.ACTION_MAIN)
            .addCategory(Intent.CATEGORY_LAUNCHER)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
    )

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaLibrarySession? =
        mediaLibrarySession

    override fun onTaskRemoved(rootIntent: Intent?) {
        super.onTaskRemoved(rootIntent)
        if (AppSettings.stopOnTaskRemoved.value) {
            crossfade?.cancelAutoMixVisual()
            eachPlayer { it.stop() }
            stopSelf()
        }
    }

    override fun onDestroy() {
        statsTickJob?.cancel()
        audioManager?.unregisterAudioDeviceCallback(outputDeviceCallback)
        bluetoothTracker.stop()
        closeAudioEffectSession()
        WearBridge.attachStreams(null)
        WearBridge.releaseSpeaker()
        karaokeMasks.stop()
        trackAnalyzer.release()
        crossfade?.release()
        mediaLibrarySession?.release()
        mediaLibrarySession = null
        if (StableSessionPlayer.running === sessionFacade) StableSessionPlayer.running = null
        sessionFacade = null
        publishedButtons = null
        publishedButtonsSession = null
        publishedButtonsController = null
        player?.release()
        player = null
        spare?.release()
        spare = null
        ListeningRecorder.onStopped()
        ListeningStats.flush()
        scope.cancel()
        super.onDestroy()
    }

    private inner class LocalSessionCallback : MediaLibrarySession.Callback {

        override fun onConnect(
            session: MediaSession,
            controller: MediaSession.ControllerInfo,
        ): MediaSession.ConnectionResult {
            val commands = MediaSession.ConnectionResult.DEFAULT_SESSION_AND_LIBRARY_COMMANDS.buildUpon()
                .add(SessionCommand(ACTION_TOGGLE_FAVORITE, Bundle.EMPTY))
                .add(SessionCommand(ACTION_TOGGLE_SHUFFLE, Bundle.EMPTY))
                .add(SessionCommand(ACTION_CLEAR_BOUNDED_CONTEXT, Bundle.EMPTY))
                .add(SessionCommand(ACTION_START_BOUNDED_CONTEXT, Bundle.EMPTY))
                .build()
            return MediaSession.ConnectionResult.AcceptedResultBuilder(session)
                .setAvailableSessionCommands(commands)
                .build()
        }

        override fun onAddMediaItems(
            mediaSession: MediaSession,
            controller: MediaSession.ControllerInfo,
            mediaItems: MutableList<MediaItem>,
        ): ListenableFuture<MutableList<MediaItem>> {
            val resolved = mediaItems.map { item ->
                if (item.localConfiguration != null) {
                    item
                } else {
                    val uri = resolveExternalMediaItemUri(
                        localUri = item.mediaMetadata.extras?.getString(EXTRA_LOCAL_URI),
                        mediaId = item.mediaId,
                    )
                    if (uri != null) {
                        item.toSong().copy(localUri = uri).toMediaItem()
                    } else {
                        item
                    }
                }
            }.toMutableList()
            return Futures.immediateFuture(resolved)
        }

        override fun onCustomCommand(
            session: MediaSession,
            controller: MediaSession.ControllerInfo,
            customCommand: SessionCommand,
            args: Bundle,
        ): ListenableFuture<SessionResult> {
            runCatching {
                when (customCommand.customAction) {
                    ACTION_TOGGLE_FAVORITE -> {
                        player?.currentMediaItem?.toSong()?.let { OfflinePlaylists.toggleLike(it) }
                        refreshCustomLayouts()
                        publishWidgetState()
                    }
                    ACTION_TOGGLE_SHUFFLE -> {
                        player?.let { QueueShuffle.toggle(it) }
                        refreshCustomLayouts()
                        publishWidgetState()
                    }
                    ACTION_CLEAR_BOUNDED_CONTEXT -> {
                        BoundedContextRequests.clear()
                    }
                    ACTION_START_BOUNDED_CONTEXT -> {
                        val request = args.getString(EXTRA_BOUNDED_CONTEXT_SONGS)
                            ?.let(BoundedContextRequests::take)
                        val exoPlayer = player
                        if (request != null && exoPlayer != null && request.songs.isNotEmpty()) {
                            val songsWithIds = request.songs.map { song ->
                                if (song.queueEntryId == null) {
                                    song.copy(queueEntryId = java.util.UUID.randomUUID().toString())
                                } else {
                                    song
                                }
                            }
                            val safeStart = request.startIndex.coerceIn(0, songsWithIds.lastIndex)
                            val contextEntries = songsWithIds.filter { it.queueTier == QueueTier.CONTEXT }
                            val canonicalIndexMap = contextEntries
                                .mapIndexed { idx, s -> s.queueEntryId!! to idx }
                                .toMap()
                            val ordered = if (request.shuffle) {
                                QueueShuffle.startingOrder(songsWithIds, safeStart)
                            } else {
                                songsWithIds
                            }
                            val mediaItems = ordered.map { song ->
                                val item = song.toMediaItem()
                                val cIndex = if (song.queueTier == QueueTier.CONTEXT) {
                                    canonicalIndexMap[song.queueEntryId]
                                } else null
                                if (cIndex != null) {
                                    QueueShuffle.withQueueMetadata(item, newCanonicalIndex = cIndex)
                                } else {
                                    item
                                }
                            }
                            val canonicalMediaItems = contextEntries.mapIndexed { idx, s ->
                                QueueShuffle.withQueueMetadata(s.toMediaItem(), newCanonicalIndex = idx)
                            }
                            QueueShuffle.setCanonicalContext(canonicalMediaItems)
                            QueueShuffle.setEnabled(request.shuffle)
                            exoPlayer.setMediaItems(
                                mediaItems,
                                queueStartIndex(safeStart, mediaItems.size, request.shuffle),
                                0L,
                            )
                            exoPlayer.prepare()
                            exoPlayer.play()
                            publishWidgetState(playing = true)
                        }
                    }
                }
            }.onFailure { error ->
                DebugLog.e("PlaybackService", "Custom command ${customCommand.customAction} failed", error)
            }
            return Futures.immediateFuture(SessionResult(SessionResult.RESULT_SUCCESS))
        }

        override fun onGetLibraryRoot(
            session: MediaLibrarySession,
            browser: MediaSession.ControllerInfo,
            params: LibraryParams?,
        ): ListenableFuture<LibraryResult<MediaItem>> {
            val root = MediaItem.Builder()
                .setMediaId(MEDIA_ROOT_ID)
                .setMediaMetadata(
                    MediaMetadata.Builder()
                        .setTitle(getString(R.string.app_name))
                        .setIsBrowsable(true)
                        .setIsPlayable(false)
                        .build(),
                )
                .build()
            return Futures.immediateFuture(LibraryResult.ofItem(root, params))
        }

        override fun onGetChildren(
            session: MediaLibrarySession,
            browser: MediaSession.ControllerInfo,
            parentId: String,
            page: Int,
            pageSize: Int,
            params: LibraryParams?,
        ): ListenableFuture<LibraryResult<ImmutableList<MediaItem>>> = scope.future(Dispatchers.IO) {
            val items = when (parentId) {
                MEDIA_ROOT_ID -> listOf(
                    browsableItem(MEDIA_LOCAL_MUSIC_ID, getString(R.string.local_music)),
                    browsableItem(MEDIA_PLAYLISTS_ID, getString(R.string.playlists)),
                    browsableItem(MEDIA_LIKED_ID, getString(R.string.auto_liked)),
                )
                MEDIA_LOCAL_MUSIC_ID -> LocalMediaRepository.getLocalMusic(this@PlaybackService)
                    .map { it.toMediaItem() }
                MEDIA_PLAYLISTS_ID -> OfflinePlaylists.playlists.value
                    .map { browsableItem(OfflinePlaylists.PREFIX + it.id, it.title) }
                MEDIA_LIKED_ID -> OfflinePlaylists.get(OfflinePlaylists.PREFIX + OfflinePlaylists.LIKED_ID)
                    ?.songs.orEmpty()
                    .map { it.toMediaItem() }
                else -> if (OfflinePlaylists.isOfflinePlaylist(parentId)) {
                    OfflinePlaylists.get(parentId)?.songs.orEmpty().map { it.toMediaItem() }
                } else {
                    emptyList()
                }
            }
            LibraryResult.ofItemList(ImmutableList.copyOf(items), params)
        }

        override fun onSearch(
            session: MediaLibrarySession,
            browser: MediaSession.ControllerInfo,
            query: String,
            params: LibraryParams?,
        ): ListenableFuture<LibraryResult<Void>> =
            Futures.immediateFuture(LibraryResult.ofVoid(params))

        override fun onGetSearchResult(
            session: MediaLibrarySession,
            browser: MediaSession.ControllerInfo,
            query: String,
            page: Int,
            pageSize: Int,
            params: LibraryParams?,
        ): ListenableFuture<LibraryResult<ImmutableList<MediaItem>>> = scope.future(Dispatchers.IO) {
            val q = query.trim()
            val matches = LocalMediaRepository.getLocalMusic(this@PlaybackService)
                .filter {
                    q.isEmpty() ||
                        it.title.contains(q, ignoreCase = true) ||
                        it.artist.contains(q, ignoreCase = true) ||
                        (it.albumName?.contains(q, ignoreCase = true) == true)
                }
                .map { it.toMediaItem() }
            LibraryResult.ofItemList(ImmutableList.copyOf(matches), params)
        }

        private fun browsableItem(id: String, title: String): MediaItem = MediaItem.Builder()
            .setMediaId(id)
            .setMediaMetadata(
                MediaMetadata.Builder()
                    .setTitle(title)
                    .setIsBrowsable(true)
                    .setIsPlayable(false)
                    .build(),
            )
            .build()
    }

    companion object {
        const val MEDIA_ROOT_ID = "root"
        const val MEDIA_LOCAL_MUSIC_ID = "local_music"
        const val MEDIA_PLAYLISTS_ID = "playlists"
        const val MEDIA_LIKED_ID = "liked"

        private const val SESSION_ID = "playback"
        private const val CHANNEL_ID = "playback_channel"
        private const val BACK_RESTARTS_AFTER_MS = 3_000L
        private const val FAR_BUFFER_MS = 120_000
        private const val START_PLAYBACK_MS = 250
        private const val RESUME_PLAYBACK_MS = 1_000
        private const val BACK_BUFFER_MS = 30_000
        private const val FAR_BUFFER_BYTES = 16 * 1024 * 1024
        private const val MIN_SILENCE_US = 1_000_000L

        private val AUDIO_ATTRIBUTES = AudioAttributes.Builder()
            .setUsage(C.USAGE_MEDIA)
            .setContentType(C.AUDIO_CONTENT_TYPE_MUSIC)
            .build()
    }
}

@androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)
private open class FfmpegFallbackRenderersFactory(context: Context) : DefaultRenderersFactory(context) {
    override fun buildAudioRenderers(
        context: Context,
        extensionRendererMode: Int,
        mediaCodecSelector: MediaCodecSelector,
        enableDecoderFallback: Boolean,
        audioSink: AudioSink,
        eventHandler: Handler,
        eventListener: AudioRendererEventListener,
        out: ArrayList<Renderer>,
    ) {
        super.buildAudioRenderers(
            context,
            extensionRendererMode,
            mediaCodecSelector,
            enableDecoderFallback,
            audioSink,
            eventHandler,
            eventListener,
            out,
        )
        out.add(FfmpegAudioRenderer(eventHandler, eventListener, audioSink))
    }
}
