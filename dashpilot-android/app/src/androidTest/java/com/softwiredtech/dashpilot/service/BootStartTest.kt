package com.softwiredtech.dashpilot.service

import android.Manifest
import android.app.ActivityManager
import android.bluetooth.BluetoothManager
import android.content.Context
import android.content.Intent
import androidx.activity.ComponentActivity
import androidx.core.content.edit
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.softwiredtech.dashpilot.datamodel.dash.DASH_PREFS_NAME
import org.junit.After
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/**
 * BootReceiver and DashKitLinkService.startAtBoot on a phone with no DashKit: what boot starts with nothing set up,
 * with a saved DashKit while Bluetooth is off (the service starts and waits for Bluetooth), and other broadcasts.
 * The receiver is called directly: a real BOOT_COMPLETED is a protected broadcast the test cannot send.
 */
@RunWith(AndroidJUnit4::class)
class BootStartTest {
    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val context: Context = instrumentation.targetContext
    private val prefs get() = context.getSharedPreferences(DASH_PREFS_NAME, Context.MODE_PRIVATE)

    @Before fun setUp() {
        // Granting does not restart the app (revoking would kill this process too).
        for (p in listOf(Manifest.permission.BLUETOOTH_CONNECT, Manifest.permission.BLUETOOTH_SCAN, Manifest.permission.POST_NOTIFICATIONS)) {
            instrumentation.uiAutomation.grantRuntimePermission(context.packageName, p)
        }
        prefs.edit(commit = true) { remove(PREF_DASHKIT_ADDRESS) }
        stopService()
        setBluetooth(false)
    }

    @After fun tearDown() {
        stopService()
        prefs.edit(commit = true) { remove(PREF_DASHKIT_ADDRESS) }
        setBluetooth(true)
    }

    @Test fun bootWithNothingSetUpStartsNothing() {
        boot(Intent.ACTION_BOOT_COMPLETED)
        Thread.sleep(1000)
        assertFalse(serviceRunning())
    }

    @Test fun otherBroadcastsAreIgnored() {
        prefs.edit(commit = true) { putString(PREF_DASHKIT_ADDRESS, SAVED_ADDRESS) }
        boot(Intent.ACTION_SCREEN_ON)
        Thread.sleep(1000)
        assertFalse(serviceRunning())
    }

    @Test fun bootWithSavedDashKitWaitsForBluetooth() {
        assumeTrue("Bluetooth could not be turned off on this device", !bluetoothOn())
        prefs.edit(commit = true) { putString(PREF_DASHKIT_ADDRESS, SAVED_ADDRESS) }
        // At a real boot the app may start a foreground service from the background; in a test it needs to be on screen.
        ActivityScenario.launch(ComponentActivity::class.java).use {
            boot(Intent.ACTION_BOOT_COMPLETED)
            assertTrue("link service did not start", waitUntil { serviceRunning() })
            Thread.sleep(1000)
            assertTrue("link service stopped while waiting for Bluetooth", serviceRunning())
            DashKitLinkService.stop(context, "test")
            assertTrue("link service did not stop", waitUntil { !serviceRunning() })
        }
    }

    private fun boot(action: String) = BootReceiver().onReceive(context, Intent(action))

    private fun stopService() {
        DashKitLinkService.stop(context, "test")
        waitUntil { !serviceRunning() }
    }

    @Suppress("DEPRECATION")  // still returns this app's own services
    private fun serviceRunning(): Boolean =
        context.getSystemService(ActivityManager::class.java).getRunningServices(Int.MAX_VALUE)
            .any { it.service.className == DashKitLinkService::class.java.name }

    private fun bluetoothOn() = context.getSystemService(BluetoothManager::class.java)?.adapter?.isEnabled == true

    private fun setBluetooth(on: Boolean) {
        if (context.getSystemService(BluetoothManager::class.java)?.adapter == null) return
        instrumentation.uiAutomation.executeShellCommand("svc bluetooth ${if (on) "enable" else "disable"}").close()
        waitUntil(10_000) { bluetoothOn() == on }
    }

    private fun waitUntil(timeoutMs: Long = 5_000, cond: () -> Boolean): Boolean {
        val end = System.currentTimeMillis() + timeoutMs
        while (System.currentTimeMillis() < end) {
            if (cond()) return true
            Thread.sleep(100)
        }
        return cond()
    }

    private companion object {
        const val PREF_DASHKIT_ADDRESS = "dashkit_address"  // DashKitLinkService's key for the saved DashKit
        const val SAVED_ADDRESS = "00:11:22:33:44:55"
    }
}
