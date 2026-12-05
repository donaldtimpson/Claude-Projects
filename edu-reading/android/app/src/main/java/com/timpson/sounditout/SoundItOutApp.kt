package com.timpson.sounditout

import android.app.Application
import com.timpson.sounditout.core.DrawingStore
import com.timpson.sounditout.core.PhotoCredit
import com.timpson.sounditout.core.PrefsStore
import com.timpson.sounditout.core.Profiles
import com.timpson.sounditout.core.Progress
import com.timpson.sounditout.core.ReadingContent
import com.timpson.sounditout.core.Settings
import com.timpson.sounditout.core.Voice
import com.timpson.sounditout.ui.Pictures
import com.timpson.sounditout.ui.theme.LetterFit
import com.timpson.sounditout.ui.theme.Skin

/**
 * Owns the app-wide objects (the @State in SoundItOutApp.swift): content, the
 * three observable stores, the voice, the drawing store. MainActivity provides
 * them to Compose as CompositionLocals.
 */
class SoundItOutApp : Application() {
    lateinit var progress: Progress; private set
    lateinit var settings: Settings; private set
    lateinit var profiles: Profiles; private set

    override fun onCreate() {
        super.onCreate()
        ReadingContent.load(this)
        PhotoCredit.load(this)
        Pictures.init(this)
        LetterFit.init(this)
        Voice.init(this)
        DrawingStore.shared.dir = filesDir

        val store = PrefsStore(this)
        Skin.live.load(store)
        settings = Settings(store)
        profiles = Profiles(store)
        progress = Progress(store)
    }
}
