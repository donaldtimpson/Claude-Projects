package com.timpsonlyceum.lyceum.drills

import androidx.compose.ui.graphics.vector.ImageVector

/**
 * One brand icon for every drill: a leather medallion struck with a gilt glyph —
 * iOS `DrillSymbols`. iOS names SF Symbols; each entry here is the [DrillGlyphs]
 * drawing of that symbol (the comment names it). Lessons aren't here: they show their lesson numeral.
 */
object DrillSymbols {
    val bySlug: Map<String, ImageVector> = mapOf(
        // Mental Math
        "arithmetic" to DrillGlyphs.plusSlashMinus,           // plus.slash.minus
        "percentages" to DrillGlyphs.percent,                 // percent
        "order-of-operations" to DrillGlyphs.parentheses,     // parentheses
        "powers-of-two" to DrillGlyphs.uptrendAxes,           // chart.line.uptrend.xyaxis — exponential growth
        "squares" to DrillGlyphs.squareRoot,                  // x.squareroot
        "gcd" to DrillGlyphs.divide,                          // divide
        "primes" to DrillGlyphs.atom,                         // atom — indivisible
        "sequences" to DrillGlyphs.ellipsis,                  // ellipsis — 1, 2, 3, …
        "logarithms" to DrillGlyphs.curveAxes,                // chart.xyaxis.line

        // Calculus
        "derivative" to DrillGlyphs.lineDiagonal,             // line.diagonal — slope of the tangent
        "integral" to DrillGlyphs.barAxis,                    // chart.bar.xaxis — Riemann sum

        // Trigonometry
        "unit-circle" to DrillGlyphs.circleAndLine,           // circle.and.line.horizontal
        "vectors" to DrillGlyphs.arrowUpRight,                // arrow.up.right

        // Linear Algebra
        "determinant" to DrillGlyphs.grid2,                   // square.grid.2x2
        "solve-system" to DrillGlyphs.equal,                  // equal
        "matrix-vector" to DrillGlyphs.multiply,              // multiply
        "dot-product" to DrillGlyphs.dotInCircle,             // smallcircle.filled.circle

        // Geography
        "name-country" to DrillGlyphs.globeAmericas,          // globe.americas.fill
        "name-state" to DrillGlyphs.map,                      // map
        "locate-country" to DrillGlyphs.scope,                // scope
        "locate-state" to DrillGlyphs.mappinEllipse,          // mappin.and.ellipse
        "capital-country" to DrillGlyphs.columns,             // building.columns
        "capital-state" to DrillGlyphs.starCircle,            // star.circle — the capital star

        // Grammar
        "its-vs-its" to DrillGlyphs.characterCursor,          // character.cursor.ibeam
        "your-youre" to DrillGlyphs.handPointRight,           // hand.point.right — you
        "there-their-theyre" to DrillGlyphs.signpost,         // signpost.right — there
        "than-then" to DrillGlyphs.scaleMass,                 // scalemass — comparison
        "affect-effect" to DrillGlyphs.wandStars,             // wand.and.stars
        "who-whom" to DrillGlyphs.personQuestion,             // person.fill.questionmark
        "fewer-less" to DrillGlyphs.number,                   // number — countable
        "a-vs-an" to DrillGlyphs.speakerWave,                 // speaker.wave.2 — the sound, not the letter
        "me-vs-i" to DrillGlyphs.personCircle,                // person.crop.circle
        "confusables-mixed" to DrillGlyphs.shuffle,           // shuffle
        "one-word-or-two" to DrillGlyphs.rectangleSplit,      // rectangle.split.2x1
        "apostrophes" to DrillGlyphs.quoteClosing,            // quote.closing
        "irregular-plurals" to DrillGlyphs.stack3d,           // square.stack.3d.up
        "irregular-verbs" to DrillGlyphs.figureRun,           // figure.run
        "subject-verb-agreement" to DrillGlyphs.thumbsUp,     // hand.thumbsup
        "comma-sense" to DrillGlyphs.pauseCircle,             // pause.circle
        "capitalization" to DrillGlyphs.textformat,           // textformat
        "spot-the-error" to DrillGlyphs.magnifier,            // magnifyingglass
        "sentence-fragment-runon" to DrillGlyphs.scissors,    // scissors
        "active-passive" to DrillGlyphs.arrowsLeftRight,      // arrow.left.arrow.right
        "subject-predicate-copula" to DrillGlyphs.link,       // link — the copula links
        "verb-classes" to DrillGlyphs.branch,                 // arrow.triangle.branch
        "predicate-nominative-case" to DrillGlyphs.equalCircle, // equal.circle — renames the subject
        "grammar-gauntlet" to DrillGlyphs.trophy,             // trophy
    )

    /** iOS falls back to "sparkles". */
    val fallback: ImageVector get() = DrillGlyphs.sparkles
}
