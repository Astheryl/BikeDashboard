package com.astheral.bikedashboard.data

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import com.astheral.bikedashboard.calc.LatestRelease
import com.astheral.bikedashboard.calc.parseLatestRelease
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.net.HttpURLConnection
import java.net.URL

/** Where the app's releases live. */
const val RELEASES_PAGE = "https://github.com/Astheryl/BikeDashboard/releases/latest"
private const val LATEST_RELEASE_API = "https://api.github.com/repos/Astheryl/BikeDashboard/releases/latest"

/** Thrown instead of connecting when internet access is switched off under Privacy. */
class InternetOffException : IllegalStateException("Internet access is off in Settings > Privacy")

/**
 * Asks GitHub for the newest release. Only runs when you tap "Check for Updates", and only if
 * internet access is on under Privacy; nothing about you or your data is sent, just a plain
 * request for the release info. Throws if it's off, there's no connection or GitHub doesn't
 * answer properly.
 */
suspend fun fetchLatestRelease(context: Context): LatestRelease = withContext(Dispatchers.IO) {
    if (!Settings.get(context).internetAllowed.value) throw InternetOffException()
    val connection = URL(LATEST_RELEASE_API).openConnection() as HttpURLConnection
    try {
        connection.connectTimeout = 10_000
        connection.readTimeout = 10_000
        connection.setRequestProperty("Accept", "application/vnd.github+json")
        connection.setRequestProperty("User-Agent", "BikeDashboard-Android")
        val code = connection.responseCode
        if (code != HttpURLConnection.HTTP_OK) throw IllegalStateException("GitHub answered $code")
        val body = connection.inputStream.bufferedReader().use { it.readText() }
        parseLatestRelease(body) ?: throw IllegalStateException("Couldn't read GitHub's answer")
    } finally {
        connection.disconnect()
    }
}

/** True when the app was installed by the Google Play Store, which then handles its updates. */
fun installedFromPlay(context: Context): Boolean {
    val installer = runCatching {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            context.packageManager.getInstallSourceInfo(context.packageName).installingPackageName
        } else {
            @Suppress("DEPRECATION")
            context.packageManager.getInstallerPackageName(context.packageName)
        }
    }.getOrNull()
    return installer == "com.android.vending"
}

/** Opens the app's Play Store page, in the Play Store app if there is one. */
fun openPlayStorePage(context: Context) {
    val pkg = context.packageName
    if (!openUrl(context, "market://details?id=$pkg")) openUrl(context, "https://play.google.com/store/apps/details?id=$pkg")
}

/** Opens a link in whatever app handles it (usually the browser). False if nothing can. */
fun openUrl(context: Context, url: String): Boolean = try {
    context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    true
} catch (e: ActivityNotFoundException) {
    false
}
