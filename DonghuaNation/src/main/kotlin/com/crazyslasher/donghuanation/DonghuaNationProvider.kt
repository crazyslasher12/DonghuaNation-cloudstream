package com.crazyslasher.donghuanation

import com.lagradost.cloudstream3.*
import com.lagradost.cloudstream3.utils.*
import org.jsoup.Jsoup
import org.jsoup.nodes.Element
import java.net.URLEncoder
import java.util.Locale

class DonghuaNationProvider : MainAPI() {
    override var mainUrl = "https://www.donghuanation.com"
    override var name = "DonghuaNation"
    override var lang = "en"
    override val hasMainPage = true
    override val hasQuickSearch = true
    override val supportedTypes = setOf(TvType.Anime, TvType.OVA, TvType.Movie)

    // These tabs are provided by DonghuaNation itself, so each row stays live
    // instead of being a locally guessed category.
    override val mainPage = listOf(
        MainPageData("Recently Updated", "$mainUrl/", false),
        MainPageData("New Releases", "$mainUrl/?ru_tab=new-release", false),
        MainPageData("Popular Donghua", "$mainUrl/?ru_tab=popular", false),
        MainPageData("Completed Donghua", "$mainUrl/?ru_tab=completed", false)
    )

    private fun absoluteUrl(raw: String): String? {
        val value = raw.trim()
        if (value.isBlank() || value.startsWith("data:")) return null
        return when {
            value.startsWith("https://", true) || value.startsWith("http://", true) -> value
            value.startsWith("//") -> "https:$value"
            else -> mainUrl.trimEnd('/') + "/" + value.trimStart('/')
        }
    }

    private fun Element.imageUrl(): String? {
        val img = selectFirst("img") ?: return null
        val raw = listOf("data-src", "data-lazy-src", "data-original", "data-original-src", "src")
            .firstNotNullOfOrNull { key -> img.attr(key).takeIf { it.isNotBlank() && !it.startsWith("data:") } }
            ?: return null
        return absoluteUrl(raw)
    }

    private fun Element.cardTitle(): String =
        selectFirst("[title]")?.attr("title")?.trim()?.takeIf { it.isNotBlank() }
            ?: selectFirst("img[alt]")?.attr("alt")?.trim()?.takeIf { it.isNotBlank() }
            ?: selectFirst("h2, h3, h4, .title, .film-name, .name")?.text()?.trim()
            ?: text().trim().lineSequence().firstOrNull().orEmpty()

    private fun cleanTitle(value: String): String =
        value.replace(Regex("\\s+"), " ")
            .replace(Regex("(?i)\\s*[-|]\\s*watch.*$"), "")
            .trim()

    private fun parseCards(html: String, pageUrl: String): List<SearchResponse> {
        // Jsoup honours the document's declared charset and decodes HTML entities.
        // Keep the source text as UTF-8; do not transliterate valid Chinese names.
        val doc = Jsoup.parse(html, pageUrl)
        val results = linkedMapOf<String, SearchResponse>()
        for (a in doc.select("a[href]")) {
            val href = a.attr("abs:href")
            if (!href.contains("/anime/")) continue
            val title = cleanTitle(a.cardTitle().ifBlank { a.text().trim() })
            if (title.isBlank() || title.length > 140) continue
            val poster = a.imageUrl() ?: a.parent()?.imageUrl() ?: a.parent()?.parent()?.imageUrl()
            results[href] = newAnimeSearchResponse(title, href) {
                posterUrl = poster
                addDubStatus(dubExist = false, subExist = true)
            }
        }
        return results.values.toList()
    }

    private fun pageUrl(data: String, page: Int): String {
        if (page <= 1) return data
        val pageKey = when {
            data.contains("ru_tab=new-release") -> "nr_pg"
            data.contains("ru_tab=popular") -> "pop_pg"
            data.contains("ru_tab=completed") -> "co_pg"
            else -> "page"
        }
        val separator = if (data.contains("?")) "&" else "?"
        return "$data$separator$pageKey=$page"
    }

    override suspend fun getMainPage(page: Int, request: MainPageRequest): HomePageResponse? {
        val target = pageUrl(request.data, page)
        val html = app.get(target, referer = mainUrl).text
        val results = parseCards(html, target)
        return newHomePageResponse(request.name, results, hasNext = results.isNotEmpty() && page < 10)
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
            val results = parseCards(html, url)
            if (results.isNotEmpty()) return results
        }
        return emptyList()
    }

    override suspend fun load(url: String): LoadResponse? {
        val pageUrl = absoluteUrl(url) ?: return null
        val html = app.get(pageUrl, referer = mainUrl).text
        val doc = Jsoup.parse(html, pageUrl)
        val title = cleanTitle(
            doc.selectFirst("h1")?.text()?.trim()
                ?: doc.selectFirst("meta[property=og:title]")?.attr("content")?.trim()
                ?: return null
        )
        val poster = absoluteUrl(
            doc.selectFirst("meta[property=og:image]")?.attr("content")
                ?.takeIf { it.isNotBlank() }
                ?: doc.selectFirst("meta[name=twitter:image]")?.attr("content").orEmpty()
        )
        val fallbackPoster = poster ?: doc.selectFirst("img")?.let { img ->
            absoluteUrl(img.attr("data-src").ifBlank { img.attr("data-lazy-src").ifBlank { img.attr("src") } })
        }
        val plot = doc.selectFirst("meta[name=description]")?.attr("content")
            ?.takeIf { it.isNotBlank() }
            ?: doc.selectFirst(".description, .film-description, .content, .summary")?.text()?.trim()

        val episodeLinks = linkedMapOf<String, Element>()
        // The site currently uses /watch/ links; include common episode-list
        // containers as a fallback when its markup changes.
        for (a in doc.select("a[href*=/watch/], .episodes a[href], .episode-list a[href], a[href*='episode']")) {
            val href = a.attr("abs:href")
            if (href.isNotBlank() && (href.contains("/watch/") || a.parents().any {
                    it.classNames().any { cls -> cls.contains("episode") }
                })) {
                episodeLinks[href] = a
            }
        }

        val episodes = episodeLinks.entries.mapIndexed { index, entry ->
            val anchor = entry.value
            val rawName = anchor.text().trim().ifBlank {
                anchor.selectFirst("[title]")?.attr("title")?.trim().orEmpty()
            }
            val number = Regex(
                """(?i)(?:episode|ep)\\s*[-:# ]*([0-9]+(?:\\.[0-9]+)?)"""
            ).find(rawName.ifBlank { entry.key })?.groupValues?.getOrNull(1)?.toDoubleOrNull()
            val episodeNumber = number?.toInt() ?: (index + 1)
            val episodeName = when {
                rawName.isBlank() -> "Episode $episodeNumber"
                rawName.length > 100 -> "Episode $episodeNumber"
                else -> cleanTitle(rawName)
            }
            newEpisode(entry.key) {
                name = episodeName
                episode = episodeNumber
                season = 1
                posterUrl = anchor.imageUrl() ?: fallbackPoster
                description = rawName.takeIf { it.isNotBlank() && it != episodeName }
            }
        }.sortedWith(compareBy({ it.season ?: 1 }, { it.episode ?: Int.MAX_VALUE }))

        return newAnimeLoadResponse(title, pageUrl, TvType.Anime) {
            posterUrl = fallbackPoster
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
        val watchUrl = absoluteUrl(data) ?: return false
        val doc = Jsoup.parse(app.get(watchUrl, referer = mainUrl).text, watchUrl)
        val sources = linkedSetOf<String>()
        for (el in doc.select("iframe[src], iframe[data-src], video[src], video source[src], source[src]")) {
            val raw = el.attr("abs:src").ifBlank { el.attr("data-src") }
            absoluteUrl(raw)?.let { sources.add(it) }
        }
        doc.select("a[href]").forEach { a ->
            val href = a.attr("abs:href")
            if (href.contains(".m3u8") || href.contains(".mp4") || href.contains(".mpd")) {
                sources.add(href)
            }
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
