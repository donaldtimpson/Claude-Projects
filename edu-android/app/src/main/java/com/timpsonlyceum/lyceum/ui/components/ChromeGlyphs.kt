package com.timpsonlyceum.lyceum.ui.components

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathFillType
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
    val flagCheckered by lazy {
        ImageVector.Builder("chromeFlagCheckered", 26.dp, 26.dp, 26f, 26f).apply {
            addPath(
                pathData = PathParser().parsePathString("M5.2,4.2 V22").toNodes(),
                stroke = SolidColor(Color.Black), strokeLineWidth = 2.2f, strokeLineCap = StrokeCap.Round,
            )
            // The cloth with its dark squares cut out (even-odd), so it tints as one colour.
            addPath(
                pathData = PathParser().parsePathString(
                    "M5.2,4.2 C8.5,2.6 11.5,5.8 15,4.6 C17.5,3.8 19.6,3.6 21.8,4.4 V14.6 " +
                        "C19.6,13.8 17.5,14 15,14.8 C11.5,16 8.5,12.8 5.2,14.4 Z " +
                        "M9.85,5.50 L10.74,5.75 L11.63,5.97 L12.51,6.13 L13.40,6.17 L13.40,8.71 L12.51,8.66 L11.63,8.50 L10.74,8.28 L9.85,8.03 Z " +
                        "M16.95,5.39 L17.84,5.25 L18.73,5.19 L19.61,5.22 L20.50,5.34 L20.50,7.87 L19.61,7.75 L18.73,7.73 L17.84,7.79 L16.95,7.92 Z " +
                        "M6.30,7.66 L7.19,7.58 L8.08,7.64 L8.96,7.80 L9.85,8.03 L9.85,10.57 L8.96,10.34 L8.08,10.17 L7.19,10.11 L6.30,10.20 Z " +
                        "M13.40,8.71 L14.29,8.62 L15.18,8.38 L16.06,8.12 L16.95,7.92 L16.95,10.46 L16.06,10.66 L15.18,10.91 L14.29,11.15 L13.40,11.24 Z " +
                        "M9.85,10.57 L10.74,10.82 L11.63,11.04 L12.51,11.19 L13.40,11.24 L13.40,13.77 L12.51,13.73 L11.63,13.57 L10.74,13.35 L9.85,13.10 Z " +
                        "M16.95,10.46 L17.84,10.32 L18.73,10.26 L19.61,10.29 L20.50,10.41 L20.50,12.94 L19.61,12.82 L18.73,12.79 L17.84,12.85 L16.95,12.99 Z",
                ).toNodes(),
                pathFillType = PathFillType.EvenOdd,
                fill = SolidColor(Color.Black),
            )
        }.build()
    }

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
