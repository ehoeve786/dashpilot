package com.softwiredtech.dashpilot.replay

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.softwiredtech.dashpilot.datasource.CanFilterSelector
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith

/** Background/foreground CAN filter switching with the decoder's real filter payloads (JNI). */
@RunWith(AndroidJUnit4::class)
class CanFilterSwitchTest {
    @Test fun switchesBetweenFullAndBackgroundFilters() {
        val decoder = Replay.decoder(InstrumentationRegistry.getInstrumentation().targetContext)
        try {
            val full = decoder.canFilterPayload()
            val small = decoder.backgroundCanFilterPayload()
            val s = CanFilterSelector()
            assertNull(s.setBackground(true))                  // no connection yet: nothing to write
            assertArrayEquals(small, s.setFilters(full, small)) // connects while off screen
            assertNull(s.setBackground(true))                  // no change, no write
            assertArrayEquals(full, s.setBackground(false))
            assertNull(s.setBackground(false))
            assertArrayEquals(small, s.setBackground(true))
            assertArrayEquals(full, s.setBackground(false))
        } finally {
            decoder.destroy()
        }
    }
}
