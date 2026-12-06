package com.timpson.sounditout

import android.app.Activity
import android.app.Application
import android.os.Bundle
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

    /** RootView's onAppear has run in this process. False again after process death,
     *  when Android restores the activity into a fresh process (see MainActivity). */
    var appeared = false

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

        // iOS suspends the app when it leaves the screen, so a prompt never carries on
        // from the pocket. Android keeps running: silence the voice when the last
        // activity stops, and let it finish what it was cut off from when one starts
        // again. A rotation (stop, then start) is not leaving.
        registerActivityLifecycleCallbacks(object : ActivityLifecycleCallbacks {
            private var started = 0
            override fun onActivityStarted(a: Activity) { if (started++ == 0) Voice.foreground() }
            override fun onActivityStopped(a: Activity) {
                started = maxOf(0, started - 1)
                if (started == 0 && !a.isChangingConfigurations) Voice.background()
            }
            override fun onActivityCreated(a: Activity, b: Bundle?) {}
            override fun onActivityResumed(a: Activity) {}
            override fun onActivityPaused(a: Activity) {}
            override fun onActivitySaveInstanceState(a: Activity, b: Bundle) {}
            override fun onActivityDestroyed(a: Activity) {}
        })
    }
}
