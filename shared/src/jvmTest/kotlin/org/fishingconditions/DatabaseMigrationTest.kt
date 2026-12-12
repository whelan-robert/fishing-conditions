package org.fishingconditions

import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import androidx.sqlite.execSQL
import kotlinx.coroutines.runBlocking
import org.fishingconditions.data.local.AlertDispatchEntity
import org.fishingconditions.data.local.MIGRATION_1_2
import org.fishingconditions.data.local.buildAppDatabase
import org.fishingconditions.data.local.createJvmDatabaseBuilder
import org.fishingconditions.data.local.toDomain
import org.fishingconditions.domain.model.HeightUnit
import org.fishingconditions.domain.model.PressureUnit
import org.fishingconditions.domain.model.TempUnit
import org.fishingconditions.domain.model.WindUnit
import java.io.File
import java.nio.file.Files
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

class DatabaseMigrationTest {

    @Test
    fun migratesV2DatabaseToV3PreservingSpotsAndPreferencesAndSupportsAlertLog() = runBlocking {
        val tempDir = Files.createTempDirectory("fc_migration_test").toFile()
        try {
            val dbFile = File(tempDir, "fishing_conditions.db")
            val driver = BundledSQLiteDriver()
            val v2Conn = driver.open(dbFile.absolutePath)
            try {
                v2Conn.execSQL(
                    "CREATE TABLE IF NOT EXISTS `spots` (`id` TEXT NOT NULL, `name` TEXT NOT NULL, `region` TEXT NOT NULL, `waterType` TEXT NOT NULL, `latitude` REAL NOT NULL, `longitude` REAL NOT NULL, `timeZoneId` TEXT NOT NULL, `noaaTideStationId` TEXT, `noaaCurrentStationId` TEXT, `usgsSiteId` TEXT, `harmonicStationKey` TEXT, `rulesJson` TEXT NOT NULL, `notes` TEXT NOT NULL, `sortOrder` INTEGER NOT NULL, `isFavorite` INTEGER NOT NULL, PRIMARY KEY(`id`))"
                )
                v2Conn.execSQL(
                    "CREATE TABLE IF NOT EXISTS `cached_conditions` (`spotId` TEXT NOT NULL, `fetchedAtEpochMs` INTEGER NOT NULL, `payloadJson` TEXT NOT NULL, PRIMARY KEY(`spotId`), FOREIGN KEY(`spotId`) REFERENCES `spots`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE )"
                )
                v2Conn.execSQL(
                    "CREATE TABLE IF NOT EXISTS `user_preferences` (`id` INTEGER NOT NULL, `windUnit` TEXT NOT NULL, `tempUnit` TEXT NOT NULL, `heightUnit` TEXT NOT NULL, `pressureUnit` TEXT NOT NULL, PRIMARY KEY(`id`))"
                )
                v2Conn.execSQL("CREATE TABLE IF NOT EXISTS room_master_table (id INTEGER PRIMARY KEY,identity_hash TEXT)")
                v2Conn.execSQL("INSERT OR REPLACE INTO room_master_table (id,identity_hash) VALUES(42, '528ccc7cae26a370575fdab18acfa43b')")
                v2Conn.execSQL(
                    """
                    INSERT INTO `spots` (`id`, `name`, `region`, `waterType`, `latitude`, `longitude`, `timeZoneId`, `noaaTideStationId`, `noaaCurrentStationId`, `usgsSiteId`, `harmonicStationKey`, `rulesJson`, `notes`, `sortOrder`, `isFavorite`)
                    VALUES ('custom-v2', 'Test Bar', 'Puget Sound', 'SALTWATER_INSHORE', 47.6, -122.4, 'America/Los_Angeles', '9447130', 'PUG1501', NULL, NULL, '{}', 'Saved in v2', 5, 1)
                    """.trimIndent()
                )
                v2Conn.execSQL(
                    "INSERT INTO `user_preferences` (`id`, `windUnit`, `tempUnit`, `heightUnit`, `pressureUnit`) VALUES (1, 'MPH', 'CELSIUS', 'METERS', 'HPA')"
                )
                v2Conn.execSQL("PRAGMA user_version = 2")
            } finally {
                v2Conn.close()
            }

            val migratedDb = buildAppDatabase(createJvmDatabaseBuilder(tempDir))
            try {
                val spot = migratedDb.spotDao().getById("custom-v2")
                assertNotNull(spot)
                assertEquals("Test Bar", spot.name)
                assertTrue(spot.isFavorite)

                val prefsEntity = migratedDb.preferencesDao().get()
                assertNotNull(prefsEntity)
                val prefs = prefsEntity.toDomain()
                assertEquals(WindUnit.MPH, prefs.windUnit)
                assertEquals(TempUnit.CELSIUS, prefs.tempUnit)
                assertEquals(HeightUnit.METERS, prefs.heightUnit)
                assertEquals(PressureUnit.HPA, prefs.pressureUnit)
                assertFalse(prefs.alertsEnabled)
                assertTrue(prefs.alertGoWindows)
                assertTrue(prefs.alertNwsAdvisories)
                assertTrue(prefs.alertRiverBlowout)
                assertEquals(6, prefs.alertCheckIntervalHours)

                val logDao = migratedDb.alertDispatchDao()
                logDao.upsertAll(
                    listOf(
                        AlertDispatchEntity("old-key", "custom-v2", 1_000L),
                        AlertDispatchEntity("fresh-key", "custom-v2", 9_000L)
                    )
                )
                val recent = logDao.getDispatchedKeysSince(5_000L)
                assertEquals(listOf("fresh-key"), recent)
                logDao.pruneOlderThan(5_000L)
                assertEquals(listOf("fresh-key"), logDao.getDispatchedKeysSince(0L))
            } finally {
                migratedDb.close()
            }
        } finally {
            tempDir.deleteRecursively()
        }
    }

    @Test
    fun migration1To2AddsIsFavoriteColumnWithDefaultFalse() {
        val tempDir = Files.createTempDirectory("fc_migration_1_2_test").toFile()
        try {
            val dbFile = File(tempDir, "migration_1_2.db")
            val driver = BundledSQLiteDriver()
            val conn = driver.open(dbFile.absolutePath)
            try {
                createV1Schema(conn)
                conn.execSQL(
                    """
                    INSERT INTO `spots` (`id`, `name`, `region`, `waterType`, `latitude`, `longitude`, `timeZoneId`, `noaaTideStationId`, `noaaCurrentStationId`, `usgsSiteId`, `harmonicStationKey`, `rulesJson`, `notes`, `sortOrder`)
                    VALUES ('v1-spot', 'Point Defiance', 'Puget Sound', 'SALTWATER_INSHORE', 47.305, -122.514, 'America/Los_Angeles', '9446484', 'PUG1515', NULL, NULL, '{}', 'Saved in v1', 3)
                    """.trimIndent()
                )

                MIGRATION_1_2.migrate(conn)

                val stmt = conn.prepare("SELECT name, isFavorite, sortOrder FROM spots WHERE id = 'v1-spot'")
                try {
                    assertTrue(stmt.step())
                    assertEquals("Point Defiance", stmt.getText(0))
                    assertEquals(0L, stmt.getLong(1))
                    assertEquals(3L, stmt.getLong(2))
                } finally {
                    stmt.close()
                }
            } finally {
                conn.close()
            }
        } finally {
            tempDir.deleteRecursively()
        }
    }

    @Test
    fun migratesV1DatabaseThroughV2ToV3PreservingSpotsCacheAndPreferences() = runBlocking {
        val tempDir = Files.createTempDirectory("fc_migration_1_2_3_test").toFile()
        try {
            val dbFile = File(tempDir, "fishing_conditions.db")
            val driver = BundledSQLiteDriver()
            val v1Conn = driver.open(dbFile.absolutePath)
            try {
                createV1Schema(v1Conn)
                v1Conn.execSQL(
                    """
                    INSERT INTO `spots` (`id`, `name`, `region`, `waterType`, `latitude`, `longitude`, `timeZoneId`, `noaaTideStationId`, `noaaCurrentStationId`, `usgsSiteId`, `harmonicStationKey`, `rulesJson`, `notes`, `sortOrder`)
                    VALUES ('v1-spot', 'Possession Bar', 'Puget Sound', 'SALTWATER_INSHORE', 47.90, -122.38, 'America/Los_Angeles', '9447130', 'PUG1501', NULL, NULL, '{}', 'Migrated v1->v3', 1)
                    """.trimIndent()
                )
                v1Conn.execSQL(
                    "INSERT INTO `cached_conditions` (`spotId`, `fetchedAtEpochMs`, `payloadJson`) VALUES ('v1-spot', 1797050000000, '{\"spotId\":\"v1-spot\"}')"
                )
                v1Conn.execSQL(
                    "INSERT INTO `user_preferences` (`id`, `windUnit`, `tempUnit`, `heightUnit`, `pressureUnit`) VALUES (1, 'KNOTS', 'FAHRENHEIT', 'FEET', 'INHG')"
                )
                v1Conn.execSQL("PRAGMA user_version = 1")
            } finally {
                v1Conn.close()
            }

            val migratedDb = buildAppDatabase(createJvmDatabaseBuilder(tempDir))
            try {
                val spot = migratedDb.spotDao().getById("v1-spot")
                assertNotNull(spot)
                assertEquals("Possession Bar", spot.name)
                assertFalse(spot.isFavorite)

                migratedDb.spotDao().setFavorite("v1-spot", true)
                assertTrue(migratedDb.spotDao().getById("v1-spot")?.isFavorite == true)

                val cached = migratedDb.conditionCacheDao().getBySpotId("v1-spot")
                assertNotNull(cached)
                assertEquals(1_797_050_000_000L, cached.fetchedAtEpochMs)
                assertEquals("{\"spotId\":\"v1-spot\"}", cached.payloadJson)

                val prefsEntity = migratedDb.preferencesDao().get()
                assertNotNull(prefsEntity)
                val prefs = prefsEntity.toDomain()
                assertEquals(WindUnit.KNOTS, prefs.windUnit)
                assertEquals(TempUnit.FAHRENHEIT, prefs.tempUnit)
                assertEquals(HeightUnit.FEET, prefs.heightUnit)
                assertEquals(PressureUnit.INHG, prefs.pressureUnit)
                assertFalse(prefs.alertsEnabled)
                assertTrue(prefs.alertGoWindows)
                assertTrue(prefs.alertNwsAdvisories)
                assertTrue(prefs.alertRiverBlowout)
                assertEquals(6, prefs.alertCheckIntervalHours)

                migratedDb.alertDispatchDao().upsertAll(
                    listOf(AlertDispatchEntity("alert-1", "v1-spot", 10_000L))
                )
                assertEquals(listOf("alert-1"), migratedDb.alertDispatchDao().getDispatchedKeysSince(5_000L))
            } finally {
                migratedDb.close()
            }
        } finally {
            tempDir.deleteRecursively()
        }
    }

    private fun createV1Schema(conn: androidx.sqlite.SQLiteConnection) {
        conn.execSQL(
            "CREATE TABLE IF NOT EXISTS `spots` (`id` TEXT NOT NULL, `name` TEXT NOT NULL, `region` TEXT NOT NULL, `waterType` TEXT NOT NULL, `latitude` REAL NOT NULL, `longitude` REAL NOT NULL, `timeZoneId` TEXT NOT NULL, `noaaTideStationId` TEXT, `noaaCurrentStationId` TEXT, `usgsSiteId` TEXT, `harmonicStationKey` TEXT, `rulesJson` TEXT NOT NULL, `notes` TEXT NOT NULL, `sortOrder` INTEGER NOT NULL, PRIMARY KEY(`id`))"
        )
        conn.execSQL(
            "CREATE TABLE IF NOT EXISTS `cached_conditions` (`spotId` TEXT NOT NULL, `fetchedAtEpochMs` INTEGER NOT NULL, `payloadJson` TEXT NOT NULL, PRIMARY KEY(`spotId`), FOREIGN KEY(`spotId`) REFERENCES `spots`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE )"
        )
        conn.execSQL(
            "CREATE TABLE IF NOT EXISTS `user_preferences` (`id` INTEGER NOT NULL, `windUnit` TEXT NOT NULL, `tempUnit` TEXT NOT NULL, `heightUnit` TEXT NOT NULL, `pressureUnit` TEXT NOT NULL, PRIMARY KEY(`id`))"
        )
        conn.execSQL("CREATE TABLE IF NOT EXISTS room_master_table (id INTEGER PRIMARY KEY,identity_hash TEXT)")
        conn.execSQL("INSERT OR REPLACE INTO room_master_table (id,identity_hash) VALUES(42, 'b9cf766ac627f495d91a9f6918e0a742')")
    }
}
