package com.farazjz.labassist.data

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.SocketTimeoutException
import java.net.UnknownHostException

/**
 * The shared Open-Protocol library on GitHub. Every .json file at the root of
 * github.com/Farazjz/Open-Protocol is one ready-made protocol; the app lists
 * them (LibraryScreen) and copies a chosen one into the user's own library.
 *
 * Uses only HttpURLConnection and org.json — no extra dependencies — and every
 * network call runs off the main thread on Dispatchers.IO.
 */
object ProtocolLibrary {

    const val REPO_OWNER = "Farazjz"
    const val REPO_NAME = "Open-Protocol"
    const val REPO_URL = "https://github.com/$REPO_OWNER/$REPO_NAME"

    /** GitHub contents API listing of the repository root (default branch). */
    private const val LIST_URL =
        "https://api.github.com/repos/$REPO_OWNER/$REPO_NAME/contents/"

    /** One protocol offered by the library. */
    data class Entry(val fileName: String, val protocol: Protocol)

    sealed class Result {
        /** Library loaded. [skipped] counts files that could not be read. */
        data class Ok(val entries: List<Entry>, val skipped: Int) : Result()
        data class Empty(val message: String) : Result()
        data class Error(val message: String) : Result()
    }

    /**
     * Lists and downloads every .json protocol in the repository. The listing
     * goes through the GitHub contents API (60 requests/hour per IP is far
     * more than this screen needs); file bodies come from the raw download
     * URLs, which are not API rate limited.
     */
    suspend fun fetch(): Result = withContext(Dispatchers.IO) {
        try {
            val (code, body) = httpGet(LIST_URL)
            when {
                code == 404 -> Result.Empty(
                    "The Open-Protocol repository is empty or not reachable yet. " +
                        "Protocol files will appear here as soon as they are published."
                )
                code == 403 -> Result.Error(
                    "GitHub's anonymous request limit for this network was reached. " +
                        "Please try again in about an hour."
                )
                code !in 200..299 -> Result.Error(
                    "GitHub answered with HTTP $code. Please try again later."
                )
                else -> readProtocols(body)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.Error(friendlyMessage(e))
        }
    }

    /** Parses the directory listing and downloads each .json protocol file. */
    private fun readProtocols(listingBody: String): Result {
        val files = try {
            val arr = JSONArray(listingBody)
            (0 until arr.length()).mapNotNull { i ->
                val o = arr.getJSONObject(i)
                val name = o.optString("name", "")
                val downloadUrl = o.optString("download_url", "")
                if (o.optString("type", "") == "file" &&
                    name.endsWith(".json", ignoreCase = true) &&
                    downloadUrl.isNotEmpty()
                ) name to downloadUrl else null
            }
        } catch (_: Exception) {
            null
        } ?: return Result.Error("Could not read the library listing from GitHub.")

        if (files.isEmpty()) {
            return Result.Empty(
                "No protocols are published in the library yet. " +
                    "Check back soon or add one to the repository."
            )
        }

        val entries = mutableListOf<Entry>()
        var skipped = 0
        for ((name, url) in files) {
            try {
                val (code, text) = httpGet(url)
                val parsed = if (code in 200..299) parseProtocols(text) else emptyList()
                if (parsed.isEmpty()) skipped++ else parsed.forEach { entries.add(Entry(name, it)) }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                skipped++
            }
        }

        entries.sortBy { it.protocol.name.lowercase() }
        return when {
            entries.isNotEmpty() -> Result.Ok(entries, skipped)
            skipped > 0 -> Result.Error(
                "Found $skipped library file(s), but none of them could be read as a protocol. " +
                    "They may be malformed JSON."
            )
            else -> Result.Empty("No protocols are published in the library yet.")
        }
    }

    /**
     * Accepts the formats a library file can have: a single protocol object
     * (the normal case), a {"protocols": [...]} wrapper, or a bare JSON array.
     */
    private fun parseProtocols(text: String): List<Protocol> {
        parseObject(text)?.let { root ->
            return when {
                root.optJSONArray("steps") != null -> listOfNotNull(safeProtocol(root))
                root.optJSONArray("protocols") != null -> {
                    val a = root.getJSONArray("protocols")
                    (0 until a.length()).mapNotNull { safeProtocol(a.optJSONObject(it)) }
                }
                else -> emptyList()
            }
        }
        return try {
            val arr = JSONArray(text)
            (0 until arr.length()).mapNotNull { safeProtocol(arr.optJSONObject(it)) }
        } catch (_: Exception) {
            emptyList()
        }
    }

    private fun parseObject(text: String): JSONObject? = try {
        JSONObject(text)
    } catch (_: Exception) {
        null
    }

    /** A library protocol must have a usable name and at least one step. */
    private fun safeProtocol(o: JSONObject?): Protocol? {
        if (o == null) return null
        val p = try {
            JsonCodec.protocolFrom(o)
        } catch (_: Exception) {
            null
        } ?: return null
        return if (p.name.isBlank() || p.steps.isEmpty()) null else p
    }

    private fun httpGet(url: String): Pair<Int, String> {
        val conn = java.net.URI(url).toURL().openConnection() as HttpURLConnection
        try {
            conn.requestMethod = "GET"
            conn.connectTimeout = 10_000
            conn.readTimeout = 20_000
            conn.instanceFollowRedirects = true
            // GitHub rejects API calls without a User-Agent.
            conn.setRequestProperty("User-Agent", "LabAssist-Android")
            conn.setRequestProperty("Accept", "application/vnd.github+json")
            val stream = if (conn.responseCode in 200..299) conn.inputStream else conn.errorStream
            val text = stream?.use { it.readBytes().decodeToString() }.orEmpty()
            return conn.responseCode to text
        } finally {
            conn.disconnect()
        }
    }

    private fun friendlyMessage(e: Exception): String = when (e) {
        is UnknownHostException ->
            "No internet connection. Check Wi-Fi or mobile data and try again."
        is SocketTimeoutException ->
            "GitHub took too long to answer. Check the connection and try again."
        is java.io.IOException ->
            "Could not reach GitHub. Check the connection and try again."
        else ->
            "Something went wrong while loading the library (" + e.javaClass.simpleName + ")."
    }
}
