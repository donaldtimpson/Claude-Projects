package com.timpsonlyceum.ludus.nav

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.timpsonlyceum.ludus.core.Heavy
import com.timpsonlyceum.ludus.core.Lu
import com.timpsonlyceum.ludus.core.LuText
import com.timpsonlyceum.ludus.core.LudusBackground
import com.timpsonlyceum.ludus.core.LudusButton
import com.timpsonlyceum.ludus.core.LudusCloseButton
import com.timpsonlyceum.ludus.core.LudusEconomy
import com.timpsonlyceum.ludus.core.LudusProgress
import com.timpsonlyceum.ludus.core.LudusStore
import com.timpsonlyceum.ludus.core.LudusWorld
import com.timpsonlyceum.ludus.core.colorHex
import com.timpsonlyceum.ludus.core.luFont
import com.timpsonlyceum.ludus.core.luGlass
import com.timpsonlyceum.ludus.core.luSerif
import com.timpsonlyceum.ludus.core.ludusWorlds
import com.timpsonlyceum.ludus.core.tap
import com.timpsonlyceum.ludus.games.GameRegistry
import com.timpsonlyceum.ludus.kit.GameEmblem
import com.timpsonlyceum.ludus.kit.LaurelPath
import com.timpsonlyceum.ludus.kit.LaurelPathStyle

// MARK: - PLACEHOLDERS owned by the Home port (Home/map, World page, Onboarding, profile picker,
// Tabularium, Duel). Replace each body with the real port; keep the signatures (LudusNav calls
// them). Until then: plain lists that reach every world and game.

/** Called once at launch (MainActivity), after the player's save is chosen: the Home port's
 *  start-up work (onboarding check, settings reset …). */
fun installHome() {}

@Composable
fun HomeScreen() {
    Box(Modifier.fillMaxSize()) {
        LudusBackground()
        Column(
            Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing).verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            LuText("LUDUS", luSerif(40f, FontWeight.Black), colorHex(Lu.gold))
            LuText("${LudusEconomy.rank.name} · ${LudusStore.denarii} silver · ${LudusEconomy.laurels} laurels",
                luFont(15f, Heavy), colorHex(Lu.inkDim))
            for (w in ludusWorlds) {
                Row(
                    Modifier.fillMaxWidth().luGlass(16.dp).tap(w.place.name) { LudusNav.push(Route.World(w.subject)) }
                        .testTag("world.${w.place.key}").padding(14.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically,
                ) {
                    LuText(w.emoji, com.timpsonlyceum.ludus.core.sysFont(30f))
                    Column(Modifier.weight(1f)) {
                        LuText(w.place.name, luSerif(22f, FontWeight.Black), colorHex(Lu.ink))
                        LuText("${w.subject} · ${w.games.count { GameRegistry.isPorted(it.game!!) }} of ${w.games.size} ported",
                            luFont(13f, Heavy), colorHex(Lu.inkDim))
                    }
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                LudusButton("Album") { LudusNav.push(Route.Album) }
                LudusButton("Records") { LudusNav.push(Route.Tabularium) }
            }
        }
    }
}

@Composable
fun WorldScreen(world: LudusWorld, onBack: () -> Unit) {
    Box(Modifier.fillMaxSize()) {
        LudusBackground()
        Column(
            Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing).verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                LudusCloseButton(onClick = onBack)
                LuText(world.place.name, luSerif(30f, FontWeight.Black), colorHex(Lu.ink))
            }
            for (g in world.games) {
                val id = g.game ?: continue
                Column(
                    Modifier.fillMaxWidth().luGlass(16.dp).tap(g.title) { LudusNav.push(Route.Game(id)) }
                        .testTag("game.${id.rawValue}").padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                        GameEmblem(g.icon, 34f)
                        Column(Modifier.weight(1f)) {
                            LuText(g.title, luSerif(20f, FontWeight.Black), colorHex(Lu.ink))
                            LuText(g.premise, luFont(13f, FontWeight.Bold), colorHex(Lu.inkDim))
                        }
                    }
                    LaurelPath(g.goal, 0, best = LudusProgress.maxLevel(id.rawValue), style = LaurelPathStyle.card, showMarker = false)
                }
            }
            Spacer(Modifier.padding(8.dp))
        }
    }
}

@Composable
fun OnboardingScreen(onDone: () -> Unit) = PlaceholderScreen("First launch", onDone)

/** "Who's playing?" (also shown over everything when `LudusProfiles.showPicker`). */
@Composable
fun PlayersScreen(onClose: () -> Unit) = PlaceholderScreen("Who's playing?", onClose)

@Composable
fun TabulariumScreen(onClose: () -> Unit) = PlaceholderScreen("Tabularium", onClose)

@Composable
fun DuelScreen(onClose: () -> Unit) = PlaceholderScreen("Duel", onClose)

@Composable
internal fun PlaceholderScreen(title: String, onClose: () -> Unit) {
    Box(Modifier.fillMaxSize()) {
        LudusBackground()
        Column(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)) {
            LudusCloseButton(onClick = onClose)
            LuText(title, luSerif(30f, FontWeight.Black), colorHex(Lu.ink))
            LuText("Not ported to Android yet", luFont(17f, Heavy), colorHex(Lu.inkDim))
        }
    }
}
