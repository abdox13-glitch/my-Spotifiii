package app.meetune

import android.app.Application
import android.content.ComponentName
import android.net.Uri
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.content.ContextCompat
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import androidx.work.*
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import java.io.File

@OptIn(ExperimentalCoroutinesApi::class)
class PlayerVM(private val app: Application) : AndroidViewModel(app) {
    private val dao = MeeDb.get(app).dao()

    var now by mutableStateOf<Song?>(null); private set
    var playing by mutableStateOf(false); private set
    var pos by mutableLongStateOf(0L); private set
    var dur by mutableLongStateOf(0L); private set
    var results by mutableStateOf<List<Song>>(emptyList()); private set
    var home by mutableStateOf<List<Song>>(emptyList()); private set
    var lyrics by mutableStateOf<List<LyricLine>>(emptyList()); private set
    var error by mutableStateOf<String?>(null); private set
    var shuffle by mutableStateOf(false); private set
    var repeat by mutableIntStateOf(Player.REPEAT_MODE_OFF); private set
    var sleepMin by mutableIntStateOf(0); private set
    var likedList by mutableStateOf<List<Song>>(emptyList()); private set
    var historyList by mutableStateOf<List<Song>>(emptyList()); private set
    var downloadsList by mutableStateOf<List<Song>>(emptyList()); private set
    var playlists by mutableStateOf<List<PlaylistE>>(emptyList()); private set
    var plSongs by mutableStateOf<List<Song>>(emptyList()); private set
    var openPl by mutableStateOf<PlaylistE?>(null); private set
    var dlProgress by mutableStateOf<Map<String, Int>>(emptyMap()); private set

    private val plId = MutableStateFlow<Long?>(null)
    private var ctrl: MediaController? = null
    private val byId = HashMap<String, Song>()
    private var sleepJob: Job? = null
    private var fetching = false

    private val listener = object : Player.Listener {
        override fun onIsPlayingChanged(isPlaying: Boolean) { playing = isPlaying }
        override fun onShuffleModeEnabledChanged(on: Boolean) { shuffle = on }
        override fun onRepeatModeChanged(mode: Int) { repeat = mode }
        override fun onMediaItemTransition(item: MediaItem?, reason: Int) {
            val s = item?.mediaId?.let { byId[it] } ?: return
            setNow(s)
            val c = ctrl ?: return
            if (c.mediaItemCount - c.currentMediaItemIndex <= 2) appendRelated(s)
        }
    }

    init {
        val token = SessionToken(app, ComponentName(app, PlayerService::class.java))
        val f = MediaController.Builder(app, token).buildAsync()
        f.addListener({
            ctrl = f.get().also { it.addListener(listener); playing = it.isPlaying; shuffle = it.shuffleModeEnabled; repeat = it.repeatMode }
        }, ContextCompat.getMainExecutor(app))
        viewModelScope.launch { while (true) { ctrl?.let { pos = it.currentPosition; dur = it.duration.coerceAtLeast(0L) }; delay(400) } }
        viewModelScope.launch { dao.liked().collect { likedList = it.map(SongE::toSong) } }
        viewModelScope.launch { dao.history().collect { historyList = it.map(SongE::toSong) } }
        viewModelScope.launch { dao.downloads().collect { downloadsList = it.map(SongE::toSong) } }
        viewModelScope.launch { dao.playlists().collect { playlists = it } }
        viewModelScope.launch {
            plId.flatMapLatest { id -> if (id == null) flowOf(emptyList()) else dao.playlistSongs(id) }
                .collect { plSongs = it.map(SongE::toSong) }
        }
        viewModelScope.launch {
            WorkManager.getInstance(app).getWorkInfosByTagFlow("dl").collect { list ->
                dlProgress = list.filter { it.state == WorkInfo.State.RUNNING || it.state == WorkInfo.State.ENQUEUED }
                    .mapNotNull { w ->
                        val id = w.tags.firstOrNull { it.startsWith("id:") }?.removePrefix("id:") ?: return@mapNotNull null
                        id to w.progress.getInt("p", 0)
                    }.toMap()
            }
        }
    }

    private fun setNow(s: Song) {
        now = s
        lyrics = emptyList()
        viewModelScope.launch(Dispatchers.IO) { dao.ignore(s.toE()); dao.setPlayed(s.id, System.currentTimeMillis()) }
        viewModelScope.launch {
            val l = withContext(Dispatchers.IO) { runCatching { Repo.lyrics(s) }.getOrDefault(emptyList()) }
            if (now?.id == s.id) lyrics = l
        }
    }

    private fun item(s: Song): MediaItem {
        val local = (downloadsList.firstOrNull { it.id == s.id }?.file ?: s.file)?.takeIf { File(it).exists() }
        val uri = if (local != null) Uri.fromFile(File(local)).toString() else "https://music.youtube.com/watch?v=${s.id}"
        return MediaItem.Builder().setMediaId(s.id).setUri(uri)
            .setMediaMetadata(MediaMetadata.Builder().setTitle(s.title).setArtist(s.artist)
                .setArtworkUri(s.art?.let(Uri::parse)).build()).build()
    }

    private fun appendRelated(s: Song) {
        if (fetching) return
        fetching = true
        viewModelScope.launch {
            try {
                val r = withContext(Dispatchers.IO) { Repo.related(s.id) }
                val c = ctrl ?: return@launch
                val have = (0 until c.mediaItemCount).map { c.getMediaItemAt(it).mediaId }.toSet()
                val add = r.filter { it.id !in have }.take(15)
                add.forEach { byId[it.id] = it }
                c.addMediaItems(add.map(::item))
            } catch (_: Exception) {
            } finally { fetching = false }
        }
    }

    fun search(q: String) {
        if (q.isBlank()) { results = emptyList(); return }
        viewModelScope.launch {
            try {
                val r = withContext(Dispatchers.IO) { Repo.search(q) }
                r.forEach { byId[it.id] = it }
                results = r; error = null
            } catch (e: Exception) { error = e.message ?: "Search failed" }
        }
    }

    fun loadHome() {
        if (home.isNotEmpty()) return
        viewModelScope.launch {
            try {
                val r = withContext(Dispatchers.IO) { Repo.search("top songs") + Repo.search("chill songs") }.distinctBy { it.id }
                r.forEach { byId[it.id] = it }
                home = r; error = null
            } catch (e: Exception) { error = e.message ?: "Couldn't load music" }
        }
    }

    fun play(list: List<Song>, index: Int) {
        val c = ctrl ?: return
        if (list.isEmpty()) return
        list.forEach { byId[it.id] = it }
        c.setMediaItems(list.map(::item), index, 0L); c.prepare(); c.play()
        setNow(list[index])
    }

    fun toggle() { ctrl?.let { if (it.isPlaying) it.pause() else it.play() } }
    fun next() { ctrl?.seekToNextMediaItem() }
    fun prev() { ctrl?.seekToPreviousMediaItem() }
    fun seekFrac(f: Float) { if (dur > 0) { ctrl?.seekTo((dur * f).toLong()); pos = (dur * f).toLong() } }
    fun progress(): Float = if (dur > 0) (pos.toFloat() / dur).coerceIn(0f, 1f) else 0f

    fun toggleShuffle() { ctrl?.let { it.shuffleModeEnabled = !it.shuffleModeEnabled } }
    fun cycleRepeat() {
        ctrl?.let {
            it.repeatMode = when (it.repeatMode) {
                Player.REPEAT_MODE_OFF -> Player.REPEAT_MODE_ALL
                Player.REPEAT_MODE_ALL -> Player.REPEAT_MODE_ONE
                else -> Player.REPEAT_MODE_OFF
            }
        }
    }
    fun cycleSleep() {
        sleepMin = when (sleepMin) { 0 -> 15; 15 -> 30; 30 -> 60; else -> 0 }
        sleepJob?.cancel()
        if (sleepMin > 0) {
            val m = sleepMin
            sleepJob = viewModelScope.launch { delay(m * 60_000L); ctrl?.pause(); sleepMin = 0 }
        }
    }

    fun isLiked(id: String) = likedList.any { it.id == id }
    fun isDownloaded(id: String) = downloadsList.any { it.id == id }
    fun toggleLike(s: Song) {
        val liked = !isLiked(s.id)
        viewModelScope.launch(Dispatchers.IO) { dao.ignore(s.toE()); dao.setLiked(s.id, liked, System.currentTimeMillis()) }
    }

    fun download(s: Song) {
        if (isDownloaded(s.id) || dlProgress.containsKey(s.id)) return
        viewModelScope.launch {
            withContext(Dispatchers.IO) { dao.ignore(s.toE()) }
            val req = OneTimeWorkRequestBuilder<DownloadWorker>().setInputData(workDataOf("id" to s.id))
                .addTag("dl").addTag("id:${s.id}")
                .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build()).build()
            WorkManager.getInstance(app).enqueueUniqueWork("dl_${s.id}", ExistingWorkPolicy.KEEP, req)
        }
    }
    fun downloadAll(list: List<Song>) = list.forEach(::download)
    fun removeDownload(s: Song) {
        viewModelScope.launch(Dispatchers.IO) { s.file?.let { File(it).delete() }; dao.setFile(s.id, null) }
    }

    fun createPlaylist(name: String, first: Song? = null) {
        if (name.isBlank()) return
        viewModelScope.launch(Dispatchers.IO) {
            val id = dao.newPlaylist(PlaylistE(name = name.trim()))
            first?.let { dao.ignore(it.toE()); dao.addTo(PlaylistSongE(id, it.id, System.currentTimeMillis())) }
        }
    }
    fun addToPlaylist(pid: Long, s: Song) {
        viewModelScope.launch(Dispatchers.IO) { dao.ignore(s.toE()); dao.addTo(PlaylistSongE(pid, s.id, System.currentTimeMillis())) }
    }
    fun openPlaylist(p: PlaylistE?) { openPl = p; plId.value = p?.id }
    fun deletePlaylist(id: Long) {
        openPlaylist(null)
        viewModelScope.launch(Dispatchers.IO) { dao.clearPlaylist(id); dao.delPlaylist(id) }
    }
}
