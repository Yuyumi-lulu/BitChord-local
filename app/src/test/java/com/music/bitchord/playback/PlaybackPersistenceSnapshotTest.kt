package com.music.bitchord.playback

import com.music.bitchord.data.model.Song
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PlaybackPersistenceSnapshotTest {

    private fun song(index: Int) = Song(
        videoId = "content://media/external/audio/media/$index",
        title = "Track $index",
        artist = "Artist",
        thumbnailUrl = null,
        fromAutoplay = false,
        localUri = "content://media/external/audio/media/$index",
    )

    @Test
    fun emptyQueueReturnsNull() {
        var calls = 0
        val snapshot = snapshotWindowForPersistence(
            count = 0,
            currentIndex = 0,
            positionMs = 1_500L,
        ) { idx ->
            calls++
            song(idx)
        }
        assertNull(snapshot)
        assertEquals(0, calls)
    }

    @Test
    fun clampsOutOfRangeIndexAndNegativePosition() {
        val snapshotHigh = snapshotWindowForPersistence(
            count = 5,
            currentIndex = 99,
            positionMs = -250L,
            itemAt = ::song,
        )
        assertNotNull(snapshotHigh)
        assertEquals(5, snapshotHigh!!.songs.size)
        assertEquals(4, snapshotHigh.index)
        assertEquals(0L, snapshotHigh.positionMs)

        val snapshotLow = snapshotWindowForPersistence(
            count = 5,
            currentIndex = -10,
            positionMs = 4_200L,
            itemAt = ::song,
        )
        assertNotNull(snapshotLow)
        assertEquals(5, snapshotLow!!.songs.size)
        assertEquals(0, snapshotLow.index)
        assertEquals(4_200L, snapshotLow.positionMs)
    }

    @Test
    fun largeQueueOnlySnapshotsLastPlayedWindow() {
        val accessed = mutableListOf<Int>()
        val snapshot = snapshotWindowForPersistence(
            count = 2_000,
            currentIndex = 500,
            positionMs = 12_345L,
        ) { idx ->
            accessed += idx
            song(idx)
        }
        assertNotNull(snapshot)
        val expectedBounds = LastPlayed.window(2_000, 500)
        assertEquals(expectedBounds.toList(), accessed)
        assertEquals(76, snapshot!!.songs.size)
        assertEquals(25, snapshot.index)
        assertEquals(12_345L, snapshot.positionMs)
        assertEquals("Track 500", snapshot.songs[snapshot.index].title)
    }

    @Test
    fun smallQueueAtStartCapturesAllItems() {
        val snapshot = snapshotWindowForPersistence(
            count = 5,
            currentIndex = 0,
            positionMs = 0L,
            itemAt = ::song,
        )
        assertNotNull(snapshot)
        assertEquals(5, snapshot!!.songs.size)
        assertEquals(0, snapshot.index)
        assertTrue(snapshot.songs.first().title == "Track 0")
        assertTrue(snapshot.songs.last().title == "Track 4")
    }
}
