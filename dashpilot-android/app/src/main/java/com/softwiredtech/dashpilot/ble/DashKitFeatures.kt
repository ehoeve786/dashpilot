package com.softwiredtech.dashpilot.ble

import android.content.Context
import android.util.Log
import org.json.JSONArray
import org.json.JSONObject
import java.util.Locale

/** A value under an automation, sent with its own opcode: a choice if [options] is set, else a number. */
data class FeatureSetting(
    /** Also the name the value is saved under. */
    val id: String,
    val opcode: Int,
    val label: String,
    val default: Int,
    val options: List<String>?,
    val range: IntRange,
    val step: Int,
    val unit: String
)

/** A card on the Automations screen. */
data class FeatureAutomation(
    val id: String,
    /** Null: no switch. */
    val opcode: Int?,
    val section: String,
    val icon: String,
    val title: String,
    val subtitle: String?,
    val settings: List<FeatureSetting>
) {
    val prefKey: String get() = "${id}_automation"
}

/** A button on the Controls screen. With [activeTitle] it is a toggle. */
data class FeatureCommand(
    val id: String,
    val category: String,
    val icon: String,
    /** The firmware's multi-finger tap code, or null. */
    val gesture: Int?,
    val opcode: Int,
    val value: Int,
    val title: String,
    val activeOpcode: Int,
    val activeValue: Int,
    val activeTitle: String?
)

/** Every DashKit automation and command: dashkit-features.json (repo root, synced into assets). */
object DashKitFeatures {
    var automations: List<FeatureAutomation> = emptyList()
        private set
    var commands: List<FeatureCommand> = emptyList()
        private set

    /** Call before the first use of vehicleControls, which is built from [commands] once. */
    fun load(context: Context) {
        try {
            val root = JSONObject(
                context.assets.open("dashkit-features.json").bufferedReader().use { it.readText() }
            )
            automations = rows(root.getJSONArray("automations")) { row ->
                FeatureAutomation(
                    id = row.getString("id"),
                    opcode = if (row.has("opcode")) Integer.decode(row.getString("opcode")) else null,
                    section = row.getString("section"),
                    icon = row.getJSONObject("icon").getString("android"),
                    title = text(row.getJSONObject("title")),
                    subtitle = row.optJSONObject("subtitle")?.let(::text),
                    settings = rows(row.optJSONArray("settings") ?: JSONArray()) { s ->
                        FeatureSetting(
                            id = s.getString("id"),
                            opcode = Integer.decode(s.getString("opcode")),
                            label = text(s.getJSONObject("label")),
                            default = s.getInt("default"),
                            options = s.optJSONArray("options")?.let { rows(it, ::text) },
                            range = s.optInt("min")..s.optInt("max"),
                            step = s.optInt("step", 1),
                            unit = s.optJSONObject("unit")?.let(::text) ?: ""
                        )
                    }
                )
            }
            commands = rows(root.getJSONArray("commands")) { row ->
                val opcode = Integer.decode(row.getString("opcode"))
                val value = row.optInt("value")
                val active = row.optJSONObject("active")
                FeatureCommand(
                    id = row.getString("id"),
                    category = row.getString("category"),
                    icon = row.getJSONObject("icon").getString("android"),
                    gesture = if (row.has("gesture")) row.getInt("gesture") else null,
                    opcode = opcode,
                    value = value,
                    title = text(row.getJSONObject("title")),
                    activeOpcode = active?.optString("opcode")?.takeIf { it.isNotEmpty() }
                        ?.let { Integer.decode(it) } ?: opcode,
                    activeValue = active?.optInt("value", value) ?: value,
                    activeTitle = active?.let { text(it.getJSONObject("title")) }
                )
            }
        } catch (e: Exception) {
            Log.e("DashPilot", "dashkit-features.json not loaded", e)
        }
    }

    private fun <T> rows(array: JSONArray, parse: (JSONObject) -> T): List<T> =
        (0 until array.length()).map { parse(array.getJSONObject(it)) }

    private fun text(byLanguage: JSONObject): String =
        byLanguage.optString(Locale.getDefault().language).ifEmpty { byLanguage.getString("en") }
}
