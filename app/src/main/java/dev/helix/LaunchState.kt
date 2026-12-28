package dev.helix

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.compose.runtime.*

enum class SetupStep { INTRO, PRIVACY, HEALTH, BLUETOOTH, COMPLETE }
class LaunchState(app: Application) : AndroidViewModel(app) {
    private val prefs = app.getSharedPreferences("setup", 0)
    var step by mutableStateOf(if (prefs.getBoolean("complete", false)) SetupStep.COMPLETE else SetupStep.INTRO)
    var brandDone by mutableStateOf(false)
    var liveAttempted = false
    var pendingHistory = false
    var autoConnect by mutableStateOf(prefs.getBoolean("autoConnect", true))
    val complete get() = step == SetupStep.COMPLETE
    fun finish(): Boolean {
        val saved = prefs.edit().putBoolean("complete", true).putBoolean("autoConnect", autoConnect).commit()
        if (saved) step = SetupStep.COMPLETE
        return saved
    }
    // Keep commit's Boolean result so a failed durable write cannot change the visible preference.
    @android.annotation.SuppressLint("UseKtx")
    fun autoConnect(enabled: Boolean) {
        if (prefs.edit().putBoolean("autoConnect", enabled).commit()) autoConnect = enabled
    }
}
