package com.gallerybridge.app.network

/** A bounded snapshot of one provider directory, not proof of cloud synchronization. */
internal object LibraryListing {
    const val LIMIT = 2000
    const val PAGE_SIZE = 100

    data class Entry(val id: String, val name: String, val mime: String, val bytes: Long?) {
        val folder: Boolean get() = mime == "vnd.android.document/directory"
        val photo: Boolean get() = mime.startsWith("image/")
    }
    data class Snapshot(val entries: List<Entry>, val incomplete: Boolean) {
        val empty: Boolean get() = entries.isEmpty() && !incomplete
        fun page(number: Int): List<Entry> {
            require(number >= 0)
            return entries.drop((number.toLong() * PAGE_SIZE).coerceAtMost(entries.size.toLong()).toInt())
                .take(PAGE_SIZE)
        }
        val pages: Int get() = (entries.size + PAGE_SIZE - 1) / PAGE_SIZE
    }

    fun snapshot(rows: List<Entry>, providerLoading: Boolean): Snapshot {
        require(rows.size <= LIMIT + 1)
        require(rows.all { it.id.isNotBlank() && it.name.isNotBlank() && it.mime.isNotBlank() })
        require(rows.map { it.id }.distinct().size == rows.size) {
            "Провайдер вернул повторяющиеся идентификаторы."
        }
        val sorted = rows.take(LIMIT).sortedWith(
            compareByDescending<Entry> { it.folder }.thenBy(String.CASE_INSENSITIVE_ORDER) { it.name }
                .thenBy { it.id }
        )
        return Snapshot(sorted, providerLoading || rows.size > LIMIT)
    }
}
