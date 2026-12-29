package com.dipti.ariwall.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [WallpaperEntity::class],
    version = 1,
    exportSchema = false,
)
abstract class AriWallDatabase : RoomDatabase() {
    abstract fun wallpaperDao(): WallpaperDao

    companion object {
        private const val DB_NAME = "ariwall.db"

        fun create(context: Context): AriWallDatabase {
            return Room.databaseBuilder(
                context.applicationContext,
                AriWallDatabase::class.java,
                DB_NAME,
            )
                .fallbackToDestructiveMigration(dropAllTables = true)
                .build()
        }
    }
}
