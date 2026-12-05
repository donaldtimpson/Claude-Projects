package com.timpson.sounditout.nav

import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.lifecycle.Lifecycle
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.toRoute
import com.timpson.sounditout.core.ReadingContent
import com.timpson.sounditout.draw.DrawLibrary
import com.timpson.sounditout.screens.BlendingScreen
import com.timpson.sounditout.screens.BookReaderScreen
import com.timpson.sounditout.screens.BooksScreen
import com.timpson.sounditout.screens.ColourSheetScreen
import com.timpson.sounditout.screens.ColorsScreen
import com.timpson.sounditout.screens.DrawHubScreen
import com.timpson.sounditout.screens.DrawSheetScreen
import com.timpson.sounditout.screens.FreeDrawScreen
import com.timpson.sounditout.screens.GalleryScreen
import com.timpson.sounditout.screens.GuidedDrawScreen
import com.timpson.sounditout.screens.HeartWordsScreen
import com.timpson.sounditout.screens.HomeScreen
import com.timpson.sounditout.screens.LetterSoundScreen
import com.timpson.sounditout.screens.LettersScreen
import com.timpson.sounditout.screens.MatchScreen
import com.timpson.sounditout.screens.NumbersScreen
import com.timpson.sounditout.screens.ParentGateScreen
import com.timpson.sounditout.screens.PhotoCreditsScreen
import com.timpson.sounditout.screens.PictureDecksHubScreen
import com.timpson.sounditout.screens.PictureWordsScreen
import com.timpson.sounditout.screens.ProfileEditorScreen
import com.timpson.sounditout.screens.ProfilePickerScreen
import com.timpson.sounditout.screens.QuizScreen
import com.timpson.sounditout.screens.RhymeScreen
import com.timpson.sounditout.screens.SceneScreen
import com.timpson.sounditout.screens.SentencesScreen
import com.timpson.sounditout.screens.SessionScreen
import com.timpson.sounditout.screens.ShapeSheetScreen
import com.timpson.sounditout.screens.ShapesScreen
import com.timpson.sounditout.screens.SoundGameMode
import com.timpson.sounditout.screens.SoundGameScreen
import com.timpson.sounditout.screens.SoundLabScreen
import com.timpson.sounditout.screens.SpellScreen
import com.timpson.sounditout.screens.StrokeSheetScreen
import com.timpson.sounditout.screens.TraceScreen
import com.timpson.sounditout.screens.WordBlendingScreen
import com.timpson.sounditout.screens.WordsScreen
import com.timpson.sounditout.screens.WorldScreen
import com.timpson.sounditout.ui.LocalNav
import com.timpson.sounditout.ui.LocalProfiles

/**
 * The NavigationStack. `go` is a NavigationLink, `back` is dismiss(), `home` pops
 * to Home (a session's "house" button). When there is nothing to pop (a DEBUG
 * screen launched directly), back leaves the app, as the system back would.
 */
class Nav(private val controller: NavHostController, private val onExit: () -> Unit) {
    fun go(route: Any) = controller.navigate(route) { launchSingleTop = true }

    fun back() {
        // A double tap on the chevron mid-transition would otherwise pop twice.
        val resumed = controller.currentBackStackEntry?.lifecycle?.currentState == Lifecycle.State.RESUMED
        if (!resumed) return
        if (!controller.popBackStack()) onExit()
    }

    fun home() {
        if (!controller.popBackStack(Route.Home, inclusive = false)) {
            controller.navigate(Route.Home) { popUpTo(0) { inclusive = true } }
        }
    }

    /** Swap the current screen for another, so Back still goes to where this one came from. */
    fun replace(route: Any) {
        val current = controller.currentBackStackEntry?.destination?.id ?: return go(route)
        controller.navigate(route) { popUpTo(current) { inclusive = true } }
    }
}

private const val PUSH_MS = 320

@Composable
fun AppNavHost(start: Any, onExit: () -> Unit) {
    val controller = rememberNavController()
    val nav = remember(controller) { Nav(controller, onExit) }
    val profiles = LocalProfiles.current

    CompositionLocalProvider(LocalNav provides nav) {
        // iOS push/pop: the new screen slides in from the right over the old one.
        NavHost(
            navController = controller,
            startDestination = start,
            enterTransition = { slideIntoContainer(AnimatedContentTransitionScope.SlideDirection.Start, tween(PUSH_MS)) },
            exitTransition = {
                slideOutOfContainer(AnimatedContentTransitionScope.SlideDirection.Start, tween(PUSH_MS)) { it / 3 }
            },
            popEnterTransition = {
                slideIntoContainer(AnimatedContentTransitionScope.SlideDirection.End, tween(PUSH_MS)) { it / 3 }
            },
            popExitTransition = { slideOutOfContainer(AnimatedContentTransitionScope.SlideDirection.End, tween(PUSH_MS)) },
        ) {
            composable<Route.Home> { HomeScreen() }
            composable<Route.Session> { SessionScreen() }

            // LISTEN AND PLAY
            composable<Route.PictureDecksHub> { PictureDecksHubScreen() }
            composable<Route.PictureWords> {
                val r = it.toRoute<Route.PictureWords>()
                PictureWordsScreen(deck = r.deck, mix = r.mix, mixSize = r.mixSize)
            }
            composable<Route.Quiz> { QuizScreen() }
            composable<Route.SoundGame> {
                val r = it.toRoute<Route.SoundGame>()
                SoundGameScreen(mode = if (r.mode == "first") SoundGameMode.FIRST else SoundGameMode.BLEND)
            }
            composable<Route.LetterSound> { LetterSoundScreen() }
            composable<Route.Rhyme> { RhymeScreen() }
            composable<Route.Match> { MatchScreen() }

            // READ
            composable<Route.Letters> { LettersScreen(start = it.toRoute<Route.Letters>().start) }
            composable<Route.Blending> { BlendingScreen() }
            composable<Route.WordBlending> { WordBlendingScreen() }
            composable<Route.Words> { WordsScreen() }
            composable<Route.HeartWords> { HeartWordsScreen() }
            composable<Route.Sentences> { SentencesScreen() }
            composable<Route.Books> { BooksScreen() }
            composable<Route.BookReader> {
                val title = it.toRoute<Route.BookReader>().title
                val books = ReadingContent.shared.books.orEmpty()
                (books.firstOrNull { b -> b.title == title } ?: books.firstOrNull())?.let { b -> BookReaderScreen(book = b) }
            }

            // WRITE
            composable<Route.Trace> { TraceScreen() }
            composable<Route.Spell> { SpellScreen() }

            // MORE
            composable<Route.Colors> { ColorsScreen() }
            composable<Route.Shapes> { ShapesScreen() }
            composable<Route.Numbers> { NumbersScreen(start = it.toRoute<Route.Numbers>().start) }

            // Draw studio
            composable<Route.DrawHub> { DrawHubScreen() }
            composable<Route.FreeDraw> { FreeDrawScreen() }
            composable<Route.Gallery> { GalleryScreen() }
            composable<Route.GuidedDraw> {
                val r = it.toRoute<Route.GuidedDraw>()
                val p = DrawLibrary.find(r.picture) ?: DrawLibrary.all[0]
                GuidedDrawScreen(picture = p, next = if (r.chain) DrawLibrary.after(p) else null)
            }

            // My World, profiles, grown-ups
            composable<Route.World> { WorldScreen() }
            composable<Route.ProfilePicker> { ProfilePickerScreen() }
            composable<Route.ProfileEditor> {
                val id = it.toRoute<Route.ProfileEditor>().id
                ProfileEditorScreen(editing = profiles.all.firstOrNull { p -> p.id == id })
            }
            composable<Route.ParentGate> { ParentGateScreen() }
            composable<Route.PhotoCredits> { PhotoCreditsScreen() }

            // DEBUG sheets
            composable<Route.DrawSheet> { DrawSheetScreen() }
            composable<Route.StrokeSheet> { StrokeSheetScreen(set = it.toRoute<Route.StrokeSheet>().set) }
            composable<Route.ShapeSheet> { ShapeSheetScreen() }
            composable<Route.ColourSheet> { ColourSheetScreen() }
            composable<Route.Scene> { SceneScreen() }
            composable<Route.SoundLab> { SoundLabScreen() }
        }
    }
}
