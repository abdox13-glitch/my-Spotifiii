package app.meetune

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Color
import android.widget.RemoteViews
import androidx.core.graphics.ColorUtils
import androidx.core.graphics.drawable.toBitmap
import androidx.palette.graphics.Palette
import coil.imageLoader
import coil.request.ImageRequest
import coil.request.SuccessResult
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class MeeWidget : AppWidgetProvider() {
    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) {
        val pending = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try { WidgetUpdater.render(context.applicationContext) } finally { pending.finish() }
        }
    }
}

object WidgetUpdater {
    private const val PREFS = "widget"

    suspend fun update(ctx: Context, title: String?, artist: String?, art: String?, playing: Boolean) {
        ctx.getSharedPreferences(PREFS, 0).edit().putString("t", title).putString("a", artist)
            .putString("u", art).putBoolean("p", playing).apply()
        render(ctx)
    }

    suspend fun render(ctx: Context) {
        val mgr = AppWidgetManager.getInstance(ctx)
        val ids = mgr.getAppWidgetIds(ComponentName(ctx, MeeWidget::class.java))
        if (ids.isEmpty()) return
        val sp = ctx.getSharedPreferences(PREFS, 0)
        var bmp: Bitmap? = null
        sp.getString("u", null)?.let { url ->
            val r = ctx.imageLoader.execute(ImageRequest.Builder(ctx).data(url).allowHardware(false).size(240).build())
            bmp = (r as? SuccessResult)?.drawable?.toBitmap()
        }
        val fallback = 0xFFF3B6A0.toInt()
        val tint = bmp?.let { b -> Palette.from(b).generate().let { it.getLightVibrantColor(it.getVibrantColor(fallback)) } } ?: fallback
        val glass = ColorUtils.setAlphaComponent(ColorUtils.blendARGB(Color.WHITE, tint, 0.22f), 0xCC)
        val flags = PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        val rv = RemoteViews(ctx.packageName, R.layout.widget_meetune)
        rv.setInt(R.id.w_bg, "setColorFilter", glass)
        rv.setTextViewText(R.id.w_title, sp.getString("t", null) ?: "MeeTune")
        rv.setTextViewText(R.id.w_artist, sp.getString("a", null) ?: "Nothing playing")
        bmp?.let { rv.setImageViewBitmap(R.id.w_art, it) }
        rv.setImageViewResource(R.id.w_play, if (sp.getBoolean("p", false)) R.drawable.ic_w_pause else R.drawable.ic_w_play)
        rv.setOnClickPendingIntent(R.id.w_play,
            PendingIntent.getService(ctx, 1, Intent(ctx, PlayerService::class.java).setAction(PlayerService.ACTION_TOGGLE), flags))
        rv.setOnClickPendingIntent(R.id.w_next,
            PendingIntent.getService(ctx, 2, Intent(ctx, PlayerService::class.java).setAction(PlayerService.ACTION_NEXT), flags))
        rv.setOnClickPendingIntent(R.id.w_art,
            PendingIntent.getActivity(ctx, 3, Intent(ctx, MainActivity::class.java).putExtra("player", true)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP), flags))
        mgr.updateAppWidget(ids, rv)
    }
}
