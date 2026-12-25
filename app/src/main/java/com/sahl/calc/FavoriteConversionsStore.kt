package com.sahl.calc

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

data class UnitFavorite(
    val categoryId: String,
    val fromSymbol: String,
    val toSymbol: String,
) {
    fun key(): String = "$categoryId:$fromSymbol->$toSymbol"
    fun label(): String = "$fromSymbol ⇄ $toSymbol"
}

/** Persistent store for pinned favorite unit conversion pairs. */
object FavoriteConversionsStore {
    private const val KEY = "unit_favorites_json"
    private const val MAX_ITEMS = 16

    val DEFAULT_FAVORITES = listOf(
        UnitFavorite("pressure", "bar", "psi"),
        UnitFavorite("pressure", "mmHg", "kPa"),
        UnitFavorite("flow_rate", "L/min", "GPM"),
        UnitFavorite("power", "kW", "BTU/h"),
        UnitFavorite("length", "cm", "in"),
    )

    fun load(ctx: Context): List<UnitFavorite> {
        val raw = SahlUi.prefs(ctx).getString(KEY, null) ?: return DEFAULT_FAVORITES
        return runCatching {
            val arr = JSONArray(raw)
            val list = mutableListOf<UnitFavorite>()
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                val cat = o.optString("cat")
                val from = o.optString("from")
                val to = o.optString("to")
                if (cat.isNotBlank() && from.isNotBlank() && to.isNotBlank()) {
                    list.add(UnitFavorite(cat, from, to))
                }
            }
            list
        }.getOrDefault(DEFAULT_FAVORITES)
    }

    fun isPinned(ctx: Context, fav: UnitFavorite): Boolean =
        load(ctx).any { it.key() == fav.key() }

    /** Toggles [fav] and returns true if it is now pinned, false if unpinned. */
    fun toggle(ctx: Context, fav: UnitFavorite): Boolean {
        val list = load(ctx).toMutableList()
        val idx = list.indexOfFirst { it.key() == fav.key() }
        val pinned = if (idx >= 0) {
            list.removeAt(idx)
            false
        } else {
            list.add(0, fav)
            while (list.size > MAX_ITEMS) list.removeAt(list.lastIndex)
            true
        }
        save(ctx, list)
        return pinned
    }

    private fun save(ctx: Context, list: List<UnitFavorite>) {
        val arr = JSONArray()
        list.forEach { f ->
            arr.put(JSONObject().apply {
                put("cat", f.categoryId)
                put("from", f.fromSymbol)
                put("to", f.toSymbol)
            })
        }
        SahlUi.prefs(ctx).edit().putString(KEY, arr.toString()).apply()
    }
}
