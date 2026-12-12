package com.timpsonlyceum.lyceum.ui.graphs

import androidx.navigation.NavGraphBuilder
import androidx.navigation.NavHostController
import androidx.navigation.compose.composable
import androidx.navigation.NavType
import androidx.navigation.navArgument
import com.timpsonlyceum.lyceum.auth.AuthViewModel
import com.timpsonlyceum.lyceum.ui.NavPayloads
import com.timpsonlyceum.lyceum.ui.Routes
import androidx.compose.foundation.layout.Box
import androidx.compose.ui.Modifier
import com.timpsonlyceum.lyceum.ui.components.ChromeScreen
import com.timpsonlyceum.lyceum.ui.components.LoadFailed
import com.timpsonlyceum.lyceum.ui.components.chromeTopPadding
import com.timpsonlyceum.lyceum.ui.decodeArg
import com.timpsonlyceum.lyceum.ui.screens.*

// Review and Progress tabs and the account: sign in, settings, achievements, a
// class hub and an assignment.
fun NavGraphBuilder.accountRoutes(nav: NavHostController, auth: AuthViewModel) {
    composable(Routes.REVIEW) { ReviewScreen(auth) { nav.navigate(Routes.SIGN_IN) } }
    composable(Routes.PROGRESS) { ProgressScreen(auth, nav) }
    composable(
        Routes.SIGN_IN_PATTERN,
        arguments = listOf(navArgument("reason") { type = NavType.StringType; nullable = true; defaultValue = null }),
    ) { e ->
        SignInScreen(auth, reason = e.arguments?.getString("reason"), onDone = { nav.popBackStack() })
    }
    composable(Routes.SETTINGS) {
        SettingsScreen(
            auth,
            onBack = { nav.popBackStack() },
            // Signing out or deleting the account returns to the Progress tab's root,
            // which is the sign-in form when signed out.
            onSignedOut = { nav.popBackStack(Routes.PROGRESS, inclusive = false) },
        )
    }
    composable(Routes.ACHIEVEMENTS) { AchievementsScreen(onBack = { nav.popBackStack() }) }
    composable(Routes.CLASS) { e ->
        ClassHubScreen(
            sectionId = e.arguments?.getString("sectionId").orEmpty(),
            sectionName = decodeArg(e.arguments?.getString("sectionName")),
            auth = auth,
            onBack = { nav.popBackStack() },
            navigate = { nav.navigate(it) },
        )
    }
    composable(Routes.ASSIGNMENT) { e ->
        val payload = NavPayloads.get(e.arguments?.getString("key")) as? AssignmentPayload
        if (payload == null) {
            // The payload is gone (process death): say so, with a way back.
            ChromeScreen("Assignment", onBack = { nav.popBackStack() }, masthead = false) {
                Box(Modifier.chromeTopPadding()) {
                    LoadFailed(title = "Couldn't open this assignment", message = "Go back and open it again.")
                }
            }
        } else {
            AssignmentScreen(payload, auth, onBack = { nav.popBackStack() }, navigate = { nav.navigate(it) })
        }
    }
}
