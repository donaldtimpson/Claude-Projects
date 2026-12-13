package com.timpsonlyceum.ludus.games.lighthouse

import com.timpsonlyceum.ludus.core.GameID
import com.timpsonlyceum.ludus.games.GameScreen

// The Lighthouse (Geography): this world's games, id → screen. Owned by the Lighthouse port;
// nothing else edits it. Each entry is `GameID.x to { onClose -> MyGameView(onClose) }`; a game
// left out shows the "not ported yet" placeholder (games/GameRegistry.kt).
val lighthouseGames: Map<GameID, GameScreen> = mapOf(
    // TODO: GameID.pigeonPost to { onClose -> PigeonPostView(onClose) },
    // TODO: GameID.agrippaMap to { onClose -> AgrippaMapView(onClose) },
    // TODO: GameID.pharosBeam to { onClose -> PharosBeamView(onClose) },
    // TODO: GameID.zooFerry to { onClose -> MenagerieView(onClose) },
    // TODO: GameID.flagFrenzy to { onClose -> FlagFrenzyView(onClose) },
)
