package com.timpsonlyceum.lyceum.ui.components

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.unit.dp

/**
 * Drawn stand-ins for SF Symbols on chrome buttons where Material's look-alike is a
 * different mark (Route, EmojiEvents) or a smaller, lighter one (Close). Drawn at their true size on a
 * 26 dp grid (one unit = one dp), matching iOS's 16 pt semibold symbol in its 38 pt
 * disc; [ChromeDisc] draws any icon that isn't Material's 24 dp at its own size.
 */
internal object ChromeGlyphs {
    private const val STROKE = 2.05f

    private fun glyph(name: String, vararg strokes: String, width: Float = STROKE): ImageVector =
        ImageVector.Builder(name, 26.dp, 26.dp, 26f, 26f).apply {
            strokes.forEach {
                addPath(
                    pathData = PathParser().parsePathString(it).toNodes(),
                    stroke = SolidColor(Color.Black), strokeLineWidth = width,
                    strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round,
                )
            }
        }.build()

    private fun ring(cx: Float, cy: Float, r: Float) =
        "M${cx - r},$cy a$r,$r 0 1,0 ${2 * r},0 a$r,$r 0 1,0 ${-2 * r},0 Z"

    /** point.topleft.down.to.point.bottomright.curvepath — the Course Map button. */
    val curvePath by lazy {
        glyph(
            "chromeCurvePath",
            ring(7.4f, 5.9f, 2.65f),
            ring(18.9f, 21.0f, 2.65f),
            "M7.4,8.55 V9.6 C7.5,12.2 9.4,13 12,13.6 C15.6,14.4 18.9,15.2 18.9,18.35",
        )
    }

    /** trophy — the Hall of Scholars button. */
    val trophy by lazy {
        glyph(
            "chromeTrophy",
            "M7.6,2.8 H18.4 V9 C18.4,12.8 16,15.3 13,15.3 C10,15.3 7.6,12.8 7.6,9 Z",
            "M7.6,4.4 H5.4 C4.5,4.4 4,4.9 4,5.8 C4,8.6 5.6,10.8 8.4,11.4",
            "M18.4,4.4 H20.6 C21.5,4.4 22,4.9 22,5.8 C22,8.6 20.4,10.8 17.6,11.4",
            "M13,15.3 V19.2",
            "M9.2,19.2 H16.8 Q18.2,19.2 18.2,20.6 V22.4 Q18.2,23.8 16.8,23.8 H9.2 Q7.8,23.8 7.8,22.4 V20.6 Q7.8,19.2 9.2,19.2 Z",
        )
    }

    /** flag.checkered — the course review's End button: a waving chequered flag on a pole. */
    val flagCheckered: ImageVector get() = SfGlyphs.flagCheckered

    /** flag — the discussion menu's Report comment, outline, in the box iOS gives a 17 pt menu symbol. */
    val flag: ImageVector get() = SfGlyphs.flag

    /** hand.raised — the discussion menu's Block, outline, in the box iOS gives a 17 pt menu symbol. */
    val handRaised: ImageVector get() = SfGlyphs.handRaised

    /** ellipsis — a comment's More actions (iOS: 13 pt regular; its box is SfGlyphs.sized(ellipsis, 13f)). */
    val ellipsis: ImageVector get() = SfGlyphs.ellipsis

    /** gearshape — the Progress tab's Settings button (Material's Settings is a filled six-tooth gear). */
    val gear by lazy {
        glyph(
            "chromeGear",
            "M10.88,6.07 L11.34,3.60 L14.66,3.60 L15.12,6.07 L16.40,6.60 L18.48,5.18 L20.82,7.52 L19.40,9.60 " +
                "L19.93,10.88 L22.40,11.34 L22.40,14.66 L19.93,15.12 L19.40,16.40 L20.82,18.48 L18.48,20.82 " +
                "L16.40,19.40 L15.12,19.93 L14.66,22.40 L11.34,22.40 L10.88,19.93 L9.60,19.40 L7.52,20.82 " +
                "L5.18,18.48 L6.60,16.40 L6.07,15.12 L3.60,14.66 L3.60,11.34 L6.07,10.88 L6.60,9.60 L5.18,7.52 " +
                "L7.52,5.18 L9.60,6.60 Z",
            ring(13f, 13f, 2.9f),
        )
    }

    /** xmark — every chrome Close button (iOS draws it 16 pt across; Material's Close is 11 dp). */
    val xmark by lazy { glyph("chromeXmark", "M6.15,6.15 L19.85,19.85 M19.85,6.15 L6.15,19.85", width = 2.25f) }
}
