package com.timpsonlyceum.ludus.games.colosseum

import com.timpsonlyceum.ludus.core.GameID
import com.timpsonlyceum.ludus.games.GameScreen

// The Colosseum (Logic & Puzzles): this world's games, id → screen. Owned by the Colosseum port;
// nothing else edits it. Each entry is `GameID.x to { onClose -> MyGameView(onClose) }`; a game
// left out shows the "not ported yet" placeholder (games/GameRegistry.kt).
val colosseumGames: Map<GameID, GameScreen> = mapOf(
    // TODO: GameID.whereLeo to { onClose -> WhereLeoView(onClose) },
    // TODO: GameID.mosaicMender to { onClose -> MosaicMenderView(onClose) },
    // TODO: GameID.chariotCode to { onClose -> ChariotCodeView(onClose) },
    // TODO: GameID.portaCustos to { onClose -> PortaCustosView(onClose) },
    // TODO: GameID.torches to { onClose -> ArenaSeatingView(onClose) },   // was Torches (id kept for laurels)
)
