package com.timpsonlyceum.ludus.games.vesuvius

import com.timpsonlyceum.ludus.core.GameID
import com.timpsonlyceum.ludus.games.GameScreen

// Mount Vesuvius (Science): this world's games, id → screen. Owned by the Vesuvius port; nothing
// else edits it. Each entry is `GameID.x to { onClose -> MyGameView(onClose) }`; a game left out
// shows the "not ported yet" placeholder (games/GameRegistry.kt).
val vesuviusGames: Map<GameID, GameScreen> = mapOf(
    // TODO: GameID.forge to { onClose -> ForgeView(onClose) },
    // TODO: GameID.dressMarcus to { onClose -> EurekaBathView(onClose) },   // id kept from the game it replaced
    // TODO: GameID.seesaw to { onClose -> SeesawView(onClose) },
    // TODO: GameID.zookeeper to { onClose -> ZookeeperView(onClose) },
    // TODO: GameID.critterSort to { onClose -> CritterSwipeView(onClose) },
)
