package io.nekohasekai.sagernet.antivirus

import android.content.Context
import io.nekohasekai.sagernet.R
import io.nekohasekai.sagernet.database.DataStore
import io.nekohasekai.sagernet.ktx.Logs
import io.nekohasekai.sagernet.ktx.fetchText
import io.nekohasekai.sagernet.outbound.config.GeneratorSettings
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

    data class PerApp(
        val enabled: Boolean,
        val bypass: Boolean,
        val packages: List<String>,
    )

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
     * The per-app settings the VPN applies, without changing DataStore. The installed packages of the list are
     * excluded from the VPN: with Apps VPN mode off it is turned on in exclusion mode, and in include mode they are
     * kept out of the selected packages.
     */
    fun effectivePerApp(context: Context): PerApp {
        val stored = GeneratorSettings.splitLines(DataStore.individual)
        val base = if (DataStore.proxyApps) {
            PerApp(true, DataStore.bypass, stored)
        } else {
            PerApp(false, DataStore.bypass, emptyList())
        }
        val banned = try {
            load(context).packages
        } catch (e: Exception) {
            Logs.w(e)
            return base
        }
        if (banned.isEmpty()) return base
        if (DataStore.proxyApps && !DataStore.bypass) {
            return PerApp(true, false, stored.filter { it !in banned })
        }
        val installed = try {
            context.packageManager.getInstalledApplications(0).mapTo(HashSet()) { it.packageName }
        } catch (e: Exception) {
            Logs.w(e)
            return base
        }
        val installedBanned = banned.filter { it in installed }
        if (!DataStore.proxyApps) {
            if (installedBanned.isEmpty()) return PerApp(false, DataStore.bypass, emptyList())
            return PerApp(true, true, (stored + installedBanned).distinct())
        }
        return PerApp(true, true, (stored + installedBanned).distinct())
    }
}
