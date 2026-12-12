package com.timpsonlyceum.lyceum.ui.graphs

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.navigation.NavGraphBuilder
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.composable
import androidx.navigation.navArgument
import com.timpsonlyceum.lyceum.auth.AuthViewModel
import com.timpsonlyceum.lyceum.ui.NavPayloads
import com.timpsonlyceum.lyceum.ui.Routes
import com.timpsonlyceum.lyceum.ui.decodeArg
import com.timpsonlyceum.lyceum.ui.screens.*
import com.timpsonlyceum.lyceum.ui.components.LoadFailed

// The Drills tab. The hub, a category, a drill's setup and its run.
fun NavGraphBuilder.drillsRoutes(nav: NavHostController, auth: AuthViewModel) {
    composable(Routes.DRILLS) { DrillsScreen(auth) { nav.navigate(Routes.SIGN_IN) } }
}
