package com.dipti.ariwall.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.dipti.ariwall.domain.model.WallpaperAlbum

@Database(
    entities = [
        WallpaperEntity::class,
        WallpaperAlbumEntity::class,
        GitHubTreeCacheEntity::class,
        TasteWeightEntity::class,
        RotationHistoryEntity::class,
    ],
    version = 5,
    exportSchema = false,
)
abstract class AriWallDatabase : RoomDatabase() {
    abstract fun wallpaperDao(): WallpaperDao
    abstract fun wallpaperAlbumDao(): WallpaperAlbumDao
    abstract fun gitHubTreeCacheDao(): GitHubTreeCacheDao
    abstract fun tasteDao(): TasteDao

    companion object {
        private const val DB_NAME = "ariwall.db"

        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `wallpaper_albums` (
                        `id` TEXT NOT NULL,
                        `name` TEXT NOT NULL,
                        `url` TEXT NOT NULL,
                        `is_enabled` INTEGER NOT NULL,
                        `is_default` INTEGER NOT NULL,
                        `sort_order` INTEGER NOT NULL,
                        `last_synced_at_ms` INTEGER,
                        `item_count` INTEGER NOT NULL,
                        `last_error` TEXT,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent()
                )

                val album1Id = WallpaperAlbum.DEFAULT_ALBUM_1_ID
                val album1Name = WallpaperAlbum.DEFAULT_ALBUM_1_NAME
                val album1Url = WallpaperAlbum.DEFAULT_ALBUM_1_URL
                val album2Id = WallpaperAlbum.DEFAULT_ALBUM_2_ID
                val album2Name = WallpaperAlbum.DEFAULT_ALBUM_2_NAME
                val album2Url = WallpaperAlbum.DEFAULT_ALBUM_2_URL

                db.execSQL(
                    """
                    INSERT OR IGNORE INTO `wallpaper_albums`
                        (`id`, `name`, `url`, `is_enabled`, `is_default`, `sort_order`, `last_synced_at_ms`, `item_count`, `last_error`)
                    VALUES
                        ('$album1Id', '$album1Name', '$album1Url', 1, 1, 0, NULL, 0, NULL),
                        ('$album2Id', '$album2Name', '$album2Url', 1, 1, 1, NULL, 0, NULL)
                    """.trimIndent()
                )

                db.execSQL(
                    "ALTER TABLE `wallpapers` ADD COLUMN `album_id` TEXT NOT NULL DEFAULT '$album1Id'"
                )
                db.execSQL(
                    "ALTER TABLE `wallpapers` ADD COLUMN `album_name` TEXT NOT NULL DEFAULT '$album1Name'"
                )
                db.execSQL(
                    "ALTER TABLE `wallpapers` ADD COLUMN `title` TEXT NOT NULL DEFAULT ''"
                )
                db.execSQL(
                    "ALTER TABLE `wallpapers` ADD COLUMN `resolution_label` TEXT NOT NULL DEFAULT ''"
                )

                db.execSQL(
                    """
                    UPDATE `wallpapers`
                    SET `resolution_label` = CASE
                        WHEN `width` <= 0 OR `height` <= 0 THEN ''
                        WHEN MAX(`width`, `height`) >= 3840 OR MIN(`width`, `height`) >= 2160 THEN '4K'
                        WHEN MAX(`width`, `height`) >= 2560 OR MIN(`width`, `height`) >= 1440 THEN '2K / QHD'
                        WHEN MAX(`width`, `height`) >= 1920 OR MIN(`width`, `height`) >= 1080 THEN 'FHD'
                        WHEN MAX(`width`, `height`) >= 1280 OR MIN(`width`, `height`) >= 720 THEN 'HD'
                        ELSE ''
                    END
                    """.trimIndent()
                )

                db.execSQL(
                    """
                    UPDATE `wallpaper_albums`
                    SET `item_count` = (
                        SELECT COUNT(*) FROM `wallpapers` WHERE `wallpapers`.`album_id` = '$album1Id'
                    )
                    WHERE `id` = '$album1Id'
                    """.trimIndent()
                )
            }
        }

        val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                val album3Id = WallpaperAlbum.DEFAULT_ALBUM_3_ID
                val album3Name = WallpaperAlbum.DEFAULT_ALBUM_3_NAME
                val album3Url = WallpaperAlbum.DEFAULT_ALBUM_3_URL

                db.execSQL(
                    """
                    INSERT OR IGNORE INTO `wallpaper_albums`
                        (`id`, `name`, `url`, `is_enabled`, `is_default`, `sort_order`, `last_synced_at_ms`, `item_count`, `last_error`)
                    VALUES
                        ('$album3Id', '$album3Name', '$album3Url', 1, 1, 2, NULL, 0, NULL)
                    """.trimIndent()
                )

                db.execSQL(
                    "ALTER TABLE `wallpapers` ADD COLUMN `category_tags` TEXT NOT NULL DEFAULT ''"
                )
                db.execSQL(
                    "ALTER TABLE `wallpapers` ADD COLUMN `darkness_score` REAL NOT NULL DEFAULT -1.0"
                )
            }
        }

        val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "ALTER TABLE `wallpapers` ADD COLUMN `source` TEXT NOT NULL DEFAULT 'google_photos'"
                )
                db.execSQL(
                    "ALTER TABLE `wallpapers` ADD COLUMN `author_name` TEXT"
                )
                db.execSQL(
                    "ALTER TABLE `wallpapers` ADD COLUMN `author_url` TEXT"
                )
                db.execSQL(
                    "ALTER TABLE `wallpapers` ADD COLUMN `download_trigger_url` TEXT"
                )
                db.execSQL(
                    "ALTER TABLE `wallpapers` ADD COLUMN `dominant_color_hex` TEXT"
                )
                db.execSQL(
                    "ALTER TABLE `wallpapers` ADD COLUMN `folder_category` TEXT"
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `github_repo_tree_cache` (
                        `repo_id` TEXT NOT NULL,
                        `default_branch` TEXT NOT NULL,
                        `entries_json` TEXT NOT NULL,
                        `fetched_at_ms` INTEGER NOT NULL,
                        `item_count` INTEGER NOT NULL,
                        PRIMARY KEY(`repo_id`)
                    )
                    """.trimIndent()
                )
            }
        }

        val MIGRATION_4_5 = object : Migration(4, 5) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `wallpaper_albums` ADD COLUMN `last_full_sync_at_ms` INTEGER")
                // Earlier versions only ever stored the first ~300 photos of an album. Marking the
                // albums as never synced makes the next launch fetch the rest straight away.
                db.execSQL("UPDATE `wallpaper_albums` SET `last_synced_at_ms` = NULL")
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `taste_weights` (
                        `feature` TEXT NOT NULL,
                        `weight` REAL NOT NULL,
                        `updated_at_ms` INTEGER NOT NULL,
                        PRIMARY KEY(`feature`)
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `rotation_history` (
                        `wallpaper_id` TEXT NOT NULL,
                        `shown_at_ms` INTEGER NOT NULL,
                        PRIMARY KEY(`wallpaper_id`)
                    )
                    """.trimIndent()
                )
            }
        }

        fun create(context: Context): AriWallDatabase {
            return Room.databaseBuilder(
                context.applicationContext,
                AriWallDatabase::class.java,
                DB_NAME,
            )
                .addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4, MIGRATION_4_5)
                .fallbackToDestructiveMigration(dropAllTables = true)
                .build()
        }
    }
}
