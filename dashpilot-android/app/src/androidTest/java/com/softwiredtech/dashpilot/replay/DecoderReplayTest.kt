package com.softwiredtech.dashpilot.replay

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.softwiredtech.dashpilot.vehicle.CanFrameDecoder
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/** The recorded drive through the real JNI decoder (C++ BLE parsing, DBCs from the app's assets, Kotlin mapping). */
@RunWith(AndroidJUnit4::class)
class DecoderReplayTest {
    private lateinit var decoder: CanFrameDecoder
    private val drive = Replay.fixture()

    @Before fun setUp() {
        decoder = Replay.decoder(InstrumentationRegistry.getInstrumentation().targetContext)
    }

    @After fun tearDown() = decoder.destroy()

    @Test fun recordedDriveDecodes() {
        val cs = Replay.decode(decoder, drive)
        assertEquals(60f, cs.egoSpeed, 0.01f)
        assertEquals(4f, cs.gear, 0f)                       // D
        assertTrue(cs.adasOn)                                 // TACC
        assertFalse(cs.autosteerActive)
        assertEquals(59.4f, cs.accSetSpeed, 0.05f)
        assertEquals(54.12f, cs.nominalEnergyRemaining, 0.01f)
        assertEquals(55.38f, cs.fullPackEnergy, 0.01f)
        assertEquals(16f, cs.cabinTemp, 0.01f)
        assertEquals(1f, cs.hvacPowerState, 0f)
        assertEquals(11f, cs.hvacFanLevel, 0f)               // auto
        assertEquals(2.80f, cs.tpmsPressureFL, 0.001f)
        assertEquals(2.85f, cs.tpmsPressureRR, 0.001f)
        assertFalse(cs.commaConnected)
    }

    @Test fun commaStatesDecode() {
        Replay.decode(decoder, drive)
        var cs = Replay.decode(decoder, drive + Replay.dashkitComma + Replay.commaChill)
        assertTrue(cs.commaConnected)
        assertTrue(cs.selfdriveActive)
        assertFalse(cs.experimentalMode)
        assertEquals(90f, cs.accSetSpeed, 0f)

        cs = Replay.decode(decoder, drive + Replay.dashkitComma + Replay.commaExperimental)
        assertTrue(cs.commaConnected && cs.selfdriveActive && cs.experimentalMode)

        // The DashKit stops reporting the comma: 2.5 s later it no longer counts, back to the car's TACC.
        Thread.sleep(2700)
        cs = Replay.decode(decoder, drive)
        assertFalse(cs.commaConnected)
        assertFalse(cs.selfdriveActive)
        assertTrue(cs.adasOn)

        cs = Replay.decode(decoder, drive + Replay.autosteerActive)
        assertTrue(cs.autosteerActive)
    }

    @Test fun canFiltersCoverTheDriveAndTheBackgroundSetIsSmaller() {
        val full = decoder.canFilterPayload()
        val background = decoder.backgroundCanFilterPayload()
        assertTrue(full.isNotEmpty())
        assertTrue(background.isNotEmpty())
        assertTrue(background.size < full.size)
    }
}
