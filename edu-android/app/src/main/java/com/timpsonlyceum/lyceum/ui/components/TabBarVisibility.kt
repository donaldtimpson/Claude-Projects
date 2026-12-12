package com.timpsonlyceum.lyceum.ui.components

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue

/**
 * Screens that want the tab bar out of the way — iOS `.toolbar(.hidden, for: .tabBar)`,
 * used by a running daily review. A count, not a flag, so two overlapping requests
 * can't un-hide each other. The scaffold's bottom bar reads [hidden].
 */
object TabBarVisibility {
    private var requests by mutableIntStateOf(0)

    /** True while any screen is asking for the tab bar to be hidden. */
    val hidden: Boolean get() = requests > 0

    /** Hides the tab bar while the calling composable is on screen and [hide] holds. */
    @Composable
    fun HideWhile(hide: Boolean) {
        DisposableEffect(hide) {
            if (hide) requests++
            onDispose { if (hide) requests-- }
        }
    }
}
