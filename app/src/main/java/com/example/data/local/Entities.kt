package com.example.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "favorites")
data class FavoriteEntity(
    @PrimaryKey val path: String,
    val name: String,
    val contentUri: String? = null,
    val isDirectory: Boolean,
    val isSaf: Boolean = false,
    val safTreeUri: String? = null,
    val addedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "recent_files")
data class RecentFileEntity(
    @PrimaryKey val path: String,
    val name: String,
    val contentUri: String? = null,
    val sizeBytes: Long,
    val mimeType: String,
    val extension: String,
    val openedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "recycle_bin")
data class RecycleBinEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val originalName: String,
    val originalPath: String,
    val trashPath: String,
    val sizeBytes: Long,
    val mimeType: String,
    val isDirectory: Boolean,
    val deletedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "file_tags")
data class FileTagEntity(
    @PrimaryKey val path: String,
    val tagLabel: String = "",
    val tagColorHex: Long = 0xFF1C9A5AL,
    val note: String = "",
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "vault_items")
data class VaultItemEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val originalName: String,
    val originalPath: String,
    val vaultFileName: String,
    val vaultPath: String,
    val sizeBytes: Long,
    val mimeType: String,
    val extension: String,
    val lockedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "saf_roots")
data class SafRootEntity(
    @PrimaryKey val treeUri: String,
    val displayName: String,
    val isSdCard: Boolean = false,
    val addedAt: Long = System.currentTimeMillis()
)
