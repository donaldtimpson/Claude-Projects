package com.timpsonlyceum.ludus.nav

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.testTagsAsResourceId
import androidx.compose.ui.ExperimentalComposeUiApi
import com.timpsonlyceum.ludus.core.GameID
import com.timpsonlyceum.ludus.core.LudusDebug
import com.timpsonlyceum.ludus.core.LudusEconomy
import com.timpsonlyceum.ludus.core.LudusProfiles
import com.timpsonlyceum.ludus.core.LudusStore
import com.timpsonlyceum.ludus.core.LudusWorld
import com.timpsonlyceum.ludus.core.easeInOut
import com.timpsonlyceum.ludus.core.ludusWorlds
import com.timpsonlyceum.ludus.games.LudusGame
import com.timpsonlyceum.ludus.kit.LudusStage
import com.timpsonlyceum.ludus.kit.ShellToastView

// MARK: - Navigation: one activity, a stack of routes
//
// iOS presents each screen as a full-screen cover / NavigationStack push; here a route stack:
//   LudusNav.push(Route.World(world)) / LudusNav.pop() / LudusNav.reset(Route.Home)
// The system Back pops (a game's shell handles Back itself: ✕ / pause / Back). Every route but a
// game is wrapped in `LudusStage` here (games stage themselves in ArcadeShell).
//
// Who owns which screen (each in its own file, so ports don't collide):
//   HomeScreens.kt  — Home (map), World page, Onboarding, profile picker, Tabularium, Duel
//   AlbumScreens.kt — Album (+ Prizes inside it)
//   games/…         — every game (GameRegistry)

sealed interface Route {
    data object Home : Route
    data class World(val subject: String) : Route
    data class Game(val id: GameID) : Route
    data object Album : Route
    data object Tabularium : Route
    data object Onboarding : Route
    data object Players : Route
    data object Duel : Route
    /** DEBUG: LUDUS_PROFILE_SELFTEST (the profile self-test verdict) and LUDUS_SCREEN=symbols. */
    data object ProfileSelfTest : Route
    data object Symbols : Route
}

object LudusNav {
    val stack = mutableStateListOf<Route>(Route.Home)

    val top: Route get() = stack.last()

    fun push(r: Route) { stack.add(r) }

    /** Back one screen (never past the root). */
    fun pop() { if (stack.size > 1) stack.removeAt(stack.size - 1) }

    /** Back to the first route matching [r] (or the root). */
    fun popTo(r: Route) {
        while (stack.size > 1 && stack.last() != r) stack.removeAt(stack.size - 1)
    }

    fun reset(root: Route = Route.Home) {
        stack.clear(); stack.add(root)
    }

    /** The world a subject names. */
    fun world(subject: String): LudusWorld? = ludusWorlds.firstOrNull { it.subject == subject }

    /** The launch routes, from the DEBUG hooks (LUDUS_GAME / LUDUS_WORLD / LUDUS_SCREEN). */
    fun startFromDebug() {
        // LUDUS_GRANT=n sets the denarii bank; LUDUS_AUREI=n gives n spare aurei.
        LudusDebug.int("LUDUS_GRANT")?.let { LudusStore.defaults.set(LudusStore.denariiKey, it) }
        LudusDebug.int("LUDUS_AUREI")?.let { LudusStore.defaults.set(LudusEconomy.spentAureiKey, -it) }
        val game = GameID.of(LudusDebug.env("LUDUS_GAME"))
        val world = LudusDebug.env("LUDUS_WORLD")?.let { world(it) }
        when {
            LudusDebug.has("LUDUS_PROFILE_SELFTEST") -> reset(Route.ProfileSelfTest)
            LudusDebug.env("LUDUS_SCREEN") == "symbols" -> reset(Route.Symbols)
            LudusDebug.env("LUDUS_SCREEN") == "album" -> reset(Route.Album)
            LudusDebug.env("LUDUS_SCREEN") == "records" -> reset(Route.Tabularium)
            LudusDebug.env("LUDUS_SCREEN") == "duel" -> reset(Route.Duel)
            game != null -> {
                reset(Route.Home)
                game.world?.let { push(Route.World(it.subject)) }
                push(Route.Game(game))
            }
            world != null -> { reset(Route.Home); push(Route.World(world.subject)) }
            LudusDebug.has("LUDUS_ONBOARD") -> { reset(Route.Home); push(Route.Onboarding) }
        }
    }
}

/** The app's root: the current route, the "+N kept" toast and the "Who's playing?" picker. */
@OptIn(ExperimentalComposeUiApi::class)
@Composable
fun LudusRoot() {
    // `.accessibilityIdentifier` → testTag, exposed as resource-ids for `uiautomator dump`.
    Box(Modifier.fillMaxSize().semantics { testTagsAsResourceId = true }) {
        val top = LudusNav.top
        BackHandler(enabled = top !is Route.Game && LudusNav.stack.size > 1) { LudusNav.pop() }
        AnimatedContent(
            targetState = top,
            transitionSpec = { fadeIn(easeInOut(0.25)) togetherWith fadeOut(easeInOut(0.25)) },
            label = "route",
        ) { r ->
            when (r) {
                is Route.Game -> LudusGame(r.id) { LudusNav.pop() }
                Route.ProfileSelfTest -> ProfileSelfTestView()
                Route.Symbols -> SymbolGalleryView()
                else -> LudusStage { RouteScreen(r) }
            }
        }
        if (top !is Route.Game) LudusStage { ShellToastView() }
        if (LudusProfiles.showPicker) LudusStage { PlayersScreen(onClose = { LudusProfiles.showPicker = false }) }
    }
}

@Composable
private fun RouteScreen(r: Route) {
    when (r) {
        Route.Home -> HomeScreen()
        is Route.World -> LudusNav.world(r.subject)?.let { WorldScreen(it, onBack = { LudusNav.pop() }) }
        Route.Album -> AlbumScreen(onClose = { LudusNav.pop() })
        Route.Tabularium -> TabulariumScreen(onClose = { LudusNav.pop() })
        Route.Onboarding -> OnboardingScreen(onDone = { LudusNav.pop() })
        Route.Players -> PlayersScreen(onClose = { LudusNav.pop() })
        Route.Duel -> DuelScreen(onClose = { LudusNav.pop() })
        is Route.Game, Route.ProfileSelfTest, Route.Symbols -> {}
    }
}
