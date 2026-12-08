package com.pulse.music.`data`.local.db

import androidx.room.InvalidationTracker
import androidx.room.RoomOpenDelegate
import androidx.room.migration.AutoMigrationSpec
import androidx.room.migration.Migration
import androidx.room.util.TableInfo
import androidx.room.util.TableInfo.Companion.read
import androidx.room.util.dropFtsSyncTriggers
import androidx.sqlite.SQLiteConnection
import androidx.sqlite.execSQL
import javax.`annotation`.processing.Generated
import kotlin.Lazy
import kotlin.String
import kotlin.Suppress
import kotlin.collections.List
import kotlin.collections.Map
import kotlin.collections.MutableList
import kotlin.collections.MutableMap
import kotlin.collections.MutableSet
import kotlin.collections.Set
import kotlin.collections.mutableListOf
import kotlin.collections.mutableMapOf
import kotlin.collections.mutableSetOf
import kotlin.reflect.KClass

@Generated(value = ["androidx.room.RoomProcessor"])
@Suppress(names = ["UNCHECKED_CAST", "DEPRECATION", "REDUNDANT_PROJECTION", "REMOVAL"])
public class PulseDatabase_Impl : PulseDatabase() {
  private val _libraryDao: Lazy<LibraryDao> = lazy {
    LibraryDao_Impl(this)
  }

  private val _playlistDao: Lazy<PlaylistDao> = lazy {
    PlaylistDao_Impl(this)
  }

  private val _historyDao: Lazy<HistoryDao> = lazy {
    HistoryDao_Impl(this)
  }

  private val _lyricsDao: Lazy<LyricsDao> = lazy {
    LyricsDao_Impl(this)
  }

  private val _artworkCacheDao: Lazy<ArtworkCacheDao> = lazy {
    ArtworkCacheDao_Impl(this)
  }

  protected override fun createOpenDelegate(): RoomOpenDelegate {
    val _openDelegate: RoomOpenDelegate = object : RoomOpenDelegate(2, "2217c83ed72cfcc5bf830ec688e2446b", "f2db3797e9e01db1173508dc5673777b") {
      public override fun createAllTables(connection: SQLiteConnection) {
        connection.execSQL("CREATE TABLE IF NOT EXISTS `tracks` (`id` TEXT NOT NULL, `title` TEXT NOT NULL, `artistName` TEXT NOT NULL, `artistId` TEXT, `albumTitle` TEXT, `albumId` TEXT, `durationMs` INTEGER NOT NULL, `artworkUrl` TEXT, `streamUrl` TEXT NOT NULL, `genre` TEXT, `playCount` INTEGER NOT NULL, `source` TEXT NOT NULL, PRIMARY KEY(`id`))")
        connection.execSQL("CREATE TABLE IF NOT EXISTS `liked_tracks` (`trackId` TEXT NOT NULL, `likedAt` INTEGER NOT NULL, PRIMARY KEY(`trackId`))")
        connection.execSQL("CREATE TABLE IF NOT EXISTS `playlists` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `name` TEXT NOT NULL, `description` TEXT NOT NULL, `createdAt` INTEGER NOT NULL, `updatedAt` INTEGER NOT NULL)")
        connection.execSQL("CREATE TABLE IF NOT EXISTS `playlist_tracks` (`playlistId` INTEGER NOT NULL, `trackId` TEXT NOT NULL, `position` INTEGER NOT NULL, `addedAt` INTEGER NOT NULL, PRIMARY KEY(`playlistId`, `trackId`), FOREIGN KEY(`playlistId`) REFERENCES `playlists`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE , FOREIGN KEY(`trackId`) REFERENCES `tracks`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE )")
        connection.execSQL("CREATE INDEX IF NOT EXISTS `index_playlist_tracks_playlistId` ON `playlist_tracks` (`playlistId`)")
        connection.execSQL("CREATE INDEX IF NOT EXISTS `index_playlist_tracks_trackId` ON `playlist_tracks` (`trackId`)")
        connection.execSQL("CREATE TABLE IF NOT EXISTS `recently_played` (`trackId` TEXT NOT NULL, `playedAt` INTEGER NOT NULL, PRIMARY KEY(`trackId`))")
        connection.execSQL("CREATE TABLE IF NOT EXISTS `lyrics_cache` (`trackId` TEXT NOT NULL, `syncedLyrics` TEXT, `plainLyrics` TEXT, `isInstrumental` INTEGER NOT NULL, `found` INTEGER NOT NULL, `fetchedAt` INTEGER NOT NULL, PRIMARY KEY(`trackId`))")
        connection.execSQL("CREATE TABLE IF NOT EXISTS `artwork_cache` (`lookupKey` TEXT NOT NULL, `artworkUrl` TEXT, `fetchedAt` INTEGER NOT NULL, PRIMARY KEY(`lookupKey`))")
        connection.execSQL("CREATE TABLE IF NOT EXISTS room_master_table (id INTEGER PRIMARY KEY,identity_hash TEXT)")
        connection.execSQL("INSERT OR REPLACE INTO room_master_table (id,identity_hash) VALUES(42, '2217c83ed72cfcc5bf830ec688e2446b')")
      }

      public override fun dropAllTables(connection: SQLiteConnection) {
        connection.execSQL("DROP TABLE IF EXISTS `tracks`")
        connection.execSQL("DROP TABLE IF EXISTS `liked_tracks`")
        connection.execSQL("DROP TABLE IF EXISTS `playlists`")
        connection.execSQL("DROP TABLE IF EXISTS `playlist_tracks`")
        connection.execSQL("DROP TABLE IF EXISTS `recently_played`")
        connection.execSQL("DROP TABLE IF EXISTS `lyrics_cache`")
        connection.execSQL("DROP TABLE IF EXISTS `artwork_cache`")
      }

      public override fun onCreate(connection: SQLiteConnection) {
      }

      public override fun onOpen(connection: SQLiteConnection) {
        connection.execSQL("PRAGMA foreign_keys = ON")
        internalInitInvalidationTracker(connection)
      }

      public override fun onPreMigrate(connection: SQLiteConnection) {
        dropFtsSyncTriggers(connection)
      }

      public override fun onPostMigrate(connection: SQLiteConnection) {
      }

      public override fun onValidateSchema(connection: SQLiteConnection): RoomOpenDelegate.ValidationResult {
        val _columnsTracks: MutableMap<String, TableInfo.Column> = mutableMapOf()
        _columnsTracks.put("id", TableInfo.Column("id", "TEXT", true, 1, null, TableInfo.CREATED_FROM_ENTITY))
        _columnsTracks.put("title", TableInfo.Column("title", "TEXT", true, 0, null, TableInfo.CREATED_FROM_ENTITY))
        _columnsTracks.put("artistName", TableInfo.Column("artistName", "TEXT", true, 0, null, TableInfo.CREATED_FROM_ENTITY))
        _columnsTracks.put("artistId", TableInfo.Column("artistId", "TEXT", false, 0, null, TableInfo.CREATED_FROM_ENTITY))
        _columnsTracks.put("albumTitle", TableInfo.Column("albumTitle", "TEXT", false, 0, null, TableInfo.CREATED_FROM_ENTITY))
        _columnsTracks.put("albumId", TableInfo.Column("albumId", "TEXT", false, 0, null, TableInfo.CREATED_FROM_ENTITY))
        _columnsTracks.put("durationMs", TableInfo.Column("durationMs", "INTEGER", true, 0, null, TableInfo.CREATED_FROM_ENTITY))
        _columnsTracks.put("artworkUrl", TableInfo.Column("artworkUrl", "TEXT", false, 0, null, TableInfo.CREATED_FROM_ENTITY))
        _columnsTracks.put("streamUrl", TableInfo.Column("streamUrl", "TEXT", true, 0, null, TableInfo.CREATED_FROM_ENTITY))
        _columnsTracks.put("genre", TableInfo.Column("genre", "TEXT", false, 0, null, TableInfo.CREATED_FROM_ENTITY))
        _columnsTracks.put("playCount", TableInfo.Column("playCount", "INTEGER", true, 0, null, TableInfo.CREATED_FROM_ENTITY))
        _columnsTracks.put("source", TableInfo.Column("source", "TEXT", true, 0, null, TableInfo.CREATED_FROM_ENTITY))
        val _foreignKeysTracks: MutableSet<TableInfo.ForeignKey> = mutableSetOf()
        val _indicesTracks: MutableSet<TableInfo.Index> = mutableSetOf()
        val _infoTracks: TableInfo = TableInfo("tracks", _columnsTracks, _foreignKeysTracks, _indicesTracks)
        val _existingTracks: TableInfo = read(connection, "tracks")
        if (!_infoTracks.equals(_existingTracks)) {
          return RoomOpenDelegate.ValidationResult(false, """
              |tracks(com.pulse.music.data.local.db.TrackEntity).
              | Expected:
              |""".trimMargin() + _infoTracks + """
              |
              | Found:
              |""".trimMargin() + _existingTracks)
        }
        val _columnsLikedTracks: MutableMap<String, TableInfo.Column> = mutableMapOf()
        _columnsLikedTracks.put("trackId", TableInfo.Column("trackId", "TEXT", true, 1, null, TableInfo.CREATED_FROM_ENTITY))
        _columnsLikedTracks.put("likedAt", TableInfo.Column("likedAt", "INTEGER", true, 0, null, TableInfo.CREATED_FROM_ENTITY))
        val _foreignKeysLikedTracks: MutableSet<TableInfo.ForeignKey> = mutableSetOf()
        val _indicesLikedTracks: MutableSet<TableInfo.Index> = mutableSetOf()
        val _infoLikedTracks: TableInfo = TableInfo("liked_tracks", _columnsLikedTracks, _foreignKeysLikedTracks, _indicesLikedTracks)
        val _existingLikedTracks: TableInfo = read(connection, "liked_tracks")
        if (!_infoLikedTracks.equals(_existingLikedTracks)) {
          return RoomOpenDelegate.ValidationResult(false, """
              |liked_tracks(com.pulse.music.data.local.db.LikedTrackEntity).
              | Expected:
              |""".trimMargin() + _infoLikedTracks + """
              |
              | Found:
              |""".trimMargin() + _existingLikedTracks)
        }
        val _columnsPlaylists: MutableMap<String, TableInfo.Column> = mutableMapOf()
        _columnsPlaylists.put("id", TableInfo.Column("id", "INTEGER", true, 1, null, TableInfo.CREATED_FROM_ENTITY))
        _columnsPlaylists.put("name", TableInfo.Column("name", "TEXT", true, 0, null, TableInfo.CREATED_FROM_ENTITY))
        _columnsPlaylists.put("description", TableInfo.Column("description", "TEXT", true, 0, null, TableInfo.CREATED_FROM_ENTITY))
        _columnsPlaylists.put("createdAt", TableInfo.Column("createdAt", "INTEGER", true, 0, null, TableInfo.CREATED_FROM_ENTITY))
        _columnsPlaylists.put("updatedAt", TableInfo.Column("updatedAt", "INTEGER", true, 0, null, TableInfo.CREATED_FROM_ENTITY))
        val _foreignKeysPlaylists: MutableSet<TableInfo.ForeignKey> = mutableSetOf()
        val _indicesPlaylists: MutableSet<TableInfo.Index> = mutableSetOf()
        val _infoPlaylists: TableInfo = TableInfo("playlists", _columnsPlaylists, _foreignKeysPlaylists, _indicesPlaylists)
        val _existingPlaylists: TableInfo = read(connection, "playlists")
        if (!_infoPlaylists.equals(_existingPlaylists)) {
          return RoomOpenDelegate.ValidationResult(false, """
              |playlists(com.pulse.music.data.local.db.PlaylistEntity).
              | Expected:
              |""".trimMargin() + _infoPlaylists + """
              |
              | Found:
              |""".trimMargin() + _existingPlaylists)
        }
        val _columnsPlaylistTracks: MutableMap<String, TableInfo.Column> = mutableMapOf()
        _columnsPlaylistTracks.put("playlistId", TableInfo.Column("playlistId", "INTEGER", true, 1, null, TableInfo.CREATED_FROM_ENTITY))
        _columnsPlaylistTracks.put("trackId", TableInfo.Column("trackId", "TEXT", true, 2, null, TableInfo.CREATED_FROM_ENTITY))
        _columnsPlaylistTracks.put("position", TableInfo.Column("position", "INTEGER", true, 0, null, TableInfo.CREATED_FROM_ENTITY))
        _columnsPlaylistTracks.put("addedAt", TableInfo.Column("addedAt", "INTEGER", true, 0, null, TableInfo.CREATED_FROM_ENTITY))
        val _foreignKeysPlaylistTracks: MutableSet<TableInfo.ForeignKey> = mutableSetOf()
        _foreignKeysPlaylistTracks.add(TableInfo.ForeignKey("playlists", "CASCADE", "NO ACTION", listOf("playlistId"), listOf("id")))
        _foreignKeysPlaylistTracks.add(TableInfo.ForeignKey("tracks", "CASCADE", "NO ACTION", listOf("trackId"), listOf("id")))
        val _indicesPlaylistTracks: MutableSet<TableInfo.Index> = mutableSetOf()
        _indicesPlaylistTracks.add(TableInfo.Index("index_playlist_tracks_playlistId", false, listOf("playlistId"), listOf("ASC")))
        _indicesPlaylistTracks.add(TableInfo.Index("index_playlist_tracks_trackId", false, listOf("trackId"), listOf("ASC")))
        val _infoPlaylistTracks: TableInfo = TableInfo("playlist_tracks", _columnsPlaylistTracks, _foreignKeysPlaylistTracks, _indicesPlaylistTracks)
        val _existingPlaylistTracks: TableInfo = read(connection, "playlist_tracks")
        if (!_infoPlaylistTracks.equals(_existingPlaylistTracks)) {
          return RoomOpenDelegate.ValidationResult(false, """
              |playlist_tracks(com.pulse.music.data.local.db.PlaylistTrackEntity).
              | Expected:
              |""".trimMargin() + _infoPlaylistTracks + """
              |
              | Found:
              |""".trimMargin() + _existingPlaylistTracks)
        }
        val _columnsRecentlyPlayed: MutableMap<String, TableInfo.Column> = mutableMapOf()
        _columnsRecentlyPlayed.put("trackId", TableInfo.Column("trackId", "TEXT", true, 1, null, TableInfo.CREATED_FROM_ENTITY))
        _columnsRecentlyPlayed.put("playedAt", TableInfo.Column("playedAt", "INTEGER", true, 0, null, TableInfo.CREATED_FROM_ENTITY))
        val _foreignKeysRecentlyPlayed: MutableSet<TableInfo.ForeignKey> = mutableSetOf()
        val _indicesRecentlyPlayed: MutableSet<TableInfo.Index> = mutableSetOf()
        val _infoRecentlyPlayed: TableInfo = TableInfo("recently_played", _columnsRecentlyPlayed, _foreignKeysRecentlyPlayed, _indicesRecentlyPlayed)
        val _existingRecentlyPlayed: TableInfo = read(connection, "recently_played")
        if (!_infoRecentlyPlayed.equals(_existingRecentlyPlayed)) {
          return RoomOpenDelegate.ValidationResult(false, """
              |recently_played(com.pulse.music.data.local.db.RecentlyPlayedEntity).
              | Expected:
              |""".trimMargin() + _infoRecentlyPlayed + """
              |
              | Found:
              |""".trimMargin() + _existingRecentlyPlayed)
        }
        val _columnsLyricsCache: MutableMap<String, TableInfo.Column> = mutableMapOf()
        _columnsLyricsCache.put("trackId", TableInfo.Column("trackId", "TEXT", true, 1, null, TableInfo.CREATED_FROM_ENTITY))
        _columnsLyricsCache.put("syncedLyrics", TableInfo.Column("syncedLyrics", "TEXT", false, 0, null, TableInfo.CREATED_FROM_ENTITY))
        _columnsLyricsCache.put("plainLyrics", TableInfo.Column("plainLyrics", "TEXT", false, 0, null, TableInfo.CREATED_FROM_ENTITY))
        _columnsLyricsCache.put("isInstrumental", TableInfo.Column("isInstrumental", "INTEGER", true, 0, null, TableInfo.CREATED_FROM_ENTITY))
        _columnsLyricsCache.put("found", TableInfo.Column("found", "INTEGER", true, 0, null, TableInfo.CREATED_FROM_ENTITY))
        _columnsLyricsCache.put("fetchedAt", TableInfo.Column("fetchedAt", "INTEGER", true, 0, null, TableInfo.CREATED_FROM_ENTITY))
        val _foreignKeysLyricsCache: MutableSet<TableInfo.ForeignKey> = mutableSetOf()
        val _indicesLyricsCache: MutableSet<TableInfo.Index> = mutableSetOf()
        val _infoLyricsCache: TableInfo = TableInfo("lyrics_cache", _columnsLyricsCache, _foreignKeysLyricsCache, _indicesLyricsCache)
        val _existingLyricsCache: TableInfo = read(connection, "lyrics_cache")
        if (!_infoLyricsCache.equals(_existingLyricsCache)) {
          return RoomOpenDelegate.ValidationResult(false, """
              |lyrics_cache(com.pulse.music.data.local.db.LyricsEntity).
              | Expected:
              |""".trimMargin() + _infoLyricsCache + """
              |
              | Found:
              |""".trimMargin() + _existingLyricsCache)
        }
        val _columnsArtworkCache: MutableMap<String, TableInfo.Column> = mutableMapOf()
        _columnsArtworkCache.put("lookupKey", TableInfo.Column("lookupKey", "TEXT", true, 1, null, TableInfo.CREATED_FROM_ENTITY))
        _columnsArtworkCache.put("artworkUrl", TableInfo.Column("artworkUrl", "TEXT", false, 0, null, TableInfo.CREATED_FROM_ENTITY))
        _columnsArtworkCache.put("fetchedAt", TableInfo.Column("fetchedAt", "INTEGER", true, 0, null, TableInfo.CREATED_FROM_ENTITY))
        val _foreignKeysArtworkCache: MutableSet<TableInfo.ForeignKey> = mutableSetOf()
        val _indicesArtworkCache: MutableSet<TableInfo.Index> = mutableSetOf()
        val _infoArtworkCache: TableInfo = TableInfo("artwork_cache", _columnsArtworkCache, _foreignKeysArtworkCache, _indicesArtworkCache)
        val _existingArtworkCache: TableInfo = read(connection, "artwork_cache")
        if (!_infoArtworkCache.equals(_existingArtworkCache)) {
          return RoomOpenDelegate.ValidationResult(false, """
              |artwork_cache(com.pulse.music.data.local.db.ArtworkCacheEntity).
              | Expected:
              |""".trimMargin() + _infoArtworkCache + """
              |
              | Found:
              |""".trimMargin() + _existingArtworkCache)
        }
        return RoomOpenDelegate.ValidationResult(true, null)
      }
    }
    return _openDelegate
  }

  protected override fun createInvalidationTracker(): InvalidationTracker {
    val _shadowTablesMap: MutableMap<String, String> = mutableMapOf()
    val _viewTables: MutableMap<String, Set<String>> = mutableMapOf()
    return InvalidationTracker(this, _shadowTablesMap, _viewTables, "tracks", "liked_tracks", "playlists", "playlist_tracks", "recently_played", "lyrics_cache", "artwork_cache")
  }

  public override fun clearAllTables() {
    super.performClear(true, "tracks", "liked_tracks", "playlists", "playlist_tracks", "recently_played", "lyrics_cache", "artwork_cache")
  }

  protected override fun getRequiredTypeConverterClasses(): Map<KClass<*>, List<KClass<*>>> {
    val _typeConvertersMap: MutableMap<KClass<*>, List<KClass<*>>> = mutableMapOf()
    _typeConvertersMap.put(LibraryDao::class, LibraryDao_Impl.getRequiredConverters())
    _typeConvertersMap.put(PlaylistDao::class, PlaylistDao_Impl.getRequiredConverters())
    _typeConvertersMap.put(HistoryDao::class, HistoryDao_Impl.getRequiredConverters())
    _typeConvertersMap.put(LyricsDao::class, LyricsDao_Impl.getRequiredConverters())
    _typeConvertersMap.put(ArtworkCacheDao::class, ArtworkCacheDao_Impl.getRequiredConverters())
    return _typeConvertersMap
  }

  public override fun getRequiredAutoMigrationSpecClasses(): Set<KClass<out AutoMigrationSpec>> {
    val _autoMigrationSpecsSet: MutableSet<KClass<out AutoMigrationSpec>> = mutableSetOf()
    return _autoMigrationSpecsSet
  }

  public override fun createAutoMigrations(autoMigrationSpecs: Map<KClass<out AutoMigrationSpec>, AutoMigrationSpec>): List<Migration> {
    val _autoMigrations: MutableList<Migration> = mutableListOf()
    return _autoMigrations
  }

  public override fun libraryDao(): LibraryDao = _libraryDao.value

  public override fun playlistDao(): PlaylistDao = _playlistDao.value

  public override fun historyDao(): HistoryDao = _historyDao.value

  public override fun lyricsDao(): LyricsDao = _lyricsDao.value

  public override fun artworkCacheDao(): ArtworkCacheDao = _artworkCacheDao.value
}
