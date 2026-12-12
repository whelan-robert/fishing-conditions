package org.fishingconditions.android

import android.app.Application
import org.fishingconditions.di.platformModule
import org.fishingconditions.di.sharedModule
import org.fishingconditions.ui.platform.initAndroidTileCache
import org.koin.android.ext.koin.androidContext
import org.koin.core.context.startKoin
import org.osmdroid.config.Configuration
import java.io.File

class FishingConditionsApp : Application() {
    override fun onCreate() {
        super.onCreate()
        Configuration.getInstance().apply {
            userAgentValue = "FishingConditionsPersonalApp/1.0 ($packageName)"
            osmdroidBasePath = File(cacheDir, "osmdroid")
            osmdroidTileCache = File(cacheDir, "osmdroid/tiles")
        }
        initAndroidTileCache(cacheDir, packageName)
        startKoin {
            androidContext(this@FishingConditionsApp)
            modules(platformModule(), sharedModule)
        }
    }
}
