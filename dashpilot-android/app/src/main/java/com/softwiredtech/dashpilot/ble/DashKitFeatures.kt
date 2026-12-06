package com.softwiredtech.dashpilot.ble

import android.content.Context
import android.util.Log
import org.json.JSONObject
import java.util.Locale

/** A switch on the Automations screen, from dashkit-features.json. */
data class FeatureAutomation(
    val id: String,
    val opcode: Int,
    val section: String,
    val title: String,
    val subtitle: String?
) {
    val prefKey: String get() = "feature_$id"
}

/** A button on the Controls screen, from dashkit-features.json. */
data class FeatureCommand(
    val id: String,
    val opcode: Int,
    val value: Int,
    val category: String,
    val title: String
)

/** The automations and commands in dashkit-features.json (repo root, synced into assets). */
object DashKitFeatures {
    var automations: List<FeatureAutomation> = emptyList()
        private set
    var commands: List<FeatureCommand> = emptyList()
        private set

    /** Call before the first use of vehicleControls, which adds [commands] once. */
    fun load(context: Context) {
        try {
            val root = JSONObject(
                context.assets.open("dashkit-features.json").bufferedReader().use { it.readText() }
            )
            automations = rows(root, "automations") {
                FeatureAutomation(
                    id = it.getString("id"),
                    opcode = Integer.decode(it.getString("opcode")),
                    section = it.getString("section"),
                    title = text(it.getJSONObject("title")),
                    subtitle = it.optJSONObject("subtitle")?.let(::text)
                )
            }
            commands = rows(root, "commands") {
                FeatureCommand(
                    id = it.getString("id"),
                    opcode = Integer.decode(it.getString("opcode")),
                    value = it.optInt("value", 0),
                    category = it.getString("category"),
                    title = text(it.getJSONObject("title"))
                )
            }
        } catch (e: Exception) {
            Log.w("DashPilot", "dashkit-features.json not loaded", e)
        }
    }

    private fun <T> rows(root: JSONObject, key: String, parse: (JSONObject) -> T): List<T> {
        val array = root.optJSONArray(key) ?: return emptyList()
        return (0 until array.length()).map { parse(array.getJSONObject(it)) }
    }

    private fun text(byLanguage: JSONObject): String =
        byLanguage.optString(Locale.getDefault().language).ifEmpty { byLanguage.getString("en") }
}
