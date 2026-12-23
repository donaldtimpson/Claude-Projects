package com.timpsonlyceum.lyceum.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import com.timpsonlyceum.lyceum.ui.components.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.timpsonlyceum.lyceum.model.QuizAce
import com.timpsonlyceum.lyceum.ui.theme.Theme
import com.timpsonlyceum.lyceum.ui.theme.serif
import com.timpsonlyceum.lyceum.ui.theme.ui

/** One question, however it reached the screen: a lecture quiz, a course test, a review card. */
data class QuizItem(
    val id: String,
    val prompt: String,
    val options: List<String>,
    val correctIndex: Int,
    val explanation: String,
)

/**
 * The question-at-a-time runner shared by the lecture quiz and the course test —
 * iOS `QuizView`: one [MCQCard] per question ("Question 3 of 10" over a gilt
 * progress bar), tap an option to answer, tap anywhere to go on.
 *
 * [onAnswered] fires once per question with the chosen index as the student moves
 * past it, so a caller that records progress need not track it separately.
 *
 * The daily review reuses it with iOS `ReviewView`'s wording: [header] draws above
 * each card (the card's source), [progressLabel] replaces "Question 3 of 10" (with
 * "3 of 10"), and [startIndex] resumes a run whose state the caller keeps. The
 * defaults are the lecture quiz's and course test's behaviour.
 */
@Composable
fun QuizRunner(
    items: List<QuizItem>,
    modifier: Modifier = Modifier,
    startIndex: Int = 0,
    progressLabel: (index: Int, total: Int) -> String = { i, n -> "Question ${i + 1} of $n" },
    header: (@Composable (index: Int) -> Unit)? = null,
    onAnswered: (index: Int, chosen: Int, correct: Boolean) -> Unit = { _, _, _ -> },
    onFinished: (score: Int, answers: List<Int?>) -> Unit,
) {
    var index by remember(items) { mutableIntStateOf(startIndex.coerceIn(0, (items.size - 1).coerceAtLeast(0))) }
    val answers = remember(items) { mutableStateListOf<Int?>().apply { repeat(items.size) { add(null) } } }

    if (items.isEmpty()) {
        Text("No questions for this lecture yet.", style = serif(16).copy(color = Theme.inkSoft))
        return
    }

    val item = items[index]
    key(item.id, index) {
        Column(modifier, verticalArrangement = Arrangement.spacedBy(10.dp)) {
            header?.invoke(index)
            MCQCard(
                prompt = item.prompt,
                options = item.options,
                correctIndex = item.correctIndex,
                explanation = item.explanation,
                progress = progressLabel(index, items.size),
                progressFraction = index.toFloat() / items.size.coerceAtLeast(1),
            ) { chosen, correct ->
                answers[index] = chosen
                onAnswered(index, chosen, correct)
                if (index + 1 < items.size) {
                    index++
                } else {
                    val score = items.indices.count { answers[it] == items[it].correctIndex }
                    onFinished(score, answers.toList())
                }
            }
        }
    }
}

/** The score card shown when a run ends (daily review and older callers). */
@Composable
fun ScoreCard(
    score: Int,
    total: Int,
    signedIn: Boolean,
    savedMessage: String,
    signedOutMessage: String,
    onRetake: () -> Unit,
    onSignIn: () -> Unit,
) {
    LyceumCard {
        Column(
            Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            val pct = if (total > 0) score * 100.0 / total else 0.0
            Text("$score / $total", style = ui(40, FontWeight.Bold).copy(color = Theme.ink, fontFeatureSettings = "tnum"))
            Text("${Math.round(pct)}%", style = ui(17, FontWeight.SemiBold).copy(color = Theme.grade(pct)))
            Text(
                if (signedIn) savedMessage else signedOutMessage,
                style = serif(16).copy(color = Theme.inkSoft, textAlign = TextAlign.Center),
            )
            if (!signedIn) {
                SignInLink(onSignIn = onSignIn)
            }
            SecondaryButton("Try again", onClick = onRetake)
        }
    }
}

/**
 * iOS `SignInPrompt`: a quiet line saying what an account keeps, over a link-style
 * "Sign in to save it" (not a filled button — the result card's own action is
 * the retake).
 */
@Composable
fun SignInLink(
    message: String? = null,
    actionTitle: String = "Sign in to save it",
    onSignIn: () -> Unit,
) {
    Column(
        Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        message?.let {
            Text(it, style = ui(14).copy(color = Theme.inkSoft, textAlign = TextAlign.Center))
        }
        Text(
            actionTitle,
            style = ui(15, FontWeight.SemiBold).copy(color = Theme.link),
            modifier = Modifier.lyceumPress(8.dp, onClick = onSignIn).padding(horizontal = 8.dp, vertical = 4.dp),
        )
    }
}

/**
 * Mirrors the web Hall of Aces: pseudonymous handles of everyone who scored 100%
 * on this lecture's quiz. "You" is always shown (even past the cap) and highlighted.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun QuizAces(aces: List<QuizAce>, myUserId: String?, modifier: Modifier = Modifier) {
    val cap = 24
    val shown = remember(aces, myUserId) {
        var s = aces.take(cap)
        val mine = myUserId?.let { id -> aces.firstOrNull { it.userId == id } }
        if (mine != null && s.none { it.userId == myUserId }) s = listOf(mine) + s.take(cap - 1)
        s
    }
    val more = aces.size - shown.size

    LyceumCard(modifier) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(
                "✦ HALL OF ACES",
                style = ui(12, FontWeight.SemiBold).copy(color = Theme.inkSoft, letterSpacing = 0.8.sp),
            )
            Spacer(Modifier.weight(1f).widthIn(min = 8.dp))
            if (aces.isNotEmpty()) {
                Text(
                    "${aces.size} perfect ${if (aces.size == 1) "score" else "scores"}",
                    style = ui(13).copy(color = Theme.inkSoft),
                )
            }
        }
        Spacer(Modifier.height(10.dp))
        if (aces.isEmpty()) {
            Text("No one has aced this lecture yet — be the first.", style = serif(15).copy(color = Theme.inkSoft))
        } else {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                shown.forEach { ace ->
                    val isMe = ace.userId == myUserId
                    val shape = RoundedCornerShape(6.dp)
                    Text(
                        if (isMe) "${ace.handle} (you)" else ace.handle,
                        style = ui(13).copy(color = if (isMe) Theme.gold300 else Theme.inkSoft),
                        modifier = Modifier
                            .clip(shape)
                            .background(if (isMe) Theme.parchmentDeep else Color.Transparent)
                            .border(1.dp, if (isMe) Theme.gold500 else Theme.line, shape)
                            .padding(horizontal = 8.dp, vertical = 4.dp),
                    )
                }
                if (more > 0) {
                    Text(
                        "+$more more",
                        style = ui(13).copy(color = Theme.inkSoft),
                        modifier = Modifier.padding(vertical = 4.dp),
                    )
                }
            }
        }
    }
}
