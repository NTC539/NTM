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
import io.ktor.serialization.gson.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.jsoup.Jsoup
import org.jsoup.nodes.Document
import org.jsoup.nodes.TextNode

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

        // Загрузка строго через Genius (API + Web Scrape / Embed)
        Log.d("GeniusDebug", "Запрос к Genius для: '$cleanArtist' - '$cleanTitle'")
        val geniusLyrics = tryFetchFromGenius(cleanArtist, cleanTitle)
            ?: if (cleanArtist != artist || cleanTitle != title) tryFetchFromGenius(artist, title) else null

        if (!geniusLyrics.isNullOrBlank()) {
            Log.d("GeniusDebug", "Текст найден через Genius!")
            return@withContext geniusLyrics
        }

        Log.w("GeniusDebug", "Текст песни не найден на Genius.")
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

            // Способ 1: Embed JS (обходит Cloudflare 403)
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

            // Декодируем экранные символы JS/JSON ответа Genius embed
            val cleanHtml = responseText
                .replace("\\\"", "\"")
                .replace("\\n", "\n")
                .replace("\\/", "/")
                .replace("\\\\", "\\")

            val doc = Jsoup.parse(cleanHtml)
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
        // Удаляем технические элементы (скрипты, сайдбары, футеры, служебную шапку)
        doc.select(
            "script, style, header, footer, .rg_embed_header, .rg_embed_footer, " +
                    "[class*=LyricsHeader], [class*=Sidebar], [class*=Footer], [class*=Share], [class*=Metadata]"
        ).remove()

        // Извлекаем только внутренние узлы текста (div[data-lyrics-container=true]), избегая внешних оберток с метаданными
        val primaryNodes = doc.select("div[data-lyrics-container=true]")
        val lyricNodes = if (primaryNodes.isNotEmpty()) {
            primaryNodes
        } else {
            doc.select("div.rg_embed_body, div.lyrics")
        }

        if (lyricNodes.isEmpty()) return null

        val sb = StringBuilder()
        for (node in lyricNodes) {
            // Подставляем токен ___BR___ вместо <br> и <p>, чтобы Jsoup.text() не схлопывал переносы в пробелы
            node.select("br").forEach { it.replaceWith(TextNode(" ___BR___ ")) }
            node.select("p").forEach { it.prepend(" ___BR___ ") }

            val rawText = node.text()
            val textWithNewlines = rawText.replace("___BR___", "\n")

            val cleanLines = textWithNewlines
                .lines()
                .map { sanitizeLine(it) }
                .filter { line -> isLyricLineValid(line) }

            val cleanText = cleanLines.joinToString("\n")
            if (cleanText.isNotBlank()) {
                sb.append(cleanText).append("\n\n")
            }
        }

        return cleanLyricsText(sb.toString())
    }

    private fun cleanLyricsText(text: String): String? {
        val cleanLines = text
            .replace("\r\n", "\n")
            .replace("\r", "\n")
            .lines()
            .map { sanitizeLine(it) }
            .filter { isLyricLineValid(it) }

        val result = cleanLines
            .joinToString("\n")
            .replace("\n{3,}".toRegex(), "\n\n")
            .trim()

        return if (result.isNotBlank()) result else null
    }

    private fun sanitizeLine(line: String): String {
        var clean = line.trim()
        if (clean.matches("^\\d+\\s*contributors?.*".toRegex(RegexOption.IGNORE_CASE))) {
            clean = clean.replace("^\\d+\\s*contributors?\\s*(lyrics|translations)?".toRegex(RegexOption.IGNORE_CASE), "").trim()
        }
        if (clean.matches("^\\d+\\s*участник.*".toRegex(RegexOption.IGNORE_CASE))) {
            clean = clean.replace("^\\d+\\s*участник(ов|а|и)?\\s*(lyrics|перевод)?".toRegex(RegexOption.IGNORE_CASE), "").trim()
        }
        return clean
    }

    private fun isLyricLineValid(line: String): Boolean {
        if (line.isBlank()) return true // Сохраняем пустые строки между куплетами

        // Заголовки разделов в квадратных скобках ([Куплет 1], [Verse 1], [Chorus] и т.д.) всегда действительны
        if (line.startsWith("[") && line.contains("]")) return true

        val lower = line.lowercase().trim()
        if (lower.matches("^\\d+\\s*contributors?$".toRegex())) return false
        if (lower.matches("^\\d+\\s*участник.*$".toRegex())) return false
        if (lower.startsWith("translations") || lower.startsWith("перевод")) return false
        if (lower == "embed" || lower == "copy url" || lower == "share") return false
        if (lower.contains("you might also like")) return false
        if (lower.contains("how to format lyrics")) return false
        if (lower.endsWith("lyrics") && line.length < 50) return false

        return true
    }

    private fun cleanQuery(input: String): String {
        return input
            .replace("\\(feat\\..*.*?\\)".toRegex(RegexOption.IGNORE_CASE), "")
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
