package com.softwiredtech.dashpilot.ui.controls

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Air
import androidx.compose.material.icons.rounded.EvStation
import androidx.compose.material.icons.rounded.Flip
import androidx.compose.material.icons.rounded.Inbox
import androidx.compose.material.icons.rounded.MeetingRoom
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.softwiredtech.dashpilot.ble.DashKitFeatures
import com.softwiredtech.dashpilot.ble.VehicleControl
import com.softwiredtech.dashpilot.datasource.DashKitBleManager
import com.softwiredtech.dashpilot.ui.theme.AccentColor
import com.softwiredtech.dashpilot.ui.theme.DarkColors
import androidx.compose.ui.res.stringResource
import com.softwiredtech.dashpilot.R

/**
 * Which toggle controls are on, by control id. There is no readback from the
 * car, so this is shared in-memory between the Controls and Home screens and
 * reset per run.
 */
object ControlsState {
    val active = mutableStateMapOf<String, Boolean>()
}

/** Categories change presentation only; command IDs and gesture codes stay stable. */
enum class ControlCategory(val titleRes: Int, val icon: ImageVector) {
    DOORS(R.string.commands_category_doors, Icons.Rounded.MeetingRoom),
    STORAGE(R.string.commands_category_storage, Icons.Rounded.Inbox),
    MIRRORS(R.string.commands_category_mirrors, Icons.Rounded.Flip),
    CLIMATE(R.string.commands_category_climate, Icons.Rounded.Air),
    BATTERY_CHARGING(R.string.commands_category_battery_charging, Icons.Rounded.EvStation)
}

/**
 * A single vehicle control. [label] and [active] are read lazily so they
 * reflect the latest [ControlsState] each recomposition.
 */
data class ControlAction(
    val id: String,
    val category: ControlCategory,
    val icon: ImageVector,
    val label: () -> String,
    val active: () -> Boolean,
    // Action code sent to the firmware when this control is bound to a
    // multi-finger infotainment gesture (g_feature_taps in the firmware's
    // features.c), or GESTURE_ACTION_NONE if it can't be bound.
    val gestureValue: Int,
    // Nullable manager: when null (e.g. debug testing without a DashKit) the
    // command is simulated — toggle state still flips, momentary actions no-op.
    val perform: (DashKitBleManager?) -> Unit
)

/** The controls on the Controls and Home screens: the commands in dashkit-features.json. */
val vehicleControls: List<ControlAction> = DashKitFeatures.commands.mapNotNull { command ->
    val category = ControlCategory.entries.firstOrNull { it.name.equals(command.category, ignoreCase = true) }
        ?: return@mapNotNull null
    val isOn = { ControlsState.active[command.id] == true }
    ControlAction(
        id = command.id,
        category = category,
        icon = featureIcon(command.icon) ?: category.icon,
        label = { if (isOn()) command.activeTitle ?: command.title else command.title },
        active = isOn,
        gestureValue = command.gesture ?: VehicleControl.GESTURE_ACTION_NONE,
        perform = { manager ->
            if (command.activeTitle == null) {
                manager?.let { VehicleControl.send(it, command.opcode, command.value) }
            } else {
                val on = isOn()
                if (manager == null || VehicleControl.send(
                        manager,
                        if (on) command.activeOpcode else command.opcode,
                        if (on) command.activeValue else command.value
                    )
                ) {
                    ControlsState.active[command.id] = !on
                }
            }
        }
    )
}

/**
 * The icon a row in dashkit-features.json names: a Material rounded icon
 * ("WaterDrop") or one of [VehicleIcons]. Looked up by name, so
 * proguard-rules.pro keeps the rounded icons.
 */
fun featureIcon(name: String): ImageVector? = when (name) {
    "Frunk" -> VehicleIcons.Frunk
    "Trunk" -> VehicleIcons.Trunk
    else -> runCatching {
        Class.forName("androidx.compose.material.icons.rounded.${name}Kt")
            .getMethod("get$name", Icons.Rounded::class.java)
            .invoke(null, Icons.Rounded) as ImageVector
    }.getOrNull()
}

/** Looks up a control by id, or null if [id] is null/unknown. */
fun controlById(id: String?): ControlAction? =
    id?.let { wanted -> vehicleControls.firstOrNull { it.id == wanted } }

/**
 * Reusable control button shared by the Controls and Home screens. Tap fires
 * [onClick]; an optional [onLongClick] toggles the pin. Shows a pin badge when
 * [pinned] and dims when not [enabled].
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun ControlActionButton(
    action: ControlAction,
    pinned: Boolean,
    enabled: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
    onLongClick: (() -> Unit)? = null
) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(56.dp)
            .clip(RoundedCornerShape(16.dp))
            .alpha(if (enabled) 1f else 0.5f)
            .background(if (action.active()) AccentColor else DarkColors.Surface)
            // Long-press (pin toggle) stays available even when disconnected so
            // pinning can be tested without a DashKit; tap still only fires the
            // control when [enabled].
            .combinedClickable(
                enabled = enabled || onLongClick != null,
                onClick = { if (enabled) onClick() },
                onLongClick = onLongClick
            )
            .padding(horizontal = 16.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.CenterStart),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .background(
                        Color.White.copy(alpha = if (action.active()) 0.18f else 0.08f),
                        RoundedCornerShape(10.dp)
                    ),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = action.icon,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(20.dp)
                )
            }
            Spacer(modifier = Modifier.size(12.dp))
            Text(
                text = action.label(),
                color = Color.White,
                fontSize = 16.sp,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.weight(1f)
            )
        }
        if (pinned) {
            Icon(
                imageVector = Icons.Rounded.PushPin,
                contentDescription = stringResource(R.string.control_pinned_cd),
                tint = Color.White,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(top = 6.dp)
                    .size(16.dp)
            )
        }
    }
}
