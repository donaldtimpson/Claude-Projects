package com.timpsonlyceum.ludus.home

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.layout
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.timpsonlyceum.ludus.core.LuText
import com.timpsonlyceum.ludus.core.colorHex
import com.timpsonlyceum.ludus.core.easeOut
import com.timpsonlyceum.ludus.core.luCinzel
import com.timpsonlyceum.ludus.core.luGaramond
import com.timpsonlyceum.ludus.core.opacity
import com.timpsonlyceum.ludus.core.shadow
import com.timpsonlyceum.ludus.core.tracking
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

// MARK: - Side panel — sideways tablets ("Atlas and Ledger") (HomeView.swift `sidePanel`)
//
// The map is a left column; this lacquer slab (SidePanel: the bar's lacquer and gilt moulding
// turned down its map-facing edge) carries the chrome: the plaque at the top, the arrival card in
// the middle — it slides in from the panel's outer edge, then unrolls — and the ledger (rank →
// Tabularium, coins → Album) at the bottom. Nothing covers the map, so the camera frames the
// whole column and an open card stays while its landmark is selected.

@Composable
internal fun SidePanel(model: HomeModel, lay: HomeLayout, rankIndex: Int, modifier: Modifier) {
    val pw = lay.panelW
    val slotH = Chrome.cardH + Chrome.cardRod + DestinationCardMetrics.rodH   // the card fully unrolled
    Box(modifier
        .size((pw + Chrome.panelShadow).dp, lay.stage.height.dp)
        .clipToBounds()) {
        Spacer(Modifier
            .wrapContentSize(Alignment.TopStart, unbounded = true)
            .size((Chrome.panel.width + Chrome.panelShadow).dp, Chrome.panel.height.dp)
            .drawBehind { drawChrome("SidePanel", Rect(Offset.Zero, size)) })
        Column(Modifier
            .padding(start = Chrome.panelShadow.dp)
            .size(pw.dp, lay.stage.height.dp),
            horizontalAlignment = Alignment.CenterHorizontally) {
            Plaque(Modifier.padding(top = (lay.insets.top + 18).dp))
            Spacer(Modifier.weight(1f).heightIn(min = 12.dp))
            Box(Modifier
                .width((pw - 22).dp)
                .drawBehind { drawCartouche() }
                .padding(vertical = 30.dp)
                .height(slotH.dp),
                contentAlignment = Alignment.TopCenter) {
                val promptA by animateFloatAsState(if (model.cardLM == null) 1f else 0f, easeOut(0.25), label = "prompt")
                PanelPrompt(model, Modifier.height(slotH.dp).graphicsLayer { alpha = promptA })
                model.cardLM?.let { lm ->
                    DestinationCardView(model, lm, min(Chrome.cardW, pw - 64), Modifier.graphicsLayer {
                        alpha = 1f - model.cardRise.value
                        translationX = model.cardRise.value * pw * 0.6f * density
                    })
                }
            }
            Spacer(Modifier.weight(1f).heightIn(min = 12.dp))
            InkedRule(pw - 96, 14f, 0.8f, colorHex(0xc99a3a).opacity(0.75f), 5f, colorHex(0xe6c15f))
            // The ledger, sized for the panel's room: who's playing, the rank, the coins.
            PlayerChip(compact = false, modifier = Modifier.padding(top = 16.dp))
            Box(Modifier.padding(top = 6.dp).height((Chrome.rank.height * 1.35f).dp), contentAlignment = Alignment.Center) {
                RankButton(model, rankIndex, Modifier
                    .wrapContentSize(unbounded = true)
                    .graphicsLayer { scaleX = 1.35f; scaleY = 1.35f })
            }
            Box(Modifier
                .layout { m, c ->
                    // .frame(height: 66).padding(.top, -14): 52 pt of room, the row centred in its 66
                    val p = m.measure(c.copy(minHeight = 0, maxHeight = (66 * density).roundToInt()))
                    layout(p.width, ((66 - 14) * density).roundToInt()) { p.place(0, (-14 * density).roundToInt()) }
                }
                .padding(bottom = 0.dp)
                .height(66.dp), contentAlignment = Alignment.Center) {
                Row(Modifier.wrapContentSize(unbounded = true).graphicsLayer { scaleX = 1.5f; scaleY = 1.5f },
                    verticalAlignment = Alignment.CenterVertically) {
                    SilverButton(model, padTrailing = true, hintBeside = true)
                    Spacer(Modifier.size(5.dp).drawBehind {
                        rotate(45f) { drawRect(colorHex(0xc99a3a).opacity(0.7f)) }
                    })
                    GoldButton(model, padLeading = true)
                }
            }
            Spacer(Modifier.height((max(lay.insets.bottom, 12f) + 4).dp))
        }
    }
}

/** The panel's middle while no card is up: where to go next, or where the traveler is headed. */
@Composable
private fun PanelPrompt(model: HomeModel, modifier: Modifier) {
    val headed = if (model.isTraveling) model.selected else null
    val sh: (androidx.compose.ui.text.TextStyle) -> androidx.compose.ui.text.TextStyle = {
        it.shadow(Color(40 / 255f, 6 / 255f, 4 / 255f).opacity(0.6f), 0f, 0f, 1f, 1f)
    }
    Column(modifier, verticalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally) {
        LuText(if (headed == null) "CHOOSE A PLACE" else "ON THE ROAD TO", luCinzel(12f, bold = true).tracking(2.2f), colorHex(0xe6c15f))
        if (headed != null) {
            LuText(headed.name.uppercase(), sh(luCinzel(26f).tracking(0.8f)), Prov.coinInk, maxLines = 1)
        } else {
            LuText("Tap a seal on the map\nto travel there", sh(luGaramond(20f)), Prov.coinInk, align = TextAlign.Center)
        }
    }
}

/** The recessed field the card docks in: a darker sunk panel with a double engraved gilt line (the
 *  plaque's moulding + fillet, in hairline) and a lozenge riveted top and bottom. */
private fun DrawScope.drawCartouche() {
    val k = density
    val gilt = colorHex(0xc99a3a)
    // the engraving's lower lip (.shadow(color: .black.opacity(0.25), radius: 0, y: 1))
    drawRoundRect(Color.Black.opacity(0.25f), Offset(0f, k), size, CornerRadius(10 * k), style = Stroke(1.2f * k))
    drawRoundRect(colorHex(0x3c0806).opacity(0.22f), cornerRadius = CornerRadius(10 * k))
    val w1 = 1.2f * k
    drawRoundRect(gilt.opacity(0.85f), Offset(w1 / 2, w1 / 2), Size(size.width - w1, size.height - w1), CornerRadius(10 * k - w1 / 2), style = Stroke(w1))
    val w2 = 0.6f * k
    val p = 4 * k
    drawRoundRect(gilt.opacity(0.45f), Offset(p + w2 / 2, p + w2 / 2), Size(size.width - 2 * p - w2, size.height - 2 * p - w2),
        CornerRadius(7 * k - w2 / 2), style = Stroke(w2))
    for (cy in listOf(-4 * k + 3.5f * k, size.height + 4 * k - 3.5f * k)) {
        val c = Offset(size.width / 2, cy)
        val s = 7 * k
        rotate(45f, Offset(c.x, c.y + k)) { drawRect(Color.Black.opacity(0.35f), Offset(c.x - s / 2, c.y + k - s / 2), Size(s, s)) }
        rotate(45f, c) { drawRect(colorHex(0xe6c15f), Offset(c.x - s / 2, c.y - s / 2), Size(s, s)) }
    }
}

@Suppress("unused") private fun unusedFill(m: Modifier) = m.fillMaxWidth()
