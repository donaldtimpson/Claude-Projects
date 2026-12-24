package com.timpsonlyceum.ludus.core

import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight


/**
 * Where iOS breaks a line, computed with iOS's own glyph widths.
 *
 * luFont / luSerif are SF Rounded / New York on iOS and Nunito / Source Serif 4 here: the same words
 * take a few per cent more or less room (SF's tracking grows at small sizes, Nunito is wider at large
 * ones), so text that wraps in a tight box broke at different words. `assets/ios_advances.txt` holds
 * every character's advance in the iOS fonts, per weight and size (CoreText, tracking included;
 * generated on a Mac from the system fonts — the iOS ones). [lines] fills each line greedily with
 * those widths, as CoreText does, then applies iOS's "no lone last word" push-out; LuText draws the
 * lines it returns (in the Android font, set a hair smaller if a line would overrun the box).
 */
object IosLines {
    /** A line fits when it is no wider than the box — no slack. The tables hold every size the app
     *  sets, at 5 decimals, with New York's kerning by optical size, so the model lands within ~0.001 pt
     *  of CoreText: iOS wraps Eureka's "tells it): is the king's crown" (300.0009 pt in a 300-pt box),
     *  which the old tables (3 decimals, 21 pt interpolated) and a 0.01-pt slack kept on one line. */
    private const val FIT = 0f

    private class Table(val chars: Map<Char, Int>, val sizes: FloatArray, val rows: Map<String, Array<FloatArray>>)

    private val table: Table? by lazy {
        try {
            val lines = Ludus.context.assets.open("ios_advances.txt").bufferedReader().readLines()
            val chars = lines[0].substringAfter(' ').split(',').mapIndexed { i, c -> c.trim().toInt().toChar() to i }.toMap()
            val sizes = lines[1].substringAfter(' ').split(',').map { it.trim().toFloat() }.toFloatArray()
            val rows = HashMap<String, Array<FloatArray>>()
            for (l in lines.drop(2)) {
                if (l.isBlank()) continue
                val p = l.split(' ', limit = 4)
                val key = "${p[0]} ${p[1]}"
                val arr = rows.getOrPut(key) { Array(sizes.size) { FloatArray(0) } }
                val si = sizes.indexOfFirst { it == p[2].toFloat() }
                if (si >= 0) arr[si] = p[3].split(',').map { it.toFloat() }.toFloatArray()
            }
            Table(chars, sizes, rows)
        } catch (e: Exception) {
            LudusDebug.log("[IosLines] no table: $e"); null
        }
    }

    /** Pair kerning (em), the nonzero pairs only: `assets/ios_kerning.txt`. A line is "family weight
     *  pairs" (the font kerns the same at every size: SF Rounded) or "family weight size pairs" (New
     *  York's optical sizes kern a little differently by size: a few sizes, interpolated between). */
    private class Kern(val size: Float, val pairs: HashMap<Long, Float>)
    private val kerning: Map<String, List<Kern>> by lazy {
        val m = HashMap<String, ArrayList<Kern>>()
        try {
            Ludus.context.assets.open("ios_kerning.txt").bufferedReader().forEachLine { l ->
                val p = l.split(' ', limit = 4)
                if (p.size < 3) return@forEachLine
                val sized = p.size == 4 && ':' !in p[2]
                val pairs = if (sized) p[3] else p.drop(2).joinToString(" ")
                val d = HashMap<Long, Float>()
                for (it in pairs.split(',')) {
                    val q = it.split(':')
                    if (q.size == 3) d[(q[0].toLong() shl 32) or q[1].toLong()] = q[2].toFloat()
                }
                m.getOrPut("${p[0]} ${p[1]}") { ArrayList() }.add(Kern(if (sized) p[2].toFloat() else 0f, d))
            }
        } catch (e: Exception) { LudusDebug.log("[IosLines] no kerning: $e") }
        m.values.forEach { it.sortBy { k -> k.size } }
        m
    }

    /** The pair's kerning (em) at [pt] in [ks], interpolated between the sizes listed. */
    private fun kernAt(ks: List<Kern>?, key: Long, pt: Float): Float {
        if (ks.isNullOrEmpty()) return 0f
        if (ks.size == 1 || pt <= ks[0].size) return ks[0].pairs[key] ?: 0f
        for (i in 1 until ks.size) if (pt <= ks[i].size) {
            val u = ks[i - 1].pairs[key] ?: 0f
            val v = ks[i].pairs[key] ?: 0f
            return u + (v - u) * (pt - ks[i - 1].size) / (ks[i].size - ks[i - 1].size)
        }
        return ks.last().pairs[key] ?: 0f
    }

    /** A width function (in points) for [st]'s iOS font, or null when this style isn't one of the two. */
    fun widthFn(st: TextStyle, k: Float = 1f): ((String) -> Float?)? {
        val t = table ?: return null
        val fam = st.fontFamily
        val rounded = fam === NunitoFamily
        if (!rounded && fam !== SerifFamily) return null
        if (st.fontSize.type != androidx.compose.ui.unit.TextUnitType.Sp) return null
        val wt = (st.fontWeight ?: FontWeight.Normal).weight.coerceIn(400, 900)
        val pt = st.fontSize.value * k / (if (rounded) ROUNDED_SCALE else if (wt >= 900) 1f else SERIF_SCALE)
        val track = if (st.letterSpacing.type == androidx.compose.ui.unit.TextUnitType.Sp) st.letterSpacing.value * k else 0f
        val name = if (rounded) "rounded" else "serif"
        val lo = (wt / 100) * 100
        val hi = minOf(900, lo + 100)
        val fw = (wt - lo) / 100f
        val a = t.rows["$name $lo"] ?: return null
        val b = t.rows["$name $hi"] ?: a
        // size interpolation
        val s = t.sizes
        val j = s.indexOfFirst { it >= pt }
        val s0: Int; val s1: Int; val sfx: Float
        when {
            j == 0 -> { s0 = 0; s1 = 0; sfx = 0f }
            j < 0 -> { s0 = s.size - 1; s1 = s.size - 1; sfx = 0f }
            else -> { s0 = j - 1; s1 = j; sfx = (pt - s[j - 1]) / (s[j] - s[j - 1]) }
        }
        fun adv(i: Int): Float {
            fun at(r: Array<FloatArray>): Float = r[s0][i] + (r[s1][i] - r[s0][i]) * sfx
            return at(a) + (at(b) - at(a)) * fw
        }
        val ka = kerning["$name $lo"]
        val kb = kerning["$name $hi"] ?: ka
        fun kern(x: Char, y: Char): Float {
            val key = (x.code.toLong() shl 32) or y.code.toLong()
            val p = kernAt(ka, key, pt)
            val q = kernAt(kb, key, pt)
            return p + (q - p) * fw
        }
        return { str ->
            var w = 0f
            var ok = true
            var prev: Char? = null
            for (c0 in str) {
                val c = if (c0 == ' ') ' ' else c0
                if (c != '​' && c != '\n') {
                    prev?.let { if (it != ' ' && c != ' ') w += kern(it, c) * pt }
                    prev = c
                }
            }
            for (c in str) {
                when (c) {
                    '​', '\n' -> {}
                    else -> {
                        val ch = if (c == ' ') ' ' else c
                        val i = t.chars[ch]
                        if (i == null) { ok = false; break }
                        w += adv(i) * pt + track
                    }
                }
            }
            if (ok) w else null
        }
    }

    /**
     * iOS's lines for [text] in a box [w] points wide (greedy, breaking after spaces and after a
     * hyphen's U+200B; never before a no-break space), then the push-out of a lone last word.
     * Null when a word alone overruns the box or a character has no iOS width (emoji…): the caller
     * then lets Android break it.
     */
    fun lines(text: String, w: Float, width: (String) -> Float?): List<String>? {
        val out = ArrayList<String>()
        val paraOf = ArrayList<Int>()
        for ((pi, para) in text.split('\n').withIndex()) {
            val toks = tokens(para)
            var line = StringBuilder()
            var lineToks = 0
            for (tok in toks) {
                val cand = line.toString() + tok
                val cw = width(trimEnd(cand)) ?: return null
                if (cw <= w + FIT || lineToks == 0) {
                    if (lineToks == 0 && cw > w + FIT) return null
                    line = StringBuilder(cand); lineToks++
                } else {
                    // A spaced dash stays with the word before it ("alone —" / "then") — unless that
                    // word fits here and the dash doesn't: then CoreText starts the next line with the
                    // dash ("A mirror! Reflect it" / "— which fits?") rather than carry the word down.
                    val nb = tok.indexOf(' ')
                    if (nb > 0 && nb + 1 < tok.length && (tok[nb + 1] == '—' || tok[nb + 1] == '–')) {
                        val head = tok.substring(0, nb)
                        val hw = width(trimEnd(line.toString() + head)) ?: return null
                        if (hw <= w + FIT) {
                            out.add(line.toString() + head); paraOf.add(pi)
                            line = StringBuilder(tok.substring(nb + 1)); lineToks = 1
                            continue
                        }
                    }
                    out.add(line.toString()); paraOf.add(pi)
                    if ((width(trimEnd(tok)) ?: return null) > w + FIT) return null
                    line = StringBuilder(tok); lineToks = 1
                }
            }
            out.add(line.toString()); paraOf.add(pi)
        }
        // The push-out (TextKit): a lone last word takes the previous line's last word with it, when
        // the new last line stays within 1.755 × the line it left (iOS kept "You won Minerva's / Owl!"
        // at 1.767 and pushed "You won / Arena Seating!" at 1.743, "You won / Rana's Editor!" at 1.68) and still fits.
        // Only a two-line paragraph: iOS left "Melt the ice into / water — then let it / sit!" (three
        // lines, a lone last word) as it is, where it pushes "You won / Arena Seating!".
        val n = out.size
        if (n == 2 && !text.endsWith("\n")) {
            val last = trimEnd(out[n - 1]).trim()
            val prevToks = tokens(out[n - 2])
            if (last.isNotEmpty() && loneWord.matches(last) && prevToks.size >= 2 && paraOf[n - 1] == paraOf[n - 2]) {
                val moved = prevToks.last()
                val newPrev = prevToks.dropLast(1).joinToString("")
                val newLast = moved + out[n - 1]
                val lw = width(trimEnd(newLast))
                val pw = width(trimEnd(newPrev))
                if (lw != null && pw != null && lw <= w + FIT && lw <= 1.755f * pw) {
                    out[n - 2] = newPrev; out[n - 1] = newLast
                }
            }
        }
        return out.map { trimEnd(it) }
    }

    /** Text with each of iOS's lines on its own line (soft breaks become "\n"). */
    fun join(lines: List<String>): String = lines.joinToString("\n")

    private fun trimEnd(s: String): String = s.trimEnd(' ', '​')

    /** Break opportunities: after a run of spaces, and after U+200B (iosBreaks' after-hyphen break). */
    private fun tokens(s: String): List<String> {
        val out = ArrayList<String>()
        val b = StringBuilder()
        var i = 0
        while (i < s.length) {
            val c = s[i]
            b.append(c)
            val next = if (i + 1 < s.length) s[i + 1] else null
            if ((c == ' ' && next != ' ') || c == '​') { out.add(b.toString()); b.clear() }
            i++
        }
        if (b.isNotEmpty()) out.add(b.toString())
        return out
    }

    private val loneWord = Regex("^[\\p{L}\\p{M}][\\p{L}\\p{M}'’]*[\\p{Pe}\\p{Pf}\\p{Po}]*$")
}
