package com.example.ntm.data

import android.content.Context
import android.util.Log
import com.example.ntm.data.genius.GeniusSearchResponse
import io.ktor.client.*
import io.ktor.client.call.*
import io.ktor.client.engine.cio.*
import io.ktor.client.plugins.contentnegotiation.*
import io.ktor.client.request.*
import io.ktor.client.statement.*
import io.ktor.http.*
import io.ktor.serialization.gson.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.jsoup.Jsoup
import org.jsoup.nodes.Document
import org.jsoup.nodes.TextNode

// Модель для lyrics.ovh
data class OvhLyricsResponse(val lyrics: String? = null)

// Модели для LRCLIB
data class LrclibResponse(
    val id: Long? = null,
    val plainLyrics: String? = null,
    val syncedLyrics: String? = null
)

class LyricsRepository(
    private val context: Context,
    private val geniusToken: String
) {
    private val client = HttpClient(CIO) {
        install(ContentNegotiation) {
            gson {
                setPrettyPrinting()
                setLenient()
            }
        }
    }

    suspend fun fetchLyrics(artist: String, title: String): String? = withContext(Dispatchers.IO) {
        val cleanArtist = cleanQuery(artist)
        val cleanTitle = cleanQuery(title)

        // 1. Пробуем загрузить через Genius (API + Web Scrape / Embed)
        Log.d("GeniusDebug", "Запрос к Genius для: '$cleanArtist' - '$cleanTitle'")
        val geniusLyrics = tryFetchFromGenius(cleanArtist, cleanTitle)
            ?: if (cleanArtist != artist || cleanTitle != title) tryFetchFromGenius(artist, title) else null

        if (!geniusLyrics.isNullOrBlank()) {
            Log.d("GeniusDebug", "Текст найден через Genius!")
            return@withContext geniusLyrics
        }

        // 2. Если Genius не дал результатов или был заблокирован — идем в LRCLIB
        Log.d("GeniusDebug", "Genius не вернул текст. Пробуем LRCLIB...")
        val lrclibLyrics = tryFetchFromLrclib(cleanArtist, cleanTitle)
            ?: if (cleanArtist != artist || cleanTitle != title) tryFetchFromLrclib(artist, title) else null

        if (!lrclibLyrics.isNullOrBlank()) {
            Log.d("GeniusDebug", "Текст найден через LRCLIB!")
            return@withContext lrclibLyrics
        }

        // 3. Если LRCLIB не помог — идем в lyrics.ovh
        Log.d("GeniusDebug", "LRCLIB не сработал. Пробуем lyrics.ovh...")
        val ovhLyrics = tryFetchFromOvh(cleanArtist, cleanTitle)
            ?: if (cleanArtist != artist || cleanTitle != title) tryFetchFromOvh(artist, title) else null

        if (!ovhLyrics.isNullOrBlank()) {
            Log.d("GeniusDebug", "Текст найден через lyrics.ovh!")
            return@withContext ovhLyrics
        }

        Log.w("GeniusDebug", "Текст песни не найден ни в одном источнике.")
        return@withContext null
    }

    private suspend fun tryFetchFromGenius(artist: String, title: String): String? {
        return try {
            val query = if (artist.isBlank()) title else "$artist $title"
            val response: GeniusSearchResponse = client.get("https://api.genius.com/search") {
                header("Authorization", "Bearer $geniusToken")
                parameter("q", query)
            }.body()

            val hit = response.response.hits.firstOrNull()?.result ?: return null
            val songUrl = hit.url
            val songId = hit.id

            Log.d("GeniusDebug", "Найдена песня на Genius: $songUrl (ID: $songId)")

            // Способ 1: Embed JS (часто обходит Cloudflare 403)
            val embedLyrics = tryFetchFromGeniusEmbed(songId)
            if (!embedLyrics.isNullOrBlank()) {
                return embedLyrics
            }

            // Способ 2: Загрузка HTML страницы через Ktor с браузерными заголовками
            val pageLyrics = tryFetchGeniusPageHtml(songUrl)
            if (!pageLyrics.isNullOrBlank()) {
                return pageLyrics
            }

            null
        } catch (e: Exception) {
            Log.e("GeniusDebug", "Ошибка Genius API / scraping: ${e.message}")
            null
        }
    }

    private suspend fun tryFetchFromGeniusEmbed(songId: Long): String? {
        return try {
            val embedUrl = "https://genius.com/songs/$songId/embed.js"
            val responseText: String = client.get(embedUrl) {
                header("User-Agent", BROWSER_USER_AGENT)
                header("Accept", "*/*")
            }.bodyAsText()

            if (responseText.isBlank()) return null

            // Парсим HTML из JS ответа Genius embed
            val doc = Jsoup.parse(responseText)
            extractLyricsFromDoc(doc)
        } catch (e: Exception) {
            Log.d("GeniusDebug", "Genius embed.js не сработал: ${e.message}")
            null
        }
    }

    private suspend fun tryFetchGeniusPageHtml(songUrl: String): String? {
        return try {
            val html: String = client.get(songUrl) {
                header("User-Agent", BROWSER_USER_AGENT)
                header("Accept", "text/html,application/xhtml+xml,application/xml;q=0.9,image/avif,image/webp,*/*;q=0.8")
                header("Accept-Language", "en-US,en;q=0.9,ru;q=0.8")
                header("Sec-Fetch-Dest", "document")
                header("Sec-Fetch-Mode", "navigate")
                header("Sec-Fetch-Site", "none")
                header("Sec-Fetch-User", "?1")
                header("Upgrade-Insecure-Requests", "1")
            }.bodyAsText()

            val doc = Jsoup.parse(html)
            extractLyricsFromDoc(doc)
        } catch (e: Exception) {
            Log.d("GeniusDebug", "Genius page HTML fetch не сработал: ${e.message}")
            null
        }
    }

    private fun extractLyricsFromDoc(doc: Document): String? {
        // Контейнеры Genius с текстом песни (современные и старые версии)
        val lyricNodes = doc.select(
            "div[data-lyrics-container=true], div[class^=Lyrics__Container], div.lyrics, div.rg_embed_body"
        )
        if (lyricNodes.isEmpty()) return null

        val sb = StringBuilder()
        for (node in lyricNodes) {
            // Заменяем тэги перевода строки на нормальные \n до получения текста
            node.select("br").forEach { it.replaceWith(TextNode("\n")) }
            node.select("p").forEach { it.prepend("\n") }
            val cleanText = node.text()
                .lines()
                .joinToString("\n") { it.trim() }
            if (cleanText.isNotBlank()) {
                sb.append(cleanText).append("\n\n")
            }
        }

        val result = sb.toString().trim()
        return if (result.isNotBlank()) result else null
    }

    private suspend fun tryFetchFromLrclib(artist: String, title: String): String? {
        return try {
            val response: LrclibResponse = client.get("https://lrclib.net/api/get") {
                parameter("artist_name", artist)
                parameter("track_name", title)
            }.body()

            formatLrclibResponse(response) ?: run {
                val searchList: List<LrclibResponse> = client.get("https://lrclib.net/api/search") {
                    parameter("q", if (artist.isBlank()) title else "$artist $title")
                }.body()
                searchList.firstNotNullOfOrNull { formatLrclibResponse(it) }
            }
        } catch (e: Exception) {
            Log.d("GeniusDebug", "Ошибка LRCLIB: ${e.message}")
            null
        }
    }

    private fun formatLrclibResponse(response: LrclibResponse): String? {
        if (!response.plainLyrics.isNullOrBlank()) {
            return response.plainLyrics.trim()
        }
        if (!response.syncedLyrics.isNullOrBlank()) {
            return response.syncedLyrics
                .replace("\\[\\d{2}:\\d{2}\\.\\d{2,3}\\]".toRegex(), "")
                .trim()
        }
        return null
    }

    private suspend fun tryFetchFromOvh(artist: String, title: String): String? {
        return try {
            val response: OvhLyricsResponse = client.get("https://api.lyrics.ovh/v1") {
                url {
                    appendPathSegments(artist, title)
                }
            }.body()
            response.lyrics?.trim()?.ifBlank { null }
        } catch (e: Exception) {
            Log.d("GeniusDebug", "Ошибка lyrics.ovh: ${e.message}")
            null
        }
    }

    private fun cleanQuery(input: String): String {
        return input
            .replace("\\(feat\\..*?\\)".toRegex(RegexOption.IGNORE_CASE), "")
            .replace("\\[.*?\\]".toRegex(), "")
            .replace("\\(.*?\\)".toRegex(), "")
            .replace("^\\d+[.\\s-]+".toRegex(), "")
            .trim()
    }

    fun close() {
        client.close()
    }

    companion object {
        private const val BROWSER_USER_AGENT =
            "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/124.0.0.0 Safari/537.36"
    }
}
