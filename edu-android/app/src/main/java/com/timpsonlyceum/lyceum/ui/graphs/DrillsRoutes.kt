package com.timpsonlyceum.lyceum.ui.graphs

import androidx.navigation.NavGraphBuilder
import androidx.navigation.NavHostController
import androidx.navigation.compose.composable
import com.timpsonlyceum.lyceum.auth.AuthViewModel
import com.timpsonlyceum.lyceum.ui.Routes
import com.timpsonlyceum.lyceum.ui.decodeArg
import com.timpsonlyceum.lyceum.ui.encodeArg
import com.timpsonlyceum.lyceum.ui.screens.*

/** The Drills tab's own pushed screen: one category's drills (iOS `DrillCategoryRoute`). */
private object DrillRoutes {
    const val CATEGORY = "drills/category/{title}"
    fun category(title: String) = "drills/category/${title.encodeArg()}"
}

// The Drills tab. The hub and a category are pushed on the tab's stack, as on iOS;
// a drill itself (setup, run, summary) opens full screen over everything — iOS's
// `.fullScreenCover` — from whichever of the two opened it (see DrillCover).
fun NavGraphBuilder.drillsRoutes(nav: NavHostController, auth: AuthViewModel) {
    composable(Routes.DRILLS) {
        DrillsScreen(
            auth,
            onOpenCategory = { nav.navigate(DrillRoutes.category(it)) },
            onSignIn = { nav.navigate(Routes.SIGN_IN) },
        )
    }
    composable(DrillRoutes.CATEGORY) { e ->
        CategoryDrillsScreen(
            title = decodeArg(e.arguments?.getString("title")),
            auth = auth,
            onBack = { nav.popBackStack() },
            onSignIn = { nav.navigate(Routes.SIGN_IN) },
        )
    }
}
