package dev.helix

import android.view.WindowManager
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.*
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk=[35])
class LaunchFlowTest {
    private val app get() = RuntimeEnvironment.getApplication() as HelixApp
    @Test fun setupPersistsButAnimationAndLaunchAttemptAreSessionState() {
        val state = LaunchState(app)
        assertEquals(SetupStep.INTRO,state.step)
        state.step=SetupStep.PRIVACY
        state.autoConnect=false
        assertTrue(state.finish())
        state.brandDone=true
        state.liveAttempted=true
        val reopened=LaunchState(app)
        assertTrue(reopened.complete)
        assertFalse(reopened.autoConnect)
        assertFalse(reopened.brandDone)
        assertFalse(reopened.liveAttempted)
        reopened.autoConnect(true)
        assertTrue(LaunchState(app).autoConnect)
    }
    @Test fun screenshotsAreAllowedAndAmbiguousNamesDoNotAutoSelect() {
        val host=Robolectric.buildActivity(MainActivity::class.java).setup()
        assertEquals(0,host.get().window.attributes.flags and WindowManager.LayoutParams.FLAG_SECURE)
        assertTrue(isHelioName("  AMAZFIT   HELIO STRAP "))
        assertTrue(isHelioName("Amazefit Helio Strap"))
        assertFalse(isHelioName("Amazfit Balance"))
        assertFalse(isHelioName("Amazfit Helio Strap impostor"))
        val adapter=app.getSystemService(android.bluetooth.BluetoothManager::class.java).adapter
        val a=Candidate(adapter.getRemoteDevice("02:00:00:00:00:01"),"Synthetic",true)
        val b=Candidate(adapter.getRemoteDevice("02:00:00:00:00:02"),"Synthetic",true)
        assertSame(a,uniqueHelio(listOf(a)))
        assertNull(uniqueHelio(listOf(a,b)))
        host.pause().stop().destroy()
    }
}
