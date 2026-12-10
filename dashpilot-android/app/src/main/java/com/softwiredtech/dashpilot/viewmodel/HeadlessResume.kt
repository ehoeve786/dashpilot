package com.softwiredtech.dashpilot.viewmodel

import com.softwiredtech.dashpilot.datasource.ConnectionStatus
import com.softwiredtech.dashpilot.datasource.DataSourceType

/**
 * HANDOFF TODO 0c: the app's DashKit session gave up and shows an Error, then the headless session (DashKitLinkService)
 * got the link back. The app then rejoins that link on its own instead of waiting for Retry; if that connect fails,
 * the Error comes back. Only while the app is on screen: in the background the next foreground reconnects anyway.
 */
object HeadlessResume {
    fun shouldResume(status: ConnectionStatus, sourceType: String?, inForeground: Boolean): Boolean =
        status is ConnectionStatus.Error && sourceType == DataSourceType.DASHKIT && inForeground
}
