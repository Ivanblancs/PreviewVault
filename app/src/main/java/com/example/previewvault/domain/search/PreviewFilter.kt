package com.example.previewvault.domain.search

import com.example.previewvault.domain.model.SavedPreview

/** User-selected narrowing of the timeline. All matching happens in memory on decrypted text. */
data class TimelineFilter(
    val query: String = "",
    /** Exact [SavedPreview.label] to show, or null for all. */
    val label: String? = null,
    val fromEpochMs: Long? = null,
    val toEpochMs: Long? = null,
    val newestFirst: Boolean = true,
) {
    /** True when anything other than the default view is applied (sort order excluded). */
    val isNarrowing: Boolean
        get() = query.isNotBlank() || label != null || fromEpochMs != null || toEpochMs != null
}

object PreviewFilter {

    /** Case-insensitive substring match over sender, conversation and body; then label and date range. */
    fun apply(items: List<SavedPreview>, filter: TimelineFilter): List<SavedPreview> {
        val q = filter.query.trim()
        val matched = items.filter { item ->
            (filter.label == null || item.label == filter.label) &&
                (filter.fromEpochMs == null || item.capturedAtEpochMs >= filter.fromEpochMs) &&
                (filter.toEpochMs == null || item.capturedAtEpochMs <= filter.toEpochMs) &&
                (q.isEmpty() || matches(item, q))
        }
        return if (filter.newestFirst) {
            matched.sortedWith(compareByDescending<SavedPreview> { it.capturedAtEpochMs }.thenByDescending { it.id })
        } else {
            matched.sortedWith(compareBy<SavedPreview> { it.capturedAtEpochMs }.thenBy { it.id })
        }
    }

    private fun matches(item: SavedPreview, q: String): Boolean =
        item.body.contains(q, ignoreCase = true) ||
            (item.sender?.contains(q, ignoreCase = true) == true) ||
            (item.conversation?.contains(q, ignoreCase = true) == true)

    /** Distinct sender/conversation labels, most frequent first, for the filter menu. */
    fun availableLabels(items: List<SavedPreview>): List<String> =
        items.mapNotNull { it.label }
            .groupingBy { it }
            .eachCount()
            .entries
            .sortedWith(compareByDescending<Map.Entry<String, Int>> { it.value }.thenBy { it.key.lowercase() })
            .map { it.key }
}
