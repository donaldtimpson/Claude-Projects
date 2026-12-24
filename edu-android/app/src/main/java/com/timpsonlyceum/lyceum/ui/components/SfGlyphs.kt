package com.timpsonlyceum.lyceum.ui.components

import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.foundation.layout.size
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.graphics.vector.group
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp

/**
 * Drawn equivalents of the SF Symbols the iOS app shows where Material's stand-in is a
 * different mark (an open book for books.vertical, a dumbbell for the weightlifter…).
 * Each is our own line art, drawn on a grid where 100 units are the symbol's point size,
 * and sized like the iOS image: at its default size a glyph's box is the frame SF gives
 * that symbol at the point size iOS uses (named per glyph), so it lays out the same.
 * Use [sized] / [SfIcon] for another point size. The path data is generated from a drawing
 * spec; redraw a glyph whole rather than nudging single numbers.
 */
object SfGlyphs {
    private sealed interface El
    private class Stroke(val width: Float, val d: String, val round: Boolean = true) : El
    private class Fill(val d: String, val evenOdd: Boolean = false, val outline: Float = 0f) : El

    private fun build(name: String, pt: Float, fw: Float, fh: Float, dy: Float, mirror: Boolean, vararg els: El): ImageVector =
        ImageVector.Builder(name, (fw * pt / 100f).dp, (fh * pt / 100f).dp, fw, fh).apply {
            group(scaleX = if (mirror) -1f else 1f, pivotX = fw / 2f) {
                group(translationX = -(70f - fw / 2f), translationY = -(70f - fh / 2f) + dy) {
                    els.forEach { e ->
                        when (e) {
                            is Stroke -> addPath(
                                pathData = PathParser().parsePathString(e.d).toNodes(),
                                stroke = SolidColor(Color.Black), strokeLineWidth = e.width,
                                strokeLineCap = if (e.round) StrokeCap.Round else StrokeCap.Butt,
                                strokeLineJoin = StrokeJoin.Round,
                            )
                            is Fill -> addPath(
                                pathData = PathParser().parsePathString(e.d).toNodes(),
                                pathFillType = if (e.evenOdd) PathFillType.EvenOdd else PathFillType.NonZero,
                                fill = SolidColor(Color.Black),
                                stroke = if (e.outline > 0f) SolidColor(Color.Black) else null,
                                strokeLineWidth = e.outline,
                                strokeLineJoin = StrokeJoin.Round,
                            )
                        }
                    }
                }
            }
        }.build()

    /** The box iOS gives [glyph] when the symbol is set at [pt] points. */
    fun sized(glyph: ImageVector, pt: Float): DpSize =
        DpSize((glyph.viewportWidth * pt / 100f).dp, (glyph.viewportHeight * pt / 100f).dp)

    /** books.vertical.fill — the Courses tab (iOS: 24 pt) */
    val booksVertical: ImageVector by lazy {
        build(
            "sf_booksVertical", 24f, 142f, 126f, -2f, false,
            Fill("M17.5,31.5 H26.5 A6,6 0 0,1 32.5,37.5 V118.5 A6,6 0 0,1 26.5,124.5 H17.5 A6,6 0 0,1 11.5,118.5 V37.5 A6,6 0 0,1 17.5,31.5 Z"),
            Fill("M44,48 H64 A6,6 0 0,1 70,54 V118.5 A6,6 0 0,1 64,124.5 H44 A6,6 0 0,1 38,118.5 V54 A6,6 0 0,1 44,48 Z M49.25,60 H58.75 A2.75,2.75 0 0,1 61.5,62.75 V62.75 A2.75,2.75 0 0,1 58.75,65.5 H49.25 A2.75,2.75 0 0,1 46.5,62.75 V62.75 A2.75,2.75 0 0,1 49.25,60 Z M49.25,107 H58.75 A2.75,2.75 0 0,1 61.5,109.75 V109.75 A2.75,2.75 0 0,1 58.75,112.5 H49.25 A2.75,2.75 0 0,1 46.5,109.75 V109.75 A2.75,2.75 0 0,1 49.25,107 Z", evenOdd = true),
            Fill("M82,18 H94 A6,6 0 0,1 100,24 V118.5 A6,6 0 0,1 94,124.5 H82 A6,6 0 0,1 76,118.5 V24 A6,6 0 0,1 82,18 Z"),
            Fill("M111.52,34.03 L113.08,34.07 L114.58,34.51 L115.92,35.33 L117,36.47 L117.74,37.84 L118.11,39.37 L126.32,117.44 L126.27,119 L125.83,120.5 L125.01,121.84 L123.87,122.92 L122.5,123.66 L120.98,124.03 L112.02,124.97 L110.46,124.93 L108.96,124.48 L107.62,123.67 L106.54,122.53 L105.8,121.15 L105.43,119.63 L97.22,41.56 L97.27,39.99 L97.71,38.49 L98.53,37.16 L99.67,36.08 L101.04,35.33 L102.56,34.97 Z"),
        )
    }

    /** square.stack.3d.up.fill — the Review tab (iOS: 24 pt) */
    val stack3dUpFill: ImageVector by lazy {
        build(
            "sf_stack3dUpFill", 24f, 125f, 136f, -2.5f, false,
            Fill("M70,29 L115,53 L70,78 L25,53 Z", outline = 9f),
            Stroke(10f, "M24,79 L70,103 L116,79"),
            Stroke(10f, "M24,101 L70,125 L116,101"),
        )
    }

    /** figure.strengthtraining.traditional — the Drills tab (iOS: 24 pt) */
    val strengthTraining: ImageVector by lazy {
        build(
            "sf_strengthTraining", 24f, 142f, 136f, -2f, false,
            Fill("M59.5,24.5 A10.5,10.5 0 1,1 80.5,24.5 A10.5,10.5 0 1,1 59.5,24.5 Z"),
            Stroke(7f, "M14,78.5 H126"),
            Stroke(9f, "M22.5,65 V92 M117.5,65 V92"),
            Stroke(9f, "M59,42 L39,80 M81,42 L101,80"),
            Fill("M59.5,37 H80.5 A4.5,4.5 0 0,1 85,41.5 V41.5 A4.5,4.5 0 0,1 80.5,46 H59.5 A4.5,4.5 0 0,1 55,41.5 V41.5 A4.5,4.5 0 0,1 59.5,37 Z"),
            Fill("M59,40 H81 V71 H59 Z"),
            Fill("M62,83 H78 A3,3 0 0,1 81,86 V90 A3,3 0 0,1 78,93 H62 A3,3 0 0,1 59,90 V86 A3,3 0 0,1 62,83 Z"),
            Stroke(9f, "M63,90 L53,125 M77,90 L87,125"),
        )
    }

    /** figure.run — the Milestones badge (iOS: 26 pt) */
    val figureRun: ImageVector by lazy {
        build(
            "sf_figureRun", 26f, 110f, 130f, -2f, false,
            Fill("M69,28 A11,11 0 1,1 91,28 A11,11 0 1,1 69,28 Z"),
            Stroke(14f, "M66,50 L58,82"),
            Stroke(12f, "M66,49 L48,51 L45,68"),
            Stroke(12f, "M70,52 L88,66 L109,58"),
            Stroke(13f, "M57,84 L51,104 L33,122"),
            Stroke(13f, "M60,84 L89,95 L72,110"),
        )
    }

    /** target — the Mastery badge (iOS: 26 pt) */
    val target: ImageVector by lazy {
        build(
            "sf_target", 26f, 121f, 121f, -1.5f, false,
            Stroke(12.5f, "M24.25,73 A45.75,45.75 0 1,1 115.75,73 A45.75,45.75 0 1,1 24.25,73 Z"),
            Stroke(10f, "M44,73 A26,26 0 1,1 96,73 A26,26 0 1,1 44,73 Z"),
            Fill("M58,73 A12,12 0 1,1 82,73 A12,12 0 1,1 58,73 Z"),
        )
    }

    /** building.columns.fill — the Lyceum's temple mark and the Completion badge (iOS: 26 pt) */
    val buildingColumnsFill: ImageVector by lazy {
        build(
            "sf_buildingColumnsFill", 26f, 143f, 131f, -1f, false,
            Fill("M70,19 L120,50 L20,50 Z", outline = 6f),
            Fill("M23.5,57 H39.5 A3,3 0 0,1 42.5,60 V62 A3,3 0 0,1 39.5,65 H23.5 A3,3 0 0,1 20.5,62 V60 A3,3 0 0,1 23.5,57 Z M49.5,57 H65.5 A3,3 0 0,1 68.5,60 V62 A3,3 0 0,1 65.5,65 H49.5 A3,3 0 0,1 46.5,62 V60 A3,3 0 0,1 49.5,57 Z M74.5,57 H90.5 A3,3 0 0,1 93.5,60 V62 A3,3 0 0,1 90.5,65 H74.5 A3,3 0 0,1 71.5,62 V60 A3,3 0 0,1 74.5,57 Z M100.5,57 H116.5 A3,3 0 0,1 119.5,60 V62 A3,3 0 0,1 116.5,65 H100.5 A3,3 0 0,1 97.5,62 V60 A3,3 0 0,1 100.5,57 Z"),
            Fill("M27,63 h9 v45 h-9 Z M53,63 h9 v45 h-9 Z M78,63 h9 v45 h-9 Z M104,63 h9 v45 h-9 Z"),
            Fill("M23.5,105 H39.5 A3,3 0 0,1 42.5,108 V110 A3,3 0 0,1 39.5,113 H23.5 A3,3 0 0,1 20.5,110 V108 A3,3 0 0,1 23.5,105 Z M49.5,105 H65.5 A3,3 0 0,1 68.5,108 V110 A3,3 0 0,1 65.5,113 H49.5 A3,3 0 0,1 46.5,110 V108 A3,3 0 0,1 49.5,105 Z M74.5,105 H90.5 A3,3 0 0,1 93.5,108 V110 A3,3 0 0,1 90.5,113 H74.5 A3,3 0 0,1 71.5,110 V108 A3,3 0 0,1 74.5,105 Z M100.5,105 H116.5 A3,3 0 0,1 119.5,108 V110 A3,3 0 0,1 116.5,113 H100.5 A3,3 0 0,1 97.5,110 V108 A3,3 0 0,1 100.5,105 Z"),
            Fill("M15.75,119.5 H124.25 A4.75,4.75 0 0,1 129,124.25 V124.25 A4.75,4.75 0 0,1 124.25,129 H15.75 A4.75,4.75 0 0,1 11,124.25 V124.25 A4.75,4.75 0 0,1 15.75,119.5 Z"),
        )
    }

    /** flame.fill — the Consistency badge and the streak (iOS: 26 pt) */
    val flameFill: ImageVector by lazy {
        build(
            "sf_flameFill", 26f, 103f, 127f, 0f, false,
            Fill("M38,22 C36.5,19 38.5,17.5 42,18.2 C72,24 113,48 113,84 C113,109 95,127 70,127 C45,127 26,110 26,90 C26,72 31,58 37.5,46 C40,52 44,55 50,57 C47,44 42,32 38,22 Z M70,111 C60,111 54,104 54,96 C54,86 59,80 63,72 C64,78 66,82 70,84 C72,78 73,72 72,66 C80,72 86,84 86,96 C86,104 80,111 70,111 Z", evenOdd = true),
        )
    }

    /** safari.fill — the Exploration badge (iOS: 26 pt) */
    val safariFill: ImageVector by lazy {
        build(
            "sf_safariFill", 26f, 121f, 121f, -1.5f, false,
            Fill("M18,72 A52,52 0 1,1 122,72 A52,52 0 1,1 18,72 Z M92.63,49.37 L78.49,80.49 L47.37,94.63 L61.51,63.51 Z", evenOdd = true),
            Fill("M63,72 A7,7 0 1,1 77,72 A7,7 0 1,1 63,72 Z"),
        )
    }

    /** sparkles — the Special badge (iOS: 26 pt) */
    val sparkles: ImageVector by lazy {
        build(
            "sf_sparkles", 26f, 115f, 131f, 0f, false,
            Fill("M77.5,53 Q80.02,86.48 113.5,89 Q80.02,91.52 77.5,125 Q74.98,91.52 41.5,89 Q74.98,86.48 77.5,53 Z", outline = 5f),
            Fill("M42.5,38.5 Q43.76,55.24 60.5,56.5 Q43.76,57.76 42.5,74.5 Q41.24,57.76 24.5,56.5 Q41.24,55.24 42.5,38.5 Z", outline = 4f),
            Fill("M66,16 Q66.81,26.7 77.5,27.5 Q66.81,28.3 66,39 Q65.19,28.3 54.5,27.5 Q65.19,26.7 66,16 Z", outline = 3.5f),
        )
    }

    /** star.fill — a badge of no known category (iOS: 26 pt) */
    val starFill: ImageVector by lazy {
        build(
            "sf_starFill", 26f, 132f, 126f, 0f, false,
            Fill("M70,21.5 L84.69,54.27 L120.41,58.12 L93.78,82.23 L101.15,117.38 L70,99.5 L38.85,117.38 L46.22,82.23 L19.59,58.12 L55.31,54.27 Z", outline = 9f),
        )
    }

    /** lock.fill — a locked badge (iOS: 26 pt) */
    val lockFill: ImageVector by lazy {
        build(
            "sf_lockFill", 26f, 99f, 117f, -2f, false,
            Stroke(12f, "M49,64 V50 A21,21 0 0,1 91,50 V64"),
            Fill("M47,62.5 H93 A12,12 0 0,1 105,74.5 V112 A12,12 0 0,1 93,124 H47 A12,12 0 0,1 35,112 V74.5 A12,12 0 0,1 47,62.5 Z"),
        )
    }

    /** chart.line.uptrend.xyaxis — the Progress tab (iOS: 24 pt) */
    val chartUptrendAxes: ImageVector by lazy {
        build(
            "sf_chartUptrendAxes", 24f, 130f, 108f, -2f, false,
            Stroke(8f, "M21,29 V114 H120"),
            Stroke(8f, "M21,87 L47,61 L73,84 L100,58"),
            Fill("M88,48 L118,40 L109,71 Z", outline = 3f),
        )
    }

    /** square.stack.3d.up — the Daily Review sign-in header (iOS: 38 pt) */
    val stack3dUp: ImageVector by lazy {
        build(
            "sf_stack3dUp", 38f, 125f, 136f, 0f, false,
            Stroke(8f, "M70,31 L114,54 L70,77 L26,54 Z"),
            Stroke(8.5f, "M24,79 L70,103 L116,79"),
            Stroke(8.5f, "M24,101 L70,125 L116,101"),
        )
    }

    /** wifi.slash — offline and couldn't-load screens (iOS: 40 pt) */
    val wifiSlash: ImageVector by lazy {
        build(
            "sf_wifiSlash", 40f, 132f, 120f, 0f, false,
            Stroke(11f, "M26,64.08 L27.22,62.89 L28.47,61.73 L29.75,60.61 L31.06,59.51 L32.39,58.46 L33.76,57.44 L35.15,56.46 L36.57,55.51 L38.01,54.6 L39.47,53.73"),
            Stroke(11f, "M61.82,45.8 L63.51,45.56 L65.2,45.36 L66.89,45.2 L68.59,45.09 L70.3,45.02 L72,45 L73.7,45.02 L75.41,45.09 L77.11,45.2 L78.8,45.36 L80.49,45.56 L82.18,45.8 L83.86,46.09 L85.53,46.42 L87.19,46.8 L88.84,47.22 L90.48,47.68 L92.11,48.19 L93.72,48.74 L95.32,49.33 L96.9,49.96 L98.46,50.63 L100.01,51.35 L101.54,52.1 L103.05,52.89 L104.53,53.73 L105.99,54.6 L107.43,55.51 L108.85,56.46 L110.24,57.44 L111.61,58.46 L112.94,59.51 L114.25,60.61 L115.53,61.73 L116.78,62.89 L118,64.08"),
            Stroke(10.5f, "M40.5,88.75 L41.21,87.74 L41.95,86.74 L42.72,85.78 L43.53,84.84 L44.36,83.92 L45.22,83.04 L46.12,82.18 L47.04,81.35 L47.98,80.55 L48.95,79.79 L49.95,79.05 L50.97,78.35 L52.01,77.68 L53.08,77.05 L54.16,76.45 L55.26,75.88 L56.38,75.36 L57.52,74.87 L58.67,74.41 L59.84,74 L61.02,73.62"),
            Stroke(10.5f, "M93.03,78.35 L94.05,79.05 L95.05,79.79 L96.02,80.55 L96.96,81.35 L97.88,82.18 L98.78,83.04 L99.64,83.92 L100.47,84.84 L101.28,85.78 L102.05,86.74 L102.79,87.74 L103.5,88.75"),
            Fill("M57.5,101 Q70,93 84,101 L73,114 Q70,117 67,114 Z", outline = 8f),
            Stroke(6f, "M32,31 L115,114"),
        )
    }

    /** infinity — the Endless mode button (iOS: 17 pt) */
    val infinity: ImageVector by lazy {
        build(
            "sf_infinity", 17f, 145f, 76f, 0f, false,
            Stroke(9.5f, "M70,72 C58,58 48,48.5 34,48.5 C19.5,48.5 9.5,59 9.5,72 C9.5,85 19.5,95.5 34,95.5 C48,95.5 58,86 70,72 C82,58 92,48.5 106,48.5 C120.5,48.5 130.5,59 130.5,72 C130.5,85 120.5,95.5 106,95.5 C92,95.5 82,86 70,72 Z"),
        )
    }

    /** checkmark.seal.fill — all caught up, streak kept (iOS: 44 pt) */
    val checkmarkSealFill: ImageVector by lazy {
        build(
            "sf_checkmarkSealFill", 44f, 129f, 132f, 0f, false,
            Fill("M125.5,70 L125.34,71.45 L124.86,72.88 L124.09,74.26 L123.06,75.58 L121.8,76.82 L120.38,77.98 L118.85,79.05 L117.26,80.05 L115.69,80.97 L114.19,81.84 L112.81,82.68 L111.6,83.52 L110.59,84.37 L109.81,85.28 L109.26,86.26 L108.96,87.34 L108.87,88.54 L108.97,89.86 L109.24,91.31 L109.62,92.88 L110.07,94.55 L110.53,96.32 L110.94,98.14 L111.27,99.98 L111.45,101.81 L111.46,103.57 L111.26,105.24 L110.83,106.76 L110.16,108.11 L109.24,109.24 L108.11,110.16 L106.76,110.83 L105.24,111.26 L103.57,111.46 L101.81,111.45 L99.98,111.27 L98.14,110.94 L96.32,110.53 L94.55,110.07 L92.88,109.62 L91.31,109.24 L89.86,108.97 L88.54,108.87 L87.34,108.96 L86.26,109.26 L85.28,109.81 L84.37,110.59 L83.52,111.6 L82.68,112.81 L81.84,114.19 L80.97,115.69 L80.05,117.26 L79.05,118.85 L77.98,120.38 L76.82,121.8 L75.58,123.06 L74.26,124.09 L72.88,124.86 L71.45,125.34 L70,125.5 L68.55,125.34 L67.12,124.86 L65.74,124.09 L64.42,123.06 L63.18,121.8 L62.02,120.38 L60.95,118.85 L59.95,117.26 L59.03,115.69 L58.16,114.19 L57.32,112.81 L56.48,111.6 L55.63,110.59 L54.72,109.81 L53.74,109.26 L52.66,108.96 L51.46,108.87 L50.14,108.97 L48.69,109.24 L47.13,109.62 L45.45,110.07 L43.68,110.53 L41.86,110.94 L40.02,111.27 L38.19,111.45 L36.43,111.46 L34.76,111.26 L33.24,110.83 L31.89,110.16 L30.76,109.24 L29.84,108.11 L29.17,106.76 L28.74,105.24 L28.54,103.57 L28.55,101.81 L28.73,99.98 L29.06,98.14 L29.47,96.32 L29.93,94.55 L30.38,92.88 L30.76,91.31 L31.03,89.86 L31.13,88.54 L31.04,87.34 L30.74,86.26 L30.19,85.28 L29.41,84.37 L28.4,83.52 L27.19,82.68 L25.81,81.84 L24.31,80.97 L22.74,80.05 L21.15,79.05 L19.62,77.98 L18.2,76.82 L16.94,75.58 L15.91,74.26 L15.14,72.88 L14.66,71.45 L14.5,70 L14.66,68.55 L15.14,67.12 L15.91,65.74 L16.94,64.42 L18.2,63.18 L19.62,62.02 L21.15,60.95 L22.74,59.95 L24.31,59.03 L25.81,58.16 L27.19,57.32 L28.4,56.48 L29.41,55.63 L30.19,54.72 L30.74,53.74 L31.04,52.66 L31.13,51.46 L31.03,50.14 L30.76,48.69 L30.38,47.13 L29.93,45.45 L29.47,43.68 L29.06,41.86 L28.73,40.02 L28.55,38.19 L28.54,36.43 L28.74,34.76 L29.17,33.24 L29.84,31.89 L30.76,30.76 L31.89,29.84 L33.24,29.17 L34.76,28.74 L36.43,28.54 L38.19,28.55 L40.02,28.73 L41.86,29.06 L43.68,29.47 L45.45,29.93 L47.12,30.38 L48.69,30.76 L50.14,31.03 L51.46,31.13 L52.66,31.04 L53.74,30.74 L54.72,30.19 L55.63,29.41 L56.48,28.4 L57.32,27.19 L58.16,25.81 L59.03,24.31 L59.95,22.74 L60.95,21.15 L62.02,19.62 L63.18,18.2 L64.42,16.94 L65.74,15.91 L67.12,15.14 L68.55,14.66 L70,14.5 L71.45,14.66 L72.88,15.14 L74.26,15.91 L75.58,16.94 L76.82,18.2 L77.98,19.62 L79.05,21.15 L80.05,22.74 L80.97,24.31 L81.84,25.81 L82.68,27.19 L83.52,28.4 L84.37,29.41 L85.28,30.19 L86.26,30.74 L87.34,31.04 L88.54,31.13 L89.86,31.03 L91.31,30.76 L92.88,30.38 L94.55,29.93 L96.32,29.47 L98.14,29.06 L99.98,28.73 L101.81,28.55 L103.57,28.54 L105.24,28.74 L106.76,29.17 L108.11,29.84 L109.24,30.76 L110.16,31.89 L110.83,33.24 L111.26,34.76 L111.46,36.43 L111.45,38.19 L111.27,40.02 L110.94,41.86 L110.53,43.68 L110.07,45.45 L109.62,47.13 L109.24,48.69 L108.97,50.14 L108.87,51.46 L108.96,52.66 L109.26,53.74 L109.81,54.72 L110.59,55.63 L111.6,56.48 L112.81,57.32 L114.19,58.16 L115.69,59.03 L117.26,59.95 L118.85,60.95 L120.38,62.02 L121.8,63.18 L123.06,64.42 L124.09,65.74 L124.86,67.12 L125.34,68.55 Z M46.7,74.06 L63.05,91.67 L93.34,58.01 L94.11,56.83 L94.48,55.47 L94.4,54.06 L93.9,52.75 L93.01,51.66 L91.83,50.89 L90.47,50.52 L89.06,50.6 L87.75,51.1 L86.66,51.99 L62.95,78.33 L53.3,67.94 L52.19,67.07 L50.87,66.58 L49.46,66.53 L48.11,66.92 L46.94,67.7 L46.07,68.81 L45.58,70.13 L45.53,71.54 L45.92,72.89 Z", evenOdd = true),
        )
    }

    /** checkmark.circle.fill — the right answer (iOS: 17 pt) */
    val checkCircleFill: ImageVector by lazy {
        build(
            "sf_checkCircleFill", 17f, 117f, 117f, 0f, false,
            Fill("M21,70 A49,49 0 1,1 119,70 A49,49 0 1,1 21,70 Z M48.02,75.66 L63.71,93.24 L91.16,57.96 L91.76,56.86 L92,55.63 L91.84,54.39 L91.31,53.26 L90.46,52.34 L89.36,51.74 L88.13,51.5 L86.89,51.66 L85.76,52.19 L84.84,53.04 L63.29,80.76 L53.98,70.34 L53.01,69.54 L51.85,69.09 L50.6,69.02 L49.39,69.34 L48.34,70.02 L47.54,70.99 L47.09,72.15 L47.02,73.4 L47.34,74.61 Z", evenOdd = true),
        )
    }

    /** xmark.circle.fill — a wrong pick (iOS: 17 pt) */
    val xmarkCircleFill: ImageVector by lazy {
        build(
            "sf_xmarkCircleFill", 17f, 117f, 117f, 0f, false,
            Fill("M21,70 A49,49 0 1,1 119,70 A49,49 0 1,1 21,70 Z M70,64.34 L82.02,52.32 L83.32,51.46 L84.85,51.15 L86.38,51.46 L87.68,52.32 L88.54,53.62 L88.85,55.15 L88.54,56.68 L87.68,57.98 L75.66,70 L87.68,82.02 L88.54,83.32 L88.85,84.85 L88.54,86.38 L87.68,87.68 L86.38,88.54 L84.85,88.85 L83.32,88.54 L82.02,87.68 L70,75.66 L57.98,87.68 L56.68,88.54 L55.15,88.85 L53.62,88.54 L52.32,87.68 L51.46,86.38 L51.15,84.85 L51.46,83.32 L52.32,82.02 L64.34,70 L52.32,57.98 L51.46,56.68 L51.15,55.15 L51.46,53.62 L52.32,52.32 L53.62,51.46 L55.15,51.15 L56.68,51.46 L57.98,52.32 Z", evenOdd = true),
        )
    }

    /** laurel.leading — frames a perfect score (iOS: 56 pt) */
    val laurelLeading: ImageVector by lazy {
        build(
            "sf_laurelLeading", 56f, 68f, 124f, 0f, false,
            Fill("M90.45,119.92 C84.57,115.79 76.22,118.41 73.76,125.16 C79.64,129.29 87.99,126.67 90.45,119.92 Z"),
            Fill("M92.08,117.26 C97.02,112.22 95.66,104.02 89.35,100.86 C84.41,105.89 85.78,114.09 92.08,117.26 Z"),
            Fill("M75.49,109.91 C70.76,104.72 62.3,105.47 58.56,111.42 C63.29,116.6 71.76,115.85 75.49,109.91 Z"),
            Fill("M77.91,107.39 C83.7,103.64 84.11,95.58 78.73,91.26 C72.94,95.01 72.54,103.08 77.91,107.39 Z"),
            Fill("M63.37,96.6 C60.83,90.23 52.87,88.05 47.45,92.25 C49.99,98.62 57.94,100.79 63.37,96.6 Z"),
            Fill("M66.85,94.93 C73.42,93.5 76.52,86.3 73.04,80.53 C66.46,81.97 63.37,89.17 66.85,94.93 Z"),
            Fill("M57.2,79.05 C57.83,72.39 51.89,67.03 45.33,68.33 C44.7,74.99 50.64,80.35 57.2,79.05 Z"),
            Fill("M61.43,79.15 C67.78,80.82 73.61,75.94 73.08,69.39 C66.73,67.72 60.9,72.6 61.43,79.15 Z"),
            Fill("M59.32,61.04 C62.17,55.16 58.56,48.3 52.11,47.32 C49.27,53.19 52.87,60.05 59.32,61.04 Z"),
            Fill("M63.59,62.73 C68.83,66.43 75.76,63.94 77.45,57.76 C72.22,54.06 65.29,56.54 63.59,62.73 Z"),
            Fill("M67.04,44.52 C70.98,39.53 68.97,32.31 63.02,30.07 C59.07,35.06 61.08,42.28 67.04,44.52 Z"),
            Fill("M71.15,47.28 C75.36,51.91 82.42,50.98 85.28,45.42 C81.08,40.79 74.01,41.72 71.15,47.28 Z"),
            Fill("M77.42,30.12 C81.88,25.82 80.84,18.64 75.34,15.77 C70.89,20.08 71.93,27.26 77.42,30.12 Z"),
        )
    }

    /** laurel.trailing — frames a perfect score (iOS: 56 pt) */
    val laurelTrailing: ImageVector by lazy {
        build(
            "sf_laurelTrailing", 56f, 68f, 124f, 0f, true,
            Fill("M90.45,119.92 C84.57,115.79 76.22,118.41 73.76,125.16 C79.64,129.29 87.99,126.67 90.45,119.92 Z"),
            Fill("M92.08,117.26 C97.02,112.22 95.66,104.02 89.35,100.86 C84.41,105.89 85.78,114.09 92.08,117.26 Z"),
            Fill("M75.49,109.91 C70.76,104.72 62.3,105.47 58.56,111.42 C63.29,116.6 71.76,115.85 75.49,109.91 Z"),
            Fill("M77.91,107.39 C83.7,103.64 84.11,95.58 78.73,91.26 C72.94,95.01 72.54,103.08 77.91,107.39 Z"),
            Fill("M63.37,96.6 C60.83,90.23 52.87,88.05 47.45,92.25 C49.99,98.62 57.94,100.79 63.37,96.6 Z"),
            Fill("M66.85,94.93 C73.42,93.5 76.52,86.3 73.04,80.53 C66.46,81.97 63.37,89.17 66.85,94.93 Z"),
            Fill("M57.2,79.05 C57.83,72.39 51.89,67.03 45.33,68.33 C44.7,74.99 50.64,80.35 57.2,79.05 Z"),
            Fill("M61.43,79.15 C67.78,80.82 73.61,75.94 73.08,69.39 C66.73,67.72 60.9,72.6 61.43,79.15 Z"),
            Fill("M59.32,61.04 C62.17,55.16 58.56,48.3 52.11,47.32 C49.27,53.19 52.87,60.05 59.32,61.04 Z"),
            Fill("M63.59,62.73 C68.83,66.43 75.76,63.94 77.45,57.76 C72.22,54.06 65.29,56.54 63.59,62.73 Z"),
            Fill("M67.04,44.52 C70.98,39.53 68.97,32.31 63.02,30.07 C59.07,35.06 61.08,42.28 67.04,44.52 Z"),
            Fill("M71.15,47.28 C75.36,51.91 82.42,50.98 85.28,45.42 C81.08,40.79 74.01,41.72 71.15,47.28 Z"),
            Fill("M77.42,30.12 C81.88,25.82 80.84,18.64 75.34,15.77 C70.89,20.08 71.93,27.26 77.42,30.12 Z"),
        )
    }

    /** flag — Report comment (outline) (iOS: 17 pt) */
    val flag: ImageVector by lazy {
        build(
            "sf_flag", 17f, 113f, 113f, 0f, false,
            Stroke(7f, "M32.5,27 V120"),
            Stroke(7f, "M32.5,31 C47,25 58,26 72,32 C87,38 100,38 113.5,33 V83 C100,89 87,89 72,83 C58,77 47,76 32.5,82"),
        )
    }

    /** hand.raised — Block (outline) (iOS: 17 pt) */
    val handRaised: ImageVector by lazy {
        build(
            "sf_handRaised", 17f, 119f, 124f, 0f, false,
            Stroke(7f, "M37,93 V43 A7.5,7.5 0 0,1 52,43 V31 A7,7 0 0,1 66,31 V28 A7,7 0 0,1 80,28 V37 A6.5,6.5 0 0,1 93,37 V84 L101,69 A6.5,6.5 0 0,1 112.5,75 L99,105 C93,116 84,121 68,121 C49,121 37,110 37,93 Z"),
            Stroke(7f, "M52,43 V70 M66,31 V68 M80,28 V70"),
        )
    }

    /** the ✓ of a finished drill (iOS sets the character in the 52 pt system font) (iOS: 52 pt) */
    val checkText: ImageVector by lazy {
        build(
            "sf_checkText", 52f, 76.92f, 119.23f, 0f, false,
            Stroke(8.076923076923077f, "M40.19,71.54 L63.27,100.38 L99.81,42.69"),
        )
    }

    /** flag.checkered — the course review's End button (iOS: 20 pt) */
    val flagCheckered: ImageVector by lazy {
        build(
            "sf_flagCheckered", 20f, 113f, 113f, 0f, false,
            Stroke(9f, "M33,28 V117.5"),
            Fill("M33,26 L35.08,25.51 L37.15,25.03 L39.23,24.56 L41.3,24.12 L43.38,23.7 L45.45,23.31 L47.52,22.97 L49.6,22.67 L51.67,22.42 L53.75,22.22 L55.83,22.08 L57.9,21.99 L59.98,21.97 L62.05,22.02 L64.12,22.12 L66.2,22.29 L68.28,22.52 L70.35,22.81 L72.42,23.16 L74.5,23.56 L76.58,24 L78.65,24.5 L80.72,25.03 L82.8,25.59 L84.88,26.19 L86.95,26.8 L89.03,27.43 L91.1,28.06 L93.17,28.69 L95.25,29.32 L97.33,29.93 L99.4,30.52 L101.47,31.08 L103.55,31.61 L105.62,32.1 L107.7,32.55 L109.78,32.94 L111.85,33.28 L113.92,33.56 L116,33.79 L116,91.79 L113.92,91.56 L111.85,91.28 L109.78,90.94 L107.7,90.55 L105.62,90.1 L103.55,89.61 L101.47,89.08 L99.4,88.52 L97.33,87.93 L95.25,87.32 L93.17,86.69 L91.1,86.06 L89.03,85.43 L86.95,84.8 L84.88,84.19 L82.8,83.59 L80.72,83.03 L78.65,82.5 L76.58,82 L74.5,81.56 L72.42,81.16 L70.35,80.81 L68.28,80.52 L66.2,80.29 L64.12,80.12 L62.05,80.02 L59.98,79.97 L57.9,79.99 L55.83,80.08 L53.75,80.22 L51.67,80.42 L49.6,80.67 L47.52,80.97 L45.45,81.31 L43.38,81.7 L41.3,82.12 L39.23,82.56 L37.15,83.03 L35.08,83.51 L33,84 Z M58,31.49 L60.75,31.48 L63.5,31.58 L66.25,31.8 L69,32.12 L71.75,32.54 L74.5,33.06 L74.5,46.39 L71.75,45.87 L69,45.45 L66.25,45.13 L63.5,44.92 L60.75,44.82 L58,44.83 Z M91,37.53 L93.75,38.37 L96.5,39.19 L99.25,39.98 L102,40.72 L104.75,41.4 L107.5,42 L107.5,55.34 L104.75,54.73 L102,54.05 L99.25,53.31 L96.5,52.52 L93.75,51.7 L91,50.86 Z M41.5,46.91 L44.25,46.37 L47,45.88 L49.75,45.48 L52.5,45.16 L55.25,44.94 L58,44.83 L58,58.16 L55.25,58.28 L52.5,58.5 L49.75,58.81 L47,59.22 L44.25,59.7 L41.5,60.24 Z M74.5,46.39 L77.25,46.99 L80,47.67 L82.75,48.41 L85.5,49.2 L88.25,50.03 L91,50.86 L91,64.2 L88.25,63.36 L85.5,62.54 L82.75,61.75 L80,61.01 L77.25,60.33 L74.5,59.72 Z M58,58.16 L60.75,58.15 L63.5,58.25 L66.25,58.46 L69,58.78 L71.75,59.2 L74.5,59.72 L74.5,73.06 L71.75,72.54 L69,72.12 L66.25,71.8 L63.5,71.58 L60.75,71.48 L58,71.49 Z M91,64.2 L93.75,65.03 L96.5,65.86 L99.25,66.65 L102,67.39 L104.75,68.07 L107.5,68.67 L107.5,82 L104.75,81.4 L102,80.72 L99.25,79.98 L96.5,79.19 L93.75,78.37 L91,77.53 Z", evenOdd = true),
        )
    }

    /** chevron.right — row disclosure (iOS: 13 pt) */
    val chevronRight: ImageVector by lazy {
        build(
            "sf_chevronRight", 13f, 77f, 105f, -5f, false,
            Stroke(11f, "M55,34 L94,73.5 L55,113"),
        )
    }

    /** chevron.left — Back, previous lecture (iOS: 16 pt) */
    val chevronLeft: ImageVector by lazy {
        build(
            "sf_chevronLeft", 16f, 77f, 105f, -5f, false,
            Stroke(11f, "M85,34 L46,73.5 L85,113"),
        )
    }

    /** arrow.up.right — opens in the browser (iOS: 13 pt) */
    val arrowUpRight: ImageVector by lazy {
        build(
            "sf_arrowUpRight", 13f, 100f, 93f, -5f, false,
            Stroke(11f, "M38,107 L102,43"),
            Stroke(11f, "M52,43 H102 V93"),
        )
    }

    /** list.bullet — Jump to a course (iOS: 16 pt) */
    val listBullet: ImageVector by lazy {
        build(
            "sf_listBullet", 16f, 128f, 93f, -5f, false,
            Fill("M17.5,44 A7.5,7.5 0 1,1 32.5,44 A7.5,7.5 0 1,1 17.5,44 Z M17.5,75 A7.5,7.5 0 1,1 32.5,75 A7.5,7.5 0 1,1 17.5,75 Z M17.5,105 A7.5,7.5 0 1,1 32.5,105 A7.5,7.5 0 1,1 17.5,105 Z"),
            Stroke(8.5f, "M50,44 H118 M50,75 H118 M50,105 H118"),
        )
    }

    /** arrow.triangle.branch — the course map's empty state (iOS: 44 pt) */
    val arrowTriangleBranch: ImageVector by lazy {
        build(
            "sf_arrowTriangleBranch", 44f, 116f, 109f, -5f, false,
            Stroke(7f, "M69,116 V78 C69,60 56,50 40,40"),
            Stroke(7f, "M69,78 C69,60 82,50 98,40"),
            Fill("M30,30 L49,34 L36,48 Z", outline = 3f),
            Fill("M108,30 L89,34 L102,48 Z", outline = 3f),
        )
    }

    /** arrow.right — open a course from the map (iOS: 15 pt) */
    val arrowRight: ImageVector by lazy {
        build(
            "sf_arrowRight", 15f, 119f, 94f, -5f, false,
            Stroke(11f, "M25,75 H112"),
            Stroke(11f, "M77,40 L112,75 L77,110"),
        )
    }

    /** arrow.down — leads to, on the course map (iOS: 14 pt) */
    val arrowDown: ImageVector by lazy {
        build(
            "sf_arrowDown", 14f, 102f, 111f, -5f, false,
            Stroke(11f, "M72,32 V117"),
            Stroke(11f, "M36,84 L72,118 L108,84"),
        )
    }

    /** checkmark — the chosen course in the map's menu (iOS: 17 pt) */
    val checkmark: ImageVector by lazy {
        build(
            "sf_checkmark", 17f, 110f, 101f, -5f, false,
            Stroke(9f, "M32,78 L60,112 L108,37"),
        )
    }

    /** checkmark at bold weight — "Correct" on a drill answer (iOS: 13 pt bold) */
    val checkmarkBold: ImageVector by lazy {
        build(
            "sf_checkmarkBold", 13f, 116f, 107f, -5f, false,
            Stroke(14f, "M32,78 L60,112 L108,37"),
        )
    }

    /** building.columns — a house scholar (iOS: 12 pt) */
    val buildingColumns: ImageVector by lazy {
        build(
            "sf_buildingColumns", 12f, 134f, 122f, -5f, false,
            Stroke(6f, "M70,24 L119,50 L21,50 Z"),
            Stroke(6f, "M24,60 H116"),
            Stroke(6f, "M32,62 V108 M54,62 V108 M86,62 V108 M108,62 V108"),
            Stroke(5f, "M26,63 H38 M48,63 H60 M80,63 H92 M102,63 H114 M26,108 H38 M48,108 H60 M80,108 H92 M102,108 H114"),
            Stroke(7f, "M18,122 H122"),
        )
    }

    /** doc.text — a problem set, a document (iOS: 13.6 pt) */
    val docText: ImageVector by lazy {
        build(
            "sf_docText", 13.6f, 110f, 124f, -5f, false,
            Stroke(9.5f, "M45,24 H76 L108,56 V111 A13,13 0 0,1 95,124 H45 A13,13 0 0,1 32,111 V37 A13,13 0 0,1 45,24 Z"),
            Stroke(9f, "M75,26 V46 A10,10 0 0,0 85,56 H106"),
            Stroke(8f, "M51,80 H89 M51,100 H89"),
        )
    }

    /** doc — a document (iOS: 13.6 pt) */
    val doc: ImageVector by lazy {
        build(
            "sf_doc", 13.6f, 110f, 124f, -5f, false,
            Stroke(9.5f, "M45,24 H76 L108,56 V111 A13,13 0 0,1 95,124 H45 A13,13 0 0,1 32,111 V37 A13,13 0 0,1 45,24 Z"),
            Stroke(9f, "M75,26 V46 A10,10 0 0,0 85,56 H106"),
        )
    }

    /** scroll — the course syllabus (iOS: 13.6 pt) */
    val scroll: ImageVector by lazy {
        build(
            "sf_scroll", 13.6f, 133f, 123f, -5f, false,
            Stroke(9.5f, "M42,104 V40 H27 A7.5,7.5 0 0,1 27,25 H96 A14,14 0 0,1 110,39 V104"),
            Stroke(9.5f, "M62,102 H120 V111 A13,13 0 0,1 107,124 H55 A13,13 0 0,1 42,111 V102"),
            Stroke(8f, "M62,102 V110 A7,7 0 0,1 55,117"),
            Stroke(8f, "M58,49 H92 M58,68 H78"),
        )
    }

    /** rectangle.on.rectangle — slides (iOS: 13.6 pt) */
    val rectangleOnRectangle: ImageVector by lazy {
        build(
            "sf_rectangleOnRectangle", 13.6f, 150f, 121f, -5f, false,
            Stroke(9.5f, "M36,95 H24 A13,13 0 0,1 11,82 V40 A13,13 0 0,1 24,27 H92 A13,13 0 0,1 105,40 V52"),
            Stroke(9.5f, "M49,52 H115 A13,13 0 0,1 128,65 V107 A13,13 0 0,1 115,120 H49 A13,13 0 0,1 36,107 V65 A13,13 0 0,1 49,52 Z"),
        )
    }

    /** pencil.and.list.clipboard — a problem set (iOS: 13.6 pt) */
    val clipboardPencil: ImageVector by lazy {
        build(
            "sf_clipboardPencil", 13.6f, 121f, 138f, -5f, false,
            Stroke(9f, "M45,36 H35 A9,9 0 0,0 26,45 V121 A9,9 0 0,0 35,130 H95 A9,9 0 0,0 104,121 V97"),
            Stroke(9f, "M89,36 H95 A9,9 0 0,1 104,45 V56"),
            Fill("M55,18 H79 A9,9 0 0,1 88,27 V31 A9,9 0 0,1 79,40 H55 A9,9 0 0,1 46,31 V27 A9,9 0 0,1 55,18 Z M63,25 A4,4 0 1,1 71,25 A4,4 0 1,1 63,25 Z", evenOdd = true),
            Stroke(8f, "M42,64 H70 M42,82 H62 M42,100 H50"),
            Stroke(12f, "M76,95 L116,55"),
            Fill("M70,101 L63,110 L73,106 Z", outline = 3f),
        )
    }

    /** link — a web link (iOS: 13.6 pt) */
    val link: ImageVector by lazy {
        build(
            "sf_link", 13.6f, 129f, 130f, -5f, false,
            Stroke(9.5f, "M53.29,68.08 L56.61,65.54 L60.47,63.94 L64.61,63.39 L68.75,63.94 L72.61,65.54 L75.92,68.08 L75.92,68.08 L78.46,71.39 L80.06,75.25 L80.61,79.39 L80.06,83.53 L78.46,87.39 L75.92,90.71 L54.71,111.92 L51.39,114.46 L47.53,116.06 L43.39,116.61 L39.25,116.06 L35.39,114.46 L32.08,111.92 L32.08,111.92 L29.54,108.61 L27.94,104.75 L27.39,100.61 L27.94,96.47 L29.54,92.61 L32.08,89.29 Z"),
            Stroke(9.5f, "M85.29,31.08 L88.61,28.54 L92.47,26.94 L96.61,26.39 L100.75,26.94 L104.61,28.54 L107.92,31.08 L107.92,31.08 L110.46,34.39 L112.06,38.25 L112.61,42.39 L112.06,46.53 L110.46,50.39 L107.92,53.71 L86.71,74.92 L83.39,77.46 L79.53,79.06 L75.39,79.61 L71.25,79.06 L67.39,77.46 L64.08,74.92 L64.08,74.92 L61.54,71.61 L59.94,67.75 L59.39,63.61 L59.94,59.47 L61.54,55.61 L64.08,52.29 Z"),
        )
    }

    /** magnifyingglass — search fields (iOS: 17 pt) */
    val magnifyingglass: ImageVector by lazy {
        build(
            "sf_magnifyingglass", 17f, 118f, 114f, -5f, false,
            Stroke(9f, "M27,64 A29,29 0 1,1 85,64 A29,29 0 1,1 27,64 Z"),
            Stroke(11f, "M78,87 L108,114"),
        )
    }

    /** hand.raised.fill — Privacy Policy (iOS: 13.6 pt) */
    val handRaisedFill: ImageVector by lazy {
        build(
            "sf_handRaisedFill", 13.6f, 121f, 126f, -5f, false,
            Stroke(11f, "M37.5,42 V85 M52.5,29 V80 M67.5,26 V80 M82.5,37 V85"),
            Fill("M32,72 H88 L93,95 L103,73 Q107,63 113,66 Q119,70 116,79 L101,113 C95,124 84,130 66,130 C46,130 32,118 32,100 Z"),
        )
    }

    /** questionmark — Support (iOS: 13.6 pt) */
    val questionmark: ImageVector by lazy {
        build(
            "sf_questionmark", 13.6f, 82f, 111f, 2f, false,
            Stroke(11f, "M45,50 C45,35 55,26 69,26 C83,26 93,35 93,48 C93,59 86,64 78,69 C71,73 68,77 68,85 V89"),
            Fill("M60.5,113 A7.5,7.5 0 1,1 75.5,113 A7.5,7.5 0 1,1 60.5,113 Z"),
        )
    }

    /** circle — not yet chosen / not watched (iOS: 22 pt) */
    val circle: ImageVector by lazy {
        build(
            "sf_circle", 22f, 117f, 117f, -5f, false,
            Stroke(7f, "M25.5,70 A44.5,44.5 0 1,1 114.5,70 A44.5,44.5 0 1,1 25.5,70 Z"),
        )
    }

    /** paperclip — Open attachment (iOS: 15 pt) */
    val paperclip: ImageVector by lazy {
        build(
            "sf_paperclip", 15f, 119f, 132f, -5f, false,
            Stroke(9.5f, "M95.21,68.93 L59.15,104.99 L58.22,105.81 L57.18,106.5 L56.07,107.05 L54.89,107.45 L53.67,107.69 L52.43,107.77 L51.19,107.69 L49.97,107.45 L48.8,107.05 L47.68,106.5 L46.65,105.81 L45.72,104.99 L44.9,104.06 L44.21,103.02 L43.66,101.91 L43.26,100.73 L43.01,99.51 L42.93,98.27 L43.01,97.03 L43.26,95.82 L43.66,94.64 L44.21,93.52 L44.9,92.49 L45.72,91.56 L93.09,44.18 L94.76,42.71 L96.61,41.48 L98.61,40.5 L100.71,39.78 L102.89,39.35 L105.11,39.2 L107.33,39.35 L109.51,39.78 L111.62,40.5 L113.61,41.48 L115.46,42.71 L117.13,44.18 L118.6,45.85 L119.84,47.7 L120.82,49.7 L121.53,51.8 L121.97,53.98 L122.11,56.2 L121.97,58.42 L121.53,60.6 L120.82,62.71 L119.84,64.7 L118.6,66.55 L117.13,68.22 L68.34,117.01 L65.88,119.17 L63.17,120.99 L60.23,122.43 L57.14,123.48 L53.93,124.12 L50.67,124.33 L47.4,124.12 L44.2,123.48 L41.1,122.43 L38.17,120.99 L35.45,119.17 L32.99,117.01 L30.83,114.55 L29.01,111.83 L27.57,108.9 L26.52,105.8 L25.88,102.6 L25.67,99.33 L25.88,96.07 L26.52,92.86 L27.57,89.77 L29.01,86.83 L30.83,84.12 L32.99,81.66 L69.05,45.59"),
        )
    }

    /** square.and.arrow.up — Share as PDF (iOS: 16 pt) */
    val squareAndArrowUp: ImageVector by lazy {
        build(
            "sf_squareAndArrowUp", 16f, 115f, 139f, -5f, false,
            Stroke(10f, "M50,58 H45 A15,15 0 0,0 30,73 V113 A15,15 0 0,0 45,128 H95 A15,15 0 0,0 110,113 V73 A15,15 0 0,0 95,58 H90"),
            Stroke(10f, "M70,90 V27"),
            Stroke(10f, "M52,44 L70,26 L88,44"),
        )
    }

    /** pencil — edit your handle (iOS: 12 pt) */
    val pencil: ImageVector by lazy {
        build(
            "sf_pencil", 12f, 110f, 106f, -5f, false,
            Stroke(13f, "M45,101 L94,52"),
            Stroke(13f, "M103,43 L107,39"),
            Fill("M30,116 L36,97 L49,110 Z", outline = 3f),
        )
    }

    /** trophy.fill — See where you stand (iOS: 13.6 pt) */
    val trophyFill: ImageVector by lazy {
        build(
            "sf_trophyFill", 13.6f, 125f, 127f, -5f, false,
            Fill("M40,20 H100 V48 C100,68 88,82 70,82 C52,82 40,68 40,48 Z"),
            Stroke(8f, "M40,29 H31 Q24,29 24,36 C24,50 31,58 42,62"),
            Stroke(8f, "M100,29 H109 Q116,29 116,36 C116,50 109,58 98,62"),
            Fill("M63,82 H77 V106 H63 Z"),
            Fill("M47,104 H93 A6,6 0 0,1 99,110 V124 A6,6 0 0,1 93,130 H47 A6,6 0 0,1 41,124 V110 A6,6 0 0,1 47,104 Z"),
        )
    }

    /** book.closed.fill — a course with nothing watched yet (iOS: 20 pt) */
    val bookClosedFill: ImageVector by lazy {
        build(
            "sf_bookClosedFill", 20f, 109f, 123f, -5f, false,
            Fill("M41,22 H98 A12,12 0 0,1 110,34 V115 A12,12 0 0,1 98,127 H41 A12,12 0 0,1 29,115 V34 A12,12 0 0,1 41,22 Z M43.5,32 H43.5 A2.5,2.5 0 0,1 46,34.5 V93.5 A2.5,2.5 0 0,1 43.5,96 H43.5 A2.5,2.5 0 0,1 41,93.5 V34.5 A2.5,2.5 0 0,1 43.5,32 Z M45,103 H104 V114 H45 A5.5,5.5 0 0,1 45,103 Z", evenOdd = true),
        )
    }

    /** rosette — badges (iOS: 22 pt) */
    val rosette: ImageVector by lazy {
        build(
            "sf_rosette", 22f, 107f, 130f, -1f, false,
            Fill("M43,80 L97,80 L97,131 L70,112 L43,131 Z"),
            Stroke(10f, "M34.5,54 A35.5,35.5 0 1,1 105.5,54 A35.5,35.5 0 1,1 34.5,54 Z"),
        )
    }

    /** play.fill — Up next (iOS: 11 pt) */
    val playFill: ImageVector by lazy {
        build(
            "sf_playFill", 11f, 95f, 107f, -5f, false,
            Fill("M42,39 L106,73 L42,108 Z", outline = 14f),
        )
    }

    /** checkmark.seal — Take the course test (iOS: 17 pt) */
    val checkmarkSeal: ImageVector by lazy {
        build(
            "sf_checkmarkSeal", 17f, 130f, 133f, -5f, false,
            Stroke(9f, "M122.5,70 L122.38,71.37 L122.04,72.73 L121.48,74.05 L120.73,75.33 L119.82,76.56 L118.78,77.73 L117.66,78.83 L116.49,79.88 L115.32,80.88 L114.19,81.84 L113.14,82.78 L112.19,83.71 L111.37,84.65 L110.7,85.62 L110.19,86.65 L109.83,87.73 L109.61,88.89 L109.52,90.14 L109.54,91.47 L109.62,92.88 L109.74,94.35 L109.86,95.89 L109.95,97.45 L109.96,99.03 L109.87,100.59 L109.64,102.1 L109.27,103.54 L108.73,104.87 L108.01,106.07 L107.12,107.12 L106.07,108.01 L104.87,108.73 L103.54,109.27 L102.1,109.64 L100.59,109.87 L99.03,109.96 L97.45,109.95 L95.89,109.86 L94.35,109.74 L92.88,109.62 L91.47,109.54 L90.14,109.52 L88.89,109.61 L87.73,109.83 L86.65,110.19 L85.62,110.7 L84.65,111.37 L83.71,112.19 L82.78,113.14 L81.84,114.19 L80.88,115.32 L79.88,116.49 L78.83,117.66 L77.73,118.78 L76.56,119.82 L75.33,120.73 L74.05,121.48 L72.73,122.04 L71.37,122.38 L70,122.5 L68.63,122.38 L67.27,122.04 L65.95,121.48 L64.67,120.73 L63.44,119.82 L62.27,118.78 L61.17,117.66 L60.12,116.49 L59.12,115.32 L58.16,114.19 L57.22,113.14 L56.29,112.19 L55.35,111.37 L54.38,110.7 L53.35,110.19 L52.27,109.83 L51.11,109.61 L49.86,109.52 L48.53,109.54 L47.13,109.62 L45.65,109.74 L44.11,109.86 L42.55,109.95 L40.97,109.96 L39.41,109.87 L37.9,109.64 L36.46,109.27 L35.13,108.73 L33.93,108.01 L32.88,107.12 L31.99,106.07 L31.27,104.87 L30.73,103.54 L30.36,102.1 L30.13,100.59 L30.04,99.03 L30.05,97.45 L30.14,95.89 L30.26,94.35 L30.38,92.88 L30.46,91.47 L30.48,90.14 L30.39,88.89 L30.17,87.73 L29.81,86.65 L29.3,85.62 L28.63,84.65 L27.81,83.71 L26.86,82.78 L25.81,81.84 L24.68,80.88 L23.51,79.88 L22.34,78.83 L21.22,77.73 L20.18,76.56 L19.27,75.33 L18.52,74.05 L17.96,72.73 L17.62,71.37 L17.5,70 L17.62,68.63 L17.96,67.27 L18.52,65.95 L19.27,64.67 L20.18,63.44 L21.22,62.27 L22.34,61.17 L23.51,60.12 L24.68,59.12 L25.81,58.16 L26.86,57.22 L27.81,56.29 L28.63,55.35 L29.3,54.38 L29.81,53.35 L30.17,52.27 L30.39,51.11 L30.48,49.86 L30.46,48.53 L30.38,47.13 L30.26,45.65 L30.14,44.11 L30.05,42.55 L30.04,40.97 L30.13,39.41 L30.36,37.9 L30.73,36.46 L31.27,35.13 L31.99,33.93 L32.88,32.88 L33.93,31.99 L35.13,31.27 L36.46,30.73 L37.9,30.36 L39.41,30.13 L40.97,30.04 L42.55,30.05 L44.11,30.14 L45.65,30.26 L47.12,30.38 L48.53,30.46 L49.86,30.48 L51.11,30.39 L52.27,30.17 L53.35,29.81 L54.38,29.3 L55.35,28.63 L56.29,27.81 L57.22,26.86 L58.16,25.81 L59.12,24.68 L60.12,23.51 L61.17,22.34 L62.27,21.22 L63.44,20.18 L64.67,19.27 L65.95,18.52 L67.27,17.96 L68.63,17.62 L70,17.5 L71.37,17.62 L72.73,17.96 L74.05,18.52 L75.33,19.27 L76.56,20.18 L77.73,21.22 L78.83,22.34 L79.88,23.51 L80.88,24.68 L81.84,25.81 L82.78,26.86 L83.71,27.81 L84.65,28.63 L85.62,29.3 L86.65,29.81 L87.73,30.17 L88.89,30.39 L90.14,30.48 L91.47,30.46 L92.88,30.38 L94.35,30.26 L95.89,30.14 L97.45,30.05 L99.03,30.04 L100.59,30.13 L102.1,30.36 L103.54,30.73 L104.87,31.27 L106.07,31.99 L107.12,32.88 L108.01,33.93 L108.73,35.13 L109.27,36.46 L109.64,37.9 L109.87,39.41 L109.96,40.97 L109.95,42.55 L109.86,44.11 L109.74,45.65 L109.62,47.13 L109.54,48.53 L109.52,49.86 L109.61,51.11 L109.83,52.27 L110.19,53.35 L110.7,54.38 L111.37,55.35 L112.19,56.29 L113.14,57.22 L114.19,58.16 L115.32,59.12 L116.49,60.12 L117.66,61.17 L118.78,62.27 L119.82,63.44 L120.73,64.67 L121.48,65.95 L122.04,67.27 L122.38,68.63 Z"),
            Stroke(8f, "M50,72 L63,86 L90,55"),
        )
    }

    /** ellipsis — a comment's More actions (iOS: 13 pt) */
    val ellipsis: ImageVector by lazy {
        build(
            "sf_ellipsis", 13f, 109f, 36f, -5f, false,
            Fill("M23,75 A10,10 0 1,1 43,75 A10,10 0 1,1 23,75 Z M60,75 A10,10 0 1,1 80,75 A10,10 0 1,1 60,75 Z M97,75 A10,10 0 1,1 117,75 A10,10 0 1,1 97,75 Z"),
        )
    }

    /** xmark — dismiss a toast, end a drill (iOS: 12 pt) */
    val xmark: ImageVector by lazy {
        build(
            "sf_xmark", 12f, 106f, 100f, -5f, false,
            Stroke(12f, "M37,38 L103,104 M103,38 L37,104"),
        )
    }
}

/** An [SfGlyphs] glyph in gold leaf, in the box iOS gives the symbol ([GiltIcon] for a square box). */
@Composable
fun GiltGlyph(icon: ImageVector, size: DpSize, modifier: Modifier = Modifier, contentDescription: String? = null) {
    Icon(
        icon, contentDescription = contentDescription, tint = Color.White,
        modifier = modifier
            .size(size)
            .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
            .drawWithContent {
                drawContent()
                drawRect(Gilt.diagonal, blendMode = BlendMode.SrcIn)
            },
    )
}

/** An [SfGlyphs] glyph set the way iOS sets the symbol at [pt] points: its box, tinted. */
@Composable
fun SfIcon(
    glyph: ImageVector,
    pt: Float,
    tint: Color,
    modifier: Modifier = Modifier,
    contentDescription: String? = null,
) {
    Icon(glyph, contentDescription = contentDescription, tint = tint, modifier = modifier.size(SfGlyphs.sized(glyph, pt)))
}
