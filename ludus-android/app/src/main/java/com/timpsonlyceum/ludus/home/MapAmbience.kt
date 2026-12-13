package com.timpsonlyceum.ludus.home

import androidx.compose.foundation.layout.Spacer
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import com.timpsonlyceum.ludus.core.LudusImages
import com.timpsonlyceum.ludus.core.LudusMotion
import com.timpsonlyceum.ludus.core.rememberAmbientTime
import com.timpsonlyceum.ludus.core.rounded
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sin

// MARK: - Map ambience — the painting, gently alive (MapAmbience.swift, MapAmbienceSurf.swift,
// MapAmbienceClouds.swift; data from tools/ambient_build.py)
//
// Every effect moves the art's OWN pixels:
//   • smoke, waterfall, river, spring, surf — cinemagraph loops (the art's own pixels in motion), played as
//     flipbooks by stepping through a sprite sheet
//   • lamp, lava       — a brightened copy of the lit pixels (+ a light halo), faded in and out
//   • sea glitter      — groups of the painting's own light flecks, twinkling in turn
//   • sheens           — sunlight sweeping across the landmarks' marble now and then
//   • clouds           — the painting's clouds drifting right, behind the peaks, wrapping at the tear
//   • ships            — cutouts rocked about their waterline (painted out of `ProvinceMap`);
//                        two of them sail off the map and back (`voyages`)
// Everything is laid out in ProvinceMap pixels (724 wide) scaled to the rendered map width.
//
// iOS plays these as Core Animation layers on one shared 15 fps grid. Here ONE layer draws them all
// from the shared ambience clock at 15 fps (`rememberAmbientTime`): the same stepped values, the same
// grid, so the screen changes at most 15 times a second and nothing recomposes. Under Reduce Motion
// the painting stays still: overlays hidden, ships and clouds shown but not moving.

internal class Flipbook(
    val image: String, val frames: Int, val cols: Int,
    val cellW: Float, val cellH: Float, val gutter: Float, val frameW: Float, val frameH: Float,
    val mapX: Float, val mapY: Float, val loop: Double,
)

private class Glow(val image: String, val mapX: Float, val mapY: Float, val w: Float, val h: Float,
                   val opacity: DoubleArray, val keyTimes: DoubleArray, val period: Double)

private class Ship(val mapX: Float, val mapY: Float, val w: Float, val h: Float,
                   val ax: Float, val ay: Float,               // waterline pivot, unit coords within the sprite
                   val degrees: Double, val period: Double, val phase: Double,
                   val bob: Float = 1.5f)                      // heave, map px (a quarter-cycle off the roll)

private val surf: List<Flipbook> = listOf(
    Flipbook("Surf0", 36, 10, 10f, 21f, 2f, 6f, 17f, 667f, 1752f, 2.4),
    Flipbook("Surf1", 36, 10, 38f, 30f, 2f, 34f, 26f, 673f, 1744f, 2.4),
    Flipbook("Surf2", 36, 10, 37f, 44f, 2f, 33f, 40f, 676f, 1770f, 2.4),
    Flipbook("Surf3", 36, 10, 8f, 21f, 2f, 4f, 17f, 629f, 1833f, 2.4),
    Flipbook("Surf4", 36, 10, 44f, 41f, 2f, 40f, 37f, 633f, 1813f, 2.4),
    Flipbook("Surf5", 36, 10, 41f, 44f, 2f, 37f, 40f, 673f, 1810f, 2.4),
    Flipbook("Surf6", 36, 10, 29f, 44f, 2f, 25f, 40f, 608f, 1850f, 2.4),
    Flipbook("Surf7", 36, 10, 44f, 44f, 2f, 40f, 40f, 633f, 1850f, 2.4),
    Flipbook("Surf8", 36, 10, 39f, 33f, 2f, 35f, 29f, 673f, 1850f, 2.4),
    Flipbook("Surf9", 36, 10, 13f, 25f, 2f, 9f, 21f, 624f, 1890f, 2.4),
    Flipbook("Surf10", 36, 10, 34f, 44f, 2f, 30f, 40f, 633f, 1890f, 2.4),
    Flipbook("Surf11", 36, 10, 14f, 6f, 2f, 10f, 2f, 490f, 1968f, 2.4),
    Flipbook("Surf12", 36, 10, 21f, 20f, 2f, 17f, 16f, 536f, 1954f, 2.4),
    Flipbook("Surf13", 36, 10, 44f, 28f, 2f, 40f, 24f, 553f, 1946f, 2.4),
    Flipbook("Surf14", 36, 10, 44f, 42f, 2f, 40f, 38f, 593f, 1932f, 2.4),
    Flipbook("Surf15", 36, 10, 33f, 42f, 2f, 29f, 38f, 633f, 1930f, 2.4),
    Flipbook("Surf16", 36, 10, 29f, 14f, 2f, 25f, 10f, 448f, 2000f, 2.4),
    Flipbook("Surf17", 36, 10, 44f, 44f, 2f, 40f, 40f, 473f, 1970f, 2.4),
    Flipbook("Surf18", 36, 10, 44f, 44f, 2f, 40f, 40f, 513f, 1970f, 2.4),
    Flipbook("Surf19", 36, 10, 44f, 19f, 2f, 40f, 15f, 553f, 1970f, 2.4),
    Flipbook("Surf20", 36, 10, 43f, 18f, 2f, 39f, 14f, 593f, 1970f, 2.4),
    Flipbook("Surf21", 36, 10, 27f, 26f, 2f, 23f, 22f, 450f, 2010f, 2.4),
    Flipbook("Surf22", 36, 10, 44f, 44f, 2f, 40f, 40f, 473f, 2010f, 2.4),
    Flipbook("Surf23", 36, 10, 33f, 44f, 2f, 29f, 40f, 513f, 2010f, 2.4),
    Flipbook("Surf24", 36, 10, 30f, 35f, 2f, 26f, 31f, 487f, 2050f, 2.4),
    Flipbook("Surf25", 36, 10, 44f, 44f, 2f, 40f, 40f, 513f, 2050f, 2.4),
    Flipbook("Surf26", 36, 10, 39f, 41f, 2f, 35f, 37f, 553f, 2053f, 2.4),
    Flipbook("Surf27", 36, 10, 33f, 7f, 2f, 29f, 3f, 524f, 2090f, 2.4),
    Flipbook("Surf28", 36, 10, 44f, 29f, 2f, 40f, 25f, 553f, 2090f, 2.4),
    Flipbook("Surf29", 36, 10, 22f, 27f, 2f, 18f, 23f, 593f, 2095f, 2.4),
    Flipbook("Surf30", 36, 10, 23f, 11f, 2f, 19f, 7f, 87f, 1692f, 2.4),
    Flipbook("Surf31", 36, 10, 17f, 11f, 2f, 13f, 7f, 106f, 1692f, 2.4),
    Flipbook("Surf32", 36, 10, 7f, 6f, 2f, 3f, 2f, 187f, 1697f, 2.4),
    Flipbook("Surf33", 36, 10, 19f, 12f, 2f, 15f, 8f, 228f, 1691f, 2.4),
    Flipbook("Surf34", 36, 10, 41f, 24f, 2f, 37f, 20f, 269f, 1679f, 2.4),
    Flipbook("Surf35", 36, 10, 13f, 8f, 2f, 9f, 4f, 306f, 1695f, 2.4),
    Flipbook("Surf36", 36, 10, 23f, 28f, 2f, 19f, 24f, 87f, 1699f, 2.4),
    Flipbook("Surf37", 36, 10, 44f, 44f, 2f, 40f, 40f, 106f, 1699f, 2.4),
    Flipbook("Surf38", 36, 10, 44f, 40f, 2f, 40f, 36f, 146f, 1703f, 2.4),
    Flipbook("Surf39", 36, 10, 44f, 44f, 2f, 40f, 40f, 186f, 1699f, 2.4),
    Flipbook("Surf40", 36, 10, 44f, 38f, 2f, 40f, 34f, 226f, 1699f, 2.4),
    Flipbook("Surf41", 36, 10, 44f, 29f, 2f, 40f, 25f, 266f, 1699f, 2.4),
    Flipbook("Surf42", 36, 10, 14f, 20f, 2f, 10f, 16f, 306f, 1699f, 2.4),
    Flipbook("Surf43", 36, 10, 28f, 9f, 2f, 24f, 5f, 159f, 1739f, 2.4),
    Flipbook("Surf44", 36, 10, 44f, 33f, 2f, 40f, 29f, 186f, 1739f, 2.4),
    Flipbook("Surf45", 36, 10, 6f, 10f, 2f, 2f, 6f, 649f, 1140f, 2.4),
    Flipbook("Surf46", 36, 10, 33f, 29f, 2f, 29f, 25f, 651f, 1137f, 2.4),
    Flipbook("Surf47", 36, 10, 39f, 44f, 2f, 35f, 40f, 656f, 1162f, 2.4),
    Flipbook("Surf48", 36, 10, 24f, 25f, 2f, 20f, 21f, 691f, 1181f, 2.4),
    Flipbook("Surf49", 36, 10, 35f, 44f, 2f, 31f, 40f, 660f, 1202f, 2.4),
    Flipbook("Surf50", 36, 10, 25f, 44f, 2f, 21f, 40f, 691f, 1202f, 2.4),
    Flipbook("Surf51", 36, 10, 14f, 16f, 2f, 10f, 12f, 641f, 1249f, 2.4),
    Flipbook("Surf52", 36, 10, 44f, 44f, 2f, 40f, 40f, 651f, 1242f, 2.4),
    Flipbook("Surf53", 36, 10, 28f, 44f, 2f, 24f, 40f, 691f, 1242f, 2.4),
    Flipbook("Surf54", 36, 10, 44f, 44f, 2f, 40f, 40f, 651f, 1282f, 2.4),
    Flipbook("Surf55", 36, 10, 27f, 44f, 2f, 23f, 40f, 691f, 1282f, 2.4),
    Flipbook("Surf56", 36, 10, 11f, 38f, 2f, 7f, 34f, 644f, 1322f, 2.4),
    Flipbook("Surf57", 36, 10, 44f, 44f, 2f, 40f, 40f, 651f, 1322f, 2.4),
    Flipbook("Surf58", 36, 10, 27f, 44f, 2f, 23f, 40f, 691f, 1322f, 2.4),
    Flipbook("Surf59", 36, 10, 27f, 15f, 2f, 23f, 11f, 668f, 1362f, 2.4),
    Flipbook("Surf60", 36, 10, 19f, 14f, 2f, 15f, 10f, 691f, 1362f, 2.4),
    Flipbook("Surf61", 36, 10, 16f, 11f, 2f, 12f, 7f, 483f, 1383f, 2.4),
    Flipbook("Surf62", 36, 10, 44f, 16f, 2f, 40f, 12f, 495f, 1378f, 2.4),
    Flipbook("Surf63", 36, 10, 20f, 11f, 2f, 16f, 7f, 535f, 1383f, 2.4),
    Flipbook("Surf64", 36, 10, 14f, 23f, 2f, 10f, 19f, 445f, 1411f, 2.4),
    Flipbook("Surf65", 36, 10, 44f, 44f, 2f, 40f, 40f, 455f, 1390f, 2.4),
    Flipbook("Surf66", 36, 10, 44f, 41f, 2f, 40f, 37f, 495f, 1390f, 2.4),
    Flipbook("Surf67", 36, 10, 20f, 20f, 2f, 16f, 16f, 535f, 1390f, 2.4),
    Flipbook("Surf68", 36, 10, 9f, 14f, 2f, 5f, 10f, 450f, 1430f, 2.4),
    Flipbook("Surf69", 36, 10, 36f, 25f, 2f, 32f, 21f, 455f, 1430f, 2.4),
    Flipbook("Surf70", 36, 10, 10f, 16f, 2f, 6f, 12f, 592f, 1555f, 2.4),
    Flipbook("Surf71", 36, 10, 33f, 29f, 2f, 29f, 25f, 598f, 1553f, 2.4),
    Flipbook("Surf72", 36, 10, 31f, 44f, 2f, 27f, 40f, 611f, 1578f, 2.4),
    Flipbook("Surf73", 36, 10, 19f, 24f, 2f, 15f, 20f, 638f, 1598f, 2.4),
    Flipbook("Surf74", 36, 10, 6f, 18f, 2f, 2f, 14f, 596f, 1644f, 2.4),
    Flipbook("Surf75", 36, 10, 44f, 44f, 2f, 40f, 40f, 598f, 1618f, 2.4),
    Flipbook("Surf76", 36, 10, 26f, 44f, 2f, 22f, 40f, 638f, 1618f, 2.4),
    Flipbook("Surf77", 36, 10, 14f, 19f, 2f, 10f, 15f, 588f, 1658f, 2.4),
    Flipbook("Surf78", 36, 10, 44f, 44f, 2f, 40f, 40f, 598f, 1658f, 2.4),
    Flipbook("Surf79", 36, 10, 23f, 27f, 2f, 19f, 23f, 638f, 1669f, 2.4),
    Flipbook("Surf80", 36, 10, 34f, 25f, 2f, 30f, 21f, 50f, 1505f, 2.4),
    Flipbook("Surf81", 36, 10, 9f, 19f, 2f, 5f, 15f, 80f, 1508f, 2.4),
    Flipbook("Surf82", 36, 10, 28f, 24f, 2f, 24f, 20f, 16f, 1546f, 2.4),
    Flipbook("Surf83", 36, 10, 38f, 44f, 2f, 34f, 40f, 40f, 1526f, 2.4),
    Flipbook("Surf84", 36, 10, 31f, 44f, 2f, 27f, 40f, 13f, 1566f, 2.4),
    Flipbook("Surf85", 36, 10, 22f, 44f, 2f, 18f, 40f, 40f, 1566f, 2.4),
    Flipbook("Surf86", 36, 10, 30f, 19f, 2f, 26f, 15f, 14f, 1606f, 2.4),
    Flipbook("Surf87", 36, 10, 5f, 6f, 2f, 1f, 2f, 40f, 1606f, 2.4),
    Flipbook("Surf88", 36, 10, 24f, 11f, 2f, 20f, 7f, 580f, 1312f, 2.4),
    Flipbook("Surf89", 36, 10, 38f, 17f, 2f, 34f, 13f, 600f, 1306f, 2.4),
    Flipbook("Surf90", 36, 10, 14f, 29f, 2f, 10f, 25f, 550f, 1325f, 2.4),
    Flipbook("Surf91", 36, 10, 44f, 44f, 2f, 40f, 40f, 560f, 1319f, 2.4),
    Flipbook("Surf92", 36, 10, 40f, 44f, 2f, 36f, 40f, 600f, 1319f, 2.4),
    Flipbook("Surf93", 36, 10, 10f, 10f, 2f, 6f, 6f, 554f, 1393f, 2.4),
    Flipbook("Surf94", 36, 10, 44f, 44f, 2f, 40f, 40f, 560f, 1359f, 2.4),
    Flipbook("Surf95", 36, 10, 28f, 44f, 2f, 24f, 40f, 600f, 1359f, 2.4),
    Flipbook("Surf96", 36, 10, 11f, 18f, 2f, 7f, 14f, 553f, 1399f, 2.4),
    Flipbook("Surf97", 36, 10, 44f, 44f, 2f, 40f, 40f, 560f, 1399f, 2.4),
    Flipbook("Surf98", 36, 10, 25f, 21f, 2f, 21f, 17f, 600f, 1399f, 2.4),
    Flipbook("Surf99", 36, 10, 33f, 20f, 2f, 29f, 16f, 565f, 1439f, 2.4),
    Flipbook("Surf100", 36, 10, 35f, 29f, 2f, 31f, 25f, 636f, 763f, 2.4),
    Flipbook("Surf101", 36, 10, 38f, 44f, 2f, 34f, 40f, 641f, 788f, 2.4),
    Flipbook("Surf102", 36, 10, 33f, 19f, 2f, 29f, 15f, 606f, 853f, 2.4),
    Flipbook("Surf103", 36, 10, 44f, 44f, 2f, 40f, 40f, 635f, 828f, 2.4),
    Flipbook("Surf104", 36, 10, 9f, 31f, 2f, 5f, 27f, 675f, 828f, 2.4),
    Flipbook("Surf105", 36, 10, 14f, 24f, 2f, 10f, 20f, 585f, 868f, 2.4),
    Flipbook("Surf106", 36, 10, 44f, 44f, 2f, 40f, 40f, 595f, 868f, 2.4),
    Flipbook("Surf107", 36, 10, 20f, 13f, 2f, 16f, 9f, 635f, 868f, 2.4),
    Flipbook("Surf108", 36, 10, 14f, 29f, 2f, 10f, 25f, 585f, 923f, 2.4),
    Flipbook("Surf109", 36, 10, 44f, 44f, 2f, 40f, 40f, 595f, 908f, 2.4),
    Flipbook("Surf110", 36, 10, 12f, 31f, 2f, 8f, 27f, 635f, 912f, 2.4),
    Flipbook("Surf111", 36, 10, 18f, 34f, 2f, 14f, 30f, 581f, 948f, 2.4),
    Flipbook("Surf112", 36, 10, 23f, 32f, 2f, 19f, 28f, 595f, 948f, 2.4),
    Flipbook("Surf113", 36, 10, 7f, 23f, 2f, 3f, 19f, 581f, 971f, 2.4),
    Flipbook("Surf114", 36, 10, 33f, 29f, 2f, 29f, 25f, 584f, 971f, 2.4),
    Flipbook("Surf115", 36, 10, 29f, 36f, 2f, 25f, 32f, 559f, 1004f, 2.4),
    Flipbook("Surf116", 36, 10, 37f, 44f, 2f, 33f, 40f, 584f, 996f, 2.4),
    Flipbook("Surf117", 36, 10, 22f, 20f, 2f, 18f, 16f, 566f, 1036f, 2.4),
    Flipbook("Surf118", 36, 10, 44f, 34f, 2f, 40f, 30f, 584f, 1036f, 2.4),
    Flipbook("Surf119", 36, 10, 44f, 39f, 2f, 40f, 35f, 624f, 1041f, 2.4),
    Flipbook("Surf120", 36, 10, 7f, 9f, 2f, 3f, 5f, 664f, 1071f, 2.4),
    Flipbook("Surf121", 36, 10, 35f, 44f, 2f, 31f, 40f, 633f, 1076f, 2.4),
    Flipbook("Surf122", 36, 10, 19f, 44f, 2f, 15f, 40f, 664f, 1076f, 2.4),
    Flipbook("Surf123", 36, 10, 40f, 26f, 2f, 36f, 22f, 628f, 1116f, 2.4),
    Flipbook("Surf124", 36, 10, 19f, 18f, 2f, 15f, 14f, 664f, 1116f, 2.4),
    Flipbook("Surf125", 36, 10, 28f, 13f, 2f, 24f, 9f, 17f, 1314f, 2.4),
    Flipbook("Surf126", 36, 10, 31f, 18f, 2f, 27f, 14f, 41f, 1309f, 2.4),
    Flipbook("Surf127", 36, 10, 29f, 8f, 2f, 25f, 4f, 86f, 1319f, 2.4),
    Flipbook("Surf128", 36, 10, 29f, 17f, 2f, 25f, 13f, 16f, 1323f, 2.4),
    Flipbook("Surf129", 36, 10, 44f, 26f, 2f, 40f, 22f, 41f, 1323f, 2.4),
    Flipbook("Surf130", 36, 10, 44f, 36f, 2f, 40f, 32f, 81f, 1323f, 2.4),
    Flipbook("Surf131", 36, 10, 44f, 34f, 2f, 40f, 30f, 121f, 1330f, 2.4),
    Flipbook("Surf132", 36, 10, 7f, 9f, 2f, 3f, 5f, 161f, 1344f, 2.4),
    Flipbook("Surf133", 36, 10, 20f, 9f, 2f, 16f, 5f, 145f, 1363f, 2.4),
    Flipbook("Surf134", 36, 10, 13f, 14f, 2f, 9f, 10f, 627f, 505f, 2.4),
    Flipbook("Surf135", 36, 10, 33f, 29f, 2f, 29f, 25f, 636f, 505f, 2.4),
    Flipbook("Surf136", 36, 10, 14f, 22f, 2f, 10f, 18f, 546f, 548f, 2.4),
    Flipbook("Surf137", 36, 10, 44f, 30f, 2f, 40f, 26f, 556f, 544f, 2.4),
    Flipbook("Surf138", 36, 10, 44f, 40f, 2f, 40f, 36f, 596f, 534f, 2.4),
    Flipbook("Surf139", 36, 10, 33f, 44f, 2f, 29f, 40f, 636f, 530f, 2.4),
    Flipbook("Surf140", 36, 10, 12f, 9f, 2f, 8f, 5f, 548f, 575f, 2.4),
    Flipbook("Surf141", 36, 10, 44f, 32f, 2f, 40f, 28f, 556f, 570f, 2.4),
    Flipbook("Surf142", 36, 10, 44f, 44f, 2f, 40f, 40f, 596f, 570f, 2.4),
    Flipbook("Surf143", 36, 10, 10f, 7f, 2f, 6f, 3f, 636f, 570f, 2.4),
    Flipbook("Surf144", 36, 10, 6f, 16f, 2f, 2f, 12f, 132f, 1467f, 2.4),
    Flipbook("Surf145", 36, 10, 22f, 30f, 2f, 18f, 26f, 134f, 1453f, 2.4),
    Flipbook("Surf146", 36, 10, 25f, 36f, 2f, 21f, 32f, 73f, 1487f, 2.4),
    Flipbook("Surf147", 36, 10, 44f, 44f, 2f, 40f, 40f, 94f, 1479f, 2.4),
    Flipbook("Surf148", 36, 10, 21f, 40f, 2f, 17f, 36f, 134f, 1479f, 2.4),
    Flipbook("Surf149", 36, 10, 21f, 14f, 2f, 17f, 10f, 76f, 1519f, 2.4),
)

private val flipbooks: List<Flipbook> = surf + listOf(
    // Volcano: painted-smoke puffs billowing out of the crater; loop = 3 lava periods (puffs swell after each glow).
    Flipbook("SmokeSheet", 144, 10, 236f, 156f, 2f, 232f, 152f, 423f, 581f, 9.6),
    Flipbook("WaterfallSheet", 60, 10, 119f, 109f, 2f, 115f, 105f, 310f, 1616f, 4.0),
    Flipbook("RiverSheet", 60, 10, 116f, 146f, 2f, 112f, 142f, 322f, 1862f, 4.0),
    Flipbook("SpringSheet", 60, 10, 89f, 49f, 2f, 85f, 45f, 354f, 2057f, 4.0),
)

private val glows: List<Glow> = listOf(
    // Lighthouse: a beacon — quick bright flash, slow fade, dark pause.
    Glow("LampGlow", 55f, 1246f, 263f, 229f, doubleArrayOf(0.1, 0.1, 1.0, 0.35, 0.1), doubleArrayOf(0.0, 0.45, 0.55, 0.75, 1.0), 4.0),
    // Lava: an even pulse — on and off for equal time.
    Glow("LavaGlow", 446f, 675f, 75f, 92f, doubleArrayOf(0.0, 1.0, 0.0), doubleArrayOf(0.0, 0.5, 1.0), 3.2),
)

// Top→bottom. The two docked in the market harbour (3, 5) rock less.
private val ships: List<Ship> = listOf(
    Ship(656f, 551f, 27f, 41f, 0.491f, 0.854f, 5.0, 2.8, 0.10),
    Ship(644f, 673f, 34f, 48f, 0.515f, 0.896f, 5.0, 3.2, 0.55),
    Ship(670f, 926f, 29f, 44f, 0.510f, 0.841f, 4.5, 2.6, 0.30),
    Ship(621f, 1363f, 70f, 66f, 0.385f, 0.833f, 3.0, 3.6, 0.80, bob = 1f),
    Ship(51f, 1410f, 37f, 63f, 0.478f, 0.778f, 5.0, 3.0, 0.45),
    Ship(513f, 1421f, 57f, 51f, 0.468f, 0.824f, 3.0, 3.4, 0.15, bob = 1f),
    Ship(648f, 1531f, 37f, 50f, 0.473f, 0.820f, 5.0, 2.7, 0.65),
    Ship(55f, 1822f, 45f, 66f, 0.493f, 0.879f, 4.5, 3.1, 0.95),
    Ship(620f, 1972f, 35f, 63f, 0.476f, 0.825f, 5.0, 2.9, 0.35),
)

/** Sea glitter: the painting's own light flecks, split into groups; each group twinkles twice per
 *  16 s loop at its own moments (slow fades), so some part of the sea always catches light. */
private class GlintRegion(val name: String, val mapX: Float, val mapY: Float, val w: Float, val h: Float)
private val glintRegions = listOf(
    GlintRegion("GlintEast", 470f, 520f, 250f, 1590f),
    GlintRegion("GlintWest", 5f, 1240f, 265f, 720f),
)
private const val glintGroups = 6
private const val glintLoop = 16.0

/** Sunlight now and then sweeping across a landmark's marble and gold: a static highlight image of
 *  its own bright stone, revealed through a soft gradient band that slides across it once per period.
 *  Staggered so only one landmark gleams at a time. */
private class Sheen(val image: String, val mapX: Float, val mapY: Float, val w: Float, val h: Float, val offset: Double)
private val sheens = listOf(
    Sheen("SheenLibrary", 288f, 318f, 240f, 114f, 4.0),
    Sheen("SheenColosseum", 98f, 866f, 210f, 128f, 14.0),
    Sheen("SheenTemple", 292f, 1022f, 171f, 90f, 24.0),
)
private const val sheenPeriod = 30.0
private const val sheenSweep = 2.8

/** One of the painting's clouds drifting right. It travels from just off the left of `cloudClip` to
 *  just off its right and wraps, inside a clip of the painted sky above the skyline — so it passes
 *  behind the peaks and disappears behind the tear. The painted clouds stay put in the map; this
 *  drifting layer passes over them at this opacity. */
private const val cloudOpacity = 0.6f
private class CloudDrift(val image: String, val mapX: Float, val mapY: Float, val w: Float, val h: Float,
                         val period: Double, val start: Double, val flip: Boolean)
private val cloudClip = Rect(5f, 275f, 5f + 713f, 275f + 123f)
private val cloudDrifts = listOf(
    CloudDrift("Cloud0", 28f, 275f, 133f, 50f, 152.8667, 0.4944, false),
    CloudDrift("Cloud0", 28f, 281f, 133f, 50f, 152.8667, 0.9944, true),
    CloudDrift("Cloud1", 488f, 278f, 230f, 115f, 270.7333, 0.0661, false),
    CloudDrift("Cloud1", 488f, 284f, 230f, 115f, 270.7333, 0.5661, true),
    CloudDrift("Cloud2", 170f, 283f, 42f, 28f, 161.5333, 0.5842, false),
    CloudDrift("Cloud2", 170f, 289f, 42f, 28f, 161.5333, 0.0842, true),
    CloudDrift("Cloud3", 5f, 309f, 129f, 68f, 205.1333, 0.4632, false),
    CloudDrift("Cloud3", 5f, 315f, 129f, 68f, 205.1333, 0.9632, true),
)

/** A ship that sails off the map and back, bow-first. Points are its waterline pivot in map px. It
 *  rests at home facing as painted (+1, bow down-left); a mirrored leg (-1) means it first comes about
 *  (narrows to 45% width, mirrors at the narrowest instant, widens — see `turnFacing`) or comes back
 *  about after returning. The direction flip between legs happens off-map, unseen. It's drawn inside a
 *  clip of the painted area (`clip`) near the torn edge, so it disappears behind it and never draws on
 *  the parchment. */
private class Voyage(
    val ship: Int,
    val clip: String, val clipX: Float, val clipY: Float, val clipW: Float, val clipH: Float,
    val out: Offset, val back: Offset,               // off-map points it sails to / returns from
    val outFacing: Float, val backFacing: Float,
    val rest: Double, val sailOut: Double, val hidden: Double, val sailBack: Double, val after: Double, val offset: Double,
) {
    companion object {
        const val turn = 1.6
        const val edgeMargin = 24f     // map px: switch to the clipped copy this close to the torn edge
    }
}
private val voyages = listOf(
    // Right-hand sea: swings round, sails out to the east, slips back in from higher up.
    Voyage(2, "SailClipRight", 590f, 860f, 134f, 220f, Offset(742f, 1003f), Offset(742f, 925f), -1f, 1f,
        rest = 8.0, sailOut = 10.0, hidden = 3.0, sailBack = 10.0, after = 4.0, offset = 0.0),
    // Lighthouse bay: sails out to the west as painted, returns from higher up and swings back round.
    Voyage(4, "SailClipLeft", 0f, 1360f, 150f, 200f, Offset(-28f, 1500f), Offset(-28f, 1420f), 1f, -1f,
        rest = 12.0, sailOut = 11.0, hidden = 3.0, sailBack = 11.0, after = 6.0, offset = 20.0),
)

// Lighthouse rays: flare in step with the LampGlow beacon (same period/keys, same clock) and reach
// outward a little at the flash — scaled about the lantern.
private val rayRect = Rect(56f, 1231f, 56f + 260f, 1231f + 260f)   // lantern at its centre

private const val fps = 15.0

/** A stepped (15 fps) loop of [period] seconds read at shared time [t]: the value at its step. */
private fun stepped(t: Double, period: Double, timeOffset: Double = 0.0, value: (Double) -> Double): Double {
    val n = max(2, (period * fps).rounded().toInt())
    val dur = n / fps
    val tt = ((t + timeOffset) % dur + dur) % dur
    val idx = floor(tt * fps).coerceIn(0.0, (n - 1).toDouble())
    return value(idx / n)
}

/** Piecewise ease-in-out through `values` at `times` (0…1), evaluated at `t`. */
private fun eased(values: DoubleArray, times: DoubleArray, t: Double): Double {
    val i = times.indices.lastOrNull { times[it] <= t }
    if (i == null || i >= values.size - 1) return values.lastOrNull() ?: 0.0
    val u = (t - times[i]) / (times[i + 1] - times[i])
    val e = u * u * (3 - 2 * u)
    return values[i] + (values[i + 1] - values[i]) * e
}

/** Horizontal scale through a turn (u: 0…1) starting from facing `from` (±1): the width eases down
 *  to `minWidth`, the sprite mirrors at the midpoint, and eases back out — a 2D stand-in for a yaw. */
private fun turnFacing(from: Float, u: Double): Float {
    val minWidth = 0.45
    val c = cos(PI * u)
    return from * ((if (c >= 0) 1 else -1) * (minWidth + (1 - minWidth) * abs(c))).toFloat()
}

/** A voyage sampled at 15 fps: (map-px position, facing) per step, and which copy shows. */
private class VoyagePlan(val pos: List<Offset>, val face: FloatArray, val nearEdge: BooleanArray) {
    val n: Int get() = pos.size
}

private val voyagePlans: List<VoyagePlan> by lazy {
    voyages.map { v ->
        val s = ships[v.ship]
        val home = Offset(s.mapX + s.ax * s.w, s.mapY + s.ay * s.h)
        val turnOut = if (v.outFacing < 0) Voyage.turn else 0.0
        val turnBack = if (v.backFacing < 0) Voyage.turn else 0.0
        val marks = listOf(v.rest, turnOut, v.sailOut, v.hidden, v.sailBack, turnBack, v.after)
        val total = marks.sum()
        val n = (total * fps).rounded().toInt()
        fun ease(u: Double) = (u * u * (3 - 2 * u)).toFloat()
        fun lerp(a: Offset, b: Offset, u: Float) = Offset(a.x + (b.x - a.x) * u, a.y + (b.y - a.y) * u)
        fun at(t0: Double): Pair<Offset, Float> {
            var t = t0
            if (t < v.rest) return home to 1f
            t -= v.rest
            // Turning: the hull narrows, swaps to its mirror image at the narrowest instant, and widens
            // again — while it glides a few px along its new course, the way a ship comes about in an arc.
            val lead = 0.03f
            if (t < turnOut) {
                val u = t / turnOut
                return lerp(home, v.out, lead * (u * u).toFloat()) to turnFacing(1f, u)
            }
            t -= turnOut
            val start = if (turnOut > 0) lerp(home, v.out, lead) else home
            if (t < v.sailOut) return lerp(start, v.out, ease(t / v.sailOut)) to v.outFacing
            t -= v.sailOut
            if (t < v.hidden) return v.back to v.backFacing          // flips off-map
            t -= v.hidden
            val end = if (turnBack > 0) lerp(v.back, home, 1 - lead) else home
            if (t < v.sailBack) return lerp(v.back, end, ease(t / v.sailBack)) to v.backFacing
            t -= v.sailBack
            if (t < turnBack) {
                val u = t / turnBack
                return lerp(end, home, (1 - (1 - u) * (1 - u)).toFloat()) to turnFacing(-1f, u)
            }
            return home to 1f
        }
        val samples = (0 until n).map { at(it / fps) }
        val lo = s.ax * s.w + Voyage.edgeMargin
        val hi = 724 - (1 - s.ax) * s.w - Voyage.edgeMargin
        VoyagePlan(samples.map { it.first }, FloatArray(n) { samples[it].second },
            BooleanArray(n) { samples[it].first.x < lo || samples[it].first.x > hi })
    }
}

/** A decoded ambience picture; glints are cropped to their lit pixels (`crop`, in the source's px). */
private class Sprite(val bmp: ImageBitmap, val crop: Rect, val srcW: Float, val srcH: Float)

/**
 * The ambience's pictures, decoded once off the main thread (≈170 sprites and sheets: decoding them
 * on the first frame stalled the map). The sea-glitter sheets are full-sea-sized and mostly empty, so
 * each is cropped to the box of its lit pixels — the same picture, far less to fill every frame.
 */
private object AmbienceImages {
    @Volatile var loaded: Map<String, Sprite>? = null

    private val names: List<String> by lazy {
        flipbooks.map { it.image } + glows.map { it.image } + listOf("RayGlow", "CloudClip") +
            glintRegions.flatMap { r -> (0 until glintGroups).map { "${r.name}$it" } } +
            sheens.map { it.image } + cloudDrifts.map { it.image }.distinct() +
            ships.indices.map { "Ship$it" } + voyages.map { it.clip }
    }

    fun load(): Map<String, Sprite> {
        loaded?.let { return it }
        val out = HashMap<String, Sprite>()
        val assets = com.timpsonlyceum.ludus.core.Ludus.context.assets
        for (n in names) {
            val b = runCatching {
                assets.open("images/$n.png").use { s ->
                    android.graphics.BitmapFactory.decodeStream(s, null, android.graphics.BitmapFactory.Options().apply { inScaled = false })
                }
            }.getOrNull() ?: continue
            val w = b.width.toFloat(); val h = b.height.toFloat()
            if (n.startsWith("Glint")) {
                // the box of its lit pixels
                val px = IntArray(b.width * b.height)
                b.getPixels(px, 0, b.width, 0, 0, b.width, b.height)
                var x0 = b.width; var y0 = b.height; var x1 = -1; var y1 = -1
                for (y in 0 until b.height) {
                    val row = y * b.width
                    for (x in 0 until b.width) if ((px[row + x] ushr 24) > 2) {
                        if (x < x0) x0 = x; if (x > x1) x1 = x; if (y < y0) y0 = y; if (y > y1) y1 = y
                    }
                }
                if (x1 >= x0 && y1 >= y0) {
                    val c = android.graphics.Bitmap.createBitmap(b, x0, y0, x1 - x0 + 1, y1 - y0 + 1)
                    out[n] = Sprite(c.asImageBitmap(), Rect(x0.toFloat(), y0.toFloat(), x1 + 1f, y1 + 1f), w, h)
                }
                continue
            }
            out[n] = Sprite(b.asImageBitmap(), Rect(0f, 0f, w, h), w, h)
        }
        loaded = out
        return out
    }
}

/**
 * Overlay sized to the whole rendered map, above the art and below the seals. [visible] gives the
 * part of the map on screen (points, top to bottom): nothing outside it is drawn.
 */
@Composable
internal fun MapAmbience(modifier: Modifier = Modifier, paused: Boolean = false, visible: () -> Pair<Float, Float>) {
    val imgs by produceState(AmbienceImages.loaded) {
        if (value == null) value = withContext(Dispatchers.Default) { AmbienceImages.load() }
    }
    val time = rememberAmbientTime(fps, paused || imgs == null)
    val still = LudusMotion.reduced
    Spacer(modifier
        .graphicsLayer()
        .drawWithCache {
            val k = size.width / 724f
            val layerPaint = Paint()
            onDrawBehind {
                val m = imgs ?: return@onDrawBehind
                val (top, bottom) = visible()      // points
                val vis = Rect(0f, top * density - 8 * k, size.width, bottom * density + 8 * k)
                val t = if (still) 0.0 else time.value
                clipRect(0f, vis.top, size.width, vis.bottom) {
                    drawAmbience(t, k, still, m, vis, layerPaint)
                }
            }
        })
}

private fun DrawScope.blit(sp: Sprite?, dst: Rect, vis: Rect, alpha: Float = 1f, src: Rect? = null, blend: BlendMode = BlendMode.SrcOver,
                           cull: Boolean = true) {
    if (sp == null || alpha <= 0.004f) return
    if (cull && !dst.overlaps(vis)) return
    val s = src ?: Rect(0f, 0f, sp.srcW, sp.srcH)
    // the part of `s` the (cropped) bitmap holds, and where it lands
    val c = Rect(maxOf(s.left, sp.crop.left), maxOf(s.top, sp.crop.top), minOf(s.right, sp.crop.right), minOf(s.bottom, sp.crop.bottom))
    if (c.width <= 0f || c.height <= 0f) return
    val fx = dst.width / s.width; val fy = dst.height / s.height
    val d = Rect(dst.left + (c.left - s.left) * fx, dst.top + (c.top - s.top) * fy, dst.left + (c.right - s.left) * fx, dst.top + (c.bottom - s.top) * fy)
    drawImage(sp.bmp, IntOffset((c.left - sp.crop.left).roundToInt(), (c.top - sp.crop.top).roundToInt()),
        IntSize(c.width.roundToInt().coerceAtLeast(1), c.height.roundToInt().coerceAtLeast(1)),
        IntOffset(d.left.roundToInt(), d.top.roundToInt()), IntSize(d.width.roundToInt().coerceAtLeast(1), d.height.roundToInt().coerceAtLeast(1)),
        alpha = alpha.coerceIn(0f, 1f), blendMode = blend, filterQuality = FilterQuality.Low)
}

private fun DrawScope.drawAmbience(t: Double, k: Float, still: Boolean, m: Map<String, Sprite>, vis: Rect, layerPaint: Paint) {
    fun bmp(n: String) = m[n]
    fun r(x: Float, y: Float, w: Float, h: Float) = Rect(x * k, y * k, (x + w) * k, (y + h) * k)

    // Sky: the drifting clouds, beneath everything else (masked by the painted sky, faded over it).
    run {
        val clip = r(cloudClip.left, cloudClip.top, cloudClip.width, cloudClip.height)
        layerPaint.alpha = cloudOpacity
        drawIntoCanvas { it.saveLayer(clip, layerPaint) }
        for (d in cloudDrifts) {
            val cy = (d.mapY - cloudClip.top + d.h / 2) * k + clip.top
            val cx = if (still) (d.mapX - cloudClip.left + d.w / 2) * k else {
                // Linear drift across the clip plus one cloud-width either side, wrapping off-map.
                val from = (-d.w / 2).toDouble()
                val to = (cloudClip.width + d.w / 2).toDouble()
                (k * stepped(t, d.period) { u -> from + (to - from) * ((u + d.start) % 1.0) }).toFloat()
            } + clip.left
            val dst = Rect(cx - d.w * k / 2, cy - d.h * k / 2, cx + d.w * k / 2, cy + d.h * k / 2)
            if (d.flip) scale(-1f, 1f, Offset(cx, cy)) { blit(bmp(d.image), dst, vis) }
            else blit(bmp(d.image), dst, vis)
        }
        blit(bmp("CloudClip"), clip, vis, blend = BlendMode.DstIn, cull = false)
        drawIntoCanvas { it.restore() }
    }

    if (!still) {
        for (f in flipbooks) {
            val b = bmp(f.image) ?: continue
            val fb = Rect(0f, 0f, b.srcW, b.srcH)
            val idx = floor(((t % f.loop + f.loop) % f.loop) / f.loop * f.frames).toInt().coerceIn(0, f.frames - 1)
            val rows = (f.frames + f.cols - 1) / f.cols
            val sx = fb.width / (f.cellW * f.cols)
            val sy = fb.height / (f.cellH * rows)
            val c = idx % f.cols; val rr = idx / f.cols
            val src = Rect((c * f.cellW + f.gutter) * sx, (rr * f.cellH + f.gutter) * sy,
                (c * f.cellW + f.gutter + f.frameW) * sx, (rr * f.cellH + f.gutter + f.frameH) * sy)
            blit(b, r(f.mapX, f.mapY, f.frameW, f.frameH), vis, src = src)
        }
        for (g in glows) {
            val a = stepped(t, g.period) { eased(g.opacity, g.keyTimes, it) }
            blit(bmp(g.image), r(g.mapX, g.mapY, g.w, g.h), vis, a.toFloat())
        }
        // The lighthouse rays: 0…1 with the beacon's flash, reaching out 8 % at the peak.
        glows.firstOrNull { it.image == "LampGlow" }?.let { lamp ->
            val lo = lamp.opacity.min(); val hi = lamp.opacity.max()
            val flare = stepped(t, lamp.period) { (eased(lamp.opacity, lamp.keyTimes, it) - lo) / max(hi - lo, 1e-6) }
            val rr = r(rayRect.left, rayRect.top, rayRect.width, rayRect.height)
            val s = (1 + 0.08 * flare).toFloat()
            scale(s, s, rr.center) { blit(bmp("RayGlow"), rr, vis, flare.toFloat()) }
        }
        for ((i, reg) in glintRegions.withIndex()) for (g in 0 until glintGroups) {
            // Two quick twinkles per loop; groups (and the two seas) staggered so it never pulses as one.
            val centers = listOf(0.0, 0.5).map { (it + (g + 0.37 * i) / glintGroups) % 1.0 }
            val a = stepped(t, glintLoop) { u ->
                centers.maxOf { c -> val d = min(abs(u - c), 1 - abs(u - c)); exp(-(d / 0.06).pow(2)) }
            }
            if (a > 0.01) blit(bmp("${reg.name}$g"), r(reg.mapX, reg.mapY, reg.w, reg.h), vis, a.toFloat())
        }
        for (s in sheens) {
            // The band rests off the left edge, then sweeps across (eased) once per period; drawn
            // only during its 2.8 s sweep.
            val rr = r(s.mapX, s.mapY, s.w, s.h)
            val showing = stepped(t, sheenPeriod) { u -> val v = (u * sheenPeriod - s.offset) / sheenSweep; if (v > -0.05 && v < 1.05) 1.0 else 0.0 }
            if (showing < 0.5) continue
            val w = rr.width.toDouble()
            val from = -w * 0.3; val to = w * 1.3
            val bandX = stepped(t, sheenPeriod) { u ->
                val v = (u * sheenPeriod - s.offset) / sheenSweep
                if (v <= 0 || v >= 1) from else from + (to - from) * v * v * (3 - 2 * v)
            }.toFloat()
            val bw = rr.width * 0.55f
            val band = Rect(rr.left + bandX - bw / 2, rr.top, rr.left + bandX + bw / 2, rr.bottom)
            layerPaint.alpha = 1f
            drawIntoCanvas { it.saveLayer(rr, layerPaint) }
            drawRect(Brush.linearGradient(listOf(Color.White.copy(alpha = 0f), Color.White, Color.White.copy(alpha = 0f)),
                start = Offset(band.left, band.top + band.height * 0.2f), end = Offset(band.right, band.top + band.height * 0.8f)),
                band.topLeft, band.size)
            blit(bmp(s.image), rr, vis, blend = BlendMode.SrcIn, cull = false)
            drawIntoCanvas { it.restore() }
        }
    }

    // Ships, above the glows: rolled about the waterline plus a heave a quarter-cycle behind it.
    fun shipXform(s: Ship): Pair<Float, Float> {
        if (still) return 0f to 0f
        val rad = s.degrees * PI / 180
        val b = (s.bob * k).toDouble()
        val off = (s.phase * (max(2, (s.period * fps).rounded().toInt()) / fps) * fps).rounded() / fps
        val roll = stepped(t, s.period, off) { -rad * cos(2 * PI * it) }
        val heave = stepped(t, s.period, off) { -b * sin(2 * PI * it) }
        return (roll * 180 / PI).toFloat() to heave.toFloat()
    }
    fun drawShip(i: Int, anchorPx: Offset, face: Float) {
        val s = ships[i]
        val (deg, heave) = shipXform(s)
        val dst = Rect(anchorPx.x - s.ax * s.w * k, anchorPx.y - s.ay * s.h * k,
            anchorPx.x + (1 - s.ax) * s.w * k, anchorPx.y + (1 - s.ay) * s.h * k)
        translate(0f, heave) {
            rotate(deg, anchorPx) {
                scale(face, 1f, anchorPx) { blit(bmp("Ship$i"), dst, vis) }
            }
        }
    }
    for ((i, s) in ships.withIndex()) {
        if (voyages.any { it.ship == i }) continue
        drawShip(i, Offset((s.mapX + s.ax * s.w) * k, (s.mapY + s.ay * s.h) * k), 1f)
    }
    for ((vi, v) in voyages.withIndex()) {
        val s = ships[v.ship]
        if (still) {
            drawShip(v.ship, Offset((s.mapX + s.ax * s.w) * k, (s.mapY + s.ay * s.h) * k), 1f)
            continue
        }
        val plan = voyagePlans[vi]
        val dur = plan.n / fps
        val off = (v.offset * fps).rounded() / fps
        val tt = ((t + off) % dur + dur) % dur
        val idx = floor(tt * fps).toInt().coerceIn(0, plan.n - 1)
        val p = plan.pos[idx]
        val anchor = Offset(p.x * k, p.y * k)
        if (plan.nearEdge[idx]) {
            // The masked copy: only near the torn edge, inside the painted area's clip.
            val clip = r(v.clipX, v.clipY, v.clipW, v.clipH)
            layerPaint.alpha = 1f
            drawIntoCanvas { it.saveLayer(clip, layerPaint) }
            drawShip(v.ship, anchor, plan.face[idx])
            blit(bmp(v.clip), clip, vis, blend = BlendMode.DstIn, cull = false)
            drawIntoCanvas { it.restore() }
        } else {
            drawShip(v.ship, anchor, plan.face[idx])
        }
    }
}

