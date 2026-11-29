package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverter
import androidx.room.TypeConverters

class Converters {
    @TypeConverter
    fun fromBuildStatus(value: BuildStatus): String = value.name

    @TypeConverter
    fun toBuildStatus(value: String): BuildStatus =
        runCatching { BuildStatus.valueOf(value) }.getOrDefault(BuildStatus.QUEUED)
}

@Database(
    entities = [RepositoryEntity::class, BuildRunEntity::class, ApkFileEntity::class],
    version = 1,
    exportSchema = false
)
@TypeConverters(Converters::class)
abstract class AppDatabase : RoomDatabase() {
    abstract fun repositoryDao(): RepositoryDao
    abstract fun buildRunDao(): BuildRunDao
    abstract fun apkFileDao(): ApkFileDao

    companion object {
        @Volatile
        private var INSTANCE: AppDatabase? = null

        fun getInstance(context: Context): AppDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    "forgeapk_database.db"
                )
                    .fallbackToDestructiveMigration(dropAllTables = true)
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}
