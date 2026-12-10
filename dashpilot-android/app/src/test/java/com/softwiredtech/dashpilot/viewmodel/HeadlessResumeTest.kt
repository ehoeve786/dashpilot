package com.softwiredtech.dashpilot.viewmodel

import com.softwiredtech.dashpilot.datasource.ConnectionStatus
import com.softwiredtech.dashpilot.datasource.DataSourceType
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class HeadlessResumeTest {
    private val error = ConnectionStatus.Error("DashKit not found")

    @Test fun errorOnScreenWithDashKitRejoins() {
        assertTrue(HeadlessResume.shouldResume(error, DataSourceType.DASHKIT, inForeground = true))
    }

    @Test fun inTheBackgroundItWaitsForTheNextForeground() {
        assertFalse(HeadlessResume.shouldResume(error, DataSourceType.DASHKIT, inForeground = false))
    }

    @Test fun noErrorNothingToClear() {
        for (st in listOf(ConnectionStatus.Connected, ConnectionStatus.Connecting, ConnectionStatus.Disconnected)) {
            assertFalse(HeadlessResume.shouldResume(st, DataSourceType.DASHKIT, inForeground = true))
        }
    }

    @Test fun otherSourcesAreLeftAlone() {
        assertFalse(HeadlessResume.shouldResume(error, DataSourceType.DEMO, inForeground = true))
        assertFalse(HeadlessResume.shouldResume(error, null, inForeground = true))
    }
}
