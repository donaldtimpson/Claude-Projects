package com.timpsonlyceum.lyceum.drills

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.CallSplit
import androidx.compose.material.icons.automirrored.filled.DirectionsRun
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.*
import androidx.compose.ui.graphics.vector.ImageVector

/**
 * One brand icon for every drill: a leather medallion struck with a gilt glyph —
 * iOS `DrillSymbols`. iOS names SF Symbols; these are the matching Material
 * icons, or [DrillGlyphs] drawn to the SF Symbol's shape where Material has none
 * (the comment on each entry names the iOS symbol). Lessons aren't here: they show their lesson numeral.
 */
object DrillSymbols {
    val bySlug: Map<String, ImageVector> = mapOf(
        // Mental Math
        "arithmetic" to DrillGlyphs.plusSlashMinus,           // plus.slash.minus
        "percentages" to Icons.Filled.Percent,
        "order-of-operations" to DrillGlyphs.parentheses,     // parentheses
        "powers-of-two" to DrillGlyphs.uptrendAxes,           // chart.line.uptrend.xyaxis — exponential growth
        "squares" to DrillGlyphs.squareRoot,                  // x.squareroot
        "gcd" to DrillGlyphs.divide,                          // divide
        "primes" to DrillGlyphs.atom,                         // atom — indivisible
        "sequences" to Icons.Filled.MoreHoriz,                 // 1, 2, 3, …
        "logarithms" to DrillGlyphs.curveAxes,                // chart.xyaxis.line

        // Calculus
        "derivative" to DrillGlyphs.lineDiagonal,             // line.diagonal — slope of the tangent
        "integral" to Icons.Filled.BarChart,                   // Riemann sum

        // Trigonometry
        "unit-circle" to DrillGlyphs.circleAndLine,          // circle.and.line.horizontal
        "vectors" to Icons.Filled.NorthEast,                   // arrow.up.right

        // Linear Algebra
        "determinant" to Icons.Filled.GridView,                // 2×2
        "solve-system" to DrillGlyphs.equal,                  // equal
        "matrix-vector" to Icons.Filled.Close,                 // multiply
        "dot-product" to Icons.Filled.RadioButtonChecked,

        // Geography
        "name-country" to Icons.Filled.Public,
        "name-state" to Icons.Filled.Map,
        "locate-country" to DrillGlyphs.scope,                 // scope
        "locate-state" to Icons.Filled.PinDrop,
        "capital-country" to Icons.Filled.AccountBalance,      // building.columns
        "capital-state" to Icons.Filled.Stars,                 // the capital star

        // Grammar
        "its-vs-its" to DrillGlyphs.characterCursor,         // character.cursor.ibeam
        "your-youre" to DrillGlyphs.handPointRight,          // hand.point.right — you
        "there-their-theyre" to Icons.Filled.Signpost,         // there
        "than-then" to DrillGlyphs.scaleMass,                 // scalemass — comparison
        "affect-effect" to Icons.Filled.AutoFixHigh,
        "who-whom" to Icons.Filled.PersonSearch,
        "fewer-less" to Icons.Filled.Tag,                      // countable
        "a-vs-an" to Icons.AutoMirrored.Filled.VolumeUp,       // the sound, not the letter
        "me-vs-i" to Icons.Filled.AccountCircle,
        "confusables-mixed" to Icons.Filled.Shuffle,
        "one-word-or-two" to DrillGlyphs.rectangleSplit,      // rectangle.split.2x1
        "apostrophes" to Icons.Filled.FormatQuote,
        "irregular-plurals" to Icons.Filled.Layers,           // square.stack.3d.up
        "irregular-verbs" to Icons.AutoMirrored.Filled.DirectionsRun,
        "subject-verb-agreement" to Icons.Filled.ThumbUp,
        "comma-sense" to Icons.Filled.PauseCircle,
        "capitalization" to Icons.Filled.TextFormat,
        "spot-the-error" to Icons.Filled.Search,
        "sentence-fragment-runon" to Icons.Filled.ContentCut,
        "active-passive" to Icons.Filled.SwapHoriz,
        "subject-predicate-copula" to Icons.Filled.Link,       // the copula links
        "verb-classes" to Icons.AutoMirrored.Filled.CallSplit,
        "predicate-nominative-case" to DrillGlyphs.equalCircle, // equal.circle — renames the subject
        "grammar-gauntlet" to Icons.Filled.EmojiEvents,        // trophy
    )

    /** iOS falls back to "sparkles". */
    val fallback: ImageVector get() = Icons.Filled.AutoAwesome
}
