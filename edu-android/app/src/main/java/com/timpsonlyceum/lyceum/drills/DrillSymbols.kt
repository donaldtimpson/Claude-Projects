package com.timpsonlyceum.lyceum.drills

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.CallSplit
import androidx.compose.material.icons.automirrored.filled.DirectionsRun
import androidx.compose.material.icons.automirrored.filled.TrendingUp
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.*
import androidx.compose.ui.graphics.vector.ImageVector

/**
 * One brand icon for every drill: a leather medallion struck with a gilt glyph —
 * iOS `DrillSymbols`. iOS names SF Symbols; these are the nearest Material
 * Symbols, chosen for the same idea (the comment on each iOS entry says what it
 * stands for). Lessons aren't here: they show their lesson numeral.
 */
object DrillSymbols {
    val bySlug: Map<String, ImageVector> = mapOf(
        // Mental Math
        "arithmetic" to Icons.Filled.Exposure,                 // plus.slash.minus
        "percentages" to Icons.Filled.Percent,
        "order-of-operations" to Icons.Filled.DataObject,      // parentheses
        "powers-of-two" to Icons.AutoMirrored.Filled.TrendingUp, // exponential growth
        "squares" to Icons.Filled.Superscript,                 // x²
        "gcd" to Icons.Filled.Calculate,                       // divide
        "primes" to Icons.Filled.Science,                      // atom — indivisible
        "sequences" to Icons.Filled.MoreHoriz,                 // 1, 2, 3, …
        "logarithms" to Icons.Filled.MultilineChart,

        // Calculus
        "derivative" to Icons.Filled.Timeline,                 // slope of the tangent
        "integral" to Icons.Filled.BarChart,                   // Riemann sum

        // Trigonometry
        "unit-circle" to Icons.Filled.TripOrigin,
        "vectors" to Icons.Filled.NorthEast,                   // arrow.up.right

        // Linear Algebra
        "determinant" to Icons.Filled.GridView,                // 2×2
        "solve-system" to Icons.Filled.DragHandle,             // equal
        "matrix-vector" to Icons.Filled.Close,                 // multiply
        "dot-product" to Icons.Filled.RadioButtonChecked,

        // Geography
        "name-country" to Icons.Filled.Public,
        "name-state" to Icons.Filled.Map,
        "locate-country" to Icons.Filled.GpsFixed,             // scope
        "locate-state" to Icons.Filled.PinDrop,
        "capital-country" to Icons.Filled.AccountBalance,      // building.columns
        "capital-state" to Icons.Filled.Stars,                 // the capital star

        // Grammar
        "its-vs-its" to Icons.Filled.TextFields,
        "your-youre" to Icons.Filled.TouchApp,                 // you
        "there-their-theyre" to Icons.Filled.Signpost,         // there
        "than-then" to Icons.Filled.Balance,                   // comparison
        "affect-effect" to Icons.Filled.AutoFixHigh,
        "who-whom" to Icons.Filled.PersonSearch,
        "fewer-less" to Icons.Filled.Tag,                      // countable
        "a-vs-an" to Icons.AutoMirrored.Filled.VolumeUp,       // the sound, not the letter
        "me-vs-i" to Icons.Filled.AccountCircle,
        "confusables-mixed" to Icons.Filled.Shuffle,
        "one-word-or-two" to Icons.Filled.VerticalSplit,
        "apostrophes" to Icons.Filled.FormatQuote,
        "irregular-plurals" to Icons.Filled.FilterNone,        // a stack
        "irregular-verbs" to Icons.AutoMirrored.Filled.DirectionsRun,
        "subject-verb-agreement" to Icons.Filled.ThumbUp,
        "comma-sense" to Icons.Filled.PauseCircle,
        "capitalization" to Icons.Filled.TextFormat,
        "spot-the-error" to Icons.Filled.Search,
        "sentence-fragment-runon" to Icons.Filled.ContentCut,
        "active-passive" to Icons.Filled.SwapHoriz,
        "subject-predicate-copula" to Icons.Filled.Link,       // the copula links
        "verb-classes" to Icons.AutoMirrored.Filled.CallSplit,
        "predicate-nominative-case" to Icons.Filled.DragIndicator,     // equal.circle — renames the subject
        "grammar-gauntlet" to Icons.Filled.EmojiEvents,        // trophy
    )

    /** iOS falls back to "sparkles". */
    val fallback: ImageVector get() = Icons.Filled.AutoAwesome
}
