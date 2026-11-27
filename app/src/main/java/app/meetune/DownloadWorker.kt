package app.meetune

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.io.IOException

class DownloadWorker(ctx: Context, p: WorkerParameters) : CoroutineWorker(ctx, p) {
    private val http = OkHttpClient()

    override suspend fun doWork(): Result = withContext(Dispatchers.IO) {
        val id = inputData.getString("id") ?: return@withContext Result.failure()
        try {
            val dir = File(applicationContext.filesDir, "dl").apply { mkdirs() }
            val out = File(dir, "$id.audio")
            val url = Repo.audioUrl(id)
            var start = 0L
            var total = -1L
            out.outputStream().use { o ->
                while (total < 0 || start < total) {
                    val req = Request.Builder().url(url).header("Range", "bytes=$start-${start + CHUNK - 1}").build()
                    http.newCall(req).execute().use { r ->
                        if (!r.isSuccessful) throw IOException("HTTP ${r.code}")
                        if (total < 0) total = r.header("Content-Range")?.substringAfter('/')?.toLongOrNull()
                            ?: r.body!!.contentLength()
                        start += r.body!!.byteStream().copyTo(o)
                    }
                    if (total > 0) setProgress(workDataOf("p" to (start * 100 / total).toInt()))
                }
            }
            MeeDb.get(applicationContext).dao().setFile(id, out.absolutePath)
            Result.success()
        } catch (e: Exception) {
            Repo.invalidate(id)
            if (runAttemptCount < 2) Result.retry() else Result.failure()
        }
    }

    companion object { private const val CHUNK = 1_048_576L }
}
