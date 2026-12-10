package com.oryn.terminal.ui

import android.app.KeyguardManager
import android.os.Build
import android.view.WindowManager
import androidx.activity.ComponentActivity

/** Only the input tests need real OS window focus. Never relax app window security. */
internal fun ComponentActivity.prepareForegroundInputTest() {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
        setShowWhenLocked(true)
        setTurnScreenOn(true)
    } else {
        @Suppress("DEPRECATION")
        window.addFlags(WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED or
            WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON)
    }
    window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
    getSystemService(KeyguardManager::class.java)?.requestDismissKeyguard(this, null)
}
