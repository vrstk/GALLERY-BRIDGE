package com.gallerybridge.app.core

import android.content.Context
import com.gallerybridge.app.transfer.QueueStore
import org.json.JSONArray
import org.json.JSONObject
import java.util.Locale

/**
 * Local, user-controlled catalog of gallery PAGE URLs (never direct media URLs).
 * Existing metadata preferences and historical queues remain untouched.
 */
data class CatalogGallery(
    val url: String,
    val model: String,
    val title: String,
    val date: String,
    val updatedAt: Long,
    val target: String = "",
    val outcome: String = "",
    val completed: Int = 0,
    val total: Int = 0,
    val source: String = "",
    val sourceId: String = "",
    val originalCaption: String = "",
    val studio: String = "",
    val displayedDate: String = "",
    val type: String = "photo",
    val previewUrl: String = "", val watchUrl: String = ""
)

object GalleryCatalogStore {
    private const val PREF = "gallery_bridge_catalog_v1"
    private const val KEY = "galleries"
    internal const val LIMIT = 1500

    /** No guessed URLs. Keep only verified canonical HTTPS gallery links. */
    internal fun decode(raw: String?): List<CatalogGallery> {
        if (raw.isNullOrBlank()) return emptyList()
        return runCatching {
            val array = JSONArray(raw)
            buildList<CatalogGallery> {
                for (i in 0 until array.length()) {
                    val item = array.optJSONObject(i) ?: continue
                    val url = GalleryKeys.canonical(item.optString("url")) ?: continue
                    val date = item.optString("date").take(10)
                    if (!GalleryKeys.validDate(date)) continue
                    add(CatalogGallery(
                        url = url,
                        model = item.optString("model").take(130),
                        title = item.optString("title").take(250),
                        date = date,
                        updatedAt = item.optLong("updatedAt").coerceAtLeast(0),
                        target = item.optString("target").take(60),
                        outcome = item.optString("outcome").take(80),
                        completed = item.optInt("completed").coerceAtLeast(0),
                        total = item.optInt("total").coerceAtLeast(0),
                        source = item.optString("source").take(40),
                        sourceId = item.optString("sourceId").take(30),
                        originalCaption = item.optString("originalCaption").take(250),
                        studio = item.optString("studio").take(130),
                        displayedDate = item.optString("displayedDate").take(10),
                        type = item.optString("type", "photo").takeIf {
                            it == "photo" || it == "video"
                        } ?: "photo",
                        previewUrl = item.optString("previewUrl").take(2048),
                        watchUrl = XeroticaBridge.watchTarget(item.optString("watchUrl")).orEmpty()
                    ))
                }
            }.let { entries ->
                // Unique catalogs are common and must not require a quadratic
                // merge/sort on the UI-thread during Activity restoration.
                // Legacy duplicate URLs and source IDs keep the original
                // merge behavior, including retained transfer metadata.
                val urls = HashSet<String>(entries.size)
                val ids = HashSet<String>(entries.size)
                if (entries.all { urls.add(it.url) && ids.add(identity(it)) }) {
                    entries.mapNotNull { merge(emptyList(), it).singleOrNull() }
                        .sortedWith(compareByDescending<CatalogGallery> { it.updatedAt }
                            .thenBy { it.url })
                        .take(LIMIT)
                } else {
                    entries.fold(emptyList<CatalogGallery>()) { list, entry ->
                        merge(list, entry)
                    }
                }
            }
        }.getOrDefault(emptyList())
    }

    internal fun encode(entries: List<CatalogGallery>): String {
        val arr = JSONArray()
        entries.take(LIMIT).forEach { entry ->
            arr.put(JSONObject()
                .put("url", entry.url).put("model", entry.model)
                .put("title", entry.title).put("date", entry.date)
                .put("updatedAt", entry.updatedAt).put("target", entry.target)
                .put("outcome", entry.outcome)
                .put("completed", entry.completed).put("total", entry.total)
                .put("source", entry.source).put("sourceId", entry.sourceId)
                .put("originalCaption", entry.originalCaption)
                .put("studio", entry.studio).put("displayedDate", entry.displayedDate)
                .put("type", entry.type).put("previewUrl", entry.previewUrl).put("watchUrl", entry.watchUrl))
        }
        return arr.toString()
    }

    /** Source-scoped ID is primary when present; canonical URL is the fallback. */
    internal fun identity(entry: CatalogGallery): String =
        if (entry.source.isNotBlank() && entry.sourceId.isNotBlank())
            entry.source.lowercase(Locale.ROOT) + ":" + entry.sourceId
        else GalleryKeys.canonical(entry.url).orEmpty()

    /** The most recent label wins; editing a label never loses prior transfer info. */
    internal fun merge(existing: List<CatalogGallery>, incoming: CatalogGallery): List<CatalogGallery> {
        val url = GalleryKeys.canonical(incoming.url) ?: return existing
        if (!GalleryKeys.validDate(incoming.date)) return existing
        val old = existing.firstOrNull {
            GalleryKeys.same(it.url, url) ||
                (incoming.source.isNotBlank() && incoming.sourceId.isNotBlank() &&
                    identity(it) == identity(incoming))
        }
        val hasTransfer = incoming.target.isNotBlank()
        val nextModel = incoming.model.trim().take(130)
        val nextTitle = incoming.title.trim().take(250)
        val nextDate = incoming.date.trim().take(10)
        val entry = incoming.copy(
            url = if (old != null && incoming.sourceId.isNotBlank() &&
                identity(old) == identity(incoming)) old.url else url,
            source = incoming.source.ifBlank { old?.source.orEmpty() },
            sourceId = incoming.sourceId.ifBlank { old?.sourceId.orEmpty() },
            originalCaption = incoming.originalCaption.ifBlank { old?.originalCaption.orEmpty() },
            studio = incoming.studio.ifBlank { old?.studio.orEmpty() },
            displayedDate = incoming.displayedDate.ifBlank { old?.displayedDate.orEmpty() },
            type = if (incoming.source.isNotBlank()) incoming.type else old?.type ?: incoming.type,
            watchUrl = incoming.watchUrl.ifBlank { old?.watchUrl.orEmpty() },
            previewUrl = incoming.previewUrl.ifBlank { old?.previewUrl.orEmpty() },
            // A transfer refreshes progress, never the labels that the user already edited.
            model = if (hasTransfer) old?.model?.takeIf { it.isNotBlank() } ?: nextModel
                else nextModel.ifBlank { old?.model.orEmpty() },
            title = if (hasTransfer) old?.title?.takeIf { it.isNotBlank() } ?: nextTitle
                else nextTitle.ifBlank { old?.title.orEmpty() },
            date = if (hasTransfer) old?.date ?: nextDate else nextDate,
            target = if (hasTransfer) incoming.target.take(60) else old?.target.orEmpty(),
            outcome = if (hasTransfer) incoming.outcome.take(80) else old?.outcome.orEmpty(),
            completed = if (hasTransfer) incoming.completed.coerceAtLeast(0) else old?.completed ?: 0,
            total = if (hasTransfer) incoming.total.coerceAtLeast(0) else old?.total ?: 0,
            updatedAt = maxOf(incoming.updatedAt, old?.updatedAt ?: 0)
        )
        return (existing.filterNot {
            GalleryKeys.same(it.url, url) ||
                (incoming.sourceId.isNotBlank() && incoming.source.isNotBlank() &&
                    identity(it) == identity(incoming))
        } + entry)
            .sortedWith(compareByDescending<CatalogGallery> { it.updatedAt }.thenBy { it.url })
            .take(LIMIT)
    }

    /** Compare values without writing them to disk. Useful for avoiding duplicate save actions. */
    internal fun contains(entries: List<CatalogGallery>, url: String): Boolean =
        entries.any { GalleryKeys.same(it.url, url) }

    internal fun hasSavedFields(
        entries: List<CatalogGallery>, url: String, fields: GalleryFields
    ): Boolean {
        val stored = entries.firstOrNull { GalleryKeys.same(it.url, url) } ?: return false
        return stored.model == fields.model.trim() &&
            stored.title == fields.title.trim() &&
            stored.date == fields.date.trim()
    }

    @Synchronized fun load(context: Context): List<CatalogGallery> =
        decode(context.getSharedPreferences(PREF, Context.MODE_PRIVATE).getString(KEY, null))

    @Synchronized private fun write(context: Context, entries: List<CatalogGallery>): Boolean =
        context.getSharedPreferences(PREF, Context.MODE_PRIVATE)
            .edit().putString(KEY, encode(entries)).commit()

    @Synchronized fun remember(context: Context, url: String, fields: GalleryFields): Boolean {
        val canonical = GalleryKeys.canonical(url) ?: return false
        if (fields.model.isBlank() || fields.title.isBlank() || !GalleryKeys.validDate(fields.date.trim())) return false
        return write(context, merge(load(context),
            CatalogGallery(canonical, fields.model, fields.title, fields.date,
                System.currentTimeMillis())))
    }

    /** Call only for a queue with a real, saved source page URL. */
    @Synchronized fun recordTransfer(context: Context, queue: QueueStore.Snapshot, outcome: String): Boolean {
        val canonical = GalleryKeys.canonical(queue.sourceUrl) ?: return false
        return write(context, merge(load(context), CatalogGallery(
            canonical, queue.model, queue.title, queue.date,
            System.currentTimeMillis(), queue.target, outcome,
            queue.entries.count { it.state == "DONE" || it.state == "SKIPPED" },
            queue.entries.size
        )))
    }

    /** Batch queue outcomes are projected per gallery without losing existing labels. */
    @Synchronized fun recordBatchTransfer(context: Context, queue: QueueStore.Snapshot): Boolean {
        val groups = queue.entries.filter { it.galleryUrl.isNotBlank() }
            .groupBy { it.galleryUrl }
        if (groups.isEmpty()) return true
        var current = load(context)
        for ((url, items) in groups) {
            val head = items.first()
            val completed = items.count { it.state == "DONE" || it.state == "SKIPPED" }
            val outcome = when {
                completed == items.size -> "Завершено"
                items.any { it.state == "FAILED" || it.state == "BLOCKED" } -> "Частично"
                else -> "В очереди"
            }
            current = merge(current, CatalogGallery(
                url = url, model = head.galleryModel, title = head.galleryTitle,
                date = head.galleryDate, updatedAt = System.currentTimeMillis(),
                target = queue.target, outcome = outcome,
                completed = completed, total = items.size,
                source = "elitebabes", sourceId = head.gallerySourceId,
                displayedDate = head.galleryDate))
        }
        return write(context, current)
    }

    /** Merge only missing backup entries and commit the new catalog synchronously. */
    @Synchronized fun importMissing(
        context: Context, imported: List<CatalogGallery>, refreshWatchLinks: Boolean = false
    ): GalleryCatalogBackup.Plan {
        val current = load(context)
        val links = if (refreshWatchLinks) imported.filter { it.type == "video" && it.watchUrl.isNotBlank() }
            .associate { GalleryKeys.canonical(it.url) to it.watchUrl } else emptyMap()
        val refreshed = if (links.isEmpty()) current else current.map { old ->
            val link = links[GalleryKeys.canonical(old.url)]
            if (link != null && old.type == "video") old.copy(watchUrl = link) else old
        }
        val planned = GalleryCatalogBackup.plan(refreshed, imported)
        if (planned.added > 0 || refreshed != current) {
            check(write(context, planned.records)) { "Не удалось сохранить каталог" }
        }
        return planned
    }

    /** Does not delete local gallery metadata, queue, history or remote files. */
    @Synchronized fun remove(context: Context, url: String): Boolean =
        removeMany(context, listOf(url))

    /** One catalog write, using only the explicitly confirmed URL snapshot. */
    @Synchronized fun removeMany(context: Context, urls: List<String>): Boolean {
        if (urls.isEmpty() || urls.any { GalleryKeys.canonical(it) == null }) return false
        val current = load(context)
        val remaining = CatalogRemoval.remaining(current, urls)
        return remaining == current || write(context, remaining)
    }
}


/** Read-only catalog projection. Filtering and sorting never modify saved data. */
internal object GalleryCatalogFilter {
    fun apply(
        entries: List<CatalogGallery>,
        search: String,
        alphabetical: Boolean,
        onlyTransferred: Boolean
    ): List<CatalogGallery> {
        val needle = search.trim().lowercase(Locale.ROOT)
        val matching = entries.filter { entry ->
            (!onlyTransferred || entry.target.isNotBlank()) &&
                (needle.isBlank() ||
                    listOf(entry.model, entry.title, entry.date, entry.url, entry.target, entry.outcome)
                        .any { it.lowercase(Locale.ROOT).contains(needle) })
        }
        return if (alphabetical) {
            matching.sortedWith(compareBy<CatalogGallery> { it.model.lowercase(Locale.ROOT) }
                .thenBy { it.title.lowercase(Locale.ROOT) }.thenByDescending { it.updatedAt })
        } else {
            matching.sortedWith(compareByDescending<CatalogGallery> { it.updatedAt }.thenBy { it.url })
        }
    }
}
