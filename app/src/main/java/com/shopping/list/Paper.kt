package com.shopping.list

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import kotlin.math.ceil
import kotlin.math.floor

/** Every row in the list is exactly this tall, so rows line up with the paper's ruled lines. */
val RowHeight = 48.dp

val Handwriting = FontFamily(Font(R.font.gveret_levin))
val Rubik = FontFamily(
    Font(R.font.rubik_regular, FontWeight.Normal),
    Font(R.font.rubik_medium, FontWeight.Medium),
    Font(R.font.rubik_bold, FontWeight.Bold),
)

data class PaperStyle(
    val id: String,
    val name: String,
    val page: Color,
    val header: Color,
    val onHeader: Color,
    val bar: Color,
    val line: Color,
    val ink: Color,
    val accent: Color,
    val onAccent: Color = Color.White,
    val margin: Color? = null,
    val grid: Boolean = false,
    val handwriting: Boolean = true,
    val dark: Boolean = false,
) {
    val inkFaded: Color get() = ink.copy(alpha = 0.45f)
    val itemFont: FontFamily get() = if (handwriting) Handwriting else Rubik
}

val PaperStyles = listOf(
    PaperStyle(
        id = "yellow", name = "מחברת צהובה",
        page = Color(0xFFFFF6A8), header = Color(0xFF8E2B2B), onHeader = Color(0xFFFFF6E0),
        bar = Color(0xFFFBEA87), line = Color(0xFF9DBCE0), margin = Color(0xFFE57373),
        ink = Color(0xFF1F2A5A), accent = Color(0xFF1F4E9C),
    ),
    PaperStyle(
        id = "white", name = "מחברת לבנה",
        page = Color(0xFFFDFDF8), header = Color(0xFF3F6FB5), onHeader = Color.White,
        bar = Color(0xFFEEF2F8), line = Color(0xFFBFD3EE), margin = Color(0xFFF08080),
        ink = Color(0xFF20325E), accent = Color(0xFF3F6FB5),
    ),
    PaperStyle(
        id = "grid", name = "דף משבצות",
        page = Color(0xFFFAFAF5), header = Color(0xFF4E7D5B), onHeader = Color.White,
        bar = Color(0xFFEAF1EB), line = Color(0xFFCFE0D3), grid = true,
        ink = Color(0xFF263238), accent = Color(0xFF4E7D5B),
    ),
    PaperStyle(
        id = "kraft", name = "נייר חום",
        page = Color(0xFFE2C9A0), header = Color(0xFF6D4C2F), onHeader = Color(0xFFFFF3E0),
        bar = Color(0xFFD4B88A), line = Color(0xFFC4A57A),
        ink = Color(0xFF3E2A17), accent = Color(0xFF6D4C2F),
    ),
    PaperStyle(
        id = "chalk", name = "לוח גיר",
        page = Color(0xFF2F4F3E), header = Color(0xFF5B3A1E), onHeader = Color(0xFFF3F1E7),
        bar = Color(0xFF26402F), line = Color(0x22FFFFFF),
        ink = Color(0xFFF3F1E7), accent = Color(0xFFF6D365), onAccent = Color(0xFF2F4F3E),
        dark = true,
    ),
    PaperStyle(
        id = "plain", name = "פשוט ונקי",
        page = Color(0xFFFFFFFF), header = Color(0xFF2E7D32), onHeader = Color.White,
        bar = Color(0xFFF1F5F1), line = Color(0xFFE3E7E3),
        ink = Color(0xFF1B1F1B), accent = Color(0xFF2E7D32), handwriting = false,
    ),
)

fun paperStyle(id: String): PaperStyle = PaperStyles.firstOrNull { it.id == id } ?: PaperStyles.first()

val LocalPaper = staticCompositionLocalOf { PaperStyles.first() }

fun PaperStyle.colorScheme(): ColorScheme {
    val base = if (dark) darkColorScheme() else lightColorScheme()
    return base.copy(
        primary = accent,
        onPrimary = onAccent,
        primaryContainer = header,
        onPrimaryContainer = onHeader,
        secondary = accent,
        background = page,
        onBackground = ink,
        surface = page,
        onSurface = ink,
        onSurfaceVariant = ink.copy(alpha = 0.7f),
        surfaceContainer = bar,
        surfaceContainerLow = bar,
        surfaceContainerHigh = page,
        surfaceContainerHighest = bar,
        outline = ink.copy(alpha = 0.5f),
        outlineVariant = line,
    )
}

fun rubikTypography(): Typography {
    val t = Typography()
    return Typography(
        displayLarge = t.displayLarge.copy(fontFamily = Rubik),
        displayMedium = t.displayMedium.copy(fontFamily = Rubik),
        displaySmall = t.displaySmall.copy(fontFamily = Rubik),
        headlineLarge = t.headlineLarge.copy(fontFamily = Rubik),
        headlineMedium = t.headlineMedium.copy(fontFamily = Rubik),
        headlineSmall = t.headlineSmall.copy(fontFamily = Rubik),
        titleLarge = t.titleLarge.copy(fontFamily = Rubik),
        titleMedium = t.titleMedium.copy(fontFamily = Rubik),
        titleSmall = t.titleSmall.copy(fontFamily = Rubik),
        bodyLarge = t.bodyLarge.copy(fontFamily = Rubik),
        bodyMedium = t.bodyMedium.copy(fontFamily = Rubik),
        bodySmall = t.bodySmall.copy(fontFamily = Rubik),
        labelLarge = t.labelLarge.copy(fontFamily = Rubik),
        labelMedium = t.labelMedium.copy(fontFamily = Rubik),
        labelSmall = t.labelSmall.copy(fontFamily = Rubik),
    )
}

/**
 * Paints the paper: background, ruled lines (or grid) and the red margin.
 * Ruled lines sit at y = [phase] + k * RowHeight, so rows and the page behind them line up.
 */
fun DrawScope.drawPaper(style: PaperStyle, phase: Float = 0f) {
    drawRect(style.page)
    val spacing = RowHeight.toPx()
    val step = if (style.grid) spacing / 2 else spacing
    val stroke = 1.dp.toPx()

    // Horizontal lines, only those strictly inside (0, height].
    var k = floor(-phase / step) + 1
    while (true) {
        val y = phase + k * step
        if (y > size.height) break
        if (y > 0f) {
            drawLine(style.line, Offset(0f, y - stroke / 2), Offset(size.width, y - stroke / 2), stroke)
        }
        k++
    }

    // Grid: vertical lines measured from the right edge (Hebrew pages start on the right).
    if (style.grid) {
        val count = ceil(size.width / step).toInt()
        for (i in 1..count) {
            val x = size.width - i * step
            drawLine(style.line, Offset(x, 0f), Offset(x, size.height), stroke)
        }
    }

    // Double red margin line, just past the checkbox column on the right.
    style.margin?.let { m ->
        val x = size.width - 54.dp.toPx()
        drawLine(m, Offset(x, 0f), Offset(x, size.height), stroke)
        drawLine(m, Offset(x - 3.dp.toPx(), 0f), Offset(x - 3.dp.toPx(), size.height), stroke)
    }
}
