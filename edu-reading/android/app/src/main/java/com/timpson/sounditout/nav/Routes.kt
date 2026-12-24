package com.timpson.sounditout.nav

import kotlinx.serialization.Serializable

// Every destination the iOS app can push (NavigationLink / sheet), as a type-safe
// navigation-compose route. Navigate with LocalNav.current.go(Route.X).
//
// Activities inside a Play session are NOT routes: SessionScreen hosts the screen
// composables directly (with LocalSession provided), exactly as SessionView embeds
// the views. Parameters that only a session passes (only/known/allowed lists,
// level filters) are therefore composable parameters, not route arguments.
object Route {
    @Serializable data object Home
    @Serializable data object Session

    // LISTEN AND PLAY
    @Serializable data object PictureDecksHub
    @Serializable data class PictureWords(val deck: String? = null, val mix: Boolean = false, val mixSize: Int = 20)
    @Serializable data object Quiz
    /** mode: "blend" (Sound Hunt) or "first" (First Sound). */
    @Serializable data class SoundGame(val mode: String)
    @Serializable data object LetterSound
    @Serializable data object Rhyme
    @Serializable data object Match

    // READ
    @Serializable data class Letters(val start: Int = 0)
    @Serializable data object Blending
    @Serializable data object WordBlending
    @Serializable data object Words
    @Serializable data object HeartWords
    @Serializable data object Sentences
    @Serializable data object Books
    @Serializable data class BookReader(val title: String)

    // WRITE
    @Serializable data object Trace
    @Serializable data object Spell

    // MORE
    @Serializable data object Colors
    @Serializable data object Shapes
    @Serializable data class Numbers(val start: Int = 0)

    // Draw studio
    @Serializable data object DrawHub
    @Serializable data object FreeDraw
    @Serializable data object Gallery
    /** chain = "▶ moves on to the following picture" (opened from the hub, not a session). */
    @Serializable data class GuidedDraw(val picture: String, val chain: Boolean = false)

    // My World, profiles, grown-ups
    @Serializable data object World
    @Serializable data object ProfilePicker
    /** iOS presents this as a sheet; id == null adds a new child. */
    @Serializable data class ProfileEditor(val id: String? = null)
    @Serializable data object ParentGate
    @Serializable data object PhotoCredits

    // DEBUG-only sheets (the `-screen` launch names on iOS)
    @Serializable data object DrawSheet
    @Serializable data class StrokeSheet(val set: String = "")
    @Serializable data object ShapeSheet
    @Serializable data object ColourSheet
    @Serializable data object Scene
    @Serializable data object SoundLab

    /**
     * The DEBUG launch extra: `adb shell am start -n com.timpson.sounditout/.MainActivity
     * --es screen <name> [--es arg <value>] [--es world <id>] [--ei seed <n>] [--ez seeddrawings true] [--ez seedwriting true]`.
     * Same names as iOS `-screen <name>`; `arg` stands in for iOS's trailing argument
     * (letters/numbers start index, drawpic name, strokesheet set).
     */
    fun forDebugScreen(name: String, arg: String?): Any = when (name) {
        "letters" -> Letters(start = arg?.toIntOrNull() ?: 0)
        "blending" -> Blending
        "wordblending" -> WordBlending
        "trace" -> Trace
        "draw" -> DrawHub
        "drawpic" -> GuidedDraw(picture = arg ?: "rain")
        "freedraw" -> FreeDraw
        "drawsheet" -> DrawSheet
        "gallery" -> Gallery
        "strokesheet" -> StrokeSheet(set = arg ?: "")
        "spell" -> Spell
        "rhyme" -> Rhyme
        "soundhunt" -> SoundGame("blend")
        "firstsound" -> SoundGame("first")
        "lettersound" -> LetterSound
        "match" -> Match
        "words" -> Words
        "sentences" -> Sentences
        "books" -> Books
        "session" -> Session
        "home" -> Home
        "book" -> BookReader(title = arg ?: "")      // empty = the first book
        "heart" -> HeartWords
        "pictures" -> PictureWords()
        "hub" -> PictureDecksHub
        "colors" -> Colors
        "shapes" -> Shapes
        "numbers" -> Numbers(start = arg?.toIntOrNull() ?: 0)
        "world" -> World
        "quiz" -> Quiz
        "profiles" -> ProfilePicker
        "parent" -> ParentGate
        "shapesheet" -> ShapeSheet
        "colorsheet" -> ColourSheet
        "scene" -> Scene
        "sounds" -> SoundLab
        // Android-only conveniences (no iOS -screen name): reachable screens.
        "credits" -> PhotoCredits
        "profileeditor" -> ProfileEditor(id = arg)
        else -> Home
    }
}
