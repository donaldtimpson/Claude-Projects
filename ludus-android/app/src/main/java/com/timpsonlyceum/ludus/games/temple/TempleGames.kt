package com.timpsonlyceum.ludus.games.temple

import com.timpsonlyceum.ludus.core.GameID
import com.timpsonlyceum.ludus.games.GameScreen

// The Temple (Math): this world's games, id → screen. Owned by the Temple port; nothing else edits it.
// Each entry is `GameID.x to { onClose -> MyGameView(onClose) }`; a game left out shows the
// "not ported yet" placeholder (games/GameRegistry.kt).
val templeGames: Map<GameID, GameScreen> = mapOf(
    GameID.ballista to { onClose -> TempleBallistaView(onClose) },
    // TODO: GameID.omnibus to { onClose -> OmnibusView(onClose) },
    // TODO: GameID.timesTableNinja to { onClose -> TimesTableNinjaView(onClose) },
    // TODO: GameID.fountain to { onClose -> TempleFountainView(onClose) },
    // TODO: GameID.libra to { onClose -> TempleLibraView(onClose) },
)
