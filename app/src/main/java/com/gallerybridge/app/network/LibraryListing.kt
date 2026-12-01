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

    enum class Filter(val label: String) {
        ALL("Все файлы"), FOLDERS("Папки"), PHOTOS("Фото")
    }

    enum class Sort(val label: String) {
        NAME_ASC("Имя А–Я"), NAME_DESC("Имя Я–А"),
        SIZE_ASC("Сначала маленькие"), SIZE_DESC("Сначала большие")
    }

    /** Local view only: no new provider query, no mutation of the original snapshot. */
    fun view(snapshot: Snapshot, query: String, filter: Filter, sort: Sort): Snapshot {
        val words = query.trim().split(Regex("\\s+")).filter { it.isNotBlank() }
        val name = compareBy<Entry, String>(String.CASE_INSENSITIVE_ORDER) { it.name }
        val bySize = compareBy<Entry> { it.bytes == null }
            .thenComparator { a, b ->
                val result = (a.bytes ?: 0L).compareTo(b.bytes ?: 0L)
                if (sort == Sort.SIZE_DESC) -result else result
            }
        val comparator = compareByDescending<Entry> { it.folder }.then(
            when (sort) {
                Sort.NAME_ASC -> name
                Sort.NAME_DESC -> name.reversed()
                Sort.SIZE_ASC, Sort.SIZE_DESC -> bySize.then(name)
            }
        ).thenBy { it.id }
        val entries = snapshot.entries.filter { entry ->
            (when (filter) {
                Filter.ALL -> true
                Filter.FOLDERS -> entry.folder
                Filter.PHOTOS -> entry.photo
            }) && words.all { entry.name.contains(it, ignoreCase = true) }
        }.sortedWith(comparator)
        return Snapshot(entries, snapshot.incomplete)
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
