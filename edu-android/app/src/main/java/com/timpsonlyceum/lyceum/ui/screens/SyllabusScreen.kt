package com.timpsonlyceum.lyceum.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.timpsonlyceum.lyceum.ui.components.ChromeScreen
import com.timpsonlyceum.lyceum.ui.components.MathWebView
import com.timpsonlyceum.lyceum.ui.components.chromeTopPadding
import com.timpsonlyceum.lyceum.ui.theme.Theme

/**
 * A course's syllabus — grading, policies, schedule — rendered from Markdown with
 * the shared math/markdown web renderer (iOS SyllabusView).
 */
@Composable
fun SyllabusScreen(title: String, markdown: String, onBack: () -> Unit) {
    ChromeScreen(title = title, onBack = onBack, masthead = false) {
        Column(
            Modifier
                .fillMaxSize()
                .background(Theme.page)
                .verticalScroll(rememberScrollState())
                .chromeTopPadding()
                .padding(16.dp),
        ) {
            MathWebView(markdown)
        }
    }
}
