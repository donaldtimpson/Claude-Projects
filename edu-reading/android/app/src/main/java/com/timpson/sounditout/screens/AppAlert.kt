package com.timpson.sounditout.screens

import com.timpson.sounditout.ui.noLoneLastWord
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.timpson.sounditout.ui.plainButton
import com.timpson.sounditout.ui.theme.softShadow

/** One button of an [AppAlert]. `destructive` is SwiftUI's `role: .destructive` (red). */
internal class AlertButton(val label: String, val destructive: Boolean = false, val action: () -> Unit)

/**
 * SwiftUI `.alert` as iOS 26 draws it, for the two places the app asks before
 * deleting something (a drawing off the fridge, a player's card). A rounded glass
 * panel with the title centred in semibold, an optional message and number field,
 * and the buttons as two capsules side by side — cancel on the left, the red
 * destructive one on the right. Like iOS 26's Liquid Glass, the panel takes its
 * colour from what is behind it: the window blurs the screen under the panel
 * (Android 12+) and the panel is a light frost over that. (Material's AlertDialog
 * was a lavender card with left-aligned Roboto and purple text buttons.)
 */
@Composable
internal fun AppAlert(
    title: String,
    message: String? = null,
    field: Pair<String, (String) -> Unit>? = null,
    fieldHint: String = "",
    cancel: AlertButton,
    confirm: AlertButton,
    onDismiss: () -> Unit,
) {
    Dialog(onDismissRequest = onDismiss) {
        // iOS dims the screen behind an alert only lightly.
        val view = androidx.compose.ui.platform.LocalView.current
        val density = androidx.compose.ui.platform.LocalDensity.current
        // Where the window can blur (Android 12+, not switched off by battery saver),
        // it also blurs what lies under the panel. The panel itself is solid.
        val glass = android.os.Build.VERSION.SDK_INT >= 31 &&
            view.context.getSystemService(android.view.WindowManager::class.java)?.isCrossWindowBlurEnabled == true
        androidx.compose.runtime.SideEffect {
            val w = (view.parent as? androidx.compose.ui.window.DialogWindowProvider)?.window ?: return@SideEffect
            w.setDimAmount(0.22f)
            if (field != null) {
                // With the number pad up, iOS centres its alert a little higher in the
                // space left above the keys than Android centres a dialog.
                val lp = w.attributes
                lp.y = -with(density) { 20.dp.roundToPx() }
                w.attributes = lp
            }
            if (glass) {
                // The window is the panel's size, its background the panel's shape, and
                // the screen under it is blurred: the frost then lets that colour through.
                w.setLayout(android.view.ViewGroup.LayoutParams.WRAP_CONTENT, android.view.ViewGroup.LayoutParams.WRAP_CONTENT)
                w.setBackgroundDrawable(android.graphics.drawable.GradientDrawable().apply {
                    cornerRadius = with(density) { 34.dp.toPx() }
                    setColor(android.graphics.Color.TRANSPARENT)
                })
                w.setBackgroundBlurRadius(with(density) { 28.dp.roundToPx() })
            }
        }
        val shape = RoundedCornerShape(34.dp)
        Column(
            Modifier
                .width(320.dp)
                .softShadow(Color.Black.copy(alpha = 0.18f), 24.dp, 8.dp, 34.dp)
                // Solid: even where the window claims to blur, a GPU may not, and any
                // see-through left the settings text behind showing through the words.
                .background(Color(0xFFF7F8F9), shape)
                .border(0.5.dp, Color.White.copy(alpha = 0.7f), shape)
                .padding(start = 16.dp, end = 16.dp, top = 22.dp, bottom = 16.dp),
            horizontalAlignment = if (field != null) Alignment.Start else Alignment.CenterHorizontally,
        ) {
            // iOS 26 sets an alert with a text field ranged left, the rest centred.
            val align = if (field != null) TextAlign.Start else TextAlign.Center
            Text(
                title.noLoneLastWord(),
                style = TextStyle(fontSize = 17.sp, fontWeight = FontWeight.SemiBold, lineHeight = 22.sp),
                color = Color(0xFF1C1C1E), textAlign = align,
                modifier = Modifier.padding(horizontal = 8.dp),
            )
            if (message != null) Text(
                message.noLoneLastWord(),
                style = TextStyle(fontSize = 15.sp, lineHeight = 20.sp),
                color = Color(0xFF3C3C43).copy(alpha = 0.6f), textAlign = align,
                modifier = Modifier.padding(top = 6.dp, start = 8.dp, end = 8.dp),
            )
            if (field != null) {
                val focus = remember { FocusRequester() }
                LaunchedEffect(Unit) { focus.requestFocus() }
                BasicTextField(
                    value = field.first, onValueChange = field.second, singleLine = true,
                    textStyle = TextStyle(fontSize = 17.sp, color = Color(0xFF1C1C1E)),
                    cursorBrush = SolidColor(barTint),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                    modifier = Modifier.padding(top = 14.dp).fillMaxWidth().focusRequester(focus),
                    decorationBox = { inner ->
                        Box(
                            // iOS 26's alert field is 48 pt tall.
                            Modifier.fillMaxWidth().height(48.dp)
                                .background(Color(0x1F787880), RoundedCornerShape(50))
                                .padding(horizontal = 14.dp),
                            contentAlignment = Alignment.CenterStart,
                        ) {
                            if (field.first.isEmpty()) Text(fieldHint, style = TextStyle(fontSize = 17.sp), color = Color(0x993C3C43))
                            inner()
                        }
                    },
                )
            }
            Row(
                Modifier.padding(top = 18.dp).fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                for (b in listOf(cancel, confirm)) {
                    Box(
                        Modifier.weight(1f).height(48.dp)
                            .background(Color(0x1F787880), RoundedCornerShape(50))
                            .plainButton(b.label, b.action),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            b.label,
                            style = TextStyle(fontSize = 17.sp, fontWeight = if (b === cancel) FontWeight.Medium else FontWeight.Normal),
                            // The cancel button wears the app's tint (Home's go green), as on iOS.
                            color = if (b.destructive) Color(0xFFFF3B30) else barTint,
                        )
                    }
                }
            }
        }
    }
}
