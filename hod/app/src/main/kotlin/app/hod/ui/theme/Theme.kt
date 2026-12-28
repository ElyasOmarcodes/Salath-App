package app.hod.ui.theme

import android.view.HapticFeedbackConstants
import android.view.View
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.LocalOverscrollFactory
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.selection.LocalTextSelectionColors
import androidx.compose.foundation.text.selection.TextSelectionColors
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.text.style.LineBreak
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.sp
import app.hod.R
import app.hod.core.Strings
import app.hod.data.Settings
import app.hod.data.ThemeMode
import app.hod.domain.Hue
import app.hod.domain.Palette
import app.hod.ui.glass.RubberBandFactory

@Immutable
class Colors(
    val dark: Boolean,
    val page: Color,
    val card: Color,
    val raised: Color,
    val ink: Color,
    val soft: Color,
    val faint: Color,
    val line: Color,
    val fill: Color,
    val accent: Color,
    val green: Color,
    val orange: Color,
    val red: Color,
)

private val LightColors = Colors(
    dark = false,
    page = Color(0xFFF2F2F7), card = Color(0xFFFFFFFF), raised = Color(0xFFF2F2F7),
    ink = Color(0xFF0B0B10), soft = Color(0xFF3C3C43).copy(alpha = 0.72f), faint = Color(0xFF3C3C43).copy(alpha = 0.36f),
    line = Color(0xFF3C3C43).copy(alpha = 0.12f), fill = Color(0xFF787880).copy(alpha = 0.13f),
    accent = Color(0xFF5B4BF0), green = Color(0xFF1F9E48), orange = Color(0xFFE07A0A), red = Color(0xFFE8323F),
)

private val DarkColors = Colors(
    dark = true,
    page = Color(0xFF000000), card = Color(0xFF1B1B1E), raised = Color(0xFF2A2A2E),
    ink = Color(0xFFFFFFFF), soft = Color(0xFFEBEBF5).copy(alpha = 0.66f), faint = Color(0xFFEBEBF5).copy(alpha = 0.34f),
    line = Color(0xFFEBEBF5).copy(alpha = 0.13f), fill = Color(0xFF787880).copy(alpha = 0.28f),
    accent = Color(0xFF9387FF), green = Color(0xFF37D267), orange = Color(0xFFFFA33A), red = Color(0xFFFF5A62),
)

private val vazirmatn = FontFamily(
    listOf(400, 500, 600, 700, 800).map { w ->
        Font(R.font.vazirmatn, FontWeight(w), variationSettings = FontVariation.Settings(FontVariation.weight(w)))
    },
)

object Type {
    private fun style(size: Int, line: Int, weight: Int) = TextStyle(
        fontFamily = vazirmatn, fontSize = size.sp, lineHeight = line.sp, fontWeight = FontWeight(weight),
        lineHeightStyle = LineHeightStyle(LineHeightStyle.Alignment.Center, LineHeightStyle.Trim.None),
    )

    val large = style(31, 46, 800)
    val title = style(23, 35, 800)
    val title2 = style(19, 30, 700)
    val head = style(16, 26, 700)
    val body = style(16, 27, 500)
    val call = style(15, 25, 500)
    val sub = style(13, 21, 500)
    val note = style(12, 19, 500)
    val tab = style(10, 14, 600)
    fun number(size: Int) = style(size, (size * 1.2f).toInt(), 800)
}

val LocalColors = staticCompositionLocalOf { LightColors }
val LocalStrings = staticCompositionLocalOf<Strings> { error("No strings") }
val LocalSettings = compositionLocalOf { Settings() }
val LocalInk = compositionLocalOf { Color.Unspecified }

/** False on a page that is kept ready but cannot be seen: its clocks stand still. */
val LocalShown = compositionLocalOf { true }

/** Shorthand for the ambient design tokens. */
object Hod {
    val colors: Colors @Composable get() = LocalColors.current
    val s: Strings @Composable get() = LocalStrings.current
}

val Hue.brush: Brush get() = Brush.verticalGradient(listOf(Color(top), Color(bottom)))
fun Hue.mark(dark: Boolean) = Color(if (dark) this.dark else light)

@Composable
fun hue(index: Int): Hue = Palette.hue(index)

@Composable
fun HodTheme(settings: Settings, content: @Composable () -> Unit) {
    val dark = when (settings.theme) {
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
    }
    val colors = if (dark) DarkColors else LightColors
    val strings = remember(settings.lang, settings.localDigits, settings.shamsi) { Strings(settings) }
    val scope = rememberCoroutineScope()
    val density = LocalDensity.current
    // Material is used only for its sheet; these colours keep that sheet in the family.
    val scheme = (if (dark) darkColorScheme() else lightColorScheme()).copy(primary = colors.accent, surface = colors.page, onSurface = colors.ink)
    MaterialTheme(colorScheme = scheme) {
        CompositionLocalProvider(
            LocalColors provides colors,
            LocalStrings provides strings,
            LocalSettings provides settings,
            LocalInk provides colors.ink,
            LocalIndication provides NoIndication,
            LocalOverscrollFactory provides remember(scope, density) { RubberBandFactory(scope, density) },
            LocalLayoutDirection provides if (strings.rtl) LayoutDirection.Rtl else LayoutDirection.Ltr,
            // Beyond 1.3 the counters and the tab bar can no longer hold a line.
            LocalDensity provides Density(density.density, density.fontScale.coerceAtMost(1.3f)),
            LocalTextSelectionColors provides TextSelectionColors(colors.accent, colors.accent.copy(alpha = 0.3f)),
            content = content,
        )
    }
}

@Composable
fun Txt(
    text: String,
    style: TextStyle = Type.body,
    modifier: Modifier = Modifier,
    color: Color = LocalInk.current,
    align: TextAlign? = null,
    maxLines: Int = Int.MAX_VALUE,
    size: TextUnit = TextUnit.Unspecified,
) {
    val colors = LocalColors.current
    var merged = style.copy(color = if (color == Color.Unspecified) colors.ink else color)
    // Centred lines share their words out evenly, so none is left alone at the end.
    if (align != null) merged = merged.copy(textAlign = align, lineBreak = if (align == TextAlign.Center) LineBreak.Heading else merged.lineBreak)
    if (size != TextUnit.Unspecified) merged = merged.copy(fontSize = size)
    BasicText(text, modifier, merged, maxLines = maxLines, overflow = TextOverflow.Ellipsis)
}

/** How many pages on screen are dark whatever the theme says; the clock and battery turn white over them. */
val nightPages = mutableIntStateOf(0)

@Composable
fun WhiteSystemBars() {
    val shown = LocalShown.current
    DisposableEffect(shown) {
        if (shown) nightPages.intValue++
        onDispose { if (shown) nightPages.intValue-- }
    }
}

/** Haptics that respect the setting. */
class Haptics(private val view: View, private val enabled: Boolean) {
    private fun play(kind: Int) { if (enabled) view.performHapticFeedback(kind) }
    fun tick() = play(HapticFeedbackConstants.CLOCK_TICK)
    fun tap() = play(HapticFeedbackConstants.CONTEXT_CLICK)
    fun success() = play(if (android.os.Build.VERSION.SDK_INT >= 30) HapticFeedbackConstants.CONFIRM else HapticFeedbackConstants.LONG_PRESS)
    fun heavy() = play(HapticFeedbackConstants.LONG_PRESS)
}

@Composable
fun rememberHaptics(): Haptics {
    val view = LocalView.current
    val on = LocalSettings.current.haptics
    return remember(view, on) { Haptics(view, on) }
}
