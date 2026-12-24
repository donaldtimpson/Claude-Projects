package com.timpson.sounditout.ui

import androidx.compose.runtime.staticCompositionLocalOf
import com.timpson.sounditout.core.Profiles
import com.timpson.sounditout.core.Progress
import com.timpson.sounditout.core.Settings
import com.timpson.sounditout.nav.Nav

// The SwiftUI @Environment objects. Provided once in MainActivity (from the
// instances SoundItOutApp owns). The objects themselves are Compose state, so a
// screen that reads `LocalProgress.current.awards` recomposes when it changes.
//
//   @Environment(Progress.self)  -> LocalProgress.current
//   @Environment(Settings.self)  -> LocalSettings.current
//   @Environment(Profiles.self)  -> LocalProfiles.current
//   @Environment(\.session)      -> LocalSession.current   (core/Path.kt)
//   @Environment(\.dismiss)      -> LocalNav.current.back()
//   NavigationLink { X() }       -> LocalNav.current.go(Route.X)
val LocalProgress = staticCompositionLocalOf<Progress> { error("No Progress provided") }
val LocalSettings = staticCompositionLocalOf<Settings> { error("No Settings provided") }
val LocalProfiles = staticCompositionLocalOf<Profiles> { error("No Profiles provided") }
val LocalNav = staticCompositionLocalOf<Nav> { error("No Nav provided") }

/**
 * iOS never leaves one word alone on the last line of a wrapped paragraph ("You read
 * a word out / loud" is set as "You read a word / out loud"); Android does. Binding
 * the last two words with a no-break space gives the same result wherever the text
 * wraps, and changes nothing where it fits on one line.
 */
fun String.noLoneLastWord(): String {
    val t = trimEnd()
    val i = t.lastIndexOf(' ')
    if (i <= 0 || t.indexOf(' ') == i) return this
    return t.substring(0, i) + "\u00A0" + t.substring(i + 1)
}
