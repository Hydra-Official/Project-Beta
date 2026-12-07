package com.pulse.music.`data`.local.db

import androidx.room.EntityInsertAdapter
import androidx.room.RoomDatabase
import androidx.room.coroutines.createFlow
import androidx.room.util.getColumnIndexOrThrow
import androidx.room.util.performSuspending
import androidx.sqlite.SQLiteStatement
import javax.`annotation`.processing.Generated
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
public class HistoryDao_Impl(
  __db: RoomDatabase,
) : HistoryDao {
  private val __db: RoomDatabase

  private val __insertAdapterOfRecentlyPlayedEntity: EntityInsertAdapter<RecentlyPlayedEntity>
  init {
    this.__db = __db
    this.__insertAdapterOfRecentlyPlayedEntity = object : EntityInsertAdapter<RecentlyPlayedEntity>() {
      protected override fun createQuery(): String = "INSERT OR REPLACE INTO `recently_played` (`trackId`,`playedAt`) VALUES (?,?)"

      protected override fun bind(statement: SQLiteStatement, entity: RecentlyPlayedEntity) {
        statement.bindText(1, entity.trackId)
        statement.bindLong(2, entity.playedAt)
      }
    }
  }

  public override suspend fun upsertRecentlyPlayed(entity: RecentlyPlayedEntity): Unit = performSuspending(__db, false, true) { _connection ->
    __insertAdapterOfRecentlyPlayedEntity.insert(_connection, entity)
  }

  public override fun observeRecentlyPlayed(limit: Int): Flow<List<TrackEntity>> {
    val _sql: String = """
        |
        |        SELECT t.* FROM tracks t
        |        INNER JOIN recently_played rp ON t.id = rp.trackId
        |        ORDER BY rp.playedAt DESC
        |        LIMIT ?
        |        
        """.trimMargin()
    return createFlow(__db, false, arrayOf("tracks", "recently_played")) { _connection ->
      val _stmt: SQLiteStatement = _connection.prepare(_sql)
      try {
        var _argIndex: Int = 1
        _stmt.bindLong(_argIndex, limit.toLong())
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

  public override suspend fun trimHistory() {
    val _sql: String = """
        |
        |        DELETE FROM recently_played
        |        WHERE trackId NOT IN (
        |            SELECT trackId FROM recently_played ORDER BY playedAt DESC LIMIT 50
        |        )
        |        
        """.trimMargin()
    return performSuspending(__db, false, true) { _connection ->
      val _stmt: SQLiteStatement = _connection.prepare(_sql)
      try {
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
