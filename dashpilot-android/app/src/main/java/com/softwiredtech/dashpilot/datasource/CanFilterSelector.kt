package com.softwiredtech.dashpilot.datasource

/**
 * Which CAN filter the DashKit should have: the full one on screen, the background subset off screen (when the
 * vehicle has one). Each call returns the payload to write now, or null when the DashKit already has the right one.
 * Plain logic, kept out of DashKitDataSource so tests can drive it without a BLE link.
 */
class CanFilterSelector {
    @Volatile private var full = ByteArray(0)
    @Volatile private var small = ByteArray(0)
    @Volatile var background = false
        private set

    /** The filters for this connection (after notifications are on). Returns the one to write; null if [full] is empty. */
    @Synchronized fun setFilters(full: ByteArray, background: ByteArray): ByteArray? {
        this.full = full
        this.small = background
        return current()
    }

    /** The app went to the background (true) or came back (false). Null if nothing changed or no filter is set yet. */
    @Synchronized fun setBackground(bg: Boolean): ByteArray? {
        if (background == bg) return null
        background = bg
        return current()
    }

    fun isBackgroundPayload(payload: ByteArray): Boolean = small.isNotEmpty() && payload === small

    private fun current(): ByteArray? {
        if (full.isEmpty()) return null
        return if (background && small.isNotEmpty()) small else full
    }
}
