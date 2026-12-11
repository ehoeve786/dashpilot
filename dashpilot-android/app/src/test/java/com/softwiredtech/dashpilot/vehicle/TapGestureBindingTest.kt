package com.softwiredtech.dashpilot.vehicle

import com.softwiredtech.dashpilot.datamodel.dash.CarState
import org.junit.Assert.assertEquals
import org.junit.Test

// Kotlin indices must match the field table (bridge/car/car_state_fields.h): on this fork the gesture slots are
// 101/102 and the pedal flag is the last field (108).
class TapGestureBindingTest {
    @Test fun readsGestureSlots() {
        val values = DoubleArray(CarState.FIELD_COUNT)
        values[108] = 1.0
        values[101] = 4.0
        values[102] = 7.0
        val car = CanFrameDecoder.arrayToCarState(values)
        assertEquals(109, CarState.FIELD_COUNT)
        assertEquals(true, car.accelPedalAvailable)
        assertEquals(4, car.gestureFingers)
        assertEquals(7, car.gestureSeq)
    }
}
