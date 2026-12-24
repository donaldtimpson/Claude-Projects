package com.timpsonlyceum.lyceum.drills

import androidx.compose.ui.graphics.vector.VectorGroup
import androidx.compose.ui.graphics.vector.VectorPath
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Every drill medallion glyph builds (its path data parses) and keeps iOS's 24-unit scale. */
class DrillGlyphsTest {
    private fun pathCount(g: VectorGroup): Int =
        g.sumOf { n -> when (n) { is VectorPath -> if (n.pathData.isNotEmpty()) 1 else 0; is VectorGroup -> pathCount(n); else -> 0 } }

    @Test fun everyDrillGlyphBuilds() {
        val glyphs = DrillSymbols.bySlug.values + DrillSymbols.fallback
        for (g in glyphs) {
            assertTrue("${g.name} has no paths", pathCount(g.root) > 0)
            assertEquals("${g.name} viewport is square", g.viewportWidth, g.viewportHeight, 0f)
            assertTrue("${g.name} viewport smaller than 24", g.viewportWidth >= 24f)
            assertEquals("${g.name} keeps 1 dp per unit", g.viewportWidth, g.defaultWidth.value, 0.001f)
        }
    }
}
