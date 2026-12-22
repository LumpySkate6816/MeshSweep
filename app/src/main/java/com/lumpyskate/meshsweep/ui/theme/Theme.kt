package com.lumpyskate.meshsweep.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.unit.dp
import com.lumpyskate.meshsweep.data.AccentPreset
import com.lumpyskate.meshsweep.data.LocalAppStrings
import com.lumpyskate.meshsweep.data.ThemeSettings
import com.lumpyskate.meshsweep.data.resolveLanguage
import com.lumpyskate.meshsweep.data.stringsFor

val LocalHostRowVerticalPadding = compositionLocalOf { 14.dp }

private fun presetSeed(preset: AccentPreset, settings: ThemeSettings): Color = when (preset) {
    AccentPreset.TEAL -> Color(0xFF0D7480)
    AccentPreset.INDIGO -> Color(0xFF3D52D5)
    AccentPreset.EMERALD -> Color(0xFF187A53)
    AccentPreset.AMBER -> Color(0xFFB35900)
    AccentPreset.CUSTOM -> Color(
        red = settings.customR.coerceIn(0, 255),
        green = settings.customG.coerceIn(0, 255),
        blue = settings.customB.coerceIn(0, 255)
    )
}

@Composable
fun MeshSweepTheme(
    settings: ThemeSettings = ThemeSettings(),
    content: @Composable () -> Unit
) {
    val seed = presetSeed(settings.accent, settings)
    val seedLum = seed.luminance()

    val colorScheme = if (settings.darkTheme) {
        val primary = when (settings.accent) {
            AccentPreset.TEAL -> Color(0xFF2EC4D4)
            AccentPreset.INDIGO -> Color(0xFF7F95FF)
            AccentPreset.EMERALD -> Color(0xFF4AD096)
            AccentPreset.AMBER -> Color(0xFFF2A64D)
            AccentPreset.CUSTOM -> if (seedLum < 0.18f) lerp(seed, Color.White, 0.36f) else seed
        }
        val onPrimary = if (primary.luminance() > 0.30f) Color(0xFF0B1218) else Color.White
        val container = lerp(Color(0xFF121A23), primary, 0.22f)
        darkColorScheme(
            primary = primary,
            onPrimary = onPrimary,
            primaryContainer = container,
            onPrimaryContainer = Color(0xFFEDF2F7),
            background = Color(0xFF0C1218),
            surface = Color(0xFF121A23),
            surfaceVariant = Color(0xFF18222D),
            onBackground = Color(0xFFEDF2F7),
            onSurface = Color(0xFFEDF2F7),
            outline = Color(0xFF253242)
        )
    } else {
        val primary = if (settings.accent == AccentPreset.CUSTOM && seedLum > 0.42f) {
            lerp(seed, Color(0xFF0C1218), 0.42f)
        } else {
            seed
        }
        val onPrimary = if (primary.luminance() > 0.36f) Color(0xFF101923) else Color.White
        val container = lerp(Color.White, primary, 0.13f)
        lightColorScheme(
            primary = primary,
            onPrimary = onPrimary,
            primaryContainer = container,
            onPrimaryContainer = Color(0xFF101923),
            background = Color(0xFFF6F8FA),
            surface = Color(0xFFFFFFFF),
            surfaceVariant = Color(0xFFEFF3F6),
            onBackground = Color(0xFF101923),
            onSurface = Color(0xFF101923),
            outline = Color(0xFFD6DFE7)
        )
    }

    val resolvedLanguage = resolveLanguage(settings.language)
    CompositionLocalProvider(
        LocalHostRowVerticalPadding provides settings.density.rowPaddingDp.dp,
        LocalAppStrings provides stringsFor(resolvedLanguage)
    ) {
        MaterialTheme(
            colorScheme = colorScheme,
            content = content
        )
    }
}
