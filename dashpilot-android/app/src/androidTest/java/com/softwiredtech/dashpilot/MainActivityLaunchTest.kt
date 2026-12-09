package com.softwiredtech.dashpilot

import androidx.lifecycle.Lifecycle
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

/** A cold start of the app's launcher activity: it comes up and stays up (a crash fails the run). */
@RunWith(AndroidJUnit4::class)
class MainActivityLaunchTest {
    @Test fun launchesAndStaysUp() {
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            Thread.sleep(5000)  // first composition, onboarding, any permission dialog
            // A system permission dialog pauses the activity, so STARTED, not RESUMED.
            assertTrue(scenario.state.isAtLeast(Lifecycle.State.STARTED))
            scenario.onActivity { assertFalse(it.isFinishing) }
        }
    }
}
