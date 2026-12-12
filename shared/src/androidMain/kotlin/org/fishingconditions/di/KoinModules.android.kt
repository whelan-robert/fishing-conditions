package org.fishingconditions.di

import org.fishingconditions.data.local.AppDatabase
import org.fishingconditions.data.local.buildAppDatabase
import org.fishingconditions.data.local.createAndroidDatabaseBuilder
import org.koin.android.ext.koin.androidContext
import org.koin.core.module.Module
import org.koin.dsl.module

actual fun platformModule(): Module = module {
    single<AppDatabase> {
        buildAppDatabase(createAndroidDatabaseBuilder(androidContext()))
    }
}
