package com.airbridge.local.update

import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import com.airbridge.local.R
import com.airbridge.local.model.AppUpdateInfo
import com.airbridge.local.model.UpdateCheckResult
import com.airbridge.local.network.NetworkUtils
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

/**
 * Checks the GitHub releases of this repository with the platform's own
 * HttpURLConnection: no new dependency. The automatic check only runs with a
 * validated internet connection and at most once a day; the manual one always
 * asks and reports its outcome.
 */
object UpdateChecker {
    private const val API_URL = "https://api.github.com/repos/jackyjeky/airbridge-android/releases/latest"
    private const val PREFS = "airbridge_prefs"
    private const val LAST_CHECK = "last_update_check_ms"
    private const val DISMISSED = "dismissed_update_tag"
    private const val DAY_MS = 24L * 60L * 60L * 1000L

    fun installedVersion(context: Context): String {
        val pm = context.packageManager
        val info = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            pm.getPackageInfo(context.packageName, PackageManager.PackageInfoFlags.of(0L))
        } else {
            @Suppress("DEPRECATION")
            pm.getPackageInfo(context.packageName, 0)
        }
        return info.versionName ?: "0.0.0"
    }

    fun dismissedTag(context: Context): String? =
        prefs(context).getString(DISMISSED, null)

    fun dismiss(context: Context, tag: String) {
        prefs(context).edit().putString(DISMISSED, tag).apply()
    }

    private fun prefs(context: Context) =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    /**
     * `manual = false` is the silent check: it does nothing offline, and only
     * once per day. `manual = true` always asks and says what happened.
     */
    suspend fun check(context: Context, manual: Boolean): UpdateCheckResult = withContext(Dispatchers.IO) {
        val prefs = prefs(context)
        if (!manual) {
            if (!NetworkUtils.hasValidatedInternet(context)) return@withContext UpdateCheckResult.Idle
            val last = prefs.getLong(LAST_CHECK, 0L)
            if (System.currentTimeMillis() - last < DAY_MS) return@withContext UpdateCheckResult.Idle
        }
        if (!NetworkUtils.hasValidatedInternet(context)) {
            return@withContext UpdateCheckResult.Error(context.getString(R.string.update_no_internet))
        }
        runCatching { fetchLatest() }.fold(
            onSuccess = { info ->
                prefs.edit().putLong(LAST_CHECK, System.currentTimeMillis()).apply()
                when {
                    info == null -> UpdateCheckResult.Error(context.getString(R.string.update_release_unreadable))
                    isNewer(info.latestVersion, installedVersion(context)) ->
                        UpdateCheckResult.UpdateAvailable(info)
                    else -> UpdateCheckResult.UpToDate
                }
            },
            onFailure = { error ->
                UpdateCheckResult.Error(error.message ?: context.getString(R.string.update_check_failed))
            }
        )
    }

    private fun fetchLatest(): AppUpdateInfo? {
        val connection = URL(API_URL).openConnection() as HttpURLConnection
        try {
            connection.connectTimeout = 5000
            connection.readTimeout = 5000
            // GitHub's REST API refuses requests without a User-Agent.
            connection.setRequestProperty("Accept", "application/vnd.github+json")
            connection.setRequestProperty("User-Agent", "AirBridge-Android")
            if (connection.responseCode !in 200..299) return null
            val body = connection.inputStream.bufferedReader().use { it.readText() }
            val json = JSONObject(body)
            val tag = json.optString("tag_name").ifBlank { return null }
            val page = json.optString("html_url")
            val changelog = json.optString("body")
                .lineSequence()
                .take(6)
                .joinToString("\n")
                .take(500)
            var apk: String? = null
            val assets = json.optJSONArray("assets")
            if (assets != null) {
                for (index in 0 until assets.length()) {
                    val url = assets.optJSONObject(index)?.optString("browser_download_url") ?: continue
                    if (url.endsWith(".apk", ignoreCase = true)) {
                        apk = url
                        break
                    }
                }
            }
            return AppUpdateInfo(
                latestVersion = tag.removePrefix("v").removePrefix("V"),
                downloadUrl = apk ?: page,
                releasePageUrl = page,
                changelog = changelog
            )
        } finally {
            connection.disconnect()
        }
    }

    /** Numeric SemVer comparison; a leading v and a pre-release suffix are ignored. */
    fun isNewer(latest: String, installed: String): Boolean {
        val a = numbers(latest) ?: return false
        val b = numbers(installed) ?: return false
        for (index in 0 until maxOf(a.size, b.size)) {
            val x = a.getOrElse(index) { 0 }
            val y = b.getOrElse(index) { 0 }
            if (x != y) return x > y
        }
        return false
    }

    private fun numbers(version: String): List<Int>? {
        val core = version.trim()
            .removePrefix("v")
            .removePrefix("V")
            .substringBefore('-')
            .substringBefore('+')
        val parts = core.split('.').mapNotNull { it.toIntOrNull() }
        return parts.ifEmpty { null }
    }
}
