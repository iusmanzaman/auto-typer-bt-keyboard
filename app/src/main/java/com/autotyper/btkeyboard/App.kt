package com.autotyper.btkeyboard

import android.app.Application

/**
 * Holds a single process-wide HidKeyboard so the BT registration and
 * connection survive navigation between screens (Main / Edit / Connection).
 */
class App : Application() {
    lateinit var keyboard: HidKeyboard
        private set

    override fun onCreate() {
        super.onCreate()
        keyboard = HidKeyboard(this)
        // Auto-reconnect to the last device we successfully connected to.
        keyboard.autoConnectAddress = Prefs.lastDevice(this)
    }
}
