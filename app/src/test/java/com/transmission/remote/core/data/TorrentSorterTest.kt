package com.transmission.remote.core.data

import com.transmission.remote.core.model.SortOption
import com.transmission.remote.core.model.Torrent
import com.transmission.remote.core.model.TorrentFilter
import com.transmission.remote.core.model.TorrentStatus
import org.junit.Assert.assertEquals
import org.junit.Test

class TorrentSorterTest {

    private val sampleTorrents = listOf(
        Torrent(
            id = 1L,
            name = "Ubuntu 24.04 LTS",
            status = TorrentStatus.DOWNLOAD,
            percentDone = 0.45,
            totalSize = 5_000_000_000L,
            sizeWhenDone = 5_000_000_000L,
            leftUntilDone = 2_750_000_000L,
            downloadedEver = 2_250_000_000L,
            uploadedEver = 500_000_000L,
            rateDownload = 12_000_000L,
            rateUpload = 500_000L,
            eta = 230L,
            uploadRatio = 0.22,
            addedDate = 1000L,
            activityDate = 3000L,
            doneDate = 0L,
            queuePosition = 1,
            downloadDir = "/downloads/iso",
            labels = listOf("Linux", "ISO")
        ),
        Torrent(
            id = 2L,
            name = "Alpine Linux",
            status = TorrentStatus.SEED,
            percentDone = 1.0,
            totalSize = 200_000_000L,
            sizeWhenDone = 200_000_000L,
            leftUntilDone = 0L,
            downloadedEver = 200_000_000L,
            uploadedEver = 800_000_000L,
            rateDownload = 0L,
            rateUpload = 2_000_000L,
            eta = -1L,
            uploadRatio = 4.0,
            addedDate = 2000L,
            activityDate = 4000L,
            doneDate = 2500L,
            queuePosition = 0,
            downloadDir = "/downloads/iso",
            labels = listOf("Linux")
        ),
        Torrent(
            id = 3L,
            name = "Big Buck Bunny 4K",
            status = TorrentStatus.STOPPED,
            percentDone = 0.1,
            totalSize = 10_000_000_000L,
            sizeWhenDone = 10_000_000_000L,
            leftUntilDone = 9_000_000_000L,
            downloadedEver = 1_000_000_000L,
            uploadedEver = 0L,
            rateDownload = 0L,
            rateUpload = 0L,
            eta = -1L,
            uploadRatio = 0.0,
            addedDate = 500L,
            activityDate = 600L,
            doneDate = 0L,
            queuePosition = 2,
            downloadDir = "/downloads/movies",
            labels = emptyList()
        )
    )

    @Test
    fun `sort by name ascending and descending`() {
        val asc = TorrentSorter.filterAndSort(
            sampleTorrents, TorrentFilter.ALL, null, "", SortOption.NAME, ascending = true
        )
        assertEquals(listOf(2L, 3L, 1L), asc.map { it.id })

        val desc = TorrentSorter.filterAndSort(
            sampleTorrents, TorrentFilter.ALL, null, "", SortOption.NAME, ascending = false
        )
        assertEquals(listOf(1L, 3L, 2L), desc.map { it.id })
    }

    @Test
    fun `sort by added date and queue order`() {
        val byDate = TorrentSorter.filterAndSort(
            sampleTorrents, TorrentFilter.ALL, null, "", SortOption.ADDED_DATE, ascending = true
        )
        assertEquals(listOf(3L, 1L, 2L), byDate.map { it.id })

        val byQueue = TorrentSorter.filterAndSort(
            sampleTorrents, TorrentFilter.ALL, null, "", SortOption.QUEUE_ORDER, ascending = true
        )
        assertEquals(listOf(2L, 1L, 3L), byQueue.map { it.id })
    }

    @Test
    fun `filter by label and unlabeled sentinel`() {
        val linuxOnly = TorrentSorter.filterAndSort(
            sampleTorrents, TorrentFilter.ALL, "linux", "", SortOption.NAME, ascending = true
        )
        assertEquals(listOf(2L, 1L), linuxOnly.map { it.id })

        val unlabeled = TorrentSorter.filterAndSort(
            sampleTorrents,
            TorrentFilter.ALL,
            TorrentSorter.UNLABELED_SENTINEL,
            "",
            SortOption.NAME,
            ascending = true
        )
        assertEquals(listOf(3L), unlabeled.map { it.id })
    }

    @Test
    fun `summarizeLabels aggregates counts and sizes`() {
        val summaries = TorrentSorter.summarizeLabels(sampleTorrents)
        assertEquals(2, summaries.size)
        assertEquals("Linux", summaries.first().name)
        assertEquals(2, summaries.first().count)
        assertEquals(5_200_000_000L, summaries.first().totalSize)
    }
}
