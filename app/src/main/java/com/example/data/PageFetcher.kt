package com.example.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.IOException
import java.net.URI
import java.util.concurrent.TimeUnit

enum class HttpFetchProfile {
    MOBILE_CHROME,
    DESKTOP_CHROME,
    MINIMAL_NOCACHE,
    GOOGLEBOT_SSR
}

class PageFetcher {

    private val client = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .followRedirects(true)
        .followSslRedirects(true)
        .build()

    private val apiUrlPattern = Regex("""["'](https?://[^"']+(?:api|numbers|msisdn|red|\.json)[^"']*|/[^"']*(?:api|numbers|msisdn)[^"']*\.json|/api/[^"']+)["']""")
    private val scriptStyleCommentRegex = Regex(
        "(?is)<!--.*?-->|<script\\b[^>]*>.*?</script>|<style\\b[^>]*>.*?</style>|<noscript\\b[^>]*>.*?</noscript>"
    )
    private val anyHtmlTagRegex = Regex("(?is)<[^>]+>")
    private val trackingParamKeys = setOf("c_id", "c_medium", "c_name", "c_source", "c_term", "c_type", "utm_source", "utm_medium", "utm_campaign", "gclid", "fbclid")

    suspend fun fetchHtml(
        url: String,
        profile: HttpFetchProfile = HttpFetchProfile.MOBILE_CHROME
    ): Result<String> = withContext(Dispatchers.IO) {
        try {
            val trimmed = url.trim()
            require(trimmed.startsWith("https://") || trimmed.startsWith("http://")) {
                "الرابط يجب أن يبدأ بـ https:// أو http://"
            }

            val builder = Request.Builder().url(trimmed)
            when (profile) {
                HttpFetchProfile.MOBILE_CHROME -> {
                    builder
                        .header(
                            "User-Agent",
                            "Mozilla/5.0 (Linux; Android 15; Pixel 8) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Mobile Safari/537.36"
                        )
                        .header("Accept", "text/html,application/xhtml+xml,application/xml;q=0.9,*/*;q=0.8")
                        .header("Accept-Language", "en-US,en;q=0.9,ar;q=0.8")
                }
                HttpFetchProfile.DESKTOP_CHROME -> {
                    builder
                        .header(
                            "User-Agent",
                            "Mozilla/5.0 (Windows NT 10.0; Win64; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Safari/537.36"
                        )
                        .header("Accept", "text/html,application/xhtml+xml,application/xml;q=0.9,image/avif,image/webp,*/*;q=0.8")
                        .header("Accept-Language", "en-US,en;q=0.9,ar;q=0.8")
                        .header("Sec-CH-UA-Platform", "\"Windows\"")
                }
                HttpFetchProfile.MINIMAL_NOCACHE -> {
                    builder
                        .header("User-Agent", "Mozilla/5.0 (compatible; SpecExtractor/1.0)")
                        .header("Accept", "text/html,application/json,*/*")
                        .header("Cache-Control", "no-cache, no-store, must-revalidate")
                        .header("Pragma", "no-cache")
                }
                HttpFetchProfile.GOOGLEBOT_SSR -> {
                    builder
                        .header(
                            "User-Agent",
                            "Mozilla/5.0 (compatible; Googlebot/2.1; +http://www.google.com/bot.html)"
                        )
                        .header("Accept", "text/html,application/xhtml+xml")
                }
            }

            client.newCall(builder.build()).execute().use { response ->
                if (!response.isSuccessful) {
                    return@withContext Result.failure(
                        IOException("فشل تحميل الصفحة (رمز HTTP ${response.code})")
                    )
                }
                val body = response.body?.string().orEmpty()
                if (body.isBlank()) {
                    return@withContext Result.failure(IOException("استجابة الصفحة فارغة."))
                }
                Result.success(body)
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun fetchMultipleUrlsText(urls: List<String>): List<String> = withContext(Dispatchers.IO) {
        val payloads = mutableListOf<String>()
        for (rawUrl in urls.distinct().take(10)) {
            if (!rawUrl.startsWith("https://") && !rawUrl.startsWith("http://")) continue
            try {
                val request = Request.Builder()
                    .url(rawUrl)
                    .header("Accept", "application/json, text/plain, text/html, */*")
                    .header(
                        "User-Agent",
                        "Mozilla/5.0 (Linux; Android 15; Pixel 8) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Mobile Safari/537.36"
                    )
                    .build()
                client.newCall(request).execute().use { resp ->
                    if (resp.isSuccessful) {
                        resp.body?.string()?.takeIf { it.isNotBlank() }?.let { payloads.add(it) }
                    }
                }
            } catch (_: Exception) {
                // Skip unreachable URL and continue
            }
        }
        payloads
    }

    suspend fun fetchSitemapAndRelatedPages(baseUrl: String): List<String> = withContext(Dispatchers.IO) {
        val uri = runCatching { URI(baseUrl) }.getOrNull() ?: return@withContext emptyList()
        val origin = "${uri.scheme}://${uri.authority}"
        val candidateMaps = listOf("$origin/sitemap.xml", "$origin/robots.txt")
        val discoveredPageUrls = linkedSetOf<String>()

        for (mapUrl in candidateMaps) {
            fetchHtml(mapUrl, HttpFetchProfile.MINIMAL_NOCACHE).onSuccess { body ->
                val urlRegex = Regex("""https?://[^\s<"']+(?:numbers|red|lines)[^\s<"']*""")
                for (m in urlRegex.findAll(body)) {
                    discoveredPageUrls.add(m.value)
                    if (discoveredPageUrls.size >= 5) break
                }
            }
        }
        if (discoveredPageUrls.isEmpty()) return@withContext emptyList()
        fetchMultipleUrlsText(discoveredPageUrls.toList())
    }

    fun stripTrackingParams(url: String): String {
        val uri = runCatching { URI(url.trim()) }.getOrNull() ?: return url.trim()
        val query = uri.rawQuery ?: return uri.toString()
        val kept = query.split("&").filter { pair ->
            val key = pair.substringBefore("=")
            key !in trackingParamKeys
        }
        val newQuery = if (kept.isEmpty()) null else kept.joinToString("&")
        return URI(uri.scheme, uri.authority, uri.path, newQuery, uri.fragment).toString()
    }

    fun switchToArabicPortalUrl(url: String): String {
        return url.trim()
            .replace("/en/", "/ar/")
            .replace("REDPlanAR", "REDPlanAR")
    }

    fun discoverApiUrlsFromHtml(baseUrl: String, html: String): List<String> {
        val baseUri = runCatching { URI(baseUrl) }.getOrNull() ?: return emptyList()
        val discovered = linkedSetOf<String>()
        for (match in apiUrlPattern.findAll(html)) {
            val candidate = match.groupValues[1].trim()
            if (candidate.endsWith(".png") || candidate.endsWith(".jpg") || candidate.endsWith(".css")) continue
            val resolved = runCatching { baseUri.resolve(candidate).toString() }.getOrNull() ?: continue
            if (resolved.startsWith("https://") || resolved.startsWith("http://")) {
                discovered.add(resolved)
            }
        }
        return discovered.take(8)
    }

    fun extractAllTextNodesFromHtml(html: String): List<String> {
        val cleaned = scriptStyleCommentRegex.replace(html, " ")
        val plain = anyHtmlTagRegex.replace(cleaned, "\n")
        return plain.lineSequence()
            .map { it.trim() }
            .filter { it.isNotEmpty() && it.contains("010") }
            .toList()
    }
}
