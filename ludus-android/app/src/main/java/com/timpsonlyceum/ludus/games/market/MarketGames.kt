package com.timpsonlyceum.ludus.games.market

import com.timpsonlyceum.ludus.core.GameID
import com.timpsonlyceum.ludus.games.GameScreen

// The Market (Money & Life Skills): this world's games, id → screen. Owned by the Market port;
// nothing else edits it. Each entry is `GameID.x to { onClose -> MyGameView(onClose) }`; a game
// left out shows the "not ported yet" placeholder (games/GameRegistry.kt).
val marketGames: Map<GameID, GameScreen> = mapOf(
    // TODO: GameID.porcus to { onClose -> PorcusView(onClose) },
    // TODO: GameID.figStall to { onClose -> FigStallView(onClose) },
    // TODO: GameID.clockTower to { onClose -> ClockTowerView(onClose) },
    // TODO: GameID.bakery to { onClose -> BakeryView(onClose) },
    // TODO: GameID.donkeyDeal to { onClose -> DonkeyDealView(onClose) },
)
