package org.fishingconditions.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import org.fishingconditions.domain.model.ConditionRating

object MaritimeColors {
    val DeepSound = Color(0xFF0A2433)
    val PugetSlate = Color(0xFF133346)
    val MarineTeal = Color(0xFF0F766E)
    val BrightSeafoam = Color(0xFF2DD4BF)
    val MistSurface = Color(0xFFF3F7F9)
    val CardWhite = Color(0xFFFFFFFF)

    val GoodGreen = Color(0xFF15803D)
    val GoodGreenContainer = Color(0xFFDCFCE7)
    val FairAmber = Color(0xFFB45309)
    val FairAmberContainer = Color(0xFFFEF3C7)
    val PoorRed = Color(0xFFB91C1C)
    val PoorRedContainer = Color(0xFFFEE2E2)
    val WarningCoral = Color(0xFFEA580C)
    val TideBlue = Color(0xFF0284C7)
    val RiverTeal = Color(0xFF0D9488)
}

private val LightColors = lightColorScheme(
    primary = MaritimeColors.MarineTeal,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFCCFBF1),
    onPrimaryContainer = Color(0xFF042F2E),
    secondary = MaritimeColors.TideBlue,
    onSecondary = Color.White,
    background = MaritimeColors.MistSurface,
    onBackground = Color(0xFF0F172A),
    surface = MaritimeColors.CardWhite,
    onSurface = Color(0xFF0F172A),
    surfaceVariant = Color(0xFFE2E8F0),
    onSurfaceVariant = Color(0xFF475569)
)

private val DarkColors = darkColorScheme(
    primary = MaritimeColors.BrightSeafoam,
    onPrimary = Color(0xFF042F2E),
    primaryContainer = Color(0xFF115E59),
    onPrimaryContainer = Color(0xFFCCFBF1),
    secondary = Color(0xFF38BDF8),
    onSecondary = Color(0xFF082F49),
    background = MaritimeColors.DeepSound,
    onBackground = Color(0xFFF1F5F9),
    surface = MaritimeColors.PugetSlate,
    onSurface = Color(0xFFF1F5F9),
    surfaceVariant = Color(0xFF1E4459),
    onSurfaceVariant = Color(0xFFCBD5E1)
)

@Composable
fun ratingColors(rating: ConditionRating): Pair<Color, Color> = when (rating) {
    ConditionRating.GOOD -> MaritimeColors.GoodGreen to MaritimeColors.GoodGreenContainer
    ConditionRating.FAIR -> MaritimeColors.FairAmber to MaritimeColors.FairAmberContainer
    ConditionRating.POOR -> MaritimeColors.PoorRed to MaritimeColors.PoorRedContainer
}

@Composable
fun FishingConditionsTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = if (darkTheme) DarkColors else LightColors,
        content = content
    )
}
