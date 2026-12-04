// Trip / park / last-trip rules of SportRecordsTracker (the same rules as the Sport page's own records).
package com.softwiredtech.dashpilot.datamodel.dash

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

private class MemStore : SportRecordsTracker.Store {
    val m = mutableMapOf<String, String>()
    override fun load(key: String) = m[key]
    override fun save(key: String, value: String?) { if (value == null) m.remove(key) else m[key] = value }
}

private fun car(gear: Int, speed: Float, odo: Float, nom: Float = 50f, ap: Boolean = false, comma: Boolean = false, sd: Boolean = false) =
    CarState(gear = gear.toFloat(), egoSpeed = speed, odometer = odo, fullPackEnergy = 78f, nominalEnergyRemaining = nom,
        energyBuffer = 3f, autosteerActive = ap, adasOn = ap, commaConnected = comma, selfdriveActive = sd,
        tpmsPressureFL = 2.9f, tpmsPressureFR = 2.9f, tpmsPressureRL = 2.9f, tpmsPressureRR = 2.9f)

class SportRecordsTest {
    @Test fun driveThenPark() {
        val st = MemStore(); val t = SportRecordsTracker(st)
        var now = 1_000_000L
        t.update(car(1, 0f, 1000f), now); assertNotNull(t.park); assertNull(t.trip)
        // 20 min at 60 km/h, 1 frame/s; Autopilot on for the first half
        for (i in 0..1200) { t.update(car(4, 60f, 1000f + i / 60f, nom = 50f - i * 0.003f, ap = i < 600), now); now += 1000 }
        val trip = t.trip!!; assertEquals(0.5, trip.eng / trip.mov, 0.01); assertNotNull(trip.p)
        assertTrue(t.json().contains("\"trip\":{"))
        t.update(car(1, 0f, 1020f, nom = 46.4f), now)
        assertNull(t.trip); val l = t.last!!
        assertEquals(20.0, l.km, 0.01); assertEquals(1_201_000L, l.ms); assertEquals(3.6, l.kwh, 0.01)
        assertEquals(1020.0, t.park!!.odo, 0.01); assertEquals(now, t.park!!.t0)
        // persisted and read back by a new tracker (app restart)
        val t2 = SportRecordsTracker(st); assertEquals(l.km, t2.last!!.km, 1e-6); assertNull(t2.trip); assertEquals(now, t2.park!!.t0)
    }

    @Test fun restartWhileParkedEndsStoredTripAtItsLastSave() {
        val st = MemStore(); val t = SportRecordsTracker(st)
        var now = 0L
        for (i in 0..600) { t.update(car(4, 60f, 2000f + i / 60f, nom = 50f - i * 0.003f), now); now += 1000 }
        // process killed mid-drive; restarts parked 2 h later, same odometer as the last save
        val t2 = SportRecordsTracker(st)
        val saved = t2.trip!!
        t2.update(car(1, 0f, saved.lastOdo.toFloat(), nom = 40f), now + 7_200_000)
        val l = t2.last!!
        assertEquals(saved.last - saved.t0, l.ms); assertEquals(saved.nom - saved.lastNom, l.kwh, 1e-6)
        assertNull(t2.trip); assertNull(st.m["trip"])
    }

    @Test fun restartAfterMovingKeepsDistanceButNoTime() {
        val st = MemStore(); val t = SportRecordsTracker(st)
        var now = 0L
        for (i in 0..600) { t.update(car(4, 60f, 3000f + i / 60f), now); now += 1000 }
        val t2 = SportRecordsTracker(st)
        t2.update(car(1, 0f, 3050f), now + 3_600_000)
        assertNull(t2.last!!.ms); assertEquals(50.0, t2.last!!.km, 1e-3)
    }

    @Test fun restartMidDriveContinuesTrip() {
        val st = MemStore(); val t = SportRecordsTracker(st)
        var now = 0L
        for (i in 0..120) { t.update(car(4, 60f, 4000f + i / 60f), now); now += 1000 }
        val t0 = t.trip!!.t0
        val t2 = SportRecordsTracker(st); t2.update(car(4, 60f, 4002f), now + 5000)
        assertEquals(t0, t2.trip!!.t0); assertNull(t2.last)
    }

    @Test fun parkReplacedWhenCarMovedUnseen() {
        val st = MemStore(); val t = SportRecordsTracker(st)
        t.update(car(1, 0f, 5000f), 0)
        val t2 = SportRecordsTracker(st); t2.update(car(1, 0f, 5030f), 9_000_000)
        assertEquals(9_000_000L, t2.park!!.t0)
        val t3 = SportRecordsTracker(st); t3.update(car(1, 0f, 5030.2f), 9_500_000)
        assertEquals(9_000_000L, t3.park!!.t0)
    }

    @Test fun commaCountsOpenpilotOnly() {
        val t = SportRecordsTracker(MemStore()); var now = 0L
        for (i in 0..100) { t.update(car(4, 60f, 6000f + i / 60f, ap = true, comma = true, sd = i < 25), now); now += 1000 }
        assertEquals(0.25, t.trip!!.eng / t.trip!!.mov, 0.02)
    }

    @Test fun noEnergyNoRecords() {
        val t = SportRecordsTracker(MemStore())
        t.update(CarState(gear = 1f, odometer = 100f), 0); assertNull(t.park)
        assertEquals("{\"v\":1,\"trip\":null,\"park\":null,\"last\":null}", t.json())
    }

    @Test fun otherCarsOdometerDropsTrip() {
        val t = SportRecordsTracker(MemStore())
        t.update(car(4, 60f, 100f), 0); t.update(car(4, 60f, 900f), 60_000)
        assertEquals(900.0, t.trip!!.odo, 1e-6)
    }
}
