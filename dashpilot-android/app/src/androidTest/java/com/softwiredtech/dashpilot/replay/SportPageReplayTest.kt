package com.softwiredtech.dashpilot.replay

import android.view.View
import android.view.ViewGroup
import android.webkit.WebView
import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.activity.compose.setContent
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.softwiredtech.dashpilot.datamodel.dash.CarState
import com.softwiredtech.dashpilot.datamodel.dash.DashState
import com.softwiredtech.dashpilot.datasource.DataSourceType
import com.softwiredtech.dashpilot.ui.LOCAL_ASSET_BASE_URL
import com.softwiredtech.dashpilot.ui.WebDashView
import com.softwiredtech.dashpilot.vehicle.CanFrameDecoder
import kotlinx.coroutines.flow.MutableStateFlow
import org.json.JSONObject
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.fail
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicReference

/**
 * The Sport dash page (assets/web-sport) in the app's WebDashView, fed CarStates decoded from the recorded drive by
 * the real JNI decoder. Reads back what the page shows: speed, gear, SoC, tyres, climate and the assist badge.
 * A plain ActivityScenario, not the Compose test rule: that rule waits for the main thread to go idle, which a live
 * WebView page never lets it do (the first CI run hung there).
 */
@RunWith(AndroidJUnit4::class)
class SportPageReplayTest {
    private lateinit var scenario: ActivityScenario<ComponentActivity>
    private lateinit var activity: ComponentActivity

    private lateinit var decoder: CanFrameDecoder
    private val drive = Replay.fixture()
    private val states = MutableStateFlow(DashState())

    @Before fun setUp() {
        scenario = ActivityScenario.launch(ComponentActivity::class.java)
        scenario.onActivity { activity = it }
        decoder = Replay.decoder(activity)
        scenario.onActivity { it.setContent {
            WebDashView(
                modifier = Modifier.fillMaxSize(),
                url = LOCAL_ASSET_BASE_URL + "web-sport/index.html",
                scope = rememberCoroutineScope(),
                dashStateFlow = states,
            )
        } }
    }

    @After fun tearDown() {
        scenario.close()
        decoder.destroy()
    }

    @Test fun drivePageShowsTheRecordedDrive() {
        show(Replay.decode(decoder, drive))
        val shown = waitFor { it.getString("speed") == "60" && it.getString("gear") == "D" }
        assertEquals("TACC", shown.getString("badge"))
        assertEquals("98", shown.getString("soc"))          // (54.12 - buffer) / (55.38 - buffer)
        val tyres = shown.getJSONObject("tyres")
        for (w in listOf("FL", "FR", "RL", "RR")) assertEquals("tyre $w", "41", tyres.getString(w))  // 2.80-2.85 bar in psi
        assertEquals("AUTO", shown.getString("fan"))
        val climate = shown.getString("climate")
        if (!climate.startsWith("CABIN 16°")) fail("climate caption: $climate")
    }

    @Test fun commaBadgeFollowsTheComma() {
        show(Replay.decode(decoder, drive))
        waitFor { it.getString("badge") == "TACC" }

        show(Replay.decode(decoder, drive + Replay.dashkitComma + Replay.commaChill))
        waitFor { it.getString("badge") == "CHILL" }

        show(Replay.decode(decoder, drive + Replay.dashkitComma + Replay.commaExperimental))
        waitFor { it.getString("badge") == "EXPERIMENTAL" }

        Thread.sleep(2700)  // no DASHKIT_status comma bit for 2.5 s: the comma is gone
        show(Replay.decode(decoder, drive))
        waitFor { it.getString("badge") == "TACC" }

        show(Replay.decode(decoder, drive + Replay.autosteerActive))
        waitFor { it.getString("badge") == "AUTOPILOT" }
    }

    private fun show(cs: CarState) {
        states.value = DashState(carState = cs, currentTime = System.currentTimeMillis(), dataSourceType = DataSourceType.DASHKIT)
    }

    /** Polls the page until [ok] holds for what it shows (15 s at most); returns that reading. */
    private fun waitFor(ok: (JSONObject) -> Boolean): JSONObject {
        val deadline = System.currentTimeMillis() + 15_000
        var last: String? = null
        while (System.currentTimeMillis() < deadline) {
            last = probe()
            if (last != null && last != "null") {
                val json = JSONObject(JSONObject("{\"v\":$last}").getString("v"))  // evaluateJavascript returns a JSON string literal
                if (ok(json)) return json
            }
            Thread.sleep(250)
        }
        fail("page never showed the expected state; last reading: $last")
        throw AssertionError()
    }

    private fun probe(): String? {
        val result = AtomicReference<String?>()
        val done = CountDownLatch(1)
        activity.runOnUiThread {
            val web = findWebView(activity.window.decorView)
            if (web == null) done.countDown()
            else web.evaluateJavascript(PROBE) { result.set(it); done.countDown() }
        }
        done.await(5, TimeUnit.SECONDS)
        return result.get()
    }

    private fun findWebView(v: View): WebView? {
        if (v is WebView) return v
        if (v is ViewGroup) for (i in 0 until v.childCount) findWebView(v.getChildAt(i))?.let { return it }
        return null
    }

    private companion object {
        // Reads the Sport page's own drawing state (its script-level S, B and C objects); null until it has built them.
        val PROBE = """
            (function () {
              if (typeof S === 'undefined' || !S.speed) return null;
              const gear = S.gears.filter((g) => g.pill.getAttribute('opacity') === '1').map((g) => g.t.textContent).join('');
              const badge = S.badge.getAttribute('opacity') !== '0' ? S.badgeText.textContent + S.badgeExp.textContent : '';
              const tyres = {};
              for (const w of ['FL', 'FR', 'RL', 'RR']) tyres[w] = B.tyres[w].textContent;
              return JSON.stringify({
                speed: S.speed.textContent, gear, badge, soc: document.getElementById('pSoc').textContent,
                tyres, climate: C.caption.textContent, fan: C.fan.firstChild.textContent,
              });
            })()
        """.trimIndent()
    }
}
