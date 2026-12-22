package com.timpson.sounditout.screens

import com.timpson.sounditout.ui.safeArea
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.unit.dp
import com.timpson.sounditout.core.Pt
import com.timpson.sounditout.draw.Strokes

/** Debug only (`screen strokesheet [lower|upper|digits]`): every item's strokes at
 *  once, start dots numbered, so a wrong stroke is seen, not trusted. */
@Composable
fun StrokeSheetScreen(set: String = "") {
    val items = remember(set) {
        val src = when (set) { "upper" -> Strokes.upper; "digits" -> Strokes.digits; else -> Strokes.lower }
        src.keys.sorted().map { it to Strokes.parse(src.getValue(it)) }
    }
    LazyVerticalGrid(
        GridCells.Fixed(5),
        Modifier.fillMaxSize().background(Color(0xFFE6E6E6)).windowInsetsPadding(WindowInsets.safeArea),
        contentPadding = PaddingValues(6.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        items(items, key = { it.first }) { (key, strokes) ->
            val label = remember { android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG) }
            Canvas(Modifier.fillMaxWidth().height(120.dp).background(Color.White)) {
                val dp = density
                val s = size.height / 1.6f
                val xs = strokes.flatMap { st -> st.points.map { it.x } }
                val ox = size.width / 2 - ((xs.minOrNull() ?: 0f) + (xs.maxOrNull() ?: 1f)) / 2 * s
                val oy = size.height * 0.05f
                fun v(p: Pt) = Offset(ox + p.x * s, oy + p.y * s)
                for (y in listOf(0f, 0.5f, 1f)) {
                    val vy = v(Pt(0f, y)).y
                    drawLine(Color.Gray.copy(alpha = 0.4f), Offset(0f, vy), Offset(size.width, vy), 0.5f * dp)
                }
                val colors = listOf(Color.Blue, Color(0xFFFF9500), Color(0xFFAF52DE), Color(0xFFFF2D55), Color(0xFFA2845E))
                strokes.forEachIndexed { i, st ->
                    val p = Path()
                    st.points.firstOrNull()?.let { p.moveTo(v(it).x, v(it).y) }
                    for (q in st.points.drop(1)) p.lineTo(v(q).x, v(q).y)
                    drawPath(p, colors[i % 5], style = Stroke(3f * dp))
                    st.points.firstOrNull()?.let { f ->
                        drawCircle(Color.Green, 5f * dp, v(f))
                        label.textSize = 9f * dp; label.isFakeBoldText = true
                        drawContext.canvas.nativeCanvas.drawText("${i + 1}", v(f).x + 5f * dp, v(f).y - 3f * dp, label)
                    }
                    if (st.points.size > 3) drawCircle(Color.Red, 3f * dp, v(st.points.last()))
                }
                label.textSize = 10f * dp; label.isFakeBoldText = false
                drawContext.canvas.nativeCanvas.drawText(key, 4f * dp, size.height - 4f * dp, label)
            }
        }
    }
}
