package com.sahl.calc

import android.app.Activity
import android.content.Intent
import android.net.Uri
import org.json.JSONObject
import java.io.IOException
import java.net.URI

/**
 * Sahl release metadata helpers and zero-permission update launcher.
 * SahlCalc declares ZERO runtime permissions (no INTERNET / REQUEST_INSTALL_PACKAGES),
 * so update checks open the verified GitHub Releases page directly in the browser.
 */
object Updater {
    const val REPO = "AliSherif1309/SahlCalc"
    const val WEB_LATEST_URL = "https://github.com/$REPO/releases/latest"
    const val INTERVAL = 24L * 60 * 60 * 1000

    data class Release(val tag: String, val apk: String, val page: String, val notes: String)

    fun compareVersions(left: String, right: String): Int? {
        fun parse(s: String): List<Int>? {
            if (!s.matches(Regex("[vV]?[0-9]+(?:\\.[0-9]+)*"))) return null
            return s.removePrefix("v").removePrefix("V").split('.').map { it.toIntOrNull() ?: return null }
        }
        val a = parse(left) ?: return null
        val b = parse(right) ?: return null
        for (i in 0 until maxOf(a.size, b.size)) {
            val c = (a.getOrElse(i) { 0 }).compareTo(b.getOrElse(i) { 0 })
            if (c != 0) return c
        }
        return 0
    }

    fun validAsset(value: String): Boolean = try {
        val u = URI(value)
        u.scheme == "https" && u.host == "github.com" && u.port == -1 && u.userInfo == null &&
            u.query == null && u.fragment == null && u.rawPath.startsWith("/$REPO/releases/download/") &&
            !u.rawPath.contains('%') && !u.rawPath.contains('\\') && u.rawPath.split('/').none { it == "." || it == ".." }
    } catch (_: Exception) {
        false
    }

    fun parseRelease(json: String): Release {
        val o = JSONObject(json)
        val tag = o.getString("tag_name")
        require(compareVersions(tag, tag) != null && !o.optBoolean("draft") && !o.optBoolean("prerelease"))
        val assets = o.getJSONArray("assets")
        val expected = "SahlCalc-v${tag.removePrefix("v").removePrefix("V")}.apk"
        val apk = (0 until assets.length()).map { assets.getJSONObject(it) }.firstOrNull {
            it.optString("name") == expected &&
                it.optString("state", "uploaded") == "uploaded" &&
                validAsset(it.optString("browser_download_url"))
        }?.getString("browser_download_url") ?: throw IOException("No signed release asset")
        require(URI(apk).rawPath == "/$REPO/releases/download/$tag/$expected")
        val notes = o.optString("body").lineSequence()
            .firstOrNull { it.isNotBlank() && !it.trim().startsWith("#") }
            ?.trim()?.take(400).orEmpty()
        return Release(tag, apk, "https://github.com/$REPO/releases/tag/$tag", notes)
    }

    fun parseTagFromReleaseUrl(url: String): String? {
        val marker = "/releases/tag/"
        val idx = url.indexOf(marker)
        if (idx < 0) return null
        val raw = url.substring(idx + marker.length)
            .substringBefore('?')
            .substringBefore('#')
            .substringBefore('/')
            .trim()
        return raw.takeIf { it.isNotEmpty() && compareVersions(it, it) != null }
    }

    fun buildReleaseFromTag(tag: String): Release {
        require(compareVersions(tag, tag) != null)
        val normalized = tag.removePrefix("v").removePrefix("V")
        val expected = "SahlCalc-v$normalized.apk"
        val apk = "https://github.com/$REPO/releases/download/$tag/$expected"
        require(validAsset(apk))
        return Release(tag, apk, "https://github.com/$REPO/releases/tag/$tag", "")
    }

    fun due(now: Long, last: Long): Boolean = last <= 0 || now < last || now - last >= INTERVAL

    fun openReleasesPage(activity: Activity): Boolean = runCatching {
        activity.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(WEB_LATEST_URL)))
    }.isSuccess
}
