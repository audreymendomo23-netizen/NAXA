package cm.naxa.app

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.animation.core.tween
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.Brush
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.*
import androidx.compose.ui.platform.LocalContext
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.ui.semantics.Role
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Contrast
import androidx.compose.material3.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.unit.dp

private val ClinicalWhite = NaxaPalette.white
private val ClinicalContainer = Color(0xFFF6F8F7)
private val PharmacyGreen = NaxaPalette.leaf
private val DeepGreen = NaxaPalette.forest
private val Canary = NaxaPalette.sun
private val Anthracite = Color(0xFF111827)
private val Mint = NaxaPalette.mint
private val Slate = NaxaPalette.ink
private val Coral = NaxaPalette.danger
private val Amber = NaxaPalette.waiting
private val Pearl = Color(0xFFE2E8F0)

private val Light = lightColorScheme(
    primary = DeepGreen, onPrimary = ClinicalWhite,
    primaryContainer = Mint, onPrimaryContainer = Slate,
    secondary = PharmacyGreen, onSecondary = Color(0xFF02190A),
    secondaryContainer = Mint, onSecondaryContainer = DeepGreen,
    tertiary = Canary, onTertiary = Anthracite,
    tertiaryContainer = Color(0xFFFFEBB5), onTertiaryContainer = Color(0xFF542D00),
    background = ClinicalWhite, onBackground = Slate,
    surface = ClinicalWhite, onSurface = Slate,
    surfaceVariant = ClinicalContainer, onSurfaceVariant = Color(0xFF465B54),
    surfaceContainer = ClinicalContainer, surfaceContainerHigh = Mint,
    outline = Color(0xFF687E75), outlineVariant = Pearl,
    error = Color(0xFFB52420), onError = ClinicalWhite,
    errorContainer = Color(0xFFFFE9E7), onErrorContainer = Color(0xFF781B17)
)

private val Dark = darkColorScheme(
    primary = Color(0xFF69DE95), onPrimary = Color(0xFF003824),
    primaryContainer = Color(0xFF173D30), onPrimaryContainer = Color(0xFFD1F8E7),
    secondary = Color(0xFF82DCB6), onSecondary = Color(0xFF063527),
    secondaryContainer = Color(0xFF173D30), onSecondaryContainer = Color(0xFFB7F5DB),
    tertiary = Color(0xFFFFE14D), onTertiary = Anthracite,
    tertiaryContainer = Color(0xFF472C0A), onTertiaryContainer = Color(0xFFFFD5A3),
    background = NaxaPalette.night, onBackground = Color(0xFFE7F5EF),
    surface = NaxaPalette.night, onSurface = Color(0xFFE7F5EF),
    surfaceVariant = NaxaPalette.panel, onSurfaceVariant = Color(0xFFB5CFC3),
    surfaceContainer = NaxaPalette.panel, surfaceContainerHigh = Color(0xFF1B3028),
    outline = Color(0xFF86A396), outlineVariant = Color(0xFF324C42),
    error = Color(0xFFFFB4AC), onError = Color(0xFF690006),
    errorContainer = Color(0xFF542121), onErrorContainer = Color(0xFFFFDAD6)
)

internal val NaxaGreen @Composable get() = MaterialTheme.colorScheme.primary
internal val NaxaInk @Composable get() = MaterialTheme.colorScheme.onSurface
internal val NaxaBackground @Composable get() = MaterialTheme.colorScheme.background
internal val NaxaMuted @Composable get() = MaterialTheme.colorScheme.onSurfaceVariant
internal val NaxaCard @Composable get() = MaterialTheme.colorScheme.surfaceContainer
internal val NaxaAmber @Composable get() = MaterialTheme.colorScheme.tertiaryContainer
internal val NaxaOnAmber @Composable get() = MaterialTheme.colorScheme.onTertiaryContainer
internal val NaxaCoral = Coral
internal val NaxaStockAmber = Amber

private val NaxaShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(32.dp)
)

@OptIn(androidx.compose.ui.text.ExperimentalTextApi::class)
private val ReadingFont = FontFamily(
    listOf(400,500,600,700,800).map { weight ->
        Font(R.font.manrope,FontWeight(weight),variationSettings=FontVariation.Settings(FontVariation.weight(weight)))
    }
)
private val DisplayFont = ReadingFont
private fun TextStyle.display(weight: FontWeight = FontWeight.SemiBold) =
    copy(fontFamily = DisplayFont, fontWeight = weight, fontFeatureSettings = "tnum")
private fun TextStyle.reading() = copy(fontFamily = ReadingFont)
private val Defaults = Typography()
private val NaxaTypography = Defaults.copy(
    displayLarge = Defaults.displayLarge.display(FontWeight.Bold),
    displayMedium = Defaults.displayMedium.display(FontWeight.Bold),
    displaySmall = Defaults.displaySmall.display(FontWeight.Bold),
    headlineLarge = Defaults.headlineLarge.display(FontWeight.Bold),
    headlineMedium = Defaults.headlineMedium.display(FontWeight.Bold),
    headlineSmall = Defaults.headlineSmall.display(),
    titleLarge = Defaults.titleLarge.display(),
    titleMedium = Defaults.titleMedium.display(),
    titleSmall = Defaults.titleSmall.display(),
    bodyLarge = Defaults.bodyLarge.reading(),
    bodyMedium = Defaults.bodyMedium.reading(),
    bodySmall = Defaults.bodySmall.reading(),
    labelLarge = Defaults.labelLarge.reading(),
    labelMedium = Defaults.labelMedium.reading(),
    labelSmall = Defaults.labelSmall.reading()
)

@Composable
internal fun NaxaTheme(content: @Composable () -> Unit) {
    val context = LocalContext.current
    val prefs = remember(context) { context.getSharedPreferences("naxa_display", 0) }
    var mode by remember { mutableStateOf(prefs.getString("appearance", null) ?: "system") }
    val dark = if (mode == "system") isSystemInDarkTheme() else mode == "dark"
    val window=(context as? android.app.Activity)?.window
    val view=androidx.compose.ui.platform.LocalView.current
    DisposableEffect(dark,window) {
        window?.let {
            androidx.core.view.WindowCompat.getInsetsController(it,view).apply {
                isAppearanceLightStatusBars=!dark
                isAppearanceLightNavigationBars=!dark
            }
        }
        onDispose {}
    }
    CompositionLocalProvider(LocalAppearance provides Appearance(mode) { next ->
        prefs.edit().putString("appearance", next).apply()
        mode = next
    }) {
    MaterialTheme(
        colorScheme = if (dark) Dark else Light,
        shapes = NaxaShapes,
        typography = NaxaTypography,
        content = {
            val lift=remember { androidx.compose.animation.core.Animatable(1f) }
            var rendered by remember { mutableStateOf(dark) }
            LaunchedEffect(dark) {
                if (rendered != dark) {
                    rendered=dark
                    if (android.animation.ValueAnimator.areAnimatorsEnabled()) {
                        lift.snapTo(0f)
                        lift.animateTo(1f,tween(360))
                    } else lift.snapTo(1f)
                }
            }
            // Single composition keeps forms, focus and navigation alive across a theme switch.
            val veil = if (dark) Light.background else Dark.background
            Box(Modifier.drawWithContent {
                drawContent()
                if (lift.value < 1f && size.width > 0f) {
                    val edge = size.width * (1.32f * lift.value - .32f)
                    drawRect(Brush.horizontalGradient(listOf(Color.Transparent, veil.copy(alpha=.72f)),
                        startX=edge, endX=edge+size.width*.32f))
                }
            },propagateMinConstraints=true) { content() }
        }
    )
    }
}

@Composable
internal fun NaxaReadingPane(
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit
) {
    Box(modifier.fillMaxWidth(), contentAlignment = Alignment.TopCenter) {
        Box(Modifier.widthIn(max = 900.dp).fillMaxWidth(), content = content)
    }
}

private data class Appearance(val mode: String, val choose: (String) -> Unit)
private val LocalAppearance = compositionLocalOf { Appearance("system") {} }

@Composable
internal fun AppearanceButton(expanded: Boolean = false) {
    val appearance = LocalAppearance.current
    var open by remember { mutableStateOf(false) }
    val options = mapOf("system" to "Comme le téléphone", "light" to "Clair", "dark" to "Sombre")
    if (expanded) {
        OutlinedButton({ open = true }, Modifier.fillMaxWidth()) {
            Icon(Icons.Rounded.Contrast, null)
            Spacer(Modifier.width(10.dp))
            Text("Apparence · " + options[appearance.mode])
        }
    } else IconButton({ open = true }) { Icon(Icons.Rounded.Contrast, "Apparence") }
    if (open) AlertDialog(
        onDismissRequest = { open = false },
        title = { Text("Apparence") },
        text = {
            Column(Modifier.selectableGroup()) {
                options.forEach { (key, label) ->
                    val selected = appearance.mode == key
                    Row(Modifier.fillMaxWidth().heightIn(min = 52.dp).selectable(
                        selected, role = Role.RadioButton, onClick = { appearance.choose(key) }
                    ), verticalAlignment = Alignment.CenterVertically) {
                        RadioButton(selected, null)
                        Spacer(Modifier.width(12.dp))
                        Text(label)
                    }
                }
            }
        },
        confirmButton = { TextButton({ open = false }) { Text("Fermer") } }
    )
}
