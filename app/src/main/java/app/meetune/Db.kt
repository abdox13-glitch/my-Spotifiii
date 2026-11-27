package app.meetune

import android.content.Context
import androidx.room.*
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "songs")
data class SongE(
    @PrimaryKey val id: String, val title: String, val artist: String, val art: String?, val durationSec: Long,
    val liked: Boolean = false, val likedAt: Long = 0, val playedAt: Long = 0, val file: String? = null)

fun SongE.toSong() = Song(id, title, artist, art, durationSec, file)
fun Song.toE() = SongE(id, title, artist, art, durationSec, file = file)

@Entity(tableName = "playlists")
data class PlaylistE(@PrimaryKey(autoGenerate = true) val id: Long = 0, val name: String)

@Entity(tableName = "playlist_songs", primaryKeys = ["playlistId", "songId"])
data class PlaylistSongE(val playlistId: Long, val songId: String, val addedAt: Long)

@Dao
interface MeeDao {
    @Insert(onConflict = OnConflictStrategy.IGNORE) suspend fun ignore(s: SongE)
    @Query("UPDATE songs SET liked=:l, likedAt=:t WHERE id=:id") suspend fun setLiked(id: String, l: Boolean, t: Long)
    @Query("UPDATE songs SET playedAt=:t WHERE id=:id") suspend fun setPlayed(id: String, t: Long)
    @Query("UPDATE songs SET file=:f WHERE id=:id") suspend fun setFile(id: String, f: String?)
    @Query("SELECT * FROM songs WHERE liked=1 ORDER BY likedAt DESC") fun liked(): Flow<List<SongE>>
    @Query("SELECT * FROM songs WHERE playedAt>0 ORDER BY playedAt DESC LIMIT 50") fun history(): Flow<List<SongE>>
    @Query("SELECT * FROM songs WHERE file IS NOT NULL") fun downloads(): Flow<List<SongE>>
    @Query("SELECT * FROM playlists ORDER BY id DESC") fun playlists(): Flow<List<PlaylistE>>
    @Insert suspend fun newPlaylist(p: PlaylistE): Long
    @Insert(onConflict = OnConflictStrategy.IGNORE) suspend fun addTo(r: PlaylistSongE)
    @Query("DELETE FROM playlists WHERE id=:id") suspend fun delPlaylist(id: Long)
    @Query("DELETE FROM playlist_songs WHERE playlistId=:id") suspend fun clearPlaylist(id: Long)
    @Query("SELECT s.* FROM songs s JOIN playlist_songs p ON s.id=p.songId WHERE p.playlistId=:pid ORDER BY p.addedAt")
    fun playlistSongs(pid: Long): Flow<List<SongE>>
}

@Database(entities = [SongE::class, PlaylistE::class, PlaylistSongE::class], version = 1, exportSchema = false)
abstract class MeeDb : RoomDatabase() {
    abstract fun dao(): MeeDao
    companion object {
        @Volatile private var inst: MeeDb? = null
        fun get(c: Context): MeeDb = inst ?: synchronized(this) {
            inst ?: Room.databaseBuilder(c.applicationContext, MeeDb::class.java, "meetune.db").build().also { inst = it }
        }
    }
}
