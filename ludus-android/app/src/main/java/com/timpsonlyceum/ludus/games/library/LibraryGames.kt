package com.timpsonlyceum.ludus.games.library

import com.timpsonlyceum.ludus.core.GameID
import com.timpsonlyceum.ludus.games.GameScreen

// The Library (Language Arts): this world's games, id → screen. Owned by the Library port;
// nothing else edits it. Each entry is `GameID.x to { onClose -> MyGameView(onClose) }`; a game
// left out shows the "not ported yet" placeholder (games/GameRegistry.kt).
val libraryGames: Map<GameID, GameScreen> = mapOf(
    GameID.polyphemus to { onClose -> PolyphemusView(onClose) },
    GameID.scrollCatcher to { onClose -> ScriptoriumView(onClose) },
    GameID.minervaOwl to { onClose -> MinervaOwlView(onClose) },
    GameID.wordBridge to { onClose -> WordBridgeView(onClose) },
    GameID.synonymSnake to { onClose -> SynonymSnakeView(onClose) },
)
