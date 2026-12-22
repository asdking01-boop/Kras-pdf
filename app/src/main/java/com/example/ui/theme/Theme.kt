package com.example.ui.theme

import android.app.Activity
import android.content.Context
import android.content.res.Configuration
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import com.example.core.LocalizedContextWrapper
import com.example.core.findActivity
import com.example.domain.model.LanguagePreference
import com.example.domain.model.ThemePreference
import java.util.Locale

private val KrasLightColorScheme = lightColorScheme(
    primary = KrasBluePrimaryLight,
    onPrimary = KrasBlueOnPrimaryLight,
    primaryContainer = KrasBlueContainerLight,
    onPrimaryContainer = KrasBlueOnContainerLight,
    secondary = KrasSlateLight,
    onSecondary = Color.White,
    secondaryContainer = KrasSlateContainerLight,
    onSecondaryContainer = KrasSlateLight,
    tertiary = KrasTealAccent,
    onTertiary = Color.White,
    tertiaryContainer = KrasTealContainerLight,
    onTertiaryContainer = KrasTealAccent,
    background = LightBackground,
    onBackground = LightOnSurface,
    surface = LightSurface,
    onSurface = LightOnSurface,
    surfaceVariant = LightSurfaceVariant,
    onSurfaceVariant = LightOnSurfaceVariant,
    surfaceContainerLow = LightSurfaceContainerLow,
    surfaceContainer = LightSurfaceContainer,
    surfaceContainerHigh = LightSurfaceContainerHigh,
    outline = LightOutline,
    outlineVariant = LightOutlineVariant
)

private val KrasDarkColorScheme = darkColorScheme(
    primary = KrasBluePrimaryDark,
    onPrimary = KrasBlueOnPrimaryDark,
    primaryContainer = KrasBlueContainerDark,
    onPrimaryContainer = KrasBlueOnContainerDark,
    secondary = KrasSlateDark,
    onSecondary = Color(0xFF151920),
    secondaryContainer = KrasSlateContainerDark,
    onSecondaryContainer = KrasSlateDark,
    tertiary = Color(0xFF2DD4BF),
    onTertiary = Color(0xFF062523),
    tertiaryContainer = KrasTealContainerDark,
    onTertiaryContainer = Color(0xFFB2DFDB),
    background = DarkBackground,
    onBackground = DarkOnSurface,
    surface = DarkSurface,
    onSurface = DarkOnSurface,
    surfaceVariant = DarkSurfaceVariant,
    onSurfaceVariant = DarkOnSurfaceVariant,
    surfaceContainerLow = DarkSurfaceContainerLow,
    surfaceContainer = DarkSurfaceContainer,
    surfaceContainerHigh = DarkSurfaceContainerHigh,
    outline = DarkOutline,
    outlineVariant = DarkOutlineVariant
)

val KrasShapes = Shapes(
    extraSmall = RoundedCornerShape(6.dp),
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(14.dp),
    large = RoundedCornerShape(18.dp),
    extraLarge = RoundedCornerShape(24.dp)
)

@Composable
fun KrasPdfTheme(
    themePreference: ThemePreference = ThemePreference.DARK,
    languagePreference: LanguagePreference = LanguagePreference.SYSTEM,
    content: @Composable () -> Unit
) {
    val darkTheme = when (themePreference) {
        ThemePreference.SYSTEM -> isSystemInDarkTheme()
        ThemePreference.LIGHT -> false
        ThemePreference.DARK -> true
    }

    val colorScheme = if (darkTheme) KrasDarkColorScheme else KrasLightColorScheme

    val baseContext = LocalContext.current
    val baseConfig = LocalConfiguration.current

    val targetLocale = remember(languagePreference, baseConfig) {
        when (languagePreference) {
            LanguagePreference.ENGLISH -> Locale.ENGLISH
            LanguagePreference.ARABIC -> Locale.forLanguageTag("ar")
            LanguagePreference.SYSTEM -> baseConfig.locales[0] ?: Locale.getDefault()
        }
    }

    val isArabic = targetLocale.language.equals("ar", ignoreCase = true)
    val layoutDirection = if (isArabic) LayoutDirection.Rtl else LayoutDirection.Ltr

    val localizedContext: Context = remember(baseContext, targetLocale, languagePreference) {
        if (languagePreference == LanguagePreference.SYSTEM) {
            baseContext
        } else {
            val config = Configuration(baseContext.resources.configuration)
            config.setLocale(targetLocale)
            config.setLayoutDirection(targetLocale)
            val configContext = baseContext.createConfigurationContext(config)
            LocalizedContextWrapper(baseContext, configContext)
        }
    }

    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = baseContext.findActivity()?.window
            if (window != null) {
                val controller = WindowCompat.getInsetsController(window, view)
                controller.isAppearanceLightStatusBars = !darkTheme
                controller.isAppearanceLightNavigationBars = !darkTheme
            }
        }
    }

    CompositionLocalProvider(
        LocalContext provides localizedContext,
        LocalLayoutDirection provides layoutDirection
    ) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = krasTypography(isArabic = isArabic),
            shapes = KrasShapes,
            content = content
        )
    }
}
