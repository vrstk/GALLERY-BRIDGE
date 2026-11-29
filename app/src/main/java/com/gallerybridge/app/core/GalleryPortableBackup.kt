package com.gallerybridge.app.core

import com.gallerybridge.app.transfer.HistoryStore
import com.gallerybridge.app.transfer.PortableHistoryBackup
import org.json.JSONArray
import org.json.JSONObject
import java.security.MessageDigest

/**
 * Versioned portable backup for user-controlled catalog and history.
 * No queue, cloud account, password, SAF permission, or photo bytes are exported.
 * Legacy catalog-only backups from 0.29 remain importable.
 */
object GalleryPortableBackup {
    private const val FORMAT = "gallery-bridge-portable"
    private const val VERSION = 2

    data class Payload(
        val galleries: List<CatalogGallery>,
        val history: List<HistoryStore.Record>,
        val darkTheme: Boolean?,
        val favorites: Set<String> = emptySet()
    )

    private fun sha256(data: String): String =
        MessageDigest.getInstance("SHA-256")
            .digest(data.toByteArray(Charsets.UTF_8))
            .joinToString("") { "%02x".format(it.toInt() and 0xff) }

    private fun checksum(version: Int, catalog: JSONObject, history: JSONArray,
        dark: Boolean, favorites: JSONArray?): String =
        sha256(
            "gallery-bridge-portable|$version\n" +
                catalog.getJSONArray("galleries").toString() + "\n" +
                history.toString() + "\n" + dark.toString() +
                if (version == 2) "\n" + requireNotNull(favorites).toString() else ""
        )

    private fun decodeFavorites(array: JSONArray): Set<String> {
        require(array.length() <= CatalogFavorites.LIMIT) { "Слишком много избранных моделей" }
        val result = linkedSetOf<String>()
        for (i in 0 until array.length()) {
            val key = array.get(i) as? String
                ?: throw IllegalArgumentException("Некорректная запись избранного")
            require(CatalogFavorites.canFavorite(key) && result.add(key)) {
                "Некорректная или повторяющаяся запись избранного"
            }
        }
        return result
    }

    fun export(
        galleries: List<CatalogGallery>,
        history: List<HistoryStore.Record>,
        darkTheme: Boolean,
        favorites: Set<String> = emptySet()
    ): String {
        val catalog = JSONObject(GalleryCatalogBackup.export(galleries))
        val transfers = PortableHistoryBackup.encode(history)
        val favoriteArray = JSONArray(favorites.sorted())
        decodeFavorites(favoriteArray)
        val payload = JSONObject()
            .put("catalog", catalog)
            .put("history", transfers)
            .put("darkTheme", darkTheme)
            .put("favorites", favoriteArray)
        val result = JSONObject()
            .put("format", FORMAT).put("version", VERSION)
            .put("payload", payload)
            .put("sha256", checksum(VERSION, catalog, transfers, darkTheme, favoriteArray))
            .toString()
        require(result.toByteArray(Charsets.UTF_8).size <= GalleryCatalogBackup.MAX_BYTES) {
            "Резервная копия превышает 2 МБ"
        }
        return result
    }

    fun parse(raw: String): Payload {
        require(raw.toByteArray(Charsets.UTF_8).size <= GalleryCatalogBackup.MAX_BYTES) {
            "Файл больше 2 МБ"
        }
        val root = JSONObject(raw)
        if (root.optString("format") == "gallery-bridge-catalog") {
            return Payload(GalleryCatalogBackup.parse(raw), emptyList(), null)
        }
        require(root.optString("format") == FORMAT) { "Неизвестный формат резервной копии" }
        val version = root.getInt("version")
        require(version == 1 || version == VERSION) { "Неподдерживаемая версия копии" }
        val payload = root.getJSONObject("payload")
        val catalog = payload.getJSONObject("catalog")
        val history = payload.getJSONArray("history")
        val dark = payload.getBoolean("darkTheme")
        val favorites = if (version == 2) payload.getJSONArray("favorites") else null
        require(root.getString("sha256") == checksum(version, catalog, history, dark, favorites)) {
            "Не совпадает контрольная сумма резервной копии"
        }
        return Payload(
            GalleryCatalogBackup.parse(catalog.toString()),
            PortableHistoryBackup.decode(history),
            dark,
            favorites?.let(::decodeFavorites).orEmpty()
        )
    }
}
