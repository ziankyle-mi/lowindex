package com.lowindex.data

import com.lowindex.parser.WikiArticleCleaner
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.net.ConnectException
import java.net.HttpURLConnection
import java.net.NoRouteToHostException
import java.net.SocketTimeoutException
import java.net.URL
import java.net.URLEncoder
import java.net.UnknownHostException

sealed interface FallbackResult<out T> {
    data class Success<T>(val value: T) : FallbackResult<T>
    data object Offline : FallbackResult<Nothing>
    data object NotFound : FallbackResult<Nothing>
    data class Failure(val reason: String) : FallbackResult<Nothing>
}

/**
 * Optional online Wikipedia fallback client when a query is missing from pack_core.db.
 * Sends the required compliant User-Agent header on every request and fails gracefully
 * in Airplane Mode without crashing or requiring extra permissions.
 */
object WikiFallbackClient {

    const val USER_AGENT = "lowindex/1.0 (contact@lowindex.app)"
    private const val API_BASE = "https://en.wikipedia.org/w/api.php"

    fun searchTitles(query: String, limit: Int = 8): FallbackResult<List<String>> {
        val trimmed = query.trim()
        if (trimmed.isEmpty()) return FallbackResult.Success(emptyList())
        val encoded = URLEncoder.encode(trimmed, "UTF-8")
        val url = "$API_BASE?action=opensearch&search=$encoded&limit=$limit&namespace=0&format=json"
        return when (val res = httpGet(url)) {
            is FallbackResult.Success -> {
                val titles = runCatching {
                    val arr = JSONArray(res.value)
                    val list = arr.optJSONArray(1) ?: return@runCatching emptyList()
                    buildList {
                        for (i in 0 until list.length()) {
                            val t = list.optString(i).trim()
                            if (t.isNotEmpty()) add(t)
                        }
                    }
                }.getOrDefault(emptyList())
                if (titles.isEmpty()) FallbackResult.NotFound else FallbackResult.Success(titles)
            }
            is FallbackResult.Offline -> FallbackResult.Offline
            is FallbackResult.NotFound -> FallbackResult.NotFound
            is FallbackResult.Failure -> res
        }
    }

    fun fetchAndCleanArticle(title: String): FallbackResult<Article> {
        val encoded = URLEncoder.encode(title.trim(), "UTF-8")
        val url = "$API_BASE?action=parse&page=$encoded&prop=text|displaytitle&format=json&formatversion=2&redirects=1&disableeditsection=1&disabletoc=1"
        return when (val res = httpGet(url)) {
            is FallbackResult.Success -> {
                val parsed = runCatching {
                    val root = JSONObject(res.value)
                    if (root.has("error")) return@runCatching null
                    val parse = root.optJSONObject("parse") ?: return@runCatching null
                    val canonical = parse.optString("title", title)
                    val html = parse.optString("text", "")
                    if (html.isBlank()) return@runCatching null
                    WikiArticleCleaner.parseHtmlArticle(canonical, html)
                }.getOrNull()
                if (parsed != null) FallbackResult.Success(parsed) else FallbackResult.NotFound
            }
            is FallbackResult.Offline -> FallbackResult.Offline
            is FallbackResult.NotFound -> FallbackResult.NotFound
            is FallbackResult.Failure -> res
        }
    }

    internal fun classifyException(e: Throwable): FallbackResult<Nothing> = when (e) {
        is UnknownHostException,
        is ConnectException,
        is NoRouteToHostException,
        is SocketTimeoutException,
        -> FallbackResult.Offline
        is IOException -> FallbackResult.Offline
        else -> FallbackResult.Failure(e.message ?: "Unexpected error")
    }

    private fun httpGet(urlString: String): FallbackResult<String> {
        var conn: HttpURLConnection? = null
        return try {
            conn = (URL(urlString).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 7000
                readTimeout = 10000
                setRequestProperty("User-Agent", USER_AGENT)
                setRequestProperty("Accept", "application/json")
            }
            val code = conn.responseCode
            if (code in 200..299) {
                val body = conn.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
                FallbackResult.Success(body)
            } else if (code == 404) {
                FallbackResult.NotFound
            } else {
                FallbackResult.Failure("Wikipedia returned HTTP $code")
            }
        } catch (e: Exception) {
            classifyException(e)
        } finally {
            conn?.disconnect()
        }
    }
}
