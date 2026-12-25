package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [
        FavoriteEntity::class,
        RecentFileEntity::class,
        RecycleBinEntity::class,
        FileTagEntity::class,
        VaultItemEntity::class,
        SafRootEntity::class,
        TransferHistoryEntity::class
    ],
    version = 2,
    exportSchema = false
)
abstract class FileMasterDatabase : RoomDatabase() {
    abstract fun favoriteDao(): FavoriteDao
    abstract fun recentFileDao(): RecentFileDao
    abstract fun recycleBinDao(): RecycleBinDao
    abstract fun fileTagDao(): FileTagDao
    abstract fun vaultDao(): VaultDao
    abstract fun safRootDao(): SafRootDao
    abstract fun transferHistoryDao(): TransferHistoryDao

    companion object {
        @Volatile
        private var INSTANCE: FileMasterDatabase? = null

        fun getInstance(context: Context): FileMasterDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    FileMasterDatabase::class.java,
                    "filemaster_pro.db"
                ).fallbackToDestructiveMigration(dropAllTables = true).build().also { INSTANCE = it }
            }
        }
    }
}
