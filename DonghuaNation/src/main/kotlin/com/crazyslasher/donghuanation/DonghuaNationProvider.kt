package com.crazyslasher.donghuanation

import com.lagradost.cloudstream3.*
import com.lagradost.cloudstream3.utils.*
import org.jsoup.Jsoup
import org.jsoup.nodes.Element
import java.net.URLEncoder

class DonghuaNationProvider : MainAPI() {
    override var mainUrl = "https://www.donghuanation.com"
    override var name = "DonghuaNation"
    override var lang = "en"
    override val hasMainPage = true
    override val hasQuickSearch = true
    override val supportedTypes = setOf(TvType.Anime, TvType.OVA, TvType.Movie)
    override val mainPage = listOf(
        MainPageData("Recently Updated", "$mainUrl/", false),
        MainPageData("New Donghua", "$mainUrl/search?sort=recent", false)
    )

    private fun Element.imageUrl(): String? {
        val img = selectFirst("img") ?: return null
        return listOf("data-src", "data-lazy-src", "data-original", "src")
            .firstNotNullOfOrNull { key -> img.attr(key).takeIf { it.isNotBlank() && !it.startsWith("data:") } }
            ?.let { if (it.startsWith("http")) it else mainUrl + if (it.startsWith("/")) it else "/$it" }
    }

    private fun Element.cardTitle(): String =
        selectFirst("[title]")?.attr("title")?.takeIf { it.isNotBlank() }
            ?: selectFirst("img[alt]")?.attr("alt")?.takeIf { it.isNotBlank() }
            ?: selectFirst("h2, h3, h4, .title, .film-name, .name")?.text()?.trim()
            ?: text().trim().lineSequence().firstOrNull().orEmpty()

    private fun parseCards(html: String): List<SearchResponse> {
        val doc = Jsoup.parse(html, mainUrl)
        val results = linkedMapOf<String, SearchResponse>()
        for (a in doc.select("a[href]")) {
            val href = a.attr("abs:href")
            if (!href.contains("/anime/")) continue
            val title = a.cardTitle().ifBlank { a.text().trim() }
            if (title.isBlank() || title.length > 140) continue
            val poster = a.imageUrl() ?: a.parent()?.imageUrl()
            results[href] = newAnimeSearchResponse(title, href) {
                posterUrl = poster
                addDubStatus(dubExist = false, subExist = true)
            }
        }
        return results.values.toList()
    }

    override suspend fun getMainPage(page: Int, request: MainPageRequest): HomePageResponse? {
        val target = if (page <= 1) request.data else request.data + if (request.data.contains("?")) "&page=$page" else "?page=$page"
        val html = app.get(target, referer = mainUrl).text
        return newHomePageResponse(request.name, parseCards(html), hasNext = page < 5)
    }

    override suspend fun search(query: String): List<SearchResponse>? {
        val encoded = URLEncoder.encode(query, "UTF-8")
        val candidates = listOf(
            "$mainUrl/search?keyword=$encoded",
            "$mainUrl/search?q=$encoded",
            "$mainUrl/?s=$encoded"
        )
        for (url in candidates) {
            val html = app.get(url, referer = mainUrl).text
            val results = parseCards(html)
            if (results.isNotEmpty()) return results
        }
        return emptyList()
    }

    override suspend fun load(url: String): LoadResponse? {
        val pageUrl = if (url.startsWith("http")) url else mainUrl + url
        val doc = Jsoup.parse(app.get(pageUrl, referer = mainUrl).text, pageUrl)
        val title = doc.selectFirst("h1")?.text()?.trim()
            ?: doc.selectFirst("meta[property=og:title]")?.attr("content")?.trim()
            ?: return null
        val poster = doc.selectFirst("meta[property=og:image]")?.attr("content")
            ?.takeIf { it.isNotBlank() }
            ?: doc.selectFirst("img")?.let { image ->
                val raw = image.attr("src").ifBlank { image.attr("data-src") }
                when {
                    raw.isBlank() -> null
                    raw.startsWith("http") -> raw
                    raw.startsWith("//") -> "https:$raw"
                    raw.startsWith("/") -> mainUrl + raw
                    else -> "$mainUrl/$raw"
                }
            }
        val plot = doc.selectFirst("meta[name=description]")?.attr("content")
            ?: doc.selectFirst(".description, .film-description, .content")?.text()
        val episodeLinks = linkedMapOf<String, Element>()
        for (a in doc.select("a[href*=/watch/]")) {
            val href = a.attr("abs:href")
            if (href.isNotBlank()) episodeLinks[href] = a
        }
        val episodes = episodeLinks.entries.mapIndexed { index, entry ->
            val epTitle = entry.value.text().trim().ifBlank { "Episode ${index + 1}" }
            newEpisode(entry.key) {
                name = epTitle
                episode = Regex("""(?:episode|ep)[-\s]*(\d+)""", RegexOption.IGNORE_CASE)
                    .find(epTitle)?.groupValues?.getOrNull(1)?.toIntOrNull() ?: (episodeLinks.size - index)
                season = 1
            }
        }.reversed()
        return newAnimeLoadResponse(title, pageUrl, TvType.Anime) {
            posterUrl = poster
            this.plot = plot
            addEpisodes(DubStatus.Subbed, episodes)
        }
    }

    override suspend fun loadLinks(
        data: String,
        isCasting: Boolean,
        subtitleCallback: (SubtitleFile) -> Unit,
        callback: (ExtractorLink) -> Unit
    ): Boolean {
        val watchUrl = if (data.startsWith("http")) data else mainUrl + data
        val doc = Jsoup.parse(app.get(watchUrl, referer = mainUrl).text, watchUrl)
        val sources = linkedSetOf<String>()
        for (el in doc.select("iframe[src], iframe[data-src], video[src], video source[src], source[src]")) {
            val raw = el.attr("abs:src").ifBlank {
                val value = el.attr("data-src")
                if (value.startsWith("http")) value else ""
            }
            if (raw.isNotBlank()) sources.add(raw)
        }
        doc.select("a[href]").forEach { a ->
            val href = a.attr("abs:href")
            if (href.contains(".m3u8") || href.contains(".mp4")) sources.add(href)
        }
        var found = false
        for (source in sources) {
            try {
                if (source.contains(".m3u8") || source.contains(".mp4") || source.contains(".mpd")) {
                    callback(
                        newExtractorLink(
                            source = name,
                            name = "DonghuaNation",
                            url = source,
                            type = if (source.contains(".m3u8")) ExtractorLinkType.M3U8 else ExtractorLinkType.VIDEO
                        ) { referer = watchUrl }
                    )
                    found = true
                } else if (loadExtractor(source, subtitleCallback, callback)) {
                    found = true
                }
            } catch (_: Exception) { }
        }
        return found
    }
}
