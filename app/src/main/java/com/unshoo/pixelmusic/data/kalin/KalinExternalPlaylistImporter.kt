package com.unshoo.pixelmusic.data.kalin

import android.net.Uri
import com.unshoo.pixelmusic.data.model.ArtistRef
import com.unshoo.pixelmusic.data.model.Song
import com.unshoo.pixelmusic.data.youtube.YouTubeMusicRepository
import com.unshoo.pixelmusic.data.youtube.YouTubeOkHttpDownloader
import java.util.Locale
import java.util.concurrent.TimeUnit
import kotlin.math.abs
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import org.schabi.newpipe.extractor.NewPipe
import org.schabi.newpipe.extractor.ServiceList
import org.schabi.newpipe.extractor.localization.ContentCountry
import org.schabi.newpipe.extractor.localization.Localization
import org.schabi.newpipe.extractor.search.SearchInfo
import org.schabi.newpipe.extractor.services.youtube.linkHandler.YoutubeSearchQueryHandlerFactory
import org.schabi.newpipe.extractor.stream.StreamInfoItem
import timber.log.Timber

enum class KalinPlaylistSource(val storageValue: String, val displayLabel: String) {
    YOUTUBE("YOUTUBE", "YouTube"),
    SPOTIFY("SPOTIFY", "Spotify"),
    APPLE_MUSIC("APPLE_MUSIC", "Apple Music");

    companion object {
        fun detectFromInput(rawInput: String): KalinPlaylistSource? {
            val lower = rawInput.trim().lowercase(Locale.ROOT)
            return when {
                lower.contains("open.spotify.com") || lower.contains("spotify.link") || lower.startsWith("spotify:playlist:") -> SPOTIFY
                lower.contains("music.apple.com") -> APPLE_MUSIC
                lower.contains("youtube.com") || lower.contains("youtu.be") || lower.contains("list=") -> YOUTUBE
                Regex("^[A-Za-z0-9_-]{12,}$").matches(rawInput.trim()) &&
                    (rawInput.trim().startsWith("PL") || rawInput.trim().startsWith("OLAK") || rawInput.trim().startsWith("UU")) -> YOUTUBE
                else -> null
            }
        }
    }
}

sealed class KalinExternalImportResult {
    data class Success(
        val playlistName: String,
        val source: KalinPlaylistSource,
        val songs: List<Song>,
        val requestedTrackCount: Int
    ) : KalinExternalImportResult()

    data class Error(val message: String) : KalinExternalImportResult()
}

private data class ExternalTrackSeed(
    val title: String,
    val artist: String,
    val durationMs: Long = 0L
)

/**
 * Unified public playlist importer for YouTube / YouTube Music, Spotify, and Apple Music.
 * Requires no user login or API keys.
 *
 * - YouTube / YouTube Music playlists are imported directly via NewPipeExtractor.
 * - Spotify and Apple Music public playlists are parsed from their public web/embed metadata
 *   and automatically matched to playable YouTube Music tracks.
 */
object KalinExternalPlaylistImporter {
    private const val MAX_EXTERNAL_TRACKS = 40
    private const val BROWSER_UA =
        "Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Mobile Safari/537.36"

    private val NEXT_DATA_REGEX =
        Regex("""<script id="__NEXT_DATA__" type="application/json"[^>]*>(.*?)</script>""", setOf(RegexOption.DOT_MATCHES_ALL, RegexOption.IGNORE_CASE))
    private val LD_JSON_REGEX =
        Regex("""<script type="application/ld\+json"[^>]*>(.*?)</script>""", setOf(RegexOption.DOT_MATCHES_ALL, RegexOption.IGNORE_CASE))
    private val SERIALIZED_APPLE_REGEX =
        Regex("""<script type="application/json" id="serialized-server-data"[^>]*>(.*?)</script>""", setOf(RegexOption.DOT_MATCHES_ALL, RegexOption.IGNORE_CASE))
    private val OG_TITLE_REGEX =
        Regex("""<meta property="og:title" content="([^"]+)"[^>]*>""", RegexOption.IGNORE_CASE)
    private val SPOTIFY_PLAYLIST_ID_REGEX = Regex("""playlist/([A-Za-z0-9]+)""")

    private val httpClient: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(20, TimeUnit.SECONDS)
            .followRedirects(true)
            .followSslRedirects(true)
            .build()
    }

    private fun ensureNewPipeInitialized() {
        val hasDownloader = runCatching { NewPipe.getDownloader() != null }.getOrDefault(false)
        if (!hasDownloader) {
            val locale = Locale.getDefault()
            val lang = locale.language.ifBlank { "es" }
            val country = locale.country.ifBlank { "US" }
            NewPipe.init(
                YouTubeOkHttpDownloader(),
                Localization(lang, country),
                ContentCountry(country)
            )
        }
    }

    suspend fun importPlaylist(
        rawInput: String,
        onProgress: (String) -> Unit = {}
    ): KalinExternalImportResult = withContext(Dispatchers.IO) {
        val source = KalinPlaylistSource.detectFromInput(rawInput)
            ?: return@withContext KalinExternalImportResult.Error(
                "Pega un enlace válido de playlist pública de YouTube, Spotify o Apple Music."
            )

        when (source) {
            KalinPlaylistSource.YOUTUBE -> {
                onProgress("Leyendo playlist de YouTube...")
                when (val yt = KalinYouTubePlaylistImporter.fetchPlaylist(rawInput)) {
                    is KalinPlaylistImportResult.Success -> KalinExternalImportResult.Success(
                        playlistName = yt.playlistName,
                        source = KalinPlaylistSource.YOUTUBE,
                        songs = yt.songs,
                        requestedTrackCount = yt.songs.size
                    )
                    is KalinPlaylistImportResult.Error -> KalinExternalImportResult.Error(yt.message)
                }
            }
            KalinPlaylistSource.SPOTIFY -> importSpotify(rawInput.trim(), onProgress)
            KalinPlaylistSource.APPLE_MUSIC -> importAppleMusic(rawInput.trim(), onProgress)
        }
    }

    private suspend fun importSpotify(
        rawInput: String,
        onProgress: (String) -> Unit
    ): KalinExternalImportResult {
        onProgress("Leyendo playlist de Spotify...")
        val playlistId = resolveSpotifyPlaylistId(rawInput)
            ?: return KalinExternalImportResult.Error(
                "No se encontró un ID de playlist válido de Spotify. Verifica que sea un enlace de lista pública."
            )

        val embedUrl = "https://open.spotify.com/embed/playlist/$playlistId"
        val html = fetchHtml(embedUrl)
            ?: return KalinExternalImportResult.Error(
                "No se pudo abrir la playlist de Spotify. Revisa tu conexión e inténtalo de nuevo."
            )

        val nextDataRaw = NEXT_DATA_REGEX.find(html)?.groupValues?.getOrNull(1)
            ?: return KalinExternalImportResult.Error(
                "No se pudo leer esta playlist de Spotify. Asegúrate de que sea pública."
            )

        val (playlistName, seeds) = parseSpotifyEmbedJson(nextDataRaw)
        if (seeds.isEmpty()) {
            return KalinExternalImportResult.Error(
                "Esta playlist de Spotify está vacía o es privada."
            )
        }

        val limited = seeds.take(MAX_EXTERNAL_TRACKS)
        val matched = matchSeedsOnYouTube(limited, playlistName, onProgress)
        if (matched.isEmpty()) {
            return KalinExternalImportResult.Error(
                "Se leyó la playlist «$playlistName», pero no se pudieron emparejar las canciones en YouTube Music en esta red."
            )
        }

        return KalinExternalImportResult.Success(
            playlistName = playlistName,
            source = KalinPlaylistSource.SPOTIFY,
            songs = matched,
            requestedTrackCount = limited.size
        )
    }

    private fun resolveSpotifyPlaylistId(rawInput: String): String? {
        if (rawInput.startsWith("spotify:playlist:", ignoreCase = true)) {
            return rawInput.substringAfter("spotify:playlist:").substringBefore("?").takeIf { it.isNotBlank() }
        }
        SPOTIFY_PLAYLIST_ID_REGEX.find(rawInput)?.groupValues?.getOrNull(1)?.let { return it }

        if (rawInput.contains("spotify.link", ignoreCase = true)) {
            val resolvedUrl = runCatching {
                val req = Request.Builder().url(rawInput).header("User-Agent", BROWSER_UA).build()
                httpClient.newCall(req).execute().use { it.request.url.toString() }
            }.getOrNull()
            if (resolvedUrl != null) {
                SPOTIFY_PLAYLIST_ID_REGEX.find(resolvedUrl)?.groupValues?.getOrNull(1)?.let { return it }
            }
        }
        return null
    }

    private fun parseSpotifyEmbedJson(rawJson: String): Pair<String, List<ExternalTrackSeed>> {
        val seeds = mutableListOf<ExternalTrackSeed>()
        var name = "Playlist de Spotify"
        runCatching {
            val entity = JSONObject(rawJson)
                .optJSONObject("props")
                ?.optJSONObject("pageProps")
                ?.optJSONObject("state")
                ?.optJSONObject("data")
                ?.optJSONObject("entity")
                ?: return@runCatching

            entity.optString("name").takeIf { it.isNotBlank() }?.let { name = it }
            val trackList = entity.optJSONArray("trackList") ?: JSONArray()
            for (i in 0 until trackList.length()) {
                val item = trackList.optJSONObject(i) ?: continue
                val title = item.optString("title").trim()
                if (title.isEmpty()) continue
                val artist = item.optString("subtitle")
                    .replace('\u00A0', ' ')
                    .trim()
                val durationMs = item.optLong("duration", 0L).coerceAtLeast(0L)
                seeds.add(ExternalTrackSeed(title = title, artist = artist, durationMs = durationMs))
            }
        }.onFailure { Timber.w(it, "Failed parsing Spotify embed JSON") }
        return name to seeds
    }

    private suspend fun importAppleMusic(
        rawInput: String,
        onProgress: (String) -> Unit
    ): KalinExternalImportResult {
        onProgress("Leyendo playlist de Apple Music...")
        val url = if (rawInput.startsWith("http://") || rawInput.startsWith("https://")) {
            rawInput
        } else {
            "https://$rawInput"
        }

        val html = fetchHtml(url)
            ?: return KalinExternalImportResult.Error(
                "No se pudo abrir la playlist de Apple Music. Revisa tu conexión y el enlace."
            )

        val ogTitle = OG_TITLE_REGEX.find(html)?.groupValues?.getOrNull(1)
            ?.let(::decodeHtmlEntities)
            ?.substringBefore(" - Playlist")
            ?.substringBefore(" on Apple Music")
            ?.substringBefore(" en Apple Music")
            ?.trim()
            ?.takeIf { it.isNotBlank() }

        val (parsedName, parsedSeeds) = parseAppleMusicHtml(html)
        val playlistName = ogTitle ?: parsedName.ifBlank { "Playlist de Apple Music" }

        if (parsedSeeds.isEmpty()) {
            return KalinExternalImportResult.Error(
                "No se pudieron leer canciones de esta playlist de Apple Music. Verifica que sea pública."
            )
        }

        val limited = parsedSeeds.take(MAX_EXTERNAL_TRACKS)
        val matched = matchSeedsOnYouTube(limited, playlistName, onProgress)
        if (matched.isEmpty()) {
            return KalinExternalImportResult.Error(
                "Se leyó «$playlistName», pero no se pudieron emparejar las canciones en YouTube Music en esta red."
            )
        }

        return KalinExternalImportResult.Success(
            playlistName = playlistName,
            source = KalinPlaylistSource.APPLE_MUSIC,
            songs = matched,
            requestedTrackCount = limited.size
        )
    }

    private fun parseAppleMusicHtml(html: String): Pair<String, List<ExternalTrackSeed>> {
        var name = "Playlist de Apple Music"
        val seeds = mutableListOf<ExternalTrackSeed>()
        val seenKeys = mutableSetOf<String>()

        // Strategy 1: serialized-server-data JSON embedded by Apple Music web player
        SERIALIZED_APPLE_REGEX.find(html)?.groupValues?.getOrNull(1)?.let { raw ->
            runCatching {
                val root = JSONObject("{\"root\":$raw}")
                extractAppleTracksRecursive(root.get("root"), seeds, seenKeys)
            }.onFailure { Timber.w(it, "Apple Music serialized-server-data parse failed") }
        }

        // Strategy 2: Schema.org JSON-LD MusicPlaylist
        if (seeds.isEmpty()) {
            LD_JSON_REGEX.findAll(html).forEach { match ->
                val raw = match.groupValues.getOrNull(1)?.trim() ?: return@forEach
                runCatching {
                    val obj = JSONObject(raw)
                    val type = obj.optString("@type")
                    if (type.equals("MusicPlaylist", ignoreCase = true)) {
                        obj.optString("name").takeIf { it.isNotBlank() }?.let { name = decodeHtmlEntities(it) }
                        val tracks = obj.optJSONArray("track") ?: JSONArray()
                        for (i in 0 until tracks.length()) {
                            val t = tracks.optJSONObject(i) ?: continue
                            val title = decodeHtmlEntities(t.optString("name").trim())
                            if (title.isEmpty()) continue
                            val artist = when (val by = t.opt("byArtist")) {
                                is JSONObject -> by.optString("name")
                                is JSONArray -> (0 until by.length())
                                    .mapNotNull { by.optJSONObject(it)?.optString("name") }
                                    .joinToString(", ")
                                else -> ""
                            }.trim()
                            val key = "${title.lowercase(Locale.ROOT)}|${artist.lowercase(Locale.ROOT)}"
                            if (seenKeys.add(key)) {
                                seeds.add(ExternalTrackSeed(title = title, artist = decodeHtmlEntities(artist)))
                            }
                        }
                    }
                }
            }
        }

        return name to seeds
    }

    private fun extractAppleTracksRecursive(
        node: Any?,
        out: MutableList<ExternalTrackSeed>,
        seenKeys: MutableSet<String>
    ) {
        if (out.size >= MAX_EXTERNAL_TRACKS * 2) return
        when (node) {
            is JSONObject -> {
                val trackId = node.optString("trackNumber")
                val playParamsKind = node.optJSONObject("playParams")?.optString("kind").orEmpty()
                val rawTitle = node.optString("title").trim()
                val artistName = node.optString("artistName").trim()
                    .ifBlank {
                        val subLinks = node.optJSONArray("subtitleLinks")
                        if (subLinks != null && subLinks.length() > 0) {
                            (0 until subLinks.length())
                                .mapNotNull { subLinks.optJSONObject(it)?.optString("title")?.trim() }
                                .filter { it.isNotBlank() }
                                .joinToString(", ")
                        } else ""
                    }
                val isSongNode = playParamsKind.equals("song", ignoreCase = true) ||
                    (trackId.isNotBlank() && node.has("duration"))
                if (isSongNode && rawTitle.isNotBlank() && artistName.isNotBlank()) {
                    val cleanTitle = decodeHtmlEntities(rawTitle)
                    val cleanArtist = decodeHtmlEntities(artistName)
                    val key = "${cleanTitle.lowercase(Locale.ROOT)}|${cleanArtist.lowercase(Locale.ROOT)}"
                    if (seenKeys.add(key)) {
                        val dur = node.optLong("duration", 0L).coerceAtLeast(0L)
                        out.add(ExternalTrackSeed(title = cleanTitle, artist = cleanArtist, durationMs = dur))
                    }
                }
                val keys = node.keys()
                while (keys.hasNext()) {
                    extractAppleTracksRecursive(node.opt(keys.next()), out, seenKeys)
                }
            }
            is JSONArray -> {
                for (i in 0 until node.length()) {
                    extractAppleTracksRecursive(node.opt(i), out, seenKeys)
                }
            }
        }
    }

    private suspend fun matchSeedsOnYouTube(
        seeds: List<ExternalTrackSeed>,
        playlistAlbumName: String,
        onProgress: (String) -> Unit
    ): List<Song> = coroutineScope {
        ensureNewPipeInitialized()
        val youtube = ServiceList.YouTube
        val idFactory = youtube.streamLHFactory
        val semaphore = Semaphore(2)
        val total = seeds.size
        var completed = 0
        val lock = Any()

        val deferreds = seeds.mapIndexed { idx, seed ->
            async(Dispatchers.IO) {
                semaphore.withPermit {
                    val query = listOf(seed.artist, seed.title).filter { it.isNotBlank() }.joinToString(" ").trim()
                    val matchedSong = findBestYouTubeMatch(youtube, idFactory, query, seed, playlistAlbumName)
                    val countNow = synchronized(lock) {
                        completed++
                        completed
                    }
                    onProgress("Emparejando $countNow de $total canciones...")
                    idx to matchedSong
                }
            }
        }

        deferreds.awaitAll()
            .sortedBy { it.first }
            .mapNotNull { it.second }
            .distinctBy { it.id }
    }

    private fun findBestYouTubeMatch(
        youtube: org.schabi.newpipe.extractor.StreamingService,
        idFactory: org.schabi.newpipe.extractor.linkhandler.LinkHandlerFactory,
        query: String,
        seed: ExternalTrackSeed,
        playlistAlbumName: String
    ): Song? {
        if (query.isBlank()) return null
        val filters = listOf(
            YoutubeSearchQueryHandlerFactory.MUSIC_SONGS,
            YoutubeSearchQueryHandlerFactory.VIDEOS
        )
        for (filter in filters) {
            val item = runCatching {
                val handler = youtube.searchQHFactory.fromQuery(query, listOf(filter), "")
                val info = SearchInfo.getInfo(youtube, handler)
                info.relatedItems.filterIsInstance<StreamInfoItem>().firstOrNull()
            }.getOrNull() ?: continue

            val videoId = runCatching { idFactory.getId(item.url) }
                .getOrNull()
                ?.takeIf { it.isNotBlank() }
                ?: continue

            val bestThumbnail = item.thumbnails
                .maxByOrNull { it.width * it.height }
                ?.url
                ?.let(YouTubeMusicRepository::upgradeThumbnailUrl)
                ?.takeIf { it.startsWith("https://") || it.startsWith("http://") }
                ?: "https://i.ytimg.com/vi/$videoId/hqdefault.jpg"

            val resolvedArtist = seed.artist.ifBlank {
                item.uploaderName?.replace(" - Topic", "")?.trim().orEmpty().ifBlank { "YouTube Music" }
            }
            val durationMs = if (item.duration > 0L) item.duration * 1000L else seed.durationMs
            val syntheticId = -abs(videoId.hashCode().toLong()).coerceAtLeast(1L)

            return Song(
                id = "${YouTubeMusicRepository.ID_PREFIX}$videoId",
                title = seed.title.ifBlank { item.name.orEmpty().ifBlank { "Sin título" } },
                artist = resolvedArtist,
                artistId = syntheticId,
                artists = listOf(ArtistRef(id = syntheticId, name = resolvedArtist, isPrimary = true)),
                album = playlistAlbumName,
                albumId = syntheticId,
                albumArtist = resolvedArtist,
                path = item.url.orEmpty(),
                contentUriString = "${YouTubeMusicRepository.URI_SCHEME}://$videoId",
                albumArtUriString = bestThumbnail,
                duration = durationMs,
                genre = "Streaming",
                mimeType = "",
                bitrate = 128,
                sampleRate = 44100
            )
        }
        return null
    }

    private fun fetchHtml(url: String): String? = runCatching {
        val req = Request.Builder()
            .url(url)
            .header("User-Agent", BROWSER_UA)
            .header("Accept", "text/html,application/xhtml+xml,application/xml;q=0.9,*/*;q=0.8")
            .header("Accept-Language", "es-ES,es;q=0.9,en;q=0.8")
            .build()
        httpClient.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) null else resp.body.string()
        }
    }.onFailure { Timber.w(it, "Failed fetching HTML for $url") }.getOrNull()

    private fun decodeHtmlEntities(input: String): String =
        input
            .replace("&amp;", "&")
            .replace("&quot;", "\"")
            .replace("&#39;", "'")
            .replace("&#x27;", "'")
            .replace("&lt;", "<")
            .replace("&gt;", ">")
}
