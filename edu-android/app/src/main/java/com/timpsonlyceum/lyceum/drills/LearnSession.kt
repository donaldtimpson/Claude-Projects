package com.timpsonlyceum.lyceum.drills

import kotlin.random.Random

/**
 * A never-ending Learn session — iOS `LearnSession`, ported rule for rule.
 *
 * Graduated introduction plus expanding rehearsal (Anki-style learning steps and
 * a new-item cap): a freshly introduced item recurs soon, then at widening gaps
 * as it sticks; anything already known to some degree comes back as a review,
 * spaced by how well it's known; a miss drops an item back to the short
 * interval. Scheduling is by "cards from now". The session never ends — once
 * everything is mastered it keeps cycling at long intervals. Persistent mastery
 * lives in [DrillStore].
 *
 * LEARNING vs REVIEW is load-bearing: only cards being met for the first time
 * this session count against [maxLearning]. Restoring every partially-known item
 * as "learning" filled the cap on the first card of a resumed session, so new
 * material never arrived on a large pool.
 */
class LearnSession(
    private val userId: String,
    private val slug: String,
    val items: List<String>,
) {
    // Reappearance gaps for successive correct reps while an item is introduced;
    // after the last it graduates onto the review schedule.
    private val steps = intArrayOf(3, 4, 6, 10)
    private val newEvery = 5
    private val maxLearning = minOf(8, maxOf(4, items.size / 75))

    private class Card(val id: String, var due: Int, var step: Int, var intro: Boolean)

    private val scheduled = mutableListOf<Card>()
    private val newQueue = ArrayDeque<String>()
    private var t = 0
    private var lastIntroT = 0
    private var currentId: String? = null

    var answered = 0
        private set
    var correctCount = 0
        private set

    init {
        for (id in items.shuffled()) {
            val box = DrillStore.box(userId, slug, id)
            if (box == 0) {
                newQueue.addLast(id)
            } else {
                scheduled += Card(id, Random.nextInt(1, reviewGap(box) + 1), steps.size, intro = false)
            }
        }
    }

    private fun reviewGap(box: Int): Int = when (box) {
        0, 1 -> 6
        2 -> 10
        3 -> 15
        4 -> 22
        else -> 30
    }

    val masteredCount: Int get() = DrillStore.masteredCount(userId, slug, items)
    val progress: Double get() = DrillStore.progress(userId, slug, items)
    private val learningCount: Int get() = scheduled.count { it.intro }

    /** The next item to show (null only for an empty pool). */
    fun next(): String? {
        if (items.isEmpty()) return null
        t += 1
        val due = dueIndex()
        val roomForNew = newQueue.isNotEmpty() && learningCount < maxLearning
        if (roomForNew && (due == null || t - lastIntroT >= newEvery)) {
            val id = newQueue.removeFirst()
            scheduled += Card(id, t, 0, intro = true)
            lastIntroT = t
            currentId = id
        } else if (due != null) {
            currentId = scheduled[due].id
        } else {
            soonestIndex()?.let { currentId = scheduled[it].id }
        }
        return currentId
    }

    fun grade(correct: Boolean) {
        answered += 1
        if (correct) correctCount += 1
        val id = currentId ?: return
        val c = scheduled.firstOrNull { it.id == id } ?: return
        val box = DrillStore.grade(userId, slug, id, correct)
        if (!correct) {
            c.step = 0
            c.due = t + steps[0]
        } else if (c.step < steps.size) {
            c.due = t + steps[c.step]
            c.step += 1
            if (c.step >= steps.size) c.intro = false
        } else {
            c.due = t + reviewGap(box) + Random.nextInt(0, 5)
        }
    }

    private fun dueIndex(): Int? {
        var best: Int? = null
        scheduled.forEachIndexed { i, c ->
            if (c.due <= t && (best == null || c.due < scheduled[best!!].due)) best = i
        }
        return best
    }

    private fun soonestIndex(): Int? {
        if (scheduled.isEmpty()) return null
        var best = 0
        scheduled.forEachIndexed { i, c -> if (c.due < scheduled[best].due) best = i }
        return best
    }
}
