package com.timpsonlyceum.ludus

import android.app.Application
import com.timpsonlyceum.ludus.core.Ludus

class LudusApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        Ludus.install(this)
    }
}
