package org.fishingconditions.data.local

import android.content.Context
import androidx.room.Room
import androidx.room.RoomDatabase

fun createAndroidDatabaseBuilder(context: Context): RoomDatabase.Builder<AppDatabase> {
    val appContext = context.applicationContext
    val dbFile = appContext.getDatabasePath("fishing_conditions.db")
    return Room.databaseBuilder<AppDatabase>(
        context = appContext,
        name = dbFile.absolutePath
    )
}
