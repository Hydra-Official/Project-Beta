package com.pulse.music.`data`.local.db

import androidx.room.EntityInsertAdapter
import androidx.room.RoomDatabase
import androidx.room.coroutines.createFlow
import androidx.room.util.getColumnIndexOrThrow
import androidx.room.util.performSuspending
import androidx.sqlite.SQLiteStatement
import javax.`annotation`.processing.Generated
import kotlin.Boolean
import kotlin.Int
import kotlin.Long
import kotlin.String
import kotlin.Suppress
import kotlin.Unit
import kotlin.collections.List
import kotlin.collections.MutableList
import kotlin.collections.mutableListOf
import kotlin.reflect.KClass
import kotlinx.coroutines.flow.Flow

@Generated(value = ["androidx.room.RoomProcessor"])
@Suppress(names = ["UNCHECKED_CAST", "DEPRECATION", "REDUNDANT_PROJECTION", "REMOVAL"])
public class LibraryDao_Impl(
  __db: RoomDatabase,
) : LibraryDao {
  private val __db: RoomDatabase

  private val __insertAdapterOfTrackEntity: EntityInsertAdapter<TrackEntity>

  private val __insertAdapterOfLikedTrackEntity: EntityInsertAdapter<LikedTrackEntity>
  init {
    this.__db = __db
    this.__insertAdapterOfTrackEntity = object : EntityInsertAdapter<TrackEntity>() {
      protected override fun createQuery(): String = "INSERT OR REPLACE INTO `tracks` (`id`,`title`,`artistName`,`artistId`,`albumTitle`,`albumId`,`durationMs`,`artworkUrl`,`streamUrl`,`genre`,`playCount`,`source`) VALUES (?,?,?,?,?,?,?,?,?,?,?,?)"

      protected override fun bind(statement: SQLiteStatement, entity: TrackEntity) {
        statement.bindText(1, entity.id)
        statement.bindText(2, entity.title)
        statement.bindText(3, entity.artistName)
        val _tmpArtistId: String? = entity.artistId
        if (_tmpArtistId == null) {
          statement.bindNull(4)
        } else {
          statement.bindText(4, _tmpArtistId)
        }
        val _tmpAlbumTitle: String? = entity.albumTitle
        if (_tmpAlbumTitle == null) {
          statement.bindNull(5)
        } else {
          statement.bindText(5, _tmpAlbumTitle)
        }
        val _tmpAlbumId: String? = entity.albumId
        if (_tmpAlbumId == null) {
          statement.bindNull(6)
        } else {
          statement.bindText(6, _tmpAlbumId)
        }
        statement.bindLong(7, entity.durationMs)
        val _tmpArtworkUrl: String? = entity.artworkUrl
        if (_tmpArtworkUrl == null) {
          statement.bindNull(8)
        } else {
          statement.bindText(8, _tmpArtworkUrl)
        }
        statement.bindText(9, entity.streamUrl)
        val _tmpGenre: String? = entity.genre
        if (_tmpGenre == null) {
          statement.bindNull(10)
        } else {
          statement.bindText(10, _tmpGenre)
        }
        statement.bindLong(11, entity.playCount)
        statement.bindText(12, entity.source)
      }
    }
    this.__insertAdapterOfLikedTrackEntity = object : EntityInsertAdapter<LikedTrackEntity>() {
      protected override fun createQuery(): String = "INSERT OR REPLACE INTO `liked_tracks` (`trackId`,`likedAt`) VALUES (?,?)"

      protected override fun bind(statement: SQLiteStatement, entity: LikedTrackEntity) {
        statement.bindText(1, entity.trackId)
        statement.bindLong(2, entity.likedAt)
      }
    }
  }

  public override suspend fun upsertTrack(track: TrackEntity): Unit = performSuspending(__db, false, true) { _connection ->
    __insertAdapterOfTrackEntity.insert(_connection, track)
  }

  public override suspend fun upsertTracks(tracks: List<TrackEntity>): Unit = performSuspending(__db, false, true) { _connection ->
    __insertAdapterOfTrackEntity.insert(_connection, tracks)
  }

  public override suspend fun insertLiked(entity: LikedTrackEntity): Unit = performSuspending(__db, false, true) { _connection ->
    __insertAdapterOfLikedTrackEntity.insert(_connection, entity)
  }

  public override fun observeLikedTrackIds(): Flow<List<String>> {
    val _sql: String = "SELECT trackId FROM liked_tracks"
    return createFlow(__db, false, arrayOf("liked_tracks")) { _connection ->
      val _stmt: SQLiteStatement = _connection.prepare(_sql)
      try {
        val _result: MutableList<String> = mutableListOf()
        while (_stmt.step()) {
          val _item: String
          _item = _stmt.getText(0)
          _result.add(_item)
        }
        _result
      } finally {
        _stmt.close()
      }
    }
  }

  public override fun observeLikedTracks(): Flow<List<TrackEntity>> {
    val _sql: String = """
        |
        |        SELECT t.* FROM tracks t
        |        INNER JOIN liked_tracks l ON t.id = l.trackId
        |        ORDER BY l.likedAt DESC
        |        
        """.trimMargin()
    return createFlow(__db, false, arrayOf("tracks", "liked_tracks")) { _connection ->
      val _stmt: SQLiteStatement = _connection.prepare(_sql)
      try {
        val _columnIndexOfId: Int = getColumnIndexOrThrow(_stmt, "id")
        val _columnIndexOfTitle: Int = getColumnIndexOrThrow(_stmt, "title")
        val _columnIndexOfArtistName: Int = getColumnIndexOrThrow(_stmt, "artistName")
        val _columnIndexOfArtistId: Int = getColumnIndexOrThrow(_stmt, "artistId")
        val _columnIndexOfAlbumTitle: Int = getColumnIndexOrThrow(_stmt, "albumTitle")
        val _columnIndexOfAlbumId: Int = getColumnIndexOrThrow(_stmt, "albumId")
        val _columnIndexOfDurationMs: Int = getColumnIndexOrThrow(_stmt, "durationMs")
        val _columnIndexOfArtworkUrl: Int = getColumnIndexOrThrow(_stmt, "artworkUrl")
        val _columnIndexOfStreamUrl: Int = getColumnIndexOrThrow(_stmt, "streamUrl")
        val _columnIndexOfGenre: Int = getColumnIndexOrThrow(_stmt, "genre")
        val _columnIndexOfPlayCount: Int = getColumnIndexOrThrow(_stmt, "playCount")
        val _columnIndexOfSource: Int = getColumnIndexOrThrow(_stmt, "source")
        val _result: MutableList<TrackEntity> = mutableListOf()
        while (_stmt.step()) {
          val _item: TrackEntity
          val _tmpId: String
          _tmpId = _stmt.getText(_columnIndexOfId)
          val _tmpTitle: String
          _tmpTitle = _stmt.getText(_columnIndexOfTitle)
          val _tmpArtistName: String
          _tmpArtistName = _stmt.getText(_columnIndexOfArtistName)
          val _tmpArtistId: String?
          if (_stmt.isNull(_columnIndexOfArtistId)) {
            _tmpArtistId = null
          } else {
            _tmpArtistId = _stmt.getText(_columnIndexOfArtistId)
          }
          val _tmpAlbumTitle: String?
          if (_stmt.isNull(_columnIndexOfAlbumTitle)) {
            _tmpAlbumTitle = null
          } else {
            _tmpAlbumTitle = _stmt.getText(_columnIndexOfAlbumTitle)
          }
          val _tmpAlbumId: String?
          if (_stmt.isNull(_columnIndexOfAlbumId)) {
            _tmpAlbumId = null
          } else {
            _tmpAlbumId = _stmt.getText(_columnIndexOfAlbumId)
          }
          val _tmpDurationMs: Long
          _tmpDurationMs = _stmt.getLong(_columnIndexOfDurationMs)
          val _tmpArtworkUrl: String?
          if (_stmt.isNull(_columnIndexOfArtworkUrl)) {
            _tmpArtworkUrl = null
          } else {
            _tmpArtworkUrl = _stmt.getText(_columnIndexOfArtworkUrl)
          }
          val _tmpStreamUrl: String
          _tmpStreamUrl = _stmt.getText(_columnIndexOfStreamUrl)
          val _tmpGenre: String?
          if (_stmt.isNull(_columnIndexOfGenre)) {
            _tmpGenre = null
          } else {
            _tmpGenre = _stmt.getText(_columnIndexOfGenre)
          }
          val _tmpPlayCount: Long
          _tmpPlayCount = _stmt.getLong(_columnIndexOfPlayCount)
          val _tmpSource: String
          _tmpSource = _stmt.getText(_columnIndexOfSource)
          _item = TrackEntity(_tmpId,_tmpTitle,_tmpArtistName,_tmpArtistId,_tmpAlbumTitle,_tmpAlbumId,_tmpDurationMs,_tmpArtworkUrl,_tmpStreamUrl,_tmpGenre,_tmpPlayCount,_tmpSource)
          _result.add(_item)
        }
        _result
      } finally {
        _stmt.close()
      }
    }
  }

  public override suspend fun isTrackLiked(trackId: String): Boolean {
    val _sql: String = "SELECT EXISTS(SELECT 1 FROM liked_tracks WHERE trackId = ?)"
    return performSuspending(__db, true, false) { _connection ->
      val _stmt: SQLiteStatement = _connection.prepare(_sql)
      try {
        var _argIndex: Int = 1
        _stmt.bindText(_argIndex, trackId)
        val _result: Boolean
        if (_stmt.step()) {
          val _tmp: Int
          _tmp = _stmt.getLong(0).toInt()
          _result = _tmp != 0
        } else {
          _result = false
        }
        _result
      } finally {
        _stmt.close()
      }
    }
  }

  public override suspend fun deleteLiked(trackId: String) {
    val _sql: String = "DELETE FROM liked_tracks WHERE trackId = ?"
    return performSuspending(__db, false, true) { _connection ->
      val _stmt: SQLiteStatement = _connection.prepare(_sql)
      try {
        var _argIndex: Int = 1
        _stmt.bindText(_argIndex, trackId)
        _stmt.step()
      } finally {
        _stmt.close()
      }
    }
  }

  public override suspend fun updateArtworkIfMissing(trackId: String, artworkUrl: String) {
    val _sql: String = "UPDATE tracks SET artworkUrl = ? WHERE id = ? AND (artworkUrl IS NULL OR artworkUrl = '')"
    return performSuspending(__db, false, true) { _connection ->
      val _stmt: SQLiteStatement = _connection.prepare(_sql)
      try {
        var _argIndex: Int = 1
        _stmt.bindText(_argIndex, artworkUrl)
        _argIndex = 2
        _stmt.bindText(_argIndex, trackId)
        _stmt.step()
      } finally {
        _stmt.close()
      }
    }
  }

  public companion object {
    public fun getRequiredConverters(): List<KClass<*>> = emptyList()
  }
}
