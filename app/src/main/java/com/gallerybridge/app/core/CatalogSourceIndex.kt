package com.gallerybridge.app.core

import okhttp3.HttpUrl.Companion.toHttpUrlOrNull

/**
 * Read-only provenance of stored HTTPS page addresses. No requests, no
 * authorization decisions, no adapter activation and no inferred identities.
 */
internal object CatalogSourceIndex {
    data class Source(val host: String, val count: Int)

    fun host(raw: String): String? {
        val url = raw.toHttpUrlOrNull() ?: return null
        if (url.scheme != "https" || url.encodedUsername.isNotEmpty() ||
            url.encodedPassword.isNotEmpty()) return null
        return url.host
    }

    fun sources(entries: List<CatalogGallery>): List<Source> =
        entries.mapNotNull { host(it.url) }.groupingBy { it }.eachCount()
            .map { (host, count) -> Source(host, count) }.sortedBy { it.host }

    fun matches(entry: CatalogGallery, selectedHost: String): Boolean =
        selectedHost.isEmpty() || host(entry.url) == selectedHost
}
