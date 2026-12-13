package com.timpsonlyceum.ludus.games

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.timpsonlyceum.ludus.core.GameID
import com.timpsonlyceum.ludus.core.Heavy
import com.timpsonlyceum.ludus.core.Lu
import com.timpsonlyceum.ludus.core.LuText
import com.timpsonlyceum.ludus.core.LudusBackground
import com.timpsonlyceum.ludus.core.LudusButton
import com.timpsonlyceum.ludus.core.colorHex
import com.timpsonlyceum.ludus.core.luFont
import com.timpsonlyceum.ludus.core.luSerif
import com.timpsonlyceum.ludus.games.colosseum.colosseumGames
import com.timpsonlyceum.ludus.games.forum.forumGames
import com.timpsonlyceum.ludus.games.library.libraryGames
import com.timpsonlyceum.ludus.games.lighthouse.lighthouseGames
import com.timpsonlyceum.ludus.games.market.marketGames
import com.timpsonlyceum.ludus.games.temple.templeGames
import com.timpsonlyceum.ludus.games.theatre.theatreGames
import com.timpsonlyceum.ludus.games.vesuvius.vesuviusGames
import com.timpsonlyceum.ludus.kit.GameEmblem
import com.timpsonlyceum.ludus.kit.LudusStage

// MARK: - Game routing (Worlds.swift `ludusGame(_:onClose:)`)
//
// One map per world, each in its own file (games/<world>/<World>Games.kt), so a world's port only
// touches its own file. A game opens full screen; `onClose` returns to where it was opened from.

/** A game's full-screen view: `@Composable (onClose) -> Unit`. */
typealias GameScreen = @Composable (onClose: () -> Unit) -> Unit

object GameRegistry {
    val all: Map<GameID, GameScreen> by lazy {
        templeGames + lighthouseGames + libraryGames + colosseumGames + vesuviusGames + forumGames + marketGames + theatreGames
    }

    fun isPorted(id: GameID): Boolean = id in all
}

/** `ludusGame(id, onClose:)`: the game's screen, or a placeholder until its world is ported. */
@Composable
fun LudusGame(id: GameID, onClose: () -> Unit) {
    val screen = GameRegistry.all[id]
    if (screen != null) screen(onClose) else NotPortedYet(id, onClose)
}

@Composable
private fun NotPortedYet(id: GameID, onClose: () -> Unit) {
    LudusStage {
        LudusBackground()
        Column(Modifier.fillMaxSize().padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterVertically)) {
            val spec = id.spec
            GameEmblem(spec?.icon ?: "🎲", 64f)
            LuText(spec?.title ?: id.rawValue, luSerif(30f), colorHex(Lu.ink), align = TextAlign.Center)
            LuText("Not ported to Android yet", luFont(17f, Heavy), colorHex(Lu.inkDim))
            LudusButton("Back", onClick = onClose)
        }
    }
}
