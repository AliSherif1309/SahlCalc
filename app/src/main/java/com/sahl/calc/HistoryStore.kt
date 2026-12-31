package com.sahl.calc

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

data class HistoryEntry(
    val expression: String,
    val result: String,
    val timestamp: Long = System.currentTimeMillis(),
    val note: String = "",
    val pinned: Boolean = false,
)

/** Local persistent calculation history (last 100 entries). */
object HistoryStore {
    const val MAX_ENTRIES = 100
    private const val PREF_KEY = "calc_history_json"

    fun load(context: Context): List<HistoryEntry> =
        decode(SahlUi.prefs(context).getString(PREF_KEY, "[]").orEmpty())

    fun add(context: Context, entry: HistoryEntry): List<HistoryEntry> {
        val updated = prependAndTrim(load(context), entry)
        save(context, updated)
        return updated
    }

    fun removeAt(context: Context, index: Int): List<HistoryEntry> {
        val current = load(context).toMutableList()
        if (index in current.indices) current.removeAt(index)
        save(context, current)
        return current
    }

    fun togglePin(context: Context, index: Int): List<HistoryEntry> {
        val current = load(context).toMutableList()
        if (index in current.indices) {
            val e = current[index]
            current[index] = e.copy(pinned = !e.pinned)
            save(context, current)
        }
        return current
    }

    fun updateNote(context: Context, index: Int, note: String): List<HistoryEntry> {
        val current = load(context).toMutableList()
        if (index in current.indices) {
            val e = current[index]
            current[index] = e.copy(note = note.trim())
            save(context, current)
        }
        return current
    }

    fun clear(context: Context) {
        SahlUi.prefs(context).edit().remove(PREF_KEY).apply()
    }

    /** Filters history by expression, result, or note, keeping pinned entries first. */
    fun filterEntries(entries: List<HistoryEntry>, query: String): List<HistoryEntry> {
        val q = query.trim().lowercase()
        val matched = if (q.isEmpty()) {
            entries
        } else {
            entries.filter {
                it.expression.lowercase().contains(q) ||
                    it.result.lowercase().contains(q) ||
                    it.note.lowercase().contains(q)
            }
        }
        return matched.sortedByDescending { it.pinned }
    }

    private fun save(context: Context, entries: List<HistoryEntry>) {
        SahlUi.prefs(context).edit().putString(PREF_KEY, encode(entries)).apply()
    }

    internal fun prependAndTrim(existing: List<HistoryEntry>, entry: HistoryEntry): List<HistoryEntry> {
        val list = ArrayList<HistoryEntry>(minOf(existing.size + 1, MAX_ENTRIES))
        list.add(entry)
        for (item in existing) {
            if (list.size >= MAX_ENTRIES) break
            list.add(item)
        }
        return list
    }

    internal fun encode(entries: List<HistoryEntry>): String {
        val arr = JSONArray()
        for (e in entries.take(MAX_ENTRIES)) {
            arr.put(
                JSONObject()
                    .put("expr", e.expression)
                    .put("res", e.result)
                    .put("ts", e.timestamp)
                    .put("note", e.note)
                    .put("pinned", e.pinned),
            )
        }
        return arr.toString()
    }

    internal fun decode(json: String): List<HistoryEntry> = runCatching {
        val arr = JSONArray(json)
        buildList(minOf(arr.length(), MAX_ENTRIES)) {
            for (i in 0 until minOf(arr.length(), MAX_ENTRIES)) {
                val o = arr.optJSONObject(i) ?: continue
                val expr = o.optString("expr")
                val res = o.optString("res")
                if (expr.isNotEmpty() && res.isNotEmpty()) {
                    add(
                        HistoryEntry(
                            expression = expr,
                            result = res,
                            timestamp = o.optLong("ts", 0L),
                            note = o.optString("note", ""),
                            pinned = o.optBoolean("pinned", false),
                        ),
                    )
                }
            }
        }
    }.getOrDefault(emptyList())
}
