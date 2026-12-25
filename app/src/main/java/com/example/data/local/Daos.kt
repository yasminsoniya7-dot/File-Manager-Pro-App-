package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface FavoriteDao {
    @Query("SELECT * FROM favorites ORDER BY addedAt DESC")
    fun observeAll(): Flow<List<FavoriteEntity>>

    @Query("SELECT EXISTS(SELECT 1 FROM favorites WHERE path = :path)")
    suspend fun isFavorite(path: String): Boolean

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: FavoriteEntity)

    @Query("DELETE FROM favorites WHERE path = :path")
    suspend fun deleteByPath(path: String)
}

@Dao
interface RecentFileDao {
    @Query("SELECT * FROM recent_files ORDER BY openedAt DESC LIMIT 30")
    fun observeRecents(): Flow<List<RecentFileEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: RecentFileEntity)

    @Query("DELETE FROM recent_files WHERE path = :path")
    suspend fun deleteByPath(path: String)

    @Query("DELETE FROM recent_files")
    suspend fun clearAll()
}

@Dao
interface RecycleBinDao {
    @Query("SELECT * FROM recycle_bin ORDER BY deletedAt DESC")
    fun observeAll(): Flow<List<RecycleBinEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(entity: RecycleBinEntity)

    @Query("DELETE FROM recycle_bin WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("DELETE FROM recycle_bin")
    suspend fun clearAll()
}

@Dao
interface FileTagDao {
    @Query("SELECT * FROM file_tags ORDER BY updatedAt DESC")
    fun observeAll(): Flow<List<FileTagEntity>>

    @Query("SELECT * FROM file_tags WHERE path = :path LIMIT 1")
    suspend fun getByPath(path: String): FileTagEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: FileTagEntity)

    @Query("DELETE FROM file_tags WHERE path = :path")
    suspend fun deleteByPath(path: String)
}

@Dao
interface VaultDao {
    @Query("SELECT * FROM vault_items ORDER BY lockedAt DESC")
    fun observeAll(): Flow<List<VaultItemEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(entity: VaultItemEntity)

    @Query("DELETE FROM vault_items WHERE id = :id")
    suspend fun deleteById(id: Long)
}

@Dao
interface SafRootDao {
    @Query("SELECT * FROM saf_roots ORDER BY addedAt DESC")
    fun observeAll(): Flow<List<SafRootEntity>>

    @Query("SELECT * FROM saf_roots ORDER BY addedAt DESC")
    suspend fun getAll(): List<SafRootEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: SafRootEntity)

    @Query("DELETE FROM saf_roots WHERE treeUri = :treeUri")
    suspend fun deleteByUri(treeUri: String)
}

@Dao
interface TransferHistoryDao {
    @Query("SELECT * FROM transfer_history ORDER BY timestamp DESC LIMIT 100")
    fun observeAll(): Flow<List<TransferHistoryEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(entity: TransferHistoryEntity)

    @Query("DELETE FROM transfer_history")
    suspend fun clearAll()
}

