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

// Review and Progress tabs and the account: sign in, settings, achievements, a
// class hub and an assignment.
fun NavGraphBuilder.accountRoutes(nav: NavHostController, auth: AuthViewModel) {
    composable(Routes.REVIEW) { ReviewScreen(auth) { nav.navigate(Routes.SIGN_IN) } }
    composable(Routes.PROGRESS) { ProgressScreen(auth, nav) }
    composable(Routes.SIGN_IN) { SignInScreen(auth, onDone = { nav.popBackStack() }) }
    composable(Routes.SETTINGS) { Text("Settings") } // TODO(account agent): SettingsScreen
    composable(Routes.ACHIEVEMENTS) { Text("Achievements") } // TODO(account agent)
    composable(Routes.CLASS) { e ->
        Text(decodeArg(e.arguments?.getString("sectionName"))) // TODO(account agent): ClassHubScreen
    }
    composable(Routes.ASSIGNMENT) { e ->
        Text("Assignment") // TODO(account agent): AssignmentScreen(NavPayloads.get(key))
    }
}
