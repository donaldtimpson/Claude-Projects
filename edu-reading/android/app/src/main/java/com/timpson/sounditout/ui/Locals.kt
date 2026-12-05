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
