package com.softwiredtech.dashpilot.service

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.Manifest
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.IBinder
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import com.softwiredtech.dashpilot.MainActivity
import com.softwiredtech.dashpilot.R
import com.softwiredtech.dashpilot.datamodel.dash.DASH_PREFS_NAME
import com.softwiredtech.dashpilot.datasource.ConnectionStatus
import com.softwiredtech.dashpilot.datasource.DashKitBleManager
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow

/**
 * Keeps DashPilot running while a DashKit session is open and the app is not on screen, so the BLE link, its
 * keepalive and the Sport trip / park records (SportRecords) carry on. The app's session (ConnectionViewModel) starts
 * it and stops it when that session ends by the user's choice.
 *
 * It also runs on its own: BootReceiver starts it when the phone has booted (or the app was updated), and Android
 * restarts it (START_STICKY) if the system kills it. With no app session it holds a headless one
 * (DashKitBackgroundSession): autoConnect to the bonded DashKit, no screen. Swiping the app away from Recents hands
 * the session over to it instead of ending it; the notification's Stop action ends it. Opening the app takes the
 * link back (the DashKit has one connection slot). The notification reads like a car app's: "DashKit" and
 * Connected / Connecting / Disconnected, following the BLE link (setStatus).
 */
class DashKitLinkService : Service() {

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        // Promptly, whatever started us: boot, the app, or a sticky restart with a null intent.
        try {
            ServiceCompat.startForeground(
                this, NOTIFICATION_ID, notification(this),
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) ServiceInfo.FOREGROUND_SERVICE_TYPE_CONNECTED_DEVICE else 0,
            )
        } catch (e: Exception) {
            // No Bluetooth permission, or Android refused a foreground service right now.
            Log.w(TAG, "could not start in the foreground: ${e.javaClass.simpleName}")
            stopSelf()
            return START_NOT_STICKY
        }
        running = true
        if (intent?.action == ACTION_STOP) {
            Log.w(TAG, "stop reason=notification")
            appSessionActive = false
            stopSelf()
            return START_NOT_STICKY
        }
        // No app session (boot, a sticky restart, the app swiped away): hold the link ourselves.
        if (!appSessionActive && !holdOrWait()) {
            stopSelf()
            return START_NOT_STICKY
        }
        return START_STICKY
    }

    private var bluetoothReceiver: BroadcastReceiver? = null

    // Holds the bonded DashKit now, or waits for Bluetooth to come on. False when there is nothing to hold.
    private fun holdOrWait(): Boolean {
        val ctx = applicationContext
        skipReason(ctx)?.let {
            Log.w(TAG, "skip reason=$it")
            return false
        }
        if (isBluetoothOn(ctx)) startBackgroundSession(ctx) else waitForBluetooth()
        return true
    }

    // Bluetooth was off (often just after boot): wait for it in this running service, then hold the DashKit.
    private fun waitForBluetooth() {
        if (bluetoothReceiver != null) return
        Log.w(TAG, "waiting for Bluetooth to turn on")
        setStatus(this, ConnectionStatus.Disconnected)
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(context: Context, intent: Intent) {
                if (intent.getIntExtra(BluetoothAdapter.EXTRA_STATE, BluetoothAdapter.ERROR) != BluetoothAdapter.STATE_ON) return
                stopWaitingForBluetooth()
                if (appSessionActive) return
                Log.w(TAG, "Bluetooth on")
                if (!holdOrWait()) stopSelf()
            }
        }
        bluetoothReceiver = receiver
        // A system broadcast still reaches a not-exported receiver.
        ContextCompat.registerReceiver(
            this, receiver, IntentFilter(BluetoothAdapter.ACTION_STATE_CHANGED), ContextCompat.RECEIVER_NOT_EXPORTED,
        )
    }

    private fun stopWaitingForBluetooth() {
        val receiver = bluetoothReceiver ?: return
        bluetoothReceiver = null
        try { unregisterReceiver(receiver) } catch (_: IllegalArgumentException) {}
    }

    override fun onDestroy() {
        Log.w(TAG, "link service stopped")
        running = false
        stopWaitingForBluetooth()
        releaseBackgroundSession()
        runPendingAppRelease("service_stopped")
        super.onDestroy()
    }

    companion object {
        private const val TAG = "DashKitLinkService"
        private const val CHANNEL_ID = "dashkit_link"
        private const val NOTIFICATION_ID = 7101
        private const val ACTION_STOP = "com.softwiredtech.dashpilot.action.STOP_LINK_SERVICE"

        @Volatile private var appSessionActive = false

        // Handoff rule, both ways: make before break, and release = close only. The app and the headless session are
        // GATT clients of one BLE link and share the DashKit's per-connection state (CCCD, role, CAN filter,
        // compact), so the side that lets go only closes its client (DashKitBleManager.disconnect: gatt.close(),
        // never a CCCD disable, role, filter or compact write) and only once the other side is Connected. The side
        // taking over writes its own CCCD, role, compact and filter after it connects; the last writer wins.
        private const val HANDOFF_RELEASE_TIMEOUT_MS = 15_000L
        private val mainHandler = Handler(Looper.getMainLooper())
        // The app session handed off (app closed): closed once the headless session is Connected, or on timeout.
        @Volatile private var pendingAppRelease: (() -> Unit)? = null
        private val appReleaseTimeout = Runnable { runPendingAppRelease("timeout") }

        private fun runPendingAppRelease(reason: String) {
            mainHandler.post {
                val release = pendingAppRelease ?: return@post
                pendingAppRelease = null
                mainHandler.removeCallbacks(appReleaseTimeout)
                Log.w(TAG, "app session closed after hand off ($reason)")
                try { release() } catch (e: Exception) { Log.w(TAG, "app release failed: ${e.javaClass.simpleName}") }
            }
        }

        private val _headlessConnects = MutableSharedFlow<Unit>(extraBufferCapacity = 1)
        /** Each time the headless session gets its DashKit link up (the app shows an Error it can now clear). */
        val headlessConnects: SharedFlow<Unit> = _headlessConnects.asSharedFlow()

        /** The headless session is connected: the app session it took over from, if any, can close. */
        internal fun headlessConnected() {
            runPendingAppRelease("headless_connected")
            _headlessConnects.tryEmit(Unit)
        }
        @Volatile private var backgroundSession: DashKitBackgroundSession? = null

        @Volatile private var running = false
        @Volatile private var status: ConnectionStatus = ConnectionStatus.Connecting

        /** The DashKit link's state, shown as the notification's text while the service runs. */
        fun setStatus(context: Context, st: ConnectionStatus) {
            if (st == status) return
            status = st
            if (!running) return
            val ctx = context.applicationContext
            try {
                ctx.getSystemService(NotificationManager::class.java).notify(NOTIFICATION_ID, notification(ctx))
            } catch (e: SecurityException) {
                Log.w(TAG, "notification update refused")
            }
        }

        private fun notification(ctx: Context): Notification {
            val nm = ctx.getSystemService(NotificationManager::class.java)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && nm.getNotificationChannel(CHANNEL_ID) == null) {
                nm.createNotificationChannel(
                    NotificationChannel(CHANNEL_ID, ctx.getString(R.string.link_service_channel), NotificationManager.IMPORTANCE_LOW)
                        .apply { setShowBadge(false) }
                )
            }
            val open = PendingIntent.getActivity(
                ctx, 0,
                Intent(ctx, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP),
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
            )
            return NotificationCompat.Builder(ctx, CHANNEL_ID)
                .setSmallIcon(R.drawable.ic_notification_car)
                .setContentTitle(ctx.getString(R.string.link_service_title))
                .setContentText(ctx.getString(when (status) {
                    ConnectionStatus.Connected -> R.string.link_status_connected
                    ConnectionStatus.Connecting -> R.string.link_status_connecting
                    else -> R.string.link_status_disconnected
                }))
                .setContentIntent(open)
                .addAction(
                    0, ctx.getString(R.string.link_service_stop),
                    PendingIntent.getService(
                        ctx, 1,
                        Intent(ctx, DashKitLinkService::class.java).setAction(ACTION_STOP),
                        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
                    ),
                )
                .setOngoing(true)
                .setSilent(true)
                .setOnlyAlertOnce(true)
                .setCategory(NotificationCompat.CATEGORY_SERVICE)
                .setForegroundServiceBehavior(NotificationCompat.FOREGROUND_SERVICE_IMMEDIATE)
                .build()
        }

        /** The app opened a DashKit session: it takes the link, so any headless session lets go of it first. */
        fun start(context: Context) {
            appSessionActive = true
            runPendingAppRelease("app_reopened")
            // A headless session still waiting (autoConnect, no link) would race the app's direct connect: two
            // connection attempts to the DashKit, and the first link failed with reason 62 on the car. Let it go now;
            // only a connected one stays until the app is connected (make before break).
            if (backgroundSession?.isConnected == false && releaseBackgroundSession()) {
                Log.w(TAG, "headless session released at app start (it had no link)")
            }
            // Make before break: a headless session keeps the link until the app's own session is connected
            // (appSessionConnected). Both are GATT clients of this app on the same BLE link, so the app connects at
            // once instead of waiting for the DashKit to drop the link, advertise again and reconnect.
            bondedDashKit(context)  // saves its address for a boot with Bluetooth off
            status = ConnectionStatus.Connecting  // a new session; the BLE state follows through setStatus
            startService(context)
        }

        /** The user ended the session (Disconnect, a switch of source, a give-up): nothing keeps running. */
        fun stop(context: Context, reason: String = "app_session_ended") {
            Log.w(TAG, "stop reason=$reason")
            runPendingAppRelease("stop")
            appSessionActive = false
            releaseBackgroundSession()
            context.stopService(Intent(context, DashKitLinkService::class.java))
        }

        /** The app's session ends but the link should carry on headless. [releaseApp] closes the app's session; it
         * runs once the headless session is connected (make before break), or after a timeout, or at once if the
         * service cannot start. */
        fun handOff(context: Context, releaseApp: (() -> Unit)? = null) {
            Log.w(TAG, "hand off to headless session")
            appSessionActive = false
            if (releaseApp != null) {
                runPendingAppRelease("superseded")
                mainHandler.post {
                    pendingAppRelease = releaseApp
                    mainHandler.postDelayed(appReleaseTimeout, HANDOFF_RELEASE_TIMEOUT_MS)
                }
            }
            if (!startService(context)) runPendingAppRelease("service_refused")
        }

        /** Phone boot or app update: start with no app session. Returns false if there is nothing to hold or start. */
        fun startAtBoot(context: Context): Boolean {
            val skip = skipReason(context)
            if (skip != null) {
                Log.w(TAG, "boot: skip reason=$skip")
                return false
            }
            Log.w(TAG, "boot: start bluetooth=${if (isBluetoothOn(context)) "on" else "off"}")
            return startService(context)
        }

        /** Why there is nothing to hold or wait for, or null: with Bluetooth off, a saved DashKit is enough. */
        private fun skipReason(context: Context): String? {
            val on = isBluetoothOn(context)
            return when {
                !hasBluetoothPermission(context) -> "no_bluetooth_permission"
                on && bondedDashKit(context) == null -> "no_bonded_dashkit"
                !on && savedDashKitAddress(context) == null -> "bluetooth_off_no_saved_dashkit"
                else -> null
            }
        }

        /** Bluetooth permission and a bonded DashKit (Bluetooth on): a headless session could hold the link. */
        fun canHoldInBackground(context: Context): Boolean =
            hasBluetoothPermission(context) && bondedDashKit(context) != null

        /** Whether a headless session holds the DashKit (the app connects straight to it, joining that link). */
        fun hasBackgroundSession(): Boolean = backgroundSession != null

        /** Whether a headless session holds the DashKit link right now (its own GATT client connected). */
        fun headlessLinkUp(): Boolean = backgroundSession?.isConnected == true

        /** The app's session is connected: the headless one, if any, can let go (the link stays up). */
        fun appSessionConnected() {
            if (appSessionActive && releaseBackgroundSession()) Log.w(TAG, "headless session released after app connect")
        }

        /** Lets go of the DashKit if a headless session holds it. Returns whether there was one. */
        fun releaseBackgroundSession(): Boolean {
            val session = backgroundSession ?: return false
            backgroundSession = null
            session.stop()
            return true
        }

        private fun startService(context: Context): Boolean =
            try {
                ContextCompat.startForegroundService(context, Intent(context, DashKitLinkService::class.java))
                Log.w(TAG, "link service started")
                true
            } catch (e: Exception) {
                // Started from the background is refused on Android 12+ unless an exemption applies (boot does).
                Log.w(TAG, "start refused: ${e.javaClass.simpleName}")
                false
            }

        private fun startBackgroundSession(context: Context) {
            if (backgroundSession != null) return
            val device = bondedDashKit(context) ?: return
            val session = DashKitBackgroundSession(context)
            backgroundSession = session
            Log.w(TAG, "headless session: waiting for the DashKit")
            session.start(device) {
                // The link gave up (Bluetooth off, permission revoked): stop, rather than hold nothing.
                if (backgroundSession === session) {
                    backgroundSession = null
                    session.stop()
                    stop(context, "headless_link_gave_up")
                }
            }
        }

        private fun hasBluetoothPermission(context: Context): Boolean =
            Build.VERSION.SDK_INT < Build.VERSION_CODES.S ||
                (ContextCompat.checkSelfPermission(context, Manifest.permission.BLUETOOTH_CONNECT) == PackageManager.PERMISSION_GRANTED &&
                    ContextCompat.checkSelfPermission(context, Manifest.permission.BLUETOOTH_SCAN) == PackageManager.PERMISSION_GRANTED)

        private fun isBluetoothOn(context: Context): Boolean =
            context.getSystemService(BluetoothManager::class.java)?.adapter?.isEnabled == true

        // The bonded DashKit's address, saved while Bluetooth is on: the bonded list is empty while it is off.
        private fun savedDashKitAddress(context: Context): String? =
            context.getSharedPreferences(DASH_PREFS_NAME, Context.MODE_PRIVATE).getString(PREF_DASHKIT_ADDRESS, null)

        @android.annotation.SuppressLint("MissingPermission")
        private fun bondedDashKit(context: Context): BluetoothDevice? {
            if (!hasBluetoothPermission(context)) return null
            return DashKitBleManager.bondedDashKit(context)?.also { device ->
                val prefs = context.getSharedPreferences(DASH_PREFS_NAME, Context.MODE_PRIVATE)
                if (prefs.getString(PREF_DASHKIT_ADDRESS, null) != device.address) {
                    prefs.edit().putString(PREF_DASHKIT_ADDRESS, device.address).apply()
                }
            }
        }

        private const val PREF_DASHKIT_ADDRESS = "dashkit_address"
    }
}
