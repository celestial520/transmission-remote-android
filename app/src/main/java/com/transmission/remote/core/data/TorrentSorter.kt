package com.transmission.remote.core.data

import com.transmission.remote.core.model.LabelSummary
import com.transmission.remote.core.model.SortOption
import com.transmission.remote.core.model.Torrent
import com.transmission.remote.core.model.TorrentFilter

object TorrentSorter {

    const val UNLABELED_SENTINEL = "__UNLABELED__"

    fun filterAndSort(
        torrents: List<Torrent>,
        filter: TorrentFilter,
        selectedLabel: String?,
        searchQuery: String,
        sortOption: SortOption,
        ascending: Boolean
    ): List<Torrent> {
        val query = searchQuery.trim().lowercase()

        val filtered = torrents.filter { torrent ->
            val matchesFilter = when (filter) {
                TorrentFilter.ALL -> true
                TorrentFilter.DOWNLOADING -> torrent.isDownloading
                TorrentFilter.SEEDING -> torrent.isSeeding
                TorrentFilter.ACTIVE -> torrent.isActive
                TorrentFilter.PAUSED -> torrent.isPaused
                TorrentFilter.COMPLETED -> torrent.isCompleted
                TorrentFilter.ERROR -> torrent.hasError
            }
            if (!matchesFilter) return@filter false

            val matchesLabel = when (selectedLabel) {
                null -> true
                UNLABELED_SENTINEL -> torrent.labels.isEmpty()
                else -> torrent.labels.any { it.equals(selectedLabel, ignoreCase = true) }
            }
            if (!matchesLabel) return@filter false

            if (query.isNotEmpty()) {
                val inName = torrent.name.lowercase().contains(query)
                val inDir = torrent.downloadDir.lowercase().contains(query)
                val inLabels = torrent.labels.any { it.lowercase().contains(query) }
                if (!inName && !inDir && !inLabels) return@filter false
            }

            true
        }

        val comparator = comparatorFor(sortOption)
        val sorted = filtered.sortedWith(comparator)
        return if (ascending) sorted else sorted.reversed()
    }

    fun summarizeLabels(torrents: List<Torrent>): List<LabelSummary> {
        val map = linkedMapOf<String, MutableList<Torrent>>()
        torrents.forEach { torrent ->
            torrent.labels.forEach { rawLabel ->
                val clean = rawLabel.trim()
                if (clean.isNotEmpty()) {
                    map.getOrPut(clean) { mutableListOf() }.add(torrent)
                }
            }
        }
        return map.entries
            .map { (label, items) ->
                LabelSummary(
                    name = label,
                    count = items.size,
                    totalSize = items.sumOf { it.totalSize },
                    activeCount = items.count { it.isActive }
                )
            }
            .sortedByDescending { it.count }
    }

    private fun comparatorFor(option: SortOption): Comparator<Torrent> = when (option) {
        SortOption.QUEUE_ORDER -> compareBy<Torrent> { it.queuePosition }.thenBy { it.id }
        SortOption.ACTIVITY -> compareBy<Torrent> { it.rateDownload + it.rateUpload }.thenBy { it.activityDate }
        SortOption.ADDED_DATE -> compareBy<Torrent> { it.addedDate }.thenBy { it.id }
        SortOption.LAST_ACTIVITY -> compareBy<Torrent> { it.activityDate }.thenBy { it.addedDate }
        SortOption.NAME -> compareBy(String.CASE_INSENSITIVE_ORDER) { it.name }
        SortOption.PROGRESS -> compareBy<Torrent> { it.percentDone }.thenBy { it.name.lowercase() }
        SortOption.SIZE -> compareBy<Torrent> { it.totalSize }.thenBy { it.name.lowercase() }
        SortOption.STATE -> compareBy<Torrent> { it.status.code }.thenBy { it.queuePosition }
        SortOption.ETA -> compareBy<Torrent> { if (it.eta < 0) Long.MAX_VALUE else it.eta }.thenBy { it.percentDone }
        SortOption.RATIO -> compareBy<Torrent> { it.uploadRatio }.thenBy { it.uploadedEver }
    }
}
