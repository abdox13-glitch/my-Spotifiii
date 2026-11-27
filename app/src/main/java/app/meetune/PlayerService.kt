package app.meetune

import android.content.Intent
import android.net.Uri
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DefaultDataSource
import androidx.media3.datasource.ResolvingDataSource
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSessionService
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

@UnstableApi
class PlayerService : MediaSessionService() {
    private var session: MediaSession? = null
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onCreate() {
        super.onCreate()
        val ds = ResolvingDataSource.Factory(DefaultDataSource.Factory(this)) { spec ->
            val id = spec.uri.getQueryParameter("v")
            if (id == null || spec.uri.host?.contains("googlevideo") == true) spec
            else spec.withUri(Uri.parse(Repo.audioUrl(id)))
        }
        val player = ExoPlayer.Builder(this)
            .setMediaSourceFactory(DefaultMediaSourceFactory(ds))
            .setAudioAttributes(
                AudioAttributes.Builder().setUsage(C.USAGE_MEDIA).setContentType(C.AUDIO_CONTENT_TYPE_MUSIC).build(), true)
            .setHandleAudioBecomingNoisy(true)
            .build()
        player.addListener(object : Player.Listener {
            override fun onIsPlayingChanged(isPlaying: Boolean) = push(player.currentMediaItem, isPlaying)
            override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) = push(mediaItem, player.isPlaying)
        })
        session = MediaSession.Builder(this, player).build()
    }

    private fun push(item: MediaItem?, playing: Boolean) {
        val m = item?.mediaMetadata
        val title = m?.title?.toString(); val artist = m?.artist?.toString(); val art = m?.artworkUri?.toString()
        scope.launch { WidgetUpdater.update(applicationContext, title, artist, art, playing) }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val p = session?.player
        when (intent?.action) {
            ACTION_TOGGLE -> p?.let { if (it.isPlaying) it.pause() else it.play() }
            ACTION_NEXT -> p?.seekToNextMediaItem()
        }
        return super.onStartCommand(intent, flags, startId)
    }

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo) = session

    override fun onDestroy() {
        scope.cancel()
        session?.run { player.release(); release() }
        session = null
        super.onDestroy()
    }

    companion object {
        const val ACTION_TOGGLE = "app.meetune.TOGGLE"
        const val ACTION_NEXT = "app.meetune.NEXT"
    }
}
