package io.nekohasekai.sagernet.ui.antivirus

import android.content.Context
import io.nekohasekai.sagernet.R
import io.nekohasekai.sagernet.database.DataStore
import io.nekohasekai.sagernet.ktx.fetchText
import io.nekohasekai.sagernet.ktx.needReload
import org.json.JSONException
import org.json.JSONObject
import java.io.File
import java.io.IOException

object AntivirusStore {

    const val ASSET_NAME = "blacklist_apps.json"
    const val REMOTE_URL = "https://raw.githubusercontent.com/DrakoVPN/ThroneForAndroid/dev/app/src/main/assets/blacklist_apps.json"

    private const val CACHE_NAME = "blacklist_apps.json"
    private const val MAX_CACHE_BYTES = 2 * 1024 * 1024
    private val PACKAGE_NAME = Regex("^[A-Za-z][A-Za-z0-9_]*(\\.[A-Za-z0-9_]+)+$")

    enum class Category(val key: String) {
        MAX("max"),
        RED("red"),
        YELLOW("yellow"),
        GREEN("green"),
    }

    data class Entry(val packageName: String, val category: Category)

    data class Catalog(
        val entries: List<Entry>,
        val updated: String,
        val version: Int,
    ) {
        val packages: Set<String> get() = entries.mapTo(LinkedHashSet()) { it.packageName }
    }

    private fun cacheFile(context: Context) = File(context.filesDir, CACHE_NAME)

    fun load(context: Context): Catalog {
        val cache = cacheFile(context)
        if (cache.isFile) {
            runCatching { parse(cache.readText()) }
                .getOrNull()
                ?.takeIf { it.entries.isNotEmpty() }
                ?.let { return it }
        }
        val text = context.assets.open(ASSET_NAME).bufferedReader().use { it.readText() }
        return parse(text)
    }

    fun refresh(context: Context): Catalog {
        val text = fetchText(REMOTE_URL)
        if (text.toByteArray().size > MAX_CACHE_BYTES) {
            throw IOException(context.getString(R.string.subs_response_too_large, MAX_CACHE_BYTES / (1024 * 1024)))
        }
        val catalog = parse(text)
        if (catalog.entries.isEmpty()) throw IOException(context.getString(R.string.antivirus_refresh_empty))
        val cache = cacheFile(context)
        val tmp = File(context.filesDir, "$CACHE_NAME.tmp")
        tmp.writeText(text)
        if (!tmp.renameTo(cache)) {
            cache.writeText(text)
            tmp.delete()
        }
        return catalog
    }

    fun parse(text: String): Catalog {
        val root = JSONObject(text)
        val version = root.optInt("version", 1)
        val updated = root.optString("updated", "").trim()
        val entries = ArrayList<Entry>()
        val seen = HashSet<String>()

        fun add(packageName: String, category: Category) {
            val name = packageName.trim()
            if (name == "android" || !PACKAGE_NAME.matches(name)) return
            if (seen.add(name)) entries.add(Entry(name, category))
        }

        val developers = root.optJSONArray("developers")
        if (developers != null) {
            for (i in 0 until developers.length()) {
                val developer = developers.optJSONObject(i) ?: continue
                val category = Category.values().firstOrNull { it.key == developer.optString("category") } ?: continue
                val apps = developer.optJSONArray("apps") ?: continue
                for (j in 0 until apps.length()) {
                    val app = apps.optJSONObject(j)
                    add(if (app != null) app.optString("package") else apps.optString(j), category)
                }
            }
        } else {
            val categories = root.optJSONObject("categories") ?: throw JSONException("Missing developers or categories")
            for (category in Category.values()) {
                val array = categories.optJSONArray(category.key) ?: continue
                for (i in 0 until array.length()) add(array.optString(i), category)
            }
        }
        return Catalog(entries, updated, version)
    }

    /**
     * The list's packages are always excluded from the VPN. With Apps VPN mode off, it is turned on in exclusion
     * mode; in include mode they are simply kept out of the selected list.
     */
    fun syncExclusions(catalog: Catalog): Boolean {
        val banned = catalog.packages
        if (banned.isEmpty()) return false
        val stored = DataStore.individual.lines().map { it.trim() }.filter { it.isNotEmpty() }.distinct()
        val wasProxyApps = DataStore.proxyApps
        val wasBypass = DataStore.bypass
        var proxyApps = wasProxyApps
        var bypass = wasBypass
        val list: List<String>
        if (!proxyApps) {
            proxyApps = true
            bypass = true
            list = (stored + banned).distinct()
        } else if (bypass) {
            list = (stored + banned).distinct()
        } else {
            list = stored.filter { it !in banned }
        }
        val listChanged = list != stored
        if (proxyApps != wasProxyApps) DataStore.proxyApps = proxyApps
        if (bypass != wasBypass) DataStore.bypass = bypass
        if (listChanged) DataStore.individual = list.joinToString("\n")
        val changed = proxyApps != wasProxyApps || bypass != wasBypass || listChanged
        if (changed) needReload()
        return changed
    }
}
