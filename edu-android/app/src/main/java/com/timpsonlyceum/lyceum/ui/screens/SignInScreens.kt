package com.timpsonlyceum.lyceum.ui.screens

import com.timpsonlyceum.lyceum.ui.theme.RAISED_SHADOW
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import com.timpsonlyceum.lyceum.ui.components.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.timpsonlyceum.lyceum.auth.AuthViewModel
import com.timpsonlyceum.lyceum.ui.components.*
import com.timpsonlyceum.lyceum.ui.theme.Theme
import com.timpsonlyceum.lyceum.ui.theme.display
import com.timpsonlyceum.lyceum.ui.theme.lyceumCard
import com.timpsonlyceum.lyceum.ui.theme.iosShadow
import com.timpsonlyceum.lyceum.ui.theme.serif
import com.timpsonlyceum.lyceum.ui.theme.ui
import kotlinx.coroutines.launch

// Sign in / create an account — a port of iOS AuthViews.swift, SignInGate.swift and
// RootView's SplashView. NOT a gate: the app opens straight into the catalog and
// everything that doesn't need an identity works signed out. The form is the
// Progress tab's body while signed out, and a sheet (or the sign-in route) from the
// places where signing in actually buys something.

/** The wordmark on leather, shown while the stored token is being resolved — iOS `SplashView`. */
@Composable
fun SplashScreen() {
    Box(Modifier.fillMaxSize().leather(hairline = false), contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(16.dp)) {
            com.timpsonlyceum.lyceum.ui.components.SfGlyphs.buildingColumnsFill.let { com.timpsonlyceum.lyceum.ui.components.GiltGlyph(it, com.timpsonlyceum.lyceum.ui.components.SfGlyphs.sized(it, 40f)) }
            Text(
                "The Timpson\nLyceum",
                style = display(36).copy(color = Leather.onLeather, textAlign = TextAlign.Center, letterSpacing = 1.5.sp, lineHeight = 44.sp),
            )
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Box(Modifier.width(40.dp).height(1.dp).background(Gilt.bar))
                GiltDiamond(6.dp)
                Box(Modifier.width(40.dp).height(1.dp).background(Gilt.bar))
            }
            CircularProgressIndicator(
                color = Leather.giltText, strokeWidth = 2.dp,
                modifier = Modifier.padding(top = 8.dp).size(22.dp),
            )
        }
    }
}

/**
 * The sign-in / create-account form under the bookplate masthead — iOS `AuthView`.
 * Draw it inside a [ChromeScreen] (the Progress tab, the sign-in route) or a sheet.
 *
 * [reason] is shown on the masthead when raised from a specific action, so the ask is
 * tied to what the student was doing. [onDone] runs after a successful sign-in.
 */
@Composable
fun AuthView(auth: AuthViewModel, reason: String? = null, onDone: (() -> Unit)? = null) {
    val scope = rememberCoroutineScope()
    var register by remember { mutableStateOf(false) }
    var name by remember { mutableStateOf("") }
    var email by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }

    val canSubmit = email.isNotEmpty() && (if (!register) password.isNotEmpty() else name.isNotEmpty() && password.length >= 8)

    fun submit() {
        if (!canSubmit || busy) return
        busy = true
        error = null
        scope.launch {
            runCatching {
                if (!register) auth.login(email.trim(), password)
                else auth.register(name.trim(), email.trim(), password)
            }.onSuccess {
                // As the Progress tab's body the screen simply swaps to My Progress;
                // as a sheet or pushed route it has to close itself.
                onDone?.invoke()
            }.onFailure { error = it.message ?: "That didn't work. Try again." }
            busy = false
        }
    }

    Column(
        Modifier
            .fillMaxSize()
            .background(Theme.page)
            .verticalScroll(rememberScrollState())
            .imePadding(),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        // The bookplate: the wordmark on leather, and what an account is for.
        Masthead(overlap = 40.dp) {
            Column(
                Modifier.fillMaxWidth().padding(top = 8.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                com.timpsonlyceum.lyceum.ui.components.SfGlyphs.buildingColumnsFill.let { com.timpsonlyceum.lyceum.ui.components.GiltGlyph(it, com.timpsonlyceum.lyceum.ui.components.SfGlyphs.sized(it, 30f)) }
                Text(
                    "The Timpson Lyceum",
                    style = display(24).copy(color = Leather.onLeather, letterSpacing = 1.4.sp, textAlign = TextAlign.Center),
                )
                Text(
                    reason ?: "Keep your progress, quiz scores, streak, and badges across your devices.",
                    style = serif(16).copy(color = Leather.onLeatherSoft, fontStyle = FontStyle.Italic, textAlign = TextAlign.Center),
                )
            }
        }

        Column(
            Modifier.widthIn(max = 520.dp).padding(horizontal = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Column(
                Modifier
                    .pullUp(40.dp)
                    .iosShadow(RAISED_SHADOW, blur = 14.dp, y = 6.dp)
                    .fillMaxWidth()
                    .lyceumCard(18.dp)
                    .animateContentSize(),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text(if (!register) "Sign in" else "Create your account", style = serif(22, FontWeight.Bold))
                if (register) {
                    AuthField(name, { name = it }, "Name")
                }
                AuthField(email, { email = it }, "Email", keyboardType = KeyboardType.Email)
                AuthField(
                    password, { password = it }, "Password",
                    keyboardType = KeyboardType.Password, secure = true, imeAction = ImeAction.Done, onDone = { submit() },
                )
                // Centred under the fields, as iOS's VStack places it.
                error?.let {
                    Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                        Text(it, style = ui(15).copy(color = Theme.danger))
                    }
                }
                PrimaryButton(if (!register) "Sign in" else "Create account", enabled = canSubmit, loading = busy) { submit() }
            }
            Text(
                if (!register) "New here? Create an account" else "I already have an account",
                style = ui(15, FontWeight.SemiBold).copy(color = Theme.link),
                // No vertical padding: iOS's text button sits 14 pt under the card, as the caption under it.
                modifier = Modifier
                    .clickable { register = !register; error = null }
                    .padding(horizontal = 4.dp),
            )
            Text(
                "Uses the same account as the website.",
                style = ui(14).copy(color = Theme.inkSoft),
                modifier = Modifier.padding(bottom = 24.dp),
            )
        }
    }
}

@Composable
private fun AuthField(
    value: String,
    onChange: (String) -> Unit,
    placeholder: String,
    keyboardType: KeyboardType = KeyboardType.Text,
    secure: Boolean = false,
    imeAction: ImeAction = ImeAction.Next,
    onDone: () -> Unit = {},
) {
    AcctTextField(
        value = value,
        onValueChange = onChange,
        placeholder = placeholder,
        fill = Theme.page,
        radius = 10.dp,
        borderWidth = 1.dp,
        textStyle = ui(17),
        visual = if (secure) PasswordVisualTransformation() else VisualTransformation.None,
        keyboardOptions = KeyboardOptions(
            keyboardType = keyboardType,
            imeAction = imeAction,
            autoCorrectEnabled = false,
        ),
        keyboardActions = androidx.compose.foundation.text.KeyboardActions(onDone = { onDone() }),
    )
}

/**
 * The one place the app asks for an account, used wherever a feature genuinely needs
 * an identity — iOS `SignInGate`. Always says what signing in buys, never just
 * "sign in required". Draws its own chrome (the tab's masthead with the crest).
 *
 * [onSignIn] null presents the sign-in form as a sheet carrying [reason] (as iOS
 * does); a caller may instead route to its own sign-in screen.
 */
@Composable
fun SignInGate(
    icon: ImageVector,
    title: String,
    message: String,
    onSignIn: (() -> Unit)? = null,
    reason: String? = null,
    auth: AuthViewModel? = null,
) {
    var showAuth by remember { mutableStateOf(false) }
    ChromeScreen(title, crest = true) {
        Column(
            Modifier.fillMaxSize().background(Theme.page).verticalScroll(rememberScrollState()),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Masthead(overlap = 40.dp) {
                Column(
                    Modifier.fillMaxWidth().padding(top = 8.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    // iOS: the symbol at 38 pt. Drawn SF glyphs take SF's box; a Material icon its 40 dp.
                    if (!icon.name.startsWith("sf_")) GiltIcon(icon, 40.dp) else com.timpsonlyceum.lyceum.ui.components.GiltGlyph(icon, com.timpsonlyceum.lyceum.ui.components.SfGlyphs.sized(icon, 38f))
                    Text(title, style = serif(28, FontWeight.Bold).copy(color = Leather.onLeather, textAlign = TextAlign.Center))
                }
            }
            Column(
                Modifier
                    .widthIn(max = 520.dp)
                    .padding(horizontal = 16.dp)
                    .pullUp(40.dp)
                    .iosShadow(RAISED_SHADOW, blur = 14.dp, y = 6.dp)
                    .fillMaxWidth()
                    .lyceumCard(18.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                Text(message, style = serif(16.5f).copy(color = Theme.inkSoft, textAlign = TextAlign.Center))
                PrimaryButton("Sign in or create an account") {
                    if (auth != null) showAuth = true else onSignIn?.invoke()
                }
            }
            Text(
                "Everything else in the app works without one.",
                style = ui(13).copy(color = Theme.inkSoft),
                modifier = Modifier.padding(top = 14.dp, bottom = 24.dp),
            )
        }
    }
    if (showAuth && auth != null) {
        AuthSheet(auth, reason) { showAuth = false }
    }
}

/** [AuthView] in a sheet, with a way out — iOS `AuthSheet`. */
@Composable
fun AuthSheet(auth: AuthViewModel, reason: String? = null, onDismiss: () -> Unit) {
    LyceumSheet("Account", onDismiss = onDismiss, closeLabel = "Not now") { close ->
        AuthView(auth, reason, onDone = close)
    }
}

/**
 * The sign-in route other screens push (a quiz's "save it", a drill's progress):
 * the form under an "Account" bar with a Not now — iOS `AuthSheet` as a page.
 */
@Composable
fun SignInScreen(auth: AuthViewModel, reason: String? = null, onDone: () -> Unit) {
    ChromeScreen("Account", leading = ChromeAction(ChromeGlyphs.xmark, "Not now", onDone)) {
        AuthView(auth, reason = reason, onDone = onDone)
    }
}

/** A labelled outlined field. Kept for callers outside the account screens. */
@Composable
fun LyceumField(
    value: String,
    label: String,
    keyboardType: KeyboardType = KeyboardType.Text,
    isPassword: Boolean = false,
    imeAction: ImeAction = ImeAction.Next,
    onChange: (String) -> Unit,
) {
    OutlinedTextField(
        value = value,
        onValueChange = onChange,
        label = { Text(label, style = ui(14).copy(color = Theme.inkSoft)) },
        singleLine = true,
        visualTransformation = if (isPassword) PasswordVisualTransformation() else VisualTransformation.None,
        keyboardOptions = KeyboardOptions(keyboardType = keyboardType, imeAction = imeAction),
        textStyle = ui(17).copy(color = Theme.ink),
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(10.dp),
        colors = OutlinedTextFieldDefaults.colors(
            focusedBorderColor = Theme.link,
            unfocusedBorderColor = Theme.line,
            cursorColor = Theme.link,
            focusedContainerColor = Theme.field,
            unfocusedContainerColor = Theme.field,
        ),
    )
}
