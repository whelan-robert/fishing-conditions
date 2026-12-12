package org.fishingconditions.data.local

import androidx.room.Room
import androidx.room.RoomDatabase
import java.io.File

fun resolveDesktopDataDir(): File {
    val overrideDir = System.getProperty("fishingconditions.dataDir")?.takeIf { it.isNotBlank() }
    val dir = if (overrideDir != null) {
        File(overrideDir)
    } else {
        val osName = System.getProperty("os.name").orEmpty().lowercase()
        val userHome = System.getProperty("user.home").orEmpty().ifBlank { "." }
        when {
            osName.contains("mac") -> File(userHome, "Library/Application Support/FishingConditions")
            osName.contains("win") -> {
                val appData = System.getenv("APPDATA")?.takeIf { it.isNotBlank() } ?: userHome
                File(appData, "FishingConditions")
            }
            else -> File(userHome, ".local/share/fishing-conditions")
        }
    }
    dir.mkdirs()
    return dir
}

fun createJvmDatabaseBuilder(dataDir: File = resolveDesktopDataDir()): RoomDatabase.Builder<AppDatabase> {
    dataDir.mkdirs()
    val dbFile = File(dataDir, "fishing_conditions.db")
    return Room.databaseBuilder<AppDatabase>(
        name = dbFile.absolutePath
    )
}
