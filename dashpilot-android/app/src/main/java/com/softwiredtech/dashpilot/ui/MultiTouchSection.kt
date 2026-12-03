package com.softwiredtech.dashpilot.ui

import android.content.Context
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ArrowDropDown
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.softwiredtech.dashpilot.R
import com.softwiredtech.dashpilot.api.HomeAssistantWebhooks
import kotlinx.coroutines.launch
import com.softwiredtech.dashpilot.ui.controls.controlById
import com.softwiredtech.dashpilot.ui.controls.vehicleControls
import com.softwiredtech.dashpilot.ui.theme.AccentColor
import com.softwiredtech.dashpilot.ui.theme.DarkColors

// Firmware MULTI_FINGER_MIN/MAX_FINGERS.
private val FINGER_COUNTS = 3..5

@Composable
internal fun MultiTouchSection(
    fingerActions: Map<Int, String>,
    onSetFingerAction: (fingers: Int, id: String?) -> Unit,
    onChangeFingerCount: (from: Int, to: Int) -> Unit,
    onRemoveFingerAction: (fingers: Int) -> Unit
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        SectionLabel(stringResource(R.string.automations_multitouch_title))
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = stringResource(R.string.automations_multitouch_subtitle),
            color = DarkColors.TextMuted,
            fontSize = 13.sp,
            modifier = Modifier.padding(start = 4.dp)
        )
        Spacer(modifier = Modifier.height(12.dp))

        val usedCounts = fingerActions.keys
        fingerActions.toSortedMap().forEach { (fingers, controlId) ->
            val fingerOptions = FINGER_COUNTS.filter { it == fingers || it !in usedCounts }
                .filter { controlId != HomeAssistantWebhooks.CONTROL_ID || it in HomeAssistantWebhooks.FINGER_COUNTS }
            FingerActionRow(
                fingers = fingers,
                controlId = controlId,
                fingerOptions = fingerOptions,
                onFingerCountChange = { onChangeFingerCount(fingers, it) },
                onActionChange = { onSetFingerAction(fingers, it) },
                onRemove = { onRemoveFingerAction(fingers) }
            )
            Spacer(modifier = Modifier.height(12.dp))
        }

        val nextFree = FINGER_COUNTS.firstOrNull { it !in usedCounts }
        if (nextFree != null) {
            AddTriggerButton(
                onClick = { onSetFingerAction(nextFree, vehicleControls.first().id) }
            )
        }
    }
}

@Composable
private fun FingerActionRow(
    fingers: Int,
    controlId: String,
    fingerOptions: List<Int>,
    onFingerCountChange: (Int) -> Unit,
    onActionChange: (String) -> Unit,
    onRemove: () -> Unit
) {
    val isHomeAssistant = controlId == HomeAssistantWebhooks.CONTROL_ID
    // Home Assistant is offered on 3 and 4 fingers only: a 5-finger hold is the DashKit's factory reset.
    val actionOptions = vehicleControls.map { it.id } +
        if (fingers in HomeAssistantWebhooks.FINGER_COUNTS) listOf(HomeAssistantWebhooks.CONTROL_ID) else emptyList()
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(DarkColors.Surface, RoundedCornerShape(16.dp))
            .padding(horizontal = 12.dp, vertical = 10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            DropdownPicker(
                selectedLabel = fingers.toString(),
                options = fingerOptions,
                optionLabel = { it.toString() },
                onSelect = onFingerCountChange
            )
            Spacer(modifier = Modifier.size(6.dp))
            Text(text = stringResource(R.string.automations_fingers), color = DarkColors.TextMuted, fontSize = 14.sp)
            Spacer(modifier = Modifier.size(10.dp))
            Text(text = stringResource(R.string.automations_action), color = DarkColors.TextMuted, fontSize = 14.sp)
            Spacer(modifier = Modifier.size(6.dp))
            DropdownPicker(
                selectedLabel = actionLabel(controlId),
                options = actionOptions,
                optionLabel = { actionLabel(it) },
                onSelect = { onActionChange(it) },
                modifier = Modifier.weight(1f)
            )
            IconButton(onClick = onRemove) {
                Icon(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = stringResource(R.string.automations_remove),
                    tint = DarkColors.TextMuted,
                    modifier = Modifier.size(20.dp)
                )
            }
        }
        if (isHomeAssistant) {
            Spacer(modifier = Modifier.height(10.dp))
            HomeAssistantWebhookEditor(fingers)
        }
    }
}

@Composable
private fun actionLabel(controlId: String): String =
    if (controlId == HomeAssistantWebhooks.CONTROL_ID) {
        stringResource(R.string.automations_ha_action)
    } else {
        controlById(controlId)?.let { stringResource(it.labelRes()) } ?: controlId
    }

/**
 * Name and webhook URL for a Home Assistant binding. The URL is validated (https, /api/webhook/<id>), encrypted on
 * save and only ever shown masked afterwards; Replace enters a new one, it never shows the stored one.
 */
@Composable
private fun HomeAssistantWebhookEditor(fingers: Int) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var saved by remember(fingers) { mutableStateOf(HomeAssistantWebhooks.saved(context, fingers)) }
    var editing by remember(fingers) { mutableStateOf(saved == null) }
    var nameDraft by remember(fingers) { mutableStateOf(saved?.label.orEmpty()) }
    var urlDraft by remember(fingers) { mutableStateOf("") }
    var urlInvalid by remember(fingers) { mutableStateOf(false) }
    var testing by remember(fingers) { mutableStateOf(false) }

    val fieldColors = OutlinedTextFieldDefaults.colors(
        unfocusedTextColor = Color.White,
        focusedTextColor = Color.White,
        unfocusedBorderColor = DarkColors.Border,
        focusedBorderColor = Color.White,
        cursorColor = Color.White,
        focusedLabelColor = Color.White,
        unfocusedLabelColor = DarkColors.TextMuted,
    )

    if (editing) {
        OutlinedTextField(
            value = nameDraft,
            onValueChange = { nameDraft = it.take(40) },
            label = { Text(stringResource(R.string.automations_ha_name)) },
            placeholder = { Text(stringResource(R.string.automations_ha_name_hint), color = DarkColors.TextSubtle) },
            singleLine = true,
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
            shape = RoundedCornerShape(12.dp),
            colors = fieldColors,
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(modifier = Modifier.height(8.dp))
        OutlinedTextField(
            value = urlDraft,
            onValueChange = {
                urlDraft = it.trim()
                urlInvalid = false
            },
            label = { Text(stringResource(R.string.automations_ha_url)) },
            placeholder = {
                Text("https://example.ui.nabu.casa/api/webhook/…", color = DarkColors.TextSubtle)
            },
            singleLine = true,
            isError = urlInvalid,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri, imeAction = ImeAction.Done),
            shape = RoundedCornerShape(12.dp),
            colors = fieldColors,
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = stringResource(
                if (urlInvalid) R.string.automations_ha_url_invalid else R.string.automations_ha_url_help
            ),
            color = if (urlInvalid) DarkColors.Error else DarkColors.TextMuted,
            fontSize = 13.sp
        )
        Spacer(modifier = Modifier.height(8.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Button(
                onClick = {
                    if (HomeAssistantWebhooks.save(context, fingers, nameDraft, urlDraft)) {
                        urlDraft = ""
                        saved = HomeAssistantWebhooks.saved(context, fingers)
                        editing = false
                    } else {
                        urlInvalid = true
                    }
                },
                enabled = urlDraft.isNotEmpty(),
                colors = ButtonDefaults.buttonColors(containerColor = AccentColor, contentColor = Color.White)
            ) {
                Text(stringResource(R.string.automations_ha_save), fontSize = 15.sp)
            }
            if (saved != null) {
                Spacer(modifier = Modifier.size(8.dp))
                OutlinedButton(onClick = {
                    urlDraft = ""
                    urlInvalid = false
                    nameDraft = saved?.label.orEmpty()
                    editing = false
                }) {
                    Text(stringResource(R.string.automations_ha_cancel), color = Color.White, fontSize = 15.sp)
                }
            }
        }
    } else {
        val current = saved
        if (current != null) {
            Text(
                text = current.label.ifBlank { stringResource(R.string.automations_ha_action) },
                color = Color.White,
                fontSize = 15.sp,
                fontWeight = FontWeight.SemiBold
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = current.maskedUrl,
                color = DarkColors.TextMuted,
                fontSize = 13.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.height(8.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Button(
                    onClick = {
                        testing = true
                        scope.launch {
                            val result = HomeAssistantWebhooks.fire(context, fingers)
                            testing = false
                            Toast.makeText(context, homeAssistantResultText(context, result), Toast.LENGTH_SHORT).show()
                        }
                    },
                    enabled = !testing,
                    colors = ButtonDefaults.buttonColors(containerColor = AccentColor, contentColor = Color.White)
                ) {
                    Text(stringResource(R.string.automations_ha_test), fontSize = 15.sp)
                }
                Spacer(modifier = Modifier.size(8.dp))
                OutlinedButton(onClick = {
                    nameDraft = current.label
                    urlDraft = ""
                    editing = true
                }) {
                    Text(stringResource(R.string.automations_ha_replace), color = Color.White, fontSize = 15.sp)
                }
            }
        }
    }
}

/** Toast text for a webhook call; shared with the tap handler in ConnectionViewModel. */
internal fun homeAssistantResultText(context: Context, result: HomeAssistantWebhooks.Result): String =
    when (result) {
        is HomeAssistantWebhooks.Result.Sent -> context.getString(R.string.automations_ha_sent)
        is HomeAssistantWebhooks.Result.HttpError ->
            context.getString(R.string.automations_ha_http_error, result.code)
        is HomeAssistantWebhooks.Result.Failed -> context.getString(R.string.automations_ha_failed)
        HomeAssistantWebhooks.Result.NotSet -> context.getString(R.string.automations_ha_not_set)
    }

@Composable
private fun <T> DropdownPicker(
    selectedLabel: String,
    options: List<T>,
    optionLabel: @Composable (T) -> String,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier
) {
    var expanded by remember { mutableStateOf(false) }
    Box(modifier = modifier) {
        Row(
            modifier = Modifier
                .clip(RoundedCornerShape(10.dp))
                .background(DarkColors.Background)
                .clickable { expanded = true }
                .padding(start = 12.dp, end = 6.dp, top = 10.dp, bottom = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = selectedLabel,
                color = Color.White,
                fontSize = 15.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f, fill = false)
            )
            Icon(
                imageVector = Icons.Rounded.ArrowDropDown,
                contentDescription = null,
                tint = DarkColors.TextMuted,
                modifier = Modifier.size(20.dp)
            )
        }
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            options.forEach { option ->
                DropdownMenuItem(
                    text = { Text(optionLabel(option)) },
                    onClick = {
                        onSelect(option)
                        expanded = false
                    }
                )
            }
        }
    }
}

@Composable
private fun AddTriggerButton(onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 8.dp, horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = Icons.Rounded.Add,
            contentDescription = stringResource(R.string.automations_add_trigger),
            tint = AccentColor,
            modifier = Modifier.size(22.dp)
        )
        Spacer(modifier = Modifier.size(8.dp))
        Text(
            text = stringResource(R.string.automations_add_trigger),
            color = AccentColor,
            fontSize = 15.sp,
            fontWeight = FontWeight.SemiBold
        )
    }
}
