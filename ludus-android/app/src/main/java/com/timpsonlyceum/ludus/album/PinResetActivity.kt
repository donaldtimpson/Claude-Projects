package com.timpsonlyceum.ludus.album

import com.timpsonlyceum.ludus.core.ludusSafeInsets
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.timpsonlyceum.ludus.core.LuText
import com.timpsonlyceum.ludus.core.LudusDefaults
import com.timpsonlyceum.ludus.core.luCinzel
import com.timpsonlyceum.ludus.core.luGaramond
import com.timpsonlyceum.ludus.core.opacity
import com.timpsonlyceum.ludus.core.tracking
import com.timpsonlyceum.ludus.villa.Fr

/**
 * The iOS Settings.bundle ("Settings → Ludus → Reset prizes PIN"), Android's way: Ludus's own settings
 * screen, which Android's Settings app links to from Apps → Ludus → "Additional settings in the app"
 * (an activity answering `android.intent.action.APPLICATION_PREFERENCES`). The switch only sets
 * `ludus_reset_pin`; Ludus honours it at launch and on every return (`GrownUpPIN.honourSettingsReset`),
 * exactly as iOS reads the Settings switch.
 *
 * Needs, in AndroidManifest.xml (shared — reported to the orchestrator):
 * ```
 * <activity android:name=".album.PinResetActivity" android:exported="true" android:label="Ludus">
 *     <intent-filter><action android:name="android.intent.action.APPLICATION_PREFERENCES" />
 *         <category android:name="android.intent.category.DEFAULT" /></intent-filter>
 * </activity>
 * ```
 */
class PinResetActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // a light page: dark status-bar and navigation icons
        val light = androidx.activity.SystemBarStyle.light(android.graphics.Color.TRANSPARENT, android.graphics.Color.TRANSPARENT)
        enableEdgeToEdge(light, light)
        val d = LudusDefaults.standard
        setContent {
            var on by remember { mutableStateOf(d.bool(GrownUpPIN.resetKey)) }
            Column(
                Modifier.fillMaxSize().background(Fr.parchment).windowInsetsPadding(ludusSafeInsets).padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                LuText("LUDUS", luCinzel(22f, bold = true).tracking(2f), Fr.frame, Modifier.padding(vertical = 12.dp))
                LuText("GROWN-UPS", luCinzel(12f, bold = true).tracking(1.2f), Fr.frame, Modifier.padding(start = 4.dp))
                Row(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(Color.White).padding(horizontal = 16.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    LuText("Reset prizes PIN", luGaramond(18f), Fr.ink, Modifier.weight(1f))
                    Switch(on, { v -> on = v; d.set(GrownUpPIN.resetKey, v) },
                        colors = SwitchDefaults.colors(checkedTrackColor = Fr.leaf))
                }
                LuText("Forgot the prizes PIN? Turn this on, then go back to Ludus: the PIN is cleared and you can choose a new one. Prizes and claims are kept.",
                    luGaramond(15f), Fr.ink.opacity(0.7f), Modifier.padding(horizontal = 4.dp))
            }
        }
    }
}
