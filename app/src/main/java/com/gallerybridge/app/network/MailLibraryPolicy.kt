package com.gallerybridge.app.network

import com.gallerybridge.app.core.Paths
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import org.jsoup.Jsoup
import org.jsoup.nodes.Element
import org.jsoup.parser.Parser

/** Only same-origin exact folder and direct-child resources may enter the library. */
internal object MailLibraryPolicy {
    private val origin = "https://webdav.cloud.mail.ru/".toHttpUrl()
    private const val DIRECTORY = "vnd.android.document/directory"
    private fun path(url: HttpUrl) = url.pathSegments.dropLastWhile { it.isEmpty() }
    private fun local(e: Element) = e.tagName().substringAfterLast(':').lowercase()
    private fun direct(e: Element, name: String) = e.children().firstOrNull { local(it) == name }
    private fun successful(status: String) = Regex("""HTTP/\d(?:\.\d)?\s+2\d\d(?:\s|$)""")
        .containsMatchIn(status.trim())

    fun root(raw: String): HttpUrl = Paths.splitRoot(raw).fold(origin) { url, name ->
        url.newBuilder().addPathSegment(name).build()
    }

    fun checked(root: HttpUrl, id: String): HttpUrl {
        val url = id.toHttpUrlOrNull() ?: error("Неверный адрес Mail WebDAV.")
        require(url.scheme == origin.scheme && url.host == origin.host && url.port == origin.port &&
            url.username.isEmpty() && url.password.isEmpty() && url.query == null && url.fragment == null)
        val segments = path(url)
        require(segments.all { it.isNotBlank() && '/' !in it && '\\' !in it &&
            it != "." && it != ".." && it.none { ch -> ch.isISOControl() } })
        require(segments.take(path(root).size) == path(root))
        return url
    }

    fun parse(root: HttpUrl, folder: HttpUrl, code: Int, xml: String): LibraryListing.Snapshot {
        require(code == 207 && xml.isNotBlank()) { "Mail WebDAV не подтвердил содержимое папки." }
        checked(root, folder.toString())
        val document = Jsoup.parse(xml, "", Parser.xmlParser())
        val multi = document.children().singleOrNull { local(it) == "multistatus" }
            ?: error("Неверный ответ Mail WebDAV.")
        val rows = mutableListOf<LibraryListing.Entry>()
        val seen = hashSetOf<List<String>>()
        var parentConfirmed = false
        var limited = false
        for (response in multi.children().filter { local(it) == "response" }) {
            val href = direct(response, "href")?.text()?.trim().orEmpty()
            require(href.isNotEmpty())
            // Servers commonly return absolute paths. Resolve relative names against a directory.
            val base = if (folder.encodedPath.endsWith("/")) folder else
                folder.newBuilder().addPathSegment("").build()
            val resolved = base.resolve(href) ?: error("Неверный адрес ресурса.")
            val url = checked(root, resolved.toString())
            val segments = path(url)
            val parent = path(folder)
            require(segments == parent ||
                (segments.size == parent.size + 1 && segments.dropLast(1) == parent)) {
                "Получен ресурс вне запрошенной папки."
            }
            require(seen.add(segments)) { "Повторяющийся ресурс Mail WebDAV." }
            direct(response, "status")?.let { require(successful(it.text())) }
            val props = response.children().filter { local(it) == "propstat" &&
                successful(direct(it, "status")?.text().orEmpty()) }
                .mapNotNull { direct(it, "prop") }.flatMap { it.children() }
            val types = props.filter { local(it) == "resourcetype" }
            require(types.size == 1) { "Не подтверждён тип ресурса." }
            val directory = types.single().children().any { local(it) == "collection" }
            if (segments == parent) {
                require(directory)
                parentConfirmed = true
                continue
            }
            val mime = if (directory) DIRECTORY else props.firstOrNull {
                local(it) == "getcontenttype"
            }?.text()?.substringBefore(';')?.trim()?.lowercase()?.takeIf { it.isNotBlank() }
                ?: "application/octet-stream"
            val sizes = props.filter { local(it) == "getcontentlength" }.map {
                it.text().trim().toLongOrNull()?.takeIf { n -> n >= 0L }
                    ?: error("Неверный размер ресурса.")
            }.distinct()
            require(sizes.size <= 1)
            if (rows.size < LibraryListing.LIMIT + 1) {
                rows += LibraryListing.Entry(url.toString(), segments.last(), mime,
                    if (directory) null else sizes.singleOrNull())
            } else limited = true
        }
        require(parentConfirmed) { "Mail WebDAV не подтвердил родительскую папку." }
        return LibraryListing.snapshot(rows, limited)
    }
}
