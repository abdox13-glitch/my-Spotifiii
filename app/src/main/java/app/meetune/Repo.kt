package app.meetune

import okhttp3.HttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import org.schabi.newpipe.extractor.ServiceList
import org.schabi.newpipe.extractor.search.SearchInfo
import org.schabi.newpipe.extractor.services.youtube.linkHandler.YoutubeSearchQueryHandlerFactory
import org.schabi.newpipe.extractor.stream.DeliveryMethod
import org.schabi.newpipe.extractor.stream.StreamInfo
import org.schabi.newpipe.extractor.stream.StreamInfoItem
import java.io.File
import java.util.concurrent.ConcurrentHashMap

data class Song(val id: String, val title: String, val artist: String, val art: String?, val durationSec: Long, val file: String? = null)
data class LyricLine(val timeMs: Long, val text: String)

object Repo {
    lateinit var dir: File
    private val http = OkHttpClient()
    private val urls = ConcurrentHashMap<String, String>()
    private val rx = Regex("""\[(\d+):(\d+(?:\.\d+)?)]\s*(.*)""")

    fun search(q: String): List<Song> {
        val yt = ServiceList.YouTube
        val h = yt.searchQHFactory.fromQuery(q, listOf(YoutubeSearchQueryHandlerFactory.MUSIC_SONGS), "")
        return SearchInfo.getInfo(yt, h).relatedItems.filterIsInstance<StreamInfoItem>().map {
            Song(it.url.substringAfter("v=").substringBefore("&"), it.name, it.uploaderName ?: "",
                it.thumbnails.lastOrNull()?.url, it.duration)
        }
    }

    fun invalidate(id: String) { urls.remove(id) }

    fun related(id: String): List<Song> =
        StreamInfo.getInfo("https://www.youtube.com/watch?v=$id").relatedItems
            .filterIsInstance<StreamInfoItem>().filter { it.duration in 60..600 }.map {
                Song(it.url.substringAfter("v=").substringBefore("&"), it.name, it.uploaderName ?: "",
                    it.thumbnails.lastOrNull()?.url, it.duration)
            }

    fun audioUrl(id: String): String = urls.getOrPut(id) {
        val info = StreamInfo.getInfo("https://www.youtube.com/watch?v=$id")
        info.audioStreams.filter { it.deliveryMethod == DeliveryMethod.PROGRESSIVE_HTTP }
            .maxByOrNull { it.averageBitrate }!!.content
    }

    fun lyrics(s: Song): List<LyricLine> {
        val f = File(dir, "lrc_${s.id}.json")
        val raw = if (f.exists()) f.readText() else {
            val u = HttpUrl.Builder().scheme("https").host("lrclib.net").addPathSegments("api/get")
                .addQueryParameter("track_name", s.title).addQueryParameter("artist_name", s.artist)
                .addQueryParameter("duration", s.durationSec.toString()).build()
            http.newCall(Request.Builder().url(u).header("User-Agent", "MeeTune/0.1").build()).execute().use { r ->
                if (!r.isSuccessful) return emptyList()
                r.body!!.string().also { f.writeText(it) }
            }
        }
        val j = JSONObject(raw)
        val synced = j.optString("syncedLyrics", "")
        if (synced.isNotBlank()) return synced.lines().mapNotNull { line ->
            val m = rx.matchEntire(line.trim()) ?: return@mapNotNull null
            LyricLine(((m.groupValues[1].toInt() * 60 + m.groupValues[2].toDouble()) * 1000).toLong(), m.groupValues[3])
        }
        return j.optString("plainLyrics", "").lines().filter { it.isNotBlank() }.map { LyricLine(-1, it) }
    }
}
