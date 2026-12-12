package org.fishingconditions.data.local

import androidx.room.ConstructedBy
import androidx.room.Database
import androidx.room.RoomDatabase
import androidx.room.RoomDatabaseConstructor
import androidx.room.migration.Migration
import androidx.sqlite.SQLiteConnection
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import androidx.sqlite.execSQL
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO

@Database(
    entities = [
        SpotEntity::class,
        CachedConditionEntity::class,
        UserPreferencesEntity::class,
        AlertDispatchEntity::class
    ],
    version = 3,
    exportSchema = true
)
@ConstructedBy(AppDatabaseConstructor::class)
abstract class AppDatabase : RoomDatabase() {
    abstract fun spotDao(): SpotDao
    abstract fun conditionCacheDao(): ConditionCacheDao
    abstract fun preferencesDao(): PreferencesDao
    abstract fun alertDispatchDao(): AlertDispatchDao
}

@Suppress("NO_ACTUAL_FOR_EXPECT", "EXPECT_ACTUAL_CLASSIFIERS_ARE_IN_BETA_WARNING")
expect object AppDatabaseConstructor : RoomDatabaseConstructor<AppDatabase>

val MIGRATION_1_2 = object : Migration(1, 2) {
    override fun migrate(connection: SQLiteConnection) {
        connection.execSQL("ALTER TABLE spots ADD COLUMN isFavorite INTEGER NOT NULL DEFAULT 0")
    }
}

val MIGRATION_2_3 = object : Migration(2, 3) {
    override fun migrate(connection: SQLiteConnection) {
        connection.execSQL("ALTER TABLE user_preferences ADD COLUMN alertsEnabled INTEGER NOT NULL DEFAULT 0")
        connection.execSQL("ALTER TABLE user_preferences ADD COLUMN alertGoWindows INTEGER NOT NULL DEFAULT 1")
        connection.execSQL("ALTER TABLE user_preferences ADD COLUMN alertNwsAdvisories INTEGER NOT NULL DEFAULT 1")
        connection.execSQL("ALTER TABLE user_preferences ADD COLUMN alertRiverBlowout INTEGER NOT NULL DEFAULT 1")
        connection.execSQL("ALTER TABLE user_preferences ADD COLUMN alertCheckIntervalHours INTEGER NOT NULL DEFAULT 6")
        connection.execSQL(
            """
            CREATE TABLE IF NOT EXISTS alert_dispatch_log (
                alertKey TEXT NOT NULL PRIMARY KEY,
                spotId TEXT NOT NULL,
                dispatchedAtEpochMs INTEGER NOT NULL
            )
            """.trimIndent()
        )
    }
}

fun buildAppDatabase(builder: RoomDatabase.Builder<AppDatabase>): AppDatabase =
    builder
        .setDriver(BundledSQLiteDriver())
        .setQueryCoroutineContext(Dispatchers.IO)
        .addMigrations(MIGRATION_1_2, MIGRATION_2_3)
        .fallbackToDestructiveMigration(dropAllTables = true)
        .build()
