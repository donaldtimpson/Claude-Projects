package com.timpsonlyceum.ludus.nav

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.timpsonlyceum.ludus.core.LuText
import com.timpsonlyceum.ludus.core.LudusDebug
import com.timpsonlyceum.ludus.core.LudusProfiles
import com.timpsonlyceum.ludus.core.Symbol
import com.timpsonlyceum.ludus.core.sysFont
import com.timpsonlyceum.ludus.core.luFont
import com.timpsonlyceum.ludus.core.luGaramond
import com.timpsonlyceum.ludus.core.luSerif
import com.timpsonlyceum.ludus.kit.libMarked

// MARK: - DEBUG screens (LudusApp.swift's DEBUG roots)

private object ProfileSelfTestResult {
    var result: List<String>? = null
}

/**
 * LUDUS_PROFILE_SELFTEST=1 LUDUS_DEMO_PLAYERS=0 LUDUS_DEMO_BANK=n: runs `LudusProfiles.selfTest` once
 * and shows the verdict (ProfilePickerView.swift's `ProfileSelfTestView`; tag `selftest-verdict`).
 */
@Composable
fun ProfileSelfTestView() {
    val fails = ProfileSelfTestResult.result ?: LudusProfiles.selfTest().also {
        ProfileSelfTestResult.result = it
        LudusDebug.log(if (it.isEmpty()) "PROFILE SELFTEST PASS" else "PROFILE SELFTEST FAIL: ${it.joinToString(" | ")}")
    }
    Column(
        Modifier.fillMaxSize().background(Color.Black),
        verticalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        // .font(.headline) = 17 pt semibold; .font(.caption) = 12 pt — in the system sans at its real size
        // (sysFont is sized for emoji: 0.86×, which set these words a size small).
        fun sys(size: Float, w: FontWeight) = androidx.compose.ui.text.TextStyle(fontSize = androidx.compose.ui.unit.TextUnit(size, androidx.compose.ui.unit.TextUnitType.Sp),
            fontWeight = w, lineHeight = androidx.compose.ui.unit.TextUnit(size * 1.2f, androidx.compose.ui.unit.TextUnitType.Sp))
        LuText(if (fails.isEmpty()) "PROFILE SELFTEST PASS" else "PROFILE SELFTEST FAIL",
            sys(17f, FontWeight.SemiBold), Color.White, Modifier.testTag("selftest-verdict"))
        for (f in fails) LuText(f, sys(12f, FontWeight.Normal), Color.White, align = TextAlign.Center)
    }
}

/** Every name `Symbol` draws (Android only, LUDUS_SCREEN=symbols): a sheet to hold beside SF Symbols. */
private val galleryNames = listOf(
    "laurel.leading", "laurel.trailing", "sparkles", "sparkle", "lock.shield.fill", "exclamationmark.lock.fill",
    "arrow.right", "arrow.left", "arrow.up", "arrow.down", "heart.fill", "heart", "leaf.fill", "star.fill",
    "xmark", "checkmark", "questionmark", "play.fill", "forward.end.fill", "arrow.counterclockwise", "arrow.clockwise",
    "chevron.left", "chevron.right", "crown.fill", "seal.fill", "lock.fill", "building.columns.fill",
) + com.timpsonlyceum.ludus.core.extraNames.sorted()

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SymbolGalleryView() {
    FlowRow(Modifier.fillMaxSize().background(Color.White).verticalScroll(androidx.compose.foundation.rememberScrollState()).padding(top = 40.dp, start = 8.dp, end = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        // marked words on one line, unconstrained (Scriptorium's lesson word): every letter must draw
        androidx.compose.foundation.layout.Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            for ((w, st) in listOf("*c*up" to luSerif(34f, FontWeight.Bold), "*sh*ip" to luSerif(20f, FontWeight.Bold),
                    "*c*up" to luSerif(34f), "*c*up" to luSerif(34f, FontWeight.Black), "*k*ite" to luFont(34f))) {
                androidx.compose.foundation.text.BasicText(libMarked(w, 0x2a1608, 0xb2442e), style = st, maxLines = 1, softWrap = false)
            }
        }
        // The laurel card's headline at its width: iOS pushes out "Echo's" and "Rana's", not "Minerva's"/"Synonym".
        for (t in listOf("You won Echo's Cave!", "You won Rana's Editor!", "You won Minerva's Owl!", "You won Synonym Snake!")) {
            Box(Modifier.width(335.dp).background(Color(0xffdddddd))) {
                com.timpsonlyceum.ludus.core.LuText(t, com.timpsonlyceum.ludus.core.luSerif(32f, FontWeight.Black), Color.Black,
                    maxLines = 2, minimumScaleFactor = 0.6f, align = androidx.compose.ui.text.style.TextAlign.Center)
            }
        }
        for (n in galleryNames) {
            Box(Modifier.size(88.dp).background(Color(0xffeeeeee)), contentAlignment = Alignment.Center) {
                Symbol(n, 50f, Color.Black, Modifier.wrapContentSize().background(Color(0x22ff0000)), weight = FontWeight.Bold)
            }
        }
    }
}
