package com.softwiredtech.dashpilot.vehicle

import com.softwiredtech.dashpilot.datamodel.dash.CarState
import com.softwiredtech.dashpilot.datamodel.dash.DashState
import com.softwiredtech.dashpilot.datamodel.dash.dashValues
import com.softwiredtech.dashpilot.js.CarStateBridge
import org.junit.Assert.*
import org.junit.Test

class AccelPedalBindingTest {
    @Test fun distinguishesMissingFromReleasedPedal() {
        for (available in listOf(false, true)) {
            val values = DashState(carState = CarState(accelPedalAvailable = available)).dashValues()
            assertEquals(0f, values["accelPedalPos"])
            assertEquals(available, values["accelPedalAvailable"])
        }
    }

    @Test fun bindsNativePedalToRiveAndWeb() {
        val values = DoubleArray(CarState.FIELD_COUNT)
        values[1] = 87.0
        values[60] = 65.0
        values[107] = 75.2 // fork layout: accelPedalPos / accelPedalAvailable are the last two fields
        values[108] = 1.0
        val car = CanFrameDecoder.arrayToCarState(values).toImperial()
        val rive = DashState(carState = car).dashValues()
        assertEquals(87f, rive["egoSpeed"])
        assertEquals(65f, car.ambientLightingBrightness)
        assertEquals(75.2f, rive["accelPedalPos"])
        assertEquals(true, rive["accelPedalAvailable"])
        val web = CarStateBridge()
        web.update(car)
        assertEquals(75.2f, web.getAccelPedalPos(), 0.001f)
        assertTrue(web.isAccelPedalAvailable())
    }

}
