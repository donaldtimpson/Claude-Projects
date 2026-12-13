package com.timpsonlyceum.ludus.games.theatre

import com.timpsonlyceum.ludus.core.GameID
import com.timpsonlyceum.ludus.games.GameScreen

// The Theatre (Music): this world's games, id → screen. Owned by the Theatre port; nothing else
// edits it. Each entry is `GameID.x to { onClose -> MyGameView(onClose) }`; a game left out shows
// the "not ported yet" placeholder (games/GameRegistry.kt).
val theatreGames: Map<GameID, GameScreen> = mapOf(
    // TODO: GameID.echoCave to { onClose -> EchoCaveView(onClose) },
    // TODO: GameID.galleyDrum to { onClose -> GalleyDrumView(onClose) },
    // TODO: GameID.maestroMouse to { onClose -> MaestroMouseView(onClose) },
    // TODO: GameID.pianoMouse to { onClose -> PianoMouseView(onClose) },
    // TODO: GameID.comedyTragedy to { onClose -> ComedyTragedyView(onClose) },
)
