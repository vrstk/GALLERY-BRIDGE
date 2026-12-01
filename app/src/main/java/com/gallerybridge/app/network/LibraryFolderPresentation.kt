package com.gallerybridge.app.network

import java.time.LocalDate

/** Presentation only. Names and provider IDs are never rewritten. */
internal object LibraryFolderPresentation {
    enum class Kind(val label: String) {
        FOLDER("Папка"), MODEL("Модель"), GALLERY("Фотогалерея"), PHOTOS("Фотографии")
    }
    data class Card(val title: String, val kind: Kind, val date: LocalDate? = null)
    private val dateTitle = Regex("""^(\d{4}-\d{2}-\d{2}|\d{2}-\d{2}-\d{2})\s+[—–-]\s+(.+)$""")

    fun describe(name: String): Card {
        val raw = name.trim()
        if (raw.startsWith("♀")) {
            val title = raw.removePrefix("♀").trimStart('\uFE0F').trim()
            if (title.isNotBlank()) return Card(title, Kind.MODEL)
        }
        if (raw.startsWith("📷")) {
            val title = raw.removePrefix("📷").trimStart('\uFE0F').trim()
            if (title.equals("Photo", ignoreCase = true) || title.equals("Фото", ignoreCase = true)) {
                return Card(title, Kind.PHOTOS)
            }
        }
        if (raw.startsWith("🍓")) {
            val title = raw.removePrefix("🍓").trim()
            val match = dateTitle.matchEntire(title)
            if (match != null) {
                val dateText = match.groupValues[1]
                // Do not infer a century for legacy two-digit dates.
                val date = if (dateText.length == 10)
                    runCatching { LocalDate.parse(dateText) }.getOrNull() else null
                if (date != null) return Card(match.groupValues[2], Kind.GALLERY, date)
            }
            if (title.isNotBlank()) return Card(title, Kind.GALLERY)
        }
        return Card(name, Kind.FOLDER)
    }
}
