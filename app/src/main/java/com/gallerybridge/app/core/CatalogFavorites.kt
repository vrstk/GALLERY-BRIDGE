package com.gallerybridge.app.core

import android.content.Context

/** Local labels, not person identities. No catalog or queue writes. */
internal object CatalogFavorites {
    private const val PREFS = "gallery_bridge_model_favorites_v1"
    private const val KEY = "keys"
    internal const val LIMIT = 1500

    fun canFavorite(key: String): Boolean =
        key.isNotBlank() && key != GalleryCatalogModels.key("") &&
            key == GalleryCatalogModels.key(key)

    internal fun change(before: Set<String>, key: String, selected: Boolean): Set<String> {
        require(canFavorite(key)) { "Неизвестное имя модели." }
        if (!selected) return before - key
        require(key in before || before.size < LIMIT) { "Достигнут лимит избранного." }
        return before + key
    }

    data class MergePlan(val keys: Set<String>, val added: Int, val noSpace: Int)

    fun plan(current: Set<String>, incoming: Set<String>): MergePlan {
        require(incoming.size <= LIMIT && incoming.all(::canFavorite)) {
            "Некорректное избранное"
        }
        val missing = (incoming - current).sorted()
        val added = missing.take((LIMIT - current.size).coerceAtLeast(0))
        return MergePlan(current + added, added.size, missing.size - added.size)
    }

    @Synchronized fun importMissing(context: Context, incoming: Set<String>): MergePlan {
        val current = load(context)
        val planned = plan(current, incoming)
        if (planned.added > 0) check(prefs(context).edit().putStringSet(KEY, planned.keys).commit()) {
            "Не удалось восстановить избранное."
        }
        return planned
    }

    private fun prefs(context: Context) =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    @Synchronized fun load(context: Context): Set<String> =
        prefs(context).getStringSet(KEY, emptySet()).orEmpty().toSet()

    @Synchronized fun set(context: Context, key: String, selected: Boolean): Set<String> {
        val before = load(context)
        val after = change(before, key, selected)
        if (after != before) check(prefs(context).edit().putStringSet(KEY, after).commit()) {
            "Не удалось сохранить избранное."
        }
        return after
    }
}
