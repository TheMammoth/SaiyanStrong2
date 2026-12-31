package com.zudon.app.domain.usecase

import com.zudon.app.domain.model.AppUpdate
import com.zudon.app.domain.util.OwnMessageException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class CheckForUpdateUseCase @Inject constructor() {

    // Returns null = genuinely up to date. Throws on network/API errors so caller can show an error state.
    suspend fun execute(currentVersionName: String): AppUpdate? = withContext(Dispatchers.IO) {
        val url = URL("https://api.github.com/repos/TheMammoth/ZUDON/releases/latest")
        val conn = (url.openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            setRequestProperty("Accept", "application/vnd.github+json")
            setRequestProperty("User-Agent", "ZUDON-Android")
            connectTimeout = 8_000
            readTimeout = 8_000
        }
        val code = conn.responseCode
        if (code != HttpURLConnection.HTTP_OK) {
            val remaining = conn.getHeaderField("x-ratelimit-remaining")
            val retryAfter = conn.getHeaderField("Retry-After")
            conn.disconnect()
            throw updateCheckError(code, remaining, retryAfter)
        }
        val body = conn.inputStream.bufferedReader().use { it.readText() }
        conn.disconnect()

        val json = JSONObject(body)
        val tagName = json.getString("tag_name")
        if (tagName.removePrefix("v") == currentVersionName) return@withContext null

        val assets = json.getJSONArray("assets")
        val downloadUrl = (0 until assets.length())
            .map { assets.getJSONObject(it) }
            .firstOrNull { it.getString("name").endsWith(".apk") }
            ?.getString("browser_download_url")
            ?: throw Exception("No APK found in release $tagName — check GitHub Assets")

        AppUpdate(tagName = tagName, downloadUrl = downloadUrl)
    }
}

internal const val TOO_MANY_CHECKS_TEXT = "Too many checks from this network. Try again in about an hour."

/** GitHub's answer [code] as an error. Its limit counts for the whole network, so only that one gets a text of its own. */
internal fun updateCheckError(code: Int, remaining: String?, retryAfter: String?): Exception {
    val isLimitReached = (code == 403 || code == 429) && (remaining?.trim() == "0" || retryAfter != null)
    return if (isLimitReached) OwnMessageException(TOO_MANY_CHECKS_TEXT) else Exception("GitHub API returned HTTP $code")
}
