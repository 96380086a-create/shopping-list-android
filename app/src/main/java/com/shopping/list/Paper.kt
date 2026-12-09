package com.shopping.list

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.random.Random

/** Every row in the list is exactly this tall, so rows line up with the paper's ruled lines. */
val RowHeight = 48.dp

val Rubik = FontFamily(
    Font(R.font.rubik_regular, FontWeight.Normal),
    Font(R.font.rubik_medium, FontWeight.Medium),
    Font(R.font.rubik_bold, FontWeight.Bold),
)

// ---------------------------------------------------------------- Fonts

/** A font for list items. [scale] evens out how big different fonts look at the same size. */
data class ItemFont(val id: String, val name: String, val family: FontFamily, val scale: Float) {
    fun size(base: Float = 16f): TextUnit = (base * scale).sp
}

val ItemFonts = listOf(
    ItemFont("gveret", "גברת לוין – כתב יד", FontFamily(Font(R.font.gveret_levin)), 1.5f),
    ItemFont("amatic", "אמטיק – כתב יד דק", FontFamily(Font(R.font.amatic_sc)), 1.55f),
    ItemFont("karantina", "קרנטינה – צר ומודגש", FontFamily(Font(R.font.karantina)), 1.5f),
    ItemFont("rubik", "רוביק – נקי ומודרני", Rubik, 1.0f),
    ItemFont("heebo", "היבו – פשוט וקריא", FontFamily(Font(R.font.heebo)), 1.0f),
    ItemFont("varela", "ורלה – עגול ורך", FontFamily(Font(R.font.varela_round)), 1.0f),
    ItemFont("secular", "סקולר – עבה", FontFamily(Font(R.font.secular_one)), 1.0f),
    ItemFont("suez", "סואץ – כותרתי", FontFamily(Font(R.font.suez_one)), 1.0f),
    ItemFont("miriam", "מרים – גיאומטרי", FontFamily(Font(R.font.miriam_libre)), 1.0f),
    ItemFont("frank", "פרנק־רוהל – ספרי", FontFamily(Font(R.font.frank_ruhl)), 1.12f),
    ItemFont("david", "דוד – קלאסי", FontFamily(Font(R.font.david_libre)), 1.12f),
    ItemFont("bellefair", "בלפייר – אלגנטי", FontFamily(Font(R.font.bellefair)), 1.15f),
    ItemFont("rashi", "כתב רש\"י", FontFamily(Font(R.font.noto_rashi)), 1.1f),
)

const val AUTO_FONT = "auto"

fun itemFont(id: String): ItemFont = ItemFonts.firstOrNull { it.id == id } ?: ItemFonts.first()

// ---------------------------------------------------------------- Paper styles

enum class Texture { None, Crumpled, Receipt, Parchment, Dots, Blueprint, Sticky }

data class PaperStyle(
    val id: String,
    val name: String,
    val page: Color,
    val header: Color,
    val onHeader: Color,
    val bar: Color,
    val line: Color?,
    val ink: Color,
    val accent: Color,
    val onAccent: Color = Color.White,
    val margin: Color? = null,
    val grid: Boolean = false,
    val dashed: Boolean = false,
    val texture: Texture = Texture.None,
    val fontId: String = "gveret",
    val dark: Boolean = false,
) {
    val inkFaded: Color get() = ink.copy(alpha = 0.45f)
}

val PaperStyles = listOf(
    PaperStyle(
        id = "yellow", name = "מחברת צהובה",
        page = Color(0xFFFFF6A8), header = Color(0xFF8E2B2B), onHeader = Color(0xFFFFF6E0),
        bar = Color(0xFFFBEA87), line = Color(0xFF9DBCE0), margin = Color(0xFFE57373),
        ink = Color(0xFF1F2A5A), accent = Color(0xFF1F4E9C),
    ),
    PaperStyle(
        id = "crumpled", name = "דף מקומט",
        page = Color(0xFFF3F1EC), header = Color(0xFF55595E), onHeader = Color.White,
        bar = Color(0xFFE6E3DC), line = Color(0x33A0AAB5), texture = Texture.Crumpled,
        ink = Color(0xFF2B2F36), accent = Color(0xFF3D5A80),
    ),
    PaperStyle(
        id = "receipt", name = "גב של קבלה",
        page = Color(0xFFF5F2EA), header = Color(0xFF3A3A3A), onHeader = Color(0xFFF5F2EA),
        bar = Color(0xFFE9E5DA), line = Color(0x40888888), dashed = true, texture = Texture.Receipt,
        ink = Color(0xFF33333A), accent = Color(0xFF555560), fontId = "gveret",
    ),
    PaperStyle(
        id = "parchment", name = "קלף עתיק",
        page = Color(0xFFF1E0BA), header = Color(0xFF5A3A1A), onHeader = Color(0xFFF8EBD0),
        bar = Color(0xFFE6D2A6), line = Color(0x30704A20), texture = Texture.Parchment,
        ink = Color(0xFF3B2410), accent = Color(0xFF7A4A1C), fontId = "rashi",
    ),
    PaperStyle(
        id = "sticky", name = "פתק דביק ורוד",
        page = Color(0xFFFFC4D8), header = Color(0xFFB0306A), onHeader = Color.White,
        bar = Color(0xFFF9B0C9), line = null, texture = Texture.Sticky,
        ink = Color(0xFF4A1830), accent = Color(0xFFB0306A), fontId = "amatic",
    ),
    PaperStyle(
        id = "dots", name = "מחברת נקודות",
        page = Color(0xFFFBFAF7), header = Color(0xFF2F3E46), onHeader = Color.White,
        bar = Color(0xFFEFEDE8), line = null, texture = Texture.Dots,
        ink = Color(0xFF22303A), accent = Color(0xFF52796F), fontId = "varela",
    ),
    PaperStyle(
        id = "blueprint", name = "שרטוט כחול",
        page = Color(0xFF1F4F8F), header = Color(0xFF15365F), onHeader = Color.White,
        bar = Color(0xFF1A4478), line = null, texture = Texture.Blueprint,
        ink = Color(0xFFF2F6FC), accent = Color(0xFFFFD166), onAccent = Color(0xFF15365F),
        fontId = "karantina", dark = true,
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
        ink = Color(0xFF1B1F1B), accent = Color(0xFF2E7D32), fontId = "rubik",
    ),
)

fun paperStyle(id: String): PaperStyle = PaperStyles.firstOrNull { it.id == id } ?: PaperStyles.first()

val LocalPaper = staticCompositionLocalOf { PaperStyles.first() }
val LocalItemFont = staticCompositionLocalOf { ItemFonts.first() }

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
        outlineVariant = line ?: ink.copy(alpha = 0.15f),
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

// ---------------------------------------------------------------- Drawing

/**
 * Paints the page: background, texture, and ruled lines at y = [phase] + k * RowHeight,
 * so the lines stay under the list rows while scrolling. [top] is where the visible page
 * starts (below the top bar). A row being swiped paints itself with [texture] = false.
 */
fun DrawScope.drawPaper(style: PaperStyle, phase: Float = 0f, top: Float = 0f, texture: Boolean = true) {
    drawRect(style.page)
    if (texture) drawTexture(style, top)

    val spacing = RowHeight.toPx()
    val step = if (style.grid) spacing / 2 else spacing
    val stroke = 1.dp.toPx()

    style.line?.let { lineColor ->
        val effect = if (style.dashed) PathEffect.dashPathEffect(floatArrayOf(4.dp.toPx(), 4.dp.toPx())) else null
        var k = floor(-phase / step) + 1
        while (true) {
            val y = phase + k * step
            if (y > size.height) break
            if (y > 0f) {
                drawLine(lineColor, Offset(0f, y - stroke / 2), Offset(size.width, y - stroke / 2), stroke, pathEffect = effect)
            }
            k++
        }
        // Grid: vertical lines measured from the right edge (Hebrew pages start on the right).
        if (style.grid) {
            val count = ceil(size.width / step).toInt()
            for (i in 1..count) {
                val x = size.width - i * step
                drawLine(lineColor, Offset(x, 0f), Offset(x, size.height), stroke)
            }
        }
    }

    // Double red margin line, just past the checkbox column on the right.
    style.margin?.let { m ->
        val x = size.width - 54.dp.toPx()
        drawLine(m, Offset(x, 0f), Offset(x, size.height), stroke)
        drawLine(m, Offset(x - 3.dp.toPx(), 0f), Offset(x - 3.dp.toPx(), size.height), stroke)
    }
}

private fun DrawScope.drawTexture(style: PaperStyle, top: Float) {
    when (style.texture) {
        Texture.None -> Unit
        Texture.Crumpled -> drawCrumpled()
        Texture.Receipt -> drawReceipt(style, top)
        Texture.Parchment -> drawParchment()
        Texture.Dots -> drawDots(style.ink.copy(alpha = 0.22f))
        Texture.Blueprint -> drawBlueprint()
        Texture.Sticky -> drawSticky()
    }
}

/** Facets of light and shadow on a jittered triangle mesh, plus a few sharp creases. */
private fun DrawScope.drawCrumpled() {
    val rnd = Random(7)
    val cell = 70.dp.toPx()
    val cols = ceil(size.width / cell).toInt() + 1
    val rows = ceil(size.height / cell).toInt() + 1
    val pts = Array(rows + 1) { r ->
        Array(cols + 1) { c ->
            Offset(
                c * cell + (rnd.nextFloat() - 0.5f) * cell * 0.7f,
                r * cell + (rnd.nextFloat() - 0.5f) * cell * 0.7f,
            )
        }
    }
    fun tri(a: Offset, b: Offset, c: Offset) {
        val shade = rnd.nextFloat()
        val color = if (shade < 0.5f) Color.Black.copy(alpha = 0.015f + shade * 0.07f)
        else Color.White.copy(alpha = (shade - 0.5f) * 0.5f)
        drawPath(Path().apply { moveTo(a.x, a.y); lineTo(b.x, b.y); lineTo(c.x, c.y); close() }, color)
    }
    for (r in 0 until rows) for (c in 0 until cols) {
        val p00 = pts[r][c]; val p01 = pts[r][c + 1]; val p10 = pts[r + 1][c]; val p11 = pts[r + 1][c + 1]
        if (rnd.nextBoolean()) { tri(p00, p01, p11); tri(p00, p11, p10) } else { tri(p00, p01, p10); tri(p01, p11, p10) }
    }
    // Long creases: a bright ridge with a soft shadow beside it.
    repeat(7) {
        val a = Offset(rnd.nextFloat() * size.width, rnd.nextFloat() * size.height)
        val b = Offset(rnd.nextFloat() * size.width, rnd.nextFloat() * size.height)
        drawLine(Color.White.copy(alpha = 0.55f), a, b, 1.5.dp.toPx())
        drawLine(Color.Black.copy(alpha = 0.06f), a + Offset(2f, 2f), b + Offset(2f, 2f), 2.dp.toPx())
    }
}

/** The back of a thermal receipt: faint mirrored print showing through, torn top edge. */
private fun DrawScope.drawReceipt(style: PaperStyle, top: Float) {
    val rnd = Random(3)
    val lineH = 14.dp.toPx()
    var y = 30.dp.toPx()
    val left = 24.dp.toPx()
    val right = size.width - 24.dp.toPx()
    while (y < size.height) {
        // A "price" block on one side and a "product" block on the other, very faint.
        val nameW = (0.25f + rnd.nextFloat() * 0.35f) * (right - left)
        val priceW = 30.dp.toPx() + rnd.nextFloat() * 20.dp.toPx()
        val ink = Color(0xFF333333).copy(alpha = 0.05f)
        drawRect(ink, Offset(right - nameW, y), androidx.compose.ui.geometry.Size(nameW, 5.dp.toPx()))
        drawRect(ink, Offset(left, y), androidx.compose.ui.geometry.Size(priceW, 5.dp.toPx()))
        y += lineH + if (rnd.nextFloat() < 0.15f) lineH else 0f
    }
    // Faded edges, like a long strip of thermal paper.
    drawRect(
        Brush.horizontalGradient(
            0f to Color.Black.copy(alpha = 0.06f), 0.06f to Color.Transparent,
            0.94f to Color.Transparent, 1f to Color.Black.copy(alpha = 0.06f),
        )
    )
    // Torn zig-zag edge hanging from the header.
    val tooth = 7.dp.toPx()
    val path = Path().apply {
        moveTo(0f, top)
        var x = 0f
        var up = false
        while (x <= size.width + tooth) {
            lineTo(x, top + if (up) 0f else tooth * (0.6f + rnd.nextFloat() * 0.6f))
            x += tooth
            up = !up
        }
        lineTo(size.width, top)
        close()
    }
    drawPath(path, style.header)
}

/** Warm vignette with age spots. */
private fun DrawScope.drawParchment() {
    val rnd = Random(11)
    repeat(25) {
        val c = Offset(rnd.nextFloat() * size.width, rnd.nextFloat() * size.height)
        val r = (20 + rnd.nextFloat() * 90).dp.toPx()
        drawCircle(
            Brush.radialGradient(listOf(Color(0xFF8B5A2B).copy(alpha = 0.07f), Color.Transparent), c, r),
            r, c,
        )
    }
    drawRect(
        Brush.radialGradient(
            0.55f to Color.Transparent,
            1f to Color(0xFF6B4423).copy(alpha = 0.35f),
            center = Offset(size.width / 2, size.height / 2),
            radius = maxOf(size.width, size.height) * 0.75f,
        )
    )
}

private fun DrawScope.drawDots(color: Color) {
    val step = 24.dp.toPx()
    val r = 1.3.dp.toPx()
    var y = step / 2
    while (y < size.height) {
        var x = size.width - step / 2
        while (x > 0) {
            drawCircle(color, r, Offset(x, y))
            x -= step
        }
        y += step
    }
}

private fun DrawScope.drawBlueprint() {
    val minor = 12.dp.toPx()
    var i = 0
    var x = size.width
    while (x > 0) {
        drawLine(Color.White.copy(alpha = if (i % 4 == 0) 0.18f else 0.07f), Offset(x, 0f), Offset(x, size.height), 1f)
        x -= minor; i++
    }
    i = 0
    var y = 0f
    while (y < size.height) {
        drawLine(Color.White.copy(alpha = if (i % 4 == 0) 0.18f else 0.07f), Offset(0f, y), Offset(size.width, y), 1f)
        y += minor; i++
    }
    drawRect(
        Brush.radialGradient(
            0.5f to Color.Transparent, 1f to Color.Black.copy(alpha = 0.3f),
            center = Offset(size.width / 2, size.height / 2),
            radius = maxOf(size.width, size.height) * 0.8f,
        )
    )
}

/** A soft lighting gradient, slightly curled at the bottom corner like a real sticky note. */
private fun DrawScope.drawSticky() {
    drawRect(
        Brush.verticalGradient(
            0f to Color.White.copy(alpha = 0.18f),
            0.3f to Color.Transparent,
            1f to Color.Black.copy(alpha = 0.08f),
        )
    )
    val c = Offset(0f, size.height)
    val r = size.width * 0.45f
    drawCircle(Brush.radialGradient(listOf(Color.Black.copy(alpha = 0.12f), Color.Transparent), c, r), r, c)
}
