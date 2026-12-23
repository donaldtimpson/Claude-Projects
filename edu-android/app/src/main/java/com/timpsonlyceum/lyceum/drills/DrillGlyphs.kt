package com.timpsonlyceum.lyceum.drills

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PanToolAlt
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.graphics.vector.group
import androidx.compose.ui.unit.dp

/**
 * Drawn stand-ins for the SF Symbols that Material has no counterpart for, so a
 * drill's medallion shows the same mark as on iOS (a Material flask is not an
 * atom). Stroked line art on a 24-unit grid, tinted by the medallion like any icon.
 */
internal object DrillGlyphs {
    private fun glyph(name: String, width: Float = 2f, vararg strokes: String, fills: List<String> = emptyList()): ImageVector =
        ImageVector.Builder(name, 24.dp, 24.dp, 24f, 24f).apply {
            strokes.forEach {
                addPath(
                    pathData = PathParser().parsePathString(it).toNodes(),
                    stroke = SolidColor(Color.Black), strokeLineWidth = width,
                    strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round,
                )
            }
            fills.forEach { addPath(pathData = PathParser().parsePathString(it).toNodes(), fill = SolidColor(Color.Black)) }
        }.build()

    /** [glyph] drawn [scale]× about the centre: line art on a smaller grid, filling the box as SF Symbols do. */
    private fun scaledGlyph(name: String, width: Float, scale: Float, vararg strokes: String, fills: List<String> = emptyList()): ImageVector =
        ImageVector.Builder(name, 24.dp, 24.dp, 24f, 24f).apply {
            group(scaleX = scale, scaleY = scale, pivotX = 12f, pivotY = 12f) {
                strokes.forEach {
                    addPath(
                        pathData = PathParser().parsePathString(it).toNodes(),
                        stroke = SolidColor(Color.Black), strokeLineWidth = width,
                        strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round,
                    )
                }
                fills.forEach { addPath(pathData = PathParser().parsePathString(it).toNodes(), fill = SolidColor(Color.Black)) }
            }
        }.build()

    private fun dot(cx: Float, cy: Float, r: Float) =
        "M${cx - r},$cy a$r,$r 0 1,0 ${2 * r},0 a$r,$r 0 1,0 ${-2 * r},0 Z"

    /** plus.forwardslash.minus / plus.slash.minus */
    val plusSlashMinus by lazy {
        glyph("plusSlashMinus", 2f, "M7,2.5 V11.5 M2.5,7 H11.5", "M17,3.5 L7,20.5", "M12.5,17 H21.5")
    }

    /** parentheses */
    val parentheses by lazy { glyph("parentheses", 2f, "M9,3 C5,7.5 5,16.5 9,21", "M15,3 C19,7.5 19,16.5 15,21") }

    /** x.squareroot */
    val squareRoot by lazy { glyph("squareRoot", 1.9f, "M2,13.5 L4.8,12.5 L8.2,20.5 L12,3.5 H22", "M14.2,9.5 L20,16.5 M20,9.5 L14.2,16.5") }

    /** divide */
    val divide by lazy { glyph("divide", 2.2f, "M4,12 H20", fills = listOf(dot(12f, 5.8f, 1.9f), dot(12f, 18.2f, 1.9f))) }

    /** atom — indivisible */
    val atom by lazy {
        ImageVector.Builder("atom", 24.dp, 24.dp, 24f, 24f).apply {
            val orbit = PathParser().parsePathString("M1.5,12 A10.5,4.2 0 1,0 22.5,12 A10.5,4.2 0 1,0 1.5,12 Z").toNodes()
            listOf(0f, 60f, 120f).forEach { deg ->
                group(rotate = deg, pivotX = 12f, pivotY = 12f) {
                    addPath(pathData = orbit, stroke = SolidColor(Color.Black), strokeLineWidth = 1.5f)
                }
            }
            addPath(pathData = PathParser().parsePathString(dot(12f, 12f, 2.1f)).toNodes(), fill = SolidColor(Color.Black))
        }.build()
    }

    /** line.diagonal — slope of the tangent */
    val lineDiagonal by lazy { glyph("lineDiagonal", 2.4f, "M5,19 L19,5") }

    /** circle.and.line.horizontal */
    val circleAndLine by lazy { glyph("circleAndLine", 2f, "M1.5,12 H7 M17,12 H22.5", "M7,12 a5,5 0 1,0 10,0 a5,5 0 1,0 -10,0 Z") }

    /** equal */
    val equal by lazy { glyph("equal", 2.4f, "M5,9 H19 M5,15 H19") }

    /** equal.circle — renames the subject */
    val equalCircle by lazy { glyph("equalCircle", 1.8f, "M2,12 a10,10 0 1,0 20,0 a10,10 0 1,0 -20,0 Z", "M7.5,9.5 H16.5 M7.5,14.5 H16.5") }

    /** angle */
    val angle by lazy { glyph("angle", 2f, "M21,19 H3.5 L16,4.5", "M11,19 A7.5,7.5 0 0,0 8.4,13.3") }

    /** function — f(x) */
    val function by lazy {
        glyph(
            "function", 1.8f,
            "M10.5,4 C8.6,3.6 7.6,4.6 7.2,6.8 L5.3,18.6 C4.9,20.6 4,21 2.5,20.7",
            "M4.5,10 H10",
            "M14,8 C12.4,10.6 12.4,15.4 14,18",
            "M21,8 C22.6,10.6 22.6,15.4 21,18",
            "M15.4,10.6 L19.6,15.4 M19.6,10.6 L15.4,15.4",
        )
    }

    /** scroll — the course syllabus row */
    val scroll by lazy {
        scaledGlyph(
            "scroll", 1.7f, 1.3f,
            // Sheet: rolled lip at the top left, roll along the bottom right.
            "M8.6,3.5 H16.8 A1.7,1.7 0 0,1 18.5,5.2 V16",
            "M8.6,3.5 A2.1,2.1 0 0,0 6.5,5.6 V7 H8.7 V18.4 A2.1,2.1 0 0,0 10.8,20.5 H18.6 A2.25,2.25 0 0,0 18.6,16 H11.2 V18.2",
            "M11.6,7.6 H15.4 M11.6,10.6 H14",
        )
    }

    /** book.closed — a textbook */
    val bookClosed by lazy {
        scaledGlyph(
            "bookClosed", 1.7f, 1.25f,
            "M6.5,18.5 V5.5 A2,2 0 0,1 8.5,3.5 H16.8 A1.7,1.7 0 0,1 18.5,5.2 V16.5 H8.6 A2,2 0 0,0 8.6,20.5 H18.5",
            "M9.4,3.8 V16.2",
        )
    }

    /** play.rectangle — a video */
    val playRectangle by lazy {
        scaledGlyph(
            "playRectangle", 1.75f, 1.2f,
            "M5.5,5 H18.5 A3,3 0 0,1 21.5,8 V16 A3,3 0 0,1 18.5,19 H5.5 A3,3 0 0,1 2.5,16 V8 A3,3 0 0,1 5.5,5 Z",
            fills = listOf("M10,8.6 L15.6,12 L10,15.4 Z"),
        )
    }

    /** chart.line.uptrend.xyaxis — exponential growth */
    val uptrendAxes by lazy { glyph("uptrendAxes", 1.9f, "M3,3 V21 H21", "M6.5,16.5 L10.5,11.5 L13.5,13.5 L20,6") }

    /** chart.xyaxis.line */
    val curveAxes by lazy { glyph("curveAxes", 1.9f, "M3,3 V21 H21", "M6,18 C8,10 12,7.5 20,6.5") }

    /** rectangle.split.2x1 */
    val rectangleSplit by lazy { glyph("rectangleSplit", 1.9f, "M5,5 H19 Q21,5 21,7 V17 Q21,19 19,19 H5 Q3,19 3,17 V7 Q3,5 5,5 Z", "M12,5 V19") }

    /** character.cursor.ibeam */
    val characterCursor by lazy { glyph("characterCursor", 1.9f, "M2.5,19.5 L7.5,4.5 L12.5,19.5 M4.6,14 H10.4", "M18,4 V20 M15.8,4 H20.2 M15.8,20 H20.2") }

    /** scope */
    val scope by lazy { glyph("scope", 1.9f, "M4,12 a8,8 0 1,0 16,0 a8,8 0 1,0 -16,0 Z", "M12,1.5 V8 M12,16 V22.5 M1.5,12 H8 M16,12 H22.5") }

    /** scalemass — comparison */
    val scaleMass by lazy { glyph("scaleMass", 1.9f, "M9.2,8 A2.8,2.8 0 1,1 14.8,8", "M6.5,8.5 H17.5 L20.5,20 H3.5 Z") }

    /** hand.point.right — Material's pointing hand, turned to point right. */
    val handPointRight by lazy { rotated("handPointRight", Icons.Filled.PanToolAlt, 90f) }

    private fun rotated(name: String, icon: ImageVector, degrees: Float): ImageVector =
        ImageVector.Builder(name, 24.dp, 24.dp, icon.viewportWidth, icon.viewportHeight).apply {
            group(rotate = degrees, pivotX = icon.viewportWidth / 2, pivotY = icon.viewportHeight / 2) {
                fun copy(g: androidx.compose.ui.graphics.vector.VectorGroup) {
                    g.forEach { node ->
                        when (node) {
                            is androidx.compose.ui.graphics.vector.VectorPath ->
                                addPath(pathData = node.pathData, pathFillType = node.pathFillType, fill = node.fill ?: SolidColor(Color.Black))
                            is androidx.compose.ui.graphics.vector.VectorGroup -> copy(node)
                        }
                    }
                }
                copy(icon.root)
            }
        }.build()
}
