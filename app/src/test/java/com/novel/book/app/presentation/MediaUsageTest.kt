package com.novel.book.app.presentation

import com.novel.book.app.model.StorageStatsSummary
import com.novel.book.app.presentation.screens.ListeningMetric
import com.novel.book.app.presentation.screens.StatsCategory
import com.novel.book.app.presentation.screens.ListeningPeriod
import com.novel.book.app.presentation.screens.ListeningRecord
import com.novel.book.app.presentation.screens.listeningPeriodData
import java.time.LocalDate
import java.time.ZoneOffset
import org.junit.Assert.*
import org.junit.Test

class MediaUsageTest {
    private val song = PlayedItem("track", "track", "A", "Artist")

    @Test fun onlyActiveIntervalsAccumulateEvenWithDuplicateEventsAndPositionChanges() {
        val saved = mutableListOf<MediaUsage>()
        val clock = PlaybackClock { saved.add(it) }
        clock.update(null, 0, 0)
        clock.update(song, 1000, 10000)
        clock.update(song, 1100, 10100)
        clock.update(song, 1250, 10250)
        clock.update(null, 2000, 11000)
        clock.update(null, 3000, 12000)
        clock.update(song, 8000, 17000)
        clock.update(song, 13000, 22000, checkpoint = true)
        clock.update(null, 13500, 22500)
        clock.update(null, 13500, 22500)
        assertEquals(listOf(1000L, 5000L, 500L), saved.map { it.duration })
        assertEquals(listOf(10000L, 17000L, 22000L), saved.map { it.start })
    }

    @Test fun switchingEpisodesDoesNotAttributeAnyTimeToUnplayedItems() {
        val saved = mutableListOf<MediaUsage>()
        val clock = PlaybackClock { saved.add(it) }
        val first = PlayedItem("episode1", "film", "Film", "")
        val next = first.copy(id = "episode2")
        clock.update(first, 0, 0)
        clock.update(next, 1200, 1200)
        clock.update(next, 1200, 1200)
        clock.update(null, 3500, 3500)
        assertEquals(listOf(MediaUsage(first, 0, 1200), MediaUsage(next, 1200, 2300)), saved)
        assertEquals(listOf(ListeningMetric.WATCH, ListeningMetric.EPISODES), StatsCategory.FILM.metrics)
        assertEquals("2 bài", ListeningMetric.SONGS.format(2))
        assertEquals("2 tập", ListeningMetric.EPISODES.format(2))
    }

    @Test fun uniqueEpisodesAndHoursAreRankedPerPeriod() {
        val start = LocalDate.of(2026, 6, 1) // Monday
        val midnight = start.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
        val episode = PlayedItem("film/1", "film", "Film", "")
        fun row(hour: Long, item: PlayedItem) = ListeningRecord(item.group, midnight + hour * 3600000L, 1L, item)
        val rows = listOf(row(-2, episode), row(-1, episode), row(1, episode), row(2, episode),
            row(3, episode.copy(id = "film/2")), row(4, episode.copy(id = "other/1", group = "other", title = "Other")),
            row(25, episode))
        for (period in ListeningPeriod.entries) {
            val data = listeningPeriodData(rows, period, start, ZoneOffset.UTC, ListeningMetric.EPISODES, emptyList())
            assertEquals(3L, data.counts.sum())
            assertEquals(listOf(2L, 1L), data.ranked.map { it.second })
            assertEquals(1L, data.previousTotal)
            val time = listeningPeriodData(rows.map { it.copy(value = 1000) }, period, start, ZoneOffset.UTC,
                ListeningMetric.WATCH, emptyList())
            assertEquals(if (period == ListeningPeriod.DAY) 4000L else 5000L, time.counts.sum())
            assertEquals(2000L, time.previousTotal)
        }
    }

    @Test fun deviceMusicDeduplicatesAliasesWithoutMergingVolumesOrChangingAppQuota() {
        val primary = musicPath("external_primary", "Music/one.mp3")
        val document = musicPath("primary", "/Music/one.mp3")
        val card = musicPath("ABCD-1234", "Music/one.mp3")
        val files = listOf(MusicFile(primary, 8000000), MusicFile(document, 8000000),
            MusicFile(card, 8000000), MusicFile("two.flac", 3200000000L),
            MusicFile("saf:three.flac", 0), MusicFile("saf:three.flac", 90000000))
        assertEquals(DeviceMusicStorage(3306000000L, true, false), totalMusicFiles(files, true, false))
        assertEquals(15L, StorageStatsSummary(localMusicBytes = 5, databaseBytes = 10).totalLocalBytes)
    }

    @Test fun unavailableUnknownAndEmptyAreDifferent() {
        assertEquals(DeviceMusicStorage(0, false, false), totalMusicFiles(emptyList(), false, false))
        assertEquals(DeviceMusicStorage(0, true, false), totalMusicFiles(emptyList(), true, false))
        assertTrue(totalMusicFiles(emptyList(), true, true).incomplete)
        assertEquals(DeviceMusicStorage(1500, true, true), totalMusicFiles(listOf(
            MusicFile("a.mp3", 1500), MusicFile("b.flac", -1)), true, false))
        assertEquals(DeviceMusicStorage(1500, false, false),
            totalMusicFiles(listOf(MusicFile("saf:a.mp3", 1500)), false, false))
    }
}
