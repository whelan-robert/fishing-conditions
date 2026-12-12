# Keep Kotlinx Serialization models and generated serializers
-keepattributes *Annotation*, InnerClasses, Signature
-keep,includedescriptorclasses class org.fishingconditions.**$$serializer { *; }
-keepclassmembers class org.fishingconditions.domain.model.** {
    *** Companion;
}
-keepclasseswithmembers class org.fishingconditions.domain.model.** {
    kotlinx.serialization.KSerializer serializer(...);
}
-keepclassmembers class org.fishingconditions.data.remote.** {
    *** Companion;
}
-keepclasseswithmembers class org.fishingconditions.data.remote.** {
    kotlinx.serialization.KSerializer serializer(...);
}

# Keep Room KMP database, entities, DAOs, and BundledSQLite JNI bindings
-keep class * extends androidx.room.RoomDatabase
-keep class org.fishingconditions.data.local.** { *; }
-keep class androidx.sqlite.driver.bundled.** { *; }

# Keep WorkManager workers & Android AppWidget providers
-keep class * extends androidx.work.CoroutineWorker {
    <init>(...);
}
-keep class org.fishingconditions.ui.platform.ConditionAlertsWorker { *; }
-keep class * extends android.appwidget.AppWidgetProvider { *; }

# Keep shared ViewModels for Koin reflection / factory creation
-keep class org.fishingconditions.presentation.** extends androidx.lifecycle.ViewModel {
    <init>(...);
}

# Keep Ktor / OkHttp runtime & coroutine classes cleanly
-dontwarn okhttp3.**
-dontwarn okio.**
-dontwarn org.conscrypt.**
-dontwarn org.bouncycastle.**
-dontwarn org.openjsse.**
-dontwarn org.slf4j.**
-dontwarn java.lang.invoke.StringConcatFactory

# Keep OSMDroid map views & overlays
-keep class org.osmdroid.** { *; }
-dontwarn org.osmdroid.**
