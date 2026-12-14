package com.zlauncher.ios.data

import android.content.Context
import com.zlauncher.ios.model.AppItem
import com.zlauncher.ios.model.FolderItem
import com.zlauncher.ios.model.HomeItem
import com.zlauncher.ios.model.Placeholder
import com.zlauncher.ios.model.WidgetItem
import com.zlauncher.ios.model.WidgetKind
import org.json.JSONArray
import org.json.JSONObject

/** Persists the home screen layout, like iOS keeps your icon arrangement. */
class LayoutStore(ctx: Context) {
    private val prefs = ctx.getSharedPreferences("layout", Context.MODE_PRIVATE)

    val hasLayout: Boolean get() = prefs.contains(K_PAGES)

    fun loadPages(): List<List<HomeItem>> = try {
        val arr = JSONArray(prefs.getString(K_PAGES, "[]"))
        List(arr.length()) { i -> parseList(arr.getJSONArray(i)) }
    } catch (e: Exception) {
        emptyList()
    }

    fun loadDock(): List<HomeItem> = try {
        parseList(JSONArray(prefs.getString(K_DOCK, "[]")))
    } catch (e: Exception) {
        emptyList()
    }

    fun loadKnown(): Set<String> = prefs.getStringSet(K_KNOWN, emptySet())?.toSet() ?: emptySet()

    fun loadRecents(): List<String> = try {
        val arr = JSONArray(prefs.getString(K_RECENTS, "[]"))
        List(arr.length()) { arr.getString(it) }
    } catch (e: Exception) {
        emptyList()
    }

    fun flag(name: String, def: Boolean) = prefs.getBoolean(name, def)
    fun str(name: String, def: String) = prefs.getString(name, def) ?: def
    fun setStr(name: String, v: String) = prefs.edit().putString(name, v).apply()
    fun num(name: String, def: Float) = prefs.getFloat(name, def)
    fun setNum(name: String, v: Float) = prefs.edit().putFloat(name, v).apply()
    fun setFlag(name: String, v: Boolean) = prefs.edit().putBoolean(name, v).apply()

    fun save(pages: List<List<HomeItem>>, dock: List<HomeItem>, known: Set<String>) {
        val p = JSONArray()
        pages.forEach { p.put(toArray(it)) }
        prefs.edit()
            .putString(K_PAGES, p.toString())
            .putString(K_DOCK, toArray(dock).toString())
            .putStringSet(K_KNOWN, known)
            .apply()
    }

    fun saveRecents(recents: List<String>) {
        prefs.edit().putString(K_RECENTS, JSONArray(recents).toString()).apply()
    }

    fun clearLayout() {
        prefs.edit().remove(K_PAGES).remove(K_DOCK).apply()
    }

    private fun toArray(items: List<HomeItem>): JSONArray {
        val a = JSONArray()
        items.forEach { item ->
            when (item) {
                is AppItem -> a.put(JSONObject().put("t", "a").put("k", item.appKey))
                is FolderItem -> a.put(
                    JSONObject().put("t", "f").put("id", item.id).put("n", item.name).put("apps", JSONArray(item.apps)),
                )
                is WidgetItem -> a.put(JSONObject().put("t", "w").put("id", item.id).put("kind", item.kind.name))
                is Placeholder -> Unit
            }
        }
        return a
    }

    private fun parseList(arr: JSONArray): List<HomeItem> = (0 until arr.length()).mapNotNull { i ->
        val o = arr.optJSONObject(i) ?: return@mapNotNull null
        when (o.optString("t")) {
            "a" -> AppItem(o.getString("k"))
            "f" -> {
                val apps = o.getJSONArray("apps")
                FolderItem(o.getString("id"), o.optString("n", "Pasta"), List(apps.length()) { apps.getString(it) })
            }
            "w" -> runCatching { WidgetItem(o.getString("id"), WidgetKind.valueOf(o.getString("kind"))) }.getOrNull()
            else -> null
        }
    }

    companion object {
        private const val K_PAGES = "pages"
        private const val K_DOCK = "dock"
        private const val K_KNOWN = "known"
        private const val K_RECENTS = "recents"
        const val F_ADD_NEW = "add_new_apps"
        const val F_SEARCH_PILL = "search_pill"
        const val F_LARGE = "large_icons"
        const val S_ICON_STYLE = "icon_style"
        const val N_TINT_HUE = "tint_hue"
        const val F_IOS_LOCK = "ios_lock"
        const val S_PREVIEWS = "previews"
    }
}
