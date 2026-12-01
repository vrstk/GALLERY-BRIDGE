package com.gallerybridge.app.core

/** Explicit local catalog selections. Never expands a selection after confirmation. */
internal object CatalogRemoval {
    data class Row(val key: String, val label: String, val urls: List<String>)

    fun rows(all: List<CatalogGallery>, visible: List<CatalogGallery>,
        byModel: Boolean): List<Row> {
        if (!byModel) return visible.map {
            Row(it.url, it.title.ifBlank { "Без названия" } + " · " +
                it.model.ifBlank { "Без имени" }, listOf(it.url))
        }
        val visibleKeys = visible.mapTo(HashSet()) { GalleryCatalogModels.key(it.model) }
        return GalleryCatalogModels.group(all).filter { it.key in visibleKeys }.map {
            Row(it.key, it.label, it.entries.map(CatalogGallery::url))
        }
    }

    fun selectedUrls(rows: List<Row>, keys: Set<String>): List<String> =
        rows.filter { it.key in keys }.flatMap { it.urls }
            .mapNotNull(GalleryKeys::canonical).distinct()

    fun remaining(entries: List<CatalogGallery>, urls: Collection<String>): List<CatalogGallery> {
        val selected = urls.mapNotNull(GalleryKeys::canonical).toSet()
        return entries.filterNot { GalleryKeys.canonical(it.url) in selected }
    }
}
