package com.timpsonlyceum.ludus.games.forum

import com.timpsonlyceum.ludus.core.GameID
import com.timpsonlyceum.ludus.games.GameScreen

// The Forum (History): this world's games, id → screen. Owned by the Forum port; nothing else
// edits it. Each entry is `GameID.x to { onClose -> MyGameView(onClose) }`; a game left out shows
// the "not ported yet" placeholder (games/GameRegistry.kt).
val forumGames: Map<GameID, GameScreen> = mapOf(
    // TODO: GameID.milestone to { onClose -> MilestoneMasonView(onClose) },
    // TODO: GameID.dig to { onClose -> TheDigView(onClose) },
    // TODO: GameID.timeGuard to { onClose -> TimeGuardView(onClose) },
    // TODO: GameID.chariot to { onClose -> ChariotRaceView(onClose) },
    // TODO: GameID.caesarWheel to { onClose -> CaesarWheelView(onClose) },
)
