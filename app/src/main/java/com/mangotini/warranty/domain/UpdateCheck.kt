package com.mangotini.warranty.domain

import org.json.JSONArray
import org.json.JSONObject

/** Details of the newest published APK from a versioned GitHub release. */
data class UpdateInfo(
    val versionName: String,
    val buildNumber: Int,
    val notes: String,
    val apkUrl: String,
    val releaseUrl: String
) {
    val key: String get() = "$versionName-$buildNumber"
}

/**
 * Pure update logic, adapted from Willow and Second Brain. Reads GitHub release JSON and
 * compares versions. No Android or network code lives here.
 *
 * Each app version has its own release tagged `v<version>`. The release body starts with
 * "Version X · build N"; N is the APK versionCode, which is the app's build number.
 * `android-latest` is only a catch-up page for older installs.
 */
object UpdateCheck {
    const val REPO = "dirtymangotini-byte/warranty-keeper-android"
    const val RELEASES_API_URL = "https://api.github.com/repos/$REPO/releases?per_page=30"

    private val VERSIONED_ASSET = Regex("""^warranty-keeper-.*-debug\.apk$""", RegexOption.IGNORE_CASE)
    private val VERSION_MARKER = Regex(
        """Version\s+(\d+(?:\.\d+)*)\s*[·•|,-]?\s*build\s+(\d+)""",
        RegexOption.IGNORE_CASE
    )

    fun assetNameFor(versionName: String): String =
        "warranty-keeper-${versionName.trim().removePrefix("v")}-debug.apk"

    fun releaseTagFor(versionName: String): String =
        "v${versionName.trim().removePrefix("v")}"

    fun parseReleaseJson(json: String): UpdateInfo? = runCatching {
        parseReleaseObject(JSONObject(json))
    }.getOrNull()

    private fun parseReleaseObject(root: JSONObject): UpdateInfo? {
        val body = root.optString("body")
        val match = VERSION_MARKER.find(body) ?: return null
        val version = match.groupValues[1]
        val build = match.groupValues[2].toIntOrNull() ?: return null
        val assets = root.optJSONArray("assets")
        val candidates = ArrayList<Pair<String, String>>()
        if (assets != null) {
            for (i in 0 until assets.length()) {
                val asset = assets.optJSONObject(i) ?: continue
                val name = asset.optString("name")
                val url = asset.optString("browser_download_url")
                if (name.isNotBlank() && url.isNotBlank()) candidates += name to url
            }
        }
        val expected = assetNameFor(version)
        val url = candidates.firstOrNull { it.first == expected }?.second
            ?: candidates.firstOrNull { VERSIONED_ASSET.matches(it.first) }?.second
            ?: return null
        return UpdateInfo(
            versionName = version,
            buildNumber = build,
            notes = cleanNotes(body),
            apkUrl = url,
            releaseUrl = root.optString("html_url")
        )
    }

    /** Reads the releases list and returns the newest versioned release. */
    fun parseReleasesJson(json: String): UpdateInfo? = runCatching {
        val list = JSONArray(json)
        val parsed = ArrayList<Pair<String, UpdateInfo>>()
        for (i in 0 until list.length()) {
            val obj = list.optJSONObject(i) ?: continue
            val tag = obj.optString("tag_name")
            val info = parseReleaseObject(obj) ?: continue
            parsed += tag to info
        }
        if (parsed.isEmpty()) return null
        val versioned = parsed.filter { (tag, info) ->
            tag.startsWith("v") && compareVersions(info.versionName, tag.removePrefix("v")) == 0
        }
        val pool = versioned.ifEmpty { parsed }
        pool.reduceOrNull { best, next ->
            if (compareReleaseOrder(next.second, best.second) > 0) next else best
        }?.second
    }.getOrNull()

    fun compareReleaseOrder(a: UpdateInfo, b: UpdateInfo): Int {
        val cmp = compareVersions(a.versionName, b.versionName)
        return if (cmp != 0) cmp else a.buildNumber.compareTo(b.buildNumber)
    }

    fun cleanNotes(body: String): String =
        body.lines()
            .filterNot { VERSION_MARKER.containsMatchIn(it) }
            .joinToString("\n")
            .trim()
            .ifBlank { "A new version of Warranty Keeper is ready." }

    fun parseVersion(version: String): List<Int> =
        version.trim().removePrefix("v").split('.').map { it.toIntOrNull() ?: 0 }

    fun compareVersions(remote: String, local: String): Int {
        val a = parseVersion(remote)
        val b = parseVersion(local)
        val size = maxOf(a.size, b.size)
        for (i in 0 until size) {
            val diff = (a.getOrNull(i) ?: 0) - (b.getOrNull(i) ?: 0)
            if (diff != 0) return diff
        }
        return 0
    }

    /**
     * True when the release is newer than the installed app. A newer version wins. For the
     * same version, a higher remote build number (versionCode) is an update.
     */
    fun isNewer(remote: UpdateInfo, localVersion: String, localBuild: Int): Boolean {
        val cmp = compareVersions(remote.versionName, localVersion)
        if (cmp != 0) return cmp > 0
        return remote.buildNumber > localBuild
    }
}
