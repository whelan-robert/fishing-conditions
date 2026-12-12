package org.fishingconditions.android

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import org.fishingconditions.android.widget.FavoritesWidgetUpdater
import org.fishingconditions.ui.navigation.AdaptiveFishingApp
import org.fishingconditions.ui.theme.FishingConditionsTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            FishingConditionsTheme {
                AdaptiveFishingApp()
            }
        }
    }

    override fun onStop() {
        super.onStop()
        FavoritesWidgetUpdater.requestUpdate(this)
    }
}
