package com.music.bitchord.playback

import com.music.bitchord.data.model.durationMillis
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class MediaIntegrationHelpersTest {

    @Test
    fun stripAlbumArtSuffixRemovesOnlyTrailingSegment() {
        assertEquals(
            "content://media/external/audio/media/42",
            stripAlbumArtSuffix("content://media/external/audio/media/42/albumart"),
        )
        assertEquals(
            "content://media/external/audio/media/42",
            stripAlbumArtSuffix("content://media/external/audio/media/42"),
        )
        assertEquals(
            "file:///cache/embedded_art/cover.img",
            stripAlbumArtSuffix("file:///cache/embedded_art/cover.img"),
        )
    }

    @Test
    fun computeSampleSizeScalesDownLargeImagesOnly() {
        assertEquals(1, computeSampleSize(544, 544, 544))
        assertEquals(1, computeSampleSize(400, 300, 544))
        assertEquals(2, computeSampleSize(1088, 1088, 544))
        assertEquals(4, computeSampleSize(2400, 2400, 544))
        assertEquals(1, computeSampleSize(0, 0, 544))
    }

    @Test
    fun resolveExternalMediaItemUriPrefersExplicitLocalUri() {
        assertEquals(
            "content://media/external/audio/media/7",
            resolveExternalMediaItemUri("content://media/external/audio/media/7", "track-7"),
        )
        assertEquals(
            "file:///sdcard/Music/song.flac",
            resolveExternalMediaItemUri(null, "file:///sdcard/Music/song.flac"),
        )
        assertEquals(
            "content://media/external/audio/media/9",
            resolveExternalMediaItemUri("", "content://media/external/audio/media/9"),
        )
        assertNull(resolveExternalMediaItemUri(null, "non-uri-id"))
    }

    @Test
    fun durationMillisParsesStandardTrackLengths() {
        assertEquals(225_000L, "3:45".durationMillis())
        assertEquals(3_723_000L, "1:02:03".durationMillis())
        assertEquals(0L, (null as String?).durationMillis())
        assertEquals(0L, "".durationMillis())
    }
}
