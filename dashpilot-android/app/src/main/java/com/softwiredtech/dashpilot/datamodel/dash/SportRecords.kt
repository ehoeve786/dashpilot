package com.softwiredtech.dashpilot.datamodel.dash

import android.content.Context
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

/**
 * Trip, park and last-trip records for the Sport dash, kept by the app so they stay right while the dash is not on
 * screen (the DashKit link runs in a foreground service). Same rules and JSON shapes as the page's own records in
 * dash-apps/web-sport/index.html (updateMode / finishTrip), which the page uses when the app does not send these.
 *
 * Everything is metric: the tracker reads the raw CarState, before toImperial().
 */
class SportRecordsTracker(private val store: Store) {

    interface Store {
        fun load(key: String): String?
        fun save(key: String, value: String?)
    }

    data class Trip(
        val t0: Long, val odo: Double, val nom: Double,
        var p: Map<String, Double>? = null,
        var last: Long = 0, var mov: Double = 0.0, var eng: Double = 0.0,
        var lastOdo: Double = 0.0, var lastNom: Double = 0.0,
        var done: Boolean = false, var cold: Boolean = false,
    )
    data class Park(val t0: Long, val soc: Double, val range: Double, var odo: Double)
    data class Last(val km: Double, val ms: Long?, val kwh: Double)

    var trip: Trip? = parseTrip(store.load(KEY_TRIP)); private set
    var park: Park? = parsePark(store.load(KEY_PARK)); private set
    var last: Last? = parseLast(store.load(KEY_LAST)); private set
    private var modeNow = ""
    private var ready = false
    private var at = 0L

    @Synchronized
    fun update(c: CarState, now: Long) {
        // A real frame has the pack's energy in it.
        if (!(c.fullPackEnergy > 0f)) return
        val mode = modeOf(c)
        val odo = c.odometer.toDouble()
        val buffer = c.energyBuffer.toDouble()
        val usable = max(0.0, c.nominalEnergyRemaining - buffer)
        val soc = (usable / max(0.01, c.fullPackEnergy - buffer) * 100).coerceIn(0.0, 100.0)
        val range = if (c.ratedRange > 0f) c.ratedRange.toDouble() else usable * 1000 / RANGE_WH_PER_KM
        val nom = c.nominalEnergyRemaining.toDouble()

        // A trip whose odometer went backwards, or further than 300 km/h since it started, began on another car's.
        trip?.let { t ->
            if (t.odo > 0 && odo > 0) {
                val km = odo - t.odo
                if (km < -0.5 || km > (now - t.t0) / 3_600_000.0 * 300 + 1) { trip = null; saveTrip() }
            }
        }
        if (!ready || mode != modeNow) {
            val load = !ready
            ready = true
            // A trip ends when the drive does. After the app (re)starts, a stored trip goes on only while still
            // driving and saved in the last 10 min; otherwise it ended while nothing was watching.
            trip?.let { t ->
                if (if (load) mode != DRIVE || now - t.last > 600_000 else modeNow == DRIVE) { t.done = true; t.cold = load }
            }
            if (mode == PARKED && (!load || park == null)) { park = Park(now, soc, range, odo); savePark() }
        }
        // The odometer can arrive after the first frame: an ended trip is recorded once it is in.
        trip?.let { t -> if (t.done && odo > 0) { finish(t, odo, nom, now); trip = null; saveTrip() } }
        // The park goes on only while the car has not moved since.
        park?.let { p ->
            if (mode == PARKED && odo > 0) {
                if (p.odo <= 0) { p.odo = odo; savePark() }
                else if (abs(odo - p.odo) > 0.5) { park = Park(now, soc, range, odo); savePark() }
            }
        }
        if (mode == DRIVE && trip == null && odo > 0) { trip = Trip(t0 = now, odo = odo, nom = nom); saveTrip() }
        trip?.let { t ->
            if (mode == DRIVE && !t.done) {
                // Seconds moving, and of those with the car driving itself: openpilot while a comma is connected,
                // else Tesla's TACC, Autosteer or FSD.
                val dt = if (at > 0) ((now - at) / 1000.0).coerceIn(0.0, 1.0) else 0.0
                val engaged = if (c.commaConnected) c.selfdriveActive else c.autosteerActive || c.adasOn
                if (c.egoSpeed > 1f) { t.mov += dt; if (engaged) t.eng += dt }
                if (t.p == null) {
                    val psi = mapOf(
                        "FL" to c.tpmsPressureFL, "FR" to c.tpmsPressureFR,
                        "RL" to c.tpmsPressureRL, "RR" to c.tpmsPressureRR,
                    ).mapValues { it.value * PSI_PER_BAR }
                    if (psi.values.all { it > 0 }) t.p = psi
                }
                if (now - t.last > 30_000) { t.last = now; t.lastOdo = odo; t.lastNom = nom; saveTrip() }
            }
        }
        at = now
        modeNow = mode
    }

    // LAST TRIP. A trip that ended while nothing was watching ends at its last save if the car has not moved since;
    // if it has, the time is unknown.
    private fun finish(t: Trip, odo: Double, nom: Double, now: Long) {
        val km = odo - t.odo
        if (!(t.odo > 0) || km <= 0.1) return
        val atSave = t.lastOdo > 0 && abs(odo - t.lastOdo) <= 0.5
        val ms = if (!t.cold) now - t.t0 else if (atSave && t.last > t.t0) t.last - t.t0 else null
        val endNom = if (t.cold && atSave && t.lastNom > 0) t.lastNom else nom
        last = Last(km, ms, t.nom - endNom)
        store.save(KEY_LAST, last?.let(::lastJson))
    }

    /** {"v":1,"trip":…,"park":…,"last":…} for the Sport page; null members are absent records. */
    @Synchronized
    fun json(): String = buildString {
        append("{\"v\":1,\"trip\":").append(trip?.takeIf { !it.done }?.let(::tripJson) ?: "null")
        append(",\"park\":").append(park?.let(::parkJson) ?: "null")
        append(",\"last\":").append(last?.let(::lastJson) ?: "null").append('}')
    }

    private fun saveTrip() = store.save(KEY_TRIP, trip?.let(::tripJson))
    private fun savePark() = store.save(KEY_PARK, park?.let(::parkJson))

    companion object {
        const val DRIVE = "drive"
        const val PARKED = "parked"
        const val CHARGING = "charging"
        private const val KEY_TRIP = "trip"
        private const val KEY_PARK = "park"
        private const val KEY_LAST = "last"
        private const val RANGE_WH_PER_KM = 150.0  // the page's estimate when the car sends no rated range
        private const val PSI_PER_BAR = 14.5038

        // Parked: P, or no valid gear (0 INVALID, 7 SNA, or not received yet) while standing still.
        fun modeOf(c: CarState): String {
            val g = c.gear.toInt()
            return when {
                c.chargeStatus.toInt() == 3 -> CHARGING
                g == 1 || ((g < 2 || g > 4) && c.egoSpeed < 1f) -> PARKED
                else -> DRIVE
            }
        }

        private fun n(v: Double) = if (v.isFinite()) v.toString() else "0"

        fun tripJson(t: Trip) = "{\"t0\":${t.t0},\"odo\":${n(t.odo)},\"nom\":${n(t.nom)},\"p\":" +
            (t.p?.entries?.joinToString(",", "{", "}") { "\"${it.key}\":${n(it.value)}" } ?: "null") +
            ",\"last\":${t.last},\"mov\":${n(t.mov)},\"eng\":${n(t.eng)},\"lastOdo\":${n(t.lastOdo)},\"lastNom\":${n(t.lastNom)}}"
        fun parkJson(p: Park) = "{\"t0\":${p.t0},\"soc\":${n(p.soc)},\"range\":${n(p.range)},\"odo\":${n(p.odo)}}"
        fun lastJson(l: Last) = "{\"km\":${n(l.km)},\"ms\":${l.ms ?: "null"},\"kwh\":${n(l.kwh)}}"

        // Tiny readers for the flat JSON written above (no org.json, so the logic runs in plain JVM tests).
        private fun field(s: String, k: String): String? {
            val i = s.indexOf("\"$k\":").takeIf { it >= 0 } ?: return null
            val from = i + k.length + 3
            if (s.startsWith("{", from)) return s.substring(from, s.indexOf('}', from) + 1)
            var end = from
            while (end < s.length && s[end] != ',' && s[end] != '}') end++
            return s.substring(from, end).takeIf { it != "null" }
        }
        private fun d(s: String, k: String) = field(s, k)?.toDoubleOrNull()
        private fun l(s: String, k: String) = field(s, k)?.toDoubleOrNull()?.toLong()

        fun parseTrip(s: String?): Trip? {
            if (s.isNullOrEmpty()) return null
            val p = field(s, "p")?.let { obj -> listOf("FL", "FR", "RL", "RR").associateWith { d(obj, it) ?: return@let null } }
            // The nested "p" holds no "last" / "mov" keys, so reading the outer object by key is safe.
            return Trip(
                t0 = l(s, "t0") ?: return null, odo = d(s, "odo") ?: return null, nom = d(s, "nom") ?: 0.0, p = p,
                last = l(s, "last") ?: 0, mov = d(s, "mov") ?: 0.0, eng = d(s, "eng") ?: 0.0,
                lastOdo = d(s, "lastOdo") ?: 0.0, lastNom = d(s, "lastNom") ?: 0.0,
            )
        }
        fun parsePark(s: String?): Park? {
            if (s.isNullOrEmpty()) return null
            return Park(l(s, "t0") ?: return null, d(s, "soc") ?: return null, d(s, "range") ?: 0.0, d(s, "odo") ?: 0.0)
        }
        fun parseLast(s: String?): Last? {
            if (s.isNullOrEmpty()) return null
            return Last(d(s, "km") ?: return null, l(s, "ms"), d(s, "kwh") ?: 0.0)
        }
    }
}

/** The app-wide tracker, stored in the sport_records prefs file. */
object SportRecords {
    private const val PREFS = "sport_records"
    @Volatile private var instance: SportRecordsTracker? = null

    fun get(context: Context): SportRecordsTracker = instance ?: synchronized(this) {
        instance ?: run {
            val prefs = context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            SportRecordsTracker(object : SportRecordsTracker.Store {
                override fun load(key: String) = prefs.getString(key, null)
                override fun save(key: String, value: String?) {
                    prefs.edit().apply { if (value == null) remove(key) else putString(key, value) }.apply()
                }
            }).also { instance = it }
        }
    }

    /** The records as JSON, or "" before anything has started the tracker. */
    fun jsonOrEmpty(): String = instance?.json() ?: ""
}
