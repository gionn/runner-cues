package net.gionn.runnercues

import android.Manifest
import android.app.Application
import android.bluetooth.BluetoothManager
import android.bluetooth.le.ScanCallback
import android.bluetooth.le.ScanRecord
import android.bluetooth.le.ScanResult
import android.bluetooth.le.ScanSettings
import android.content.Intent
import android.media.AudioManager
import android.speech.tts.TextToSpeech
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import androidx.test.espresso.Espresso
import androidx.test.ext.junit.runners.AndroidJUnit4
import java.io.File
import java.time.Duration
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Shadows.shadowOf
import org.robolectric.shadows.ShadowTextToSpeech
import org.robolectric.util.ReflectionHelpers
import org.robolectric.util.ReflectionHelpers.ClassParameter

@RunWith(AndroidJUnit4::class)
class HeartRateAppTest {
    @get:Rule
    val compose = createEmptyComposeRule()

    private val app = ApplicationProvider.getApplicationContext<Application>()
    private val adapter = app.getSystemService(BluetoothManager::class.java).adapter
    private val run = RunServiceDriver()

    @Before
    fun setUp() {
        shadowOf(app).grantPermissions(Manifest.permission.BLUETOOTH_SCAN, Manifest.permission.POST_NOTIFICATIONS)
        shadowOf(adapter).setEnabled(true)
        ShadowTextToSpeech.reset()
    }

    @After
    fun tearDown() {
        run.destroy()
    }

    @Test
    fun `running over the limit is spoken from the band's broadcast`() {
        startMonitoring()
        broadcast(seconds = 15, heartRate = 171)
        assertEquals(171, RunService.heartRate)
        assertEquals(listOf("Slow down"), spoken())
        broadcast(seconds = 15, heartRate = 140)
        assertEquals(listOf("Slow down", "OK"), spoken())
    }

    @Test
    fun `a broadcast without a usable reading counts as lost`() {
        startMonitoring()
        broadcast(seconds = 5, heartRate = 140)
        broadcast(seconds = 35, heartRate = 0)
        broadcast(seconds = 30, heartRate = 255)
        assertEquals(null, RunService.heartRate)
        assertEquals(listOf("Heart rate signal lost", "Heart rate signal lost"), spoken())
    }

    @Test
    fun `a stuck value is spoken with its duration, and so is its return`() {
        startMonitoring()
        broadcast(seconds = 5, heartRate = 140)
        broadcast(seconds = 95, heartRate = 140, frozen = true)
        assertEquals(
            listOf("Heart rate stuck for more than 60 seconds", "Heart rate stuck for more than 90 seconds"),
            spoken(),
        )
        broadcast(seconds = 5, heartRate = 150)
        assertEquals(listOf("Heart rate back"), spoken().drop(2))
    }

    @Test
    fun `the log tells a repeated value, silence and unusable readings apart`() {
        startMonitoring()
        broadcast(seconds = 5, heartRate = 140)
        broadcast(seconds = 65, heartRate = 140, frozen = true)
        broadcast(seconds = 5, heartRate = 150)
        idle(seconds = 35)
        broadcast(seconds = 5, heartRate = 155)
        broadcast(seconds = 35, heartRate = 255)

        val events = logs().single().readLines().map { it.substringAfter(' ') }
        assertEquals(
            listOf(
                "Lost: last broadcast 1 s ago, last reading 1 s ago, last change 60 s ago",
                "Lost: last broadcast 30 s ago, last reading 30 s ago, last change 30 s ago",
                "Lost: last broadcast 1 s ago, last reading 30 s ago, last change 30 s ago",
            ),
            events.filter { it.startsWith("Lost") },
        )
        assertEquals(
            listOf("Back: 66 s since the previous change", "Back: 36 s since the previous change"),
            events.filter { it.startsWith("Back") },
        )
    }

    @Test
    fun `each session has its own log and only the last five are kept`() {
        val first = newSessionLog()
        val later = List(5) { newSessionLog() }
        assertEquals(later, logs())
        assertTrue(first !in logs())
    }

    @Test
    fun `sessions started within the same second have separate logs`() {
        repeat(3) {
            SessionLog(app)
            Thread.sleep(5)
        }
        assertEquals(3, logs().size)
    }

    @Test
    fun `another runner's band is ignored`() {
        startMonitoring()
        repeat(20) {
            advertise(139 + it % 2, BAND)
            broadcast(seconds = 1, heartRate = 190, address = OTHER_BAND)
        }
        assertEquals(140, RunService.heartRate)
        assertEquals(emptyList<String>(), spoken())
    }

    @Test
    fun `scanning ends with monitoring`() {
        startMonitoring()
        assertEquals(1, callbacks().size)
        run.destroy()
        assertTrue(callbacks().isEmpty())
        assertEquals(null, RunService.heartRate)
    }

    @Test
    fun `the metronome alone does not scan for the band`() {
        startMonitoring(Feature.METRONOME)
        idle(seconds = 40)
        assertTrue(callbacks().isEmpty())
        assertEquals(setOf(Feature.METRONOME), RunService.active)
    }

    @Test
    fun `the band is picked from nearby broadcasts and the limit is adjustable`() {
        ActivityScenario.launch(MainActivity::class.java).use {
            compose.onNodeWithText("Heart rate").performClick()
            compose.onNodeWithText("Settings").performScrollTo().performClick()
            compose.onNodeWithText("No band chosen").assertIsDisplayed()
            compose.onNodeWithText("Choose band").performClick()
            compose.waitForIdle()
            advertise(81, BAND)
            advertise(120, OTHER_BAND)
            compose.onNodeWithText("Band 4455").assertIsDisplayed()
            compose.onNodeWithText("81").assertIsDisplayed()
            compose.onNodeWithText("Band 4455").performClick()
            compose.waitForIdle()
            assertEquals(BAND, Settings(app).bandAddress)
            assertTrue(callbacks().isEmpty())

            compose.onNodeWithContentDescription("Maximum 160").performScrollTo().assertIsDisplayed()
            compose.onNodeWithContentDescription("Decrease maximum").performScrollTo().performClick()
            compose.onNodeWithContentDescription("Maximum 155").assertIsDisplayed()
            assertEquals(155, Settings(app).maximumHeartRate)
        }
    }

    @Test
    fun `each tab shows its own controls`() {
        ActivityScenario.launch(MainActivity::class.java).use {
            compose.onNodeWithText("Metronome").assertIsSelected()
            compose.onNodeWithText("BPM").assertIsDisplayed()
            compose.onNodeWithText("Start").assertIsDisplayed()
            compose.onNodeWithContentDescription("Maximum 160").assertDoesNotExist()

            compose.onNodeWithText("Heart rate").performClick()
            compose.onNodeWithText("Heart rate").assertIsSelected()
            compose.onNodeWithContentDescription("Maximum 160").assertIsDisplayed()
            compose.onNodeWithText("BPM").assertDoesNotExist()
            compose.onNodeWithText("Click volume").assertDoesNotExist()
            compose.onNodeWithText("Start").assertIsDisplayed()
        }
    }

    @Test
    fun `both limits stay adjustable below the stop button while running`() {
        Settings(app).minimumEnabled = true
        ActivityScenario.launch(MainActivity::class.java).use {
            compose.onNodeWithText("Heart rate").performClick()
            startMonitoring()
            val stop = compose.onNodeWithText("Stop").getUnclippedBoundsInRoot()
            val maximum = compose.onNodeWithContentDescription("Increase maximum").getUnclippedBoundsInRoot()
            val minimum = compose.onNodeWithContentDescription("Increase minimum").getUnclippedBoundsInRoot()
            assertTrue("maximum at ${maximum.top}, stop at ${stop.top}", maximum.top > stop.bottom)
            assertTrue("minimum at ${minimum.top}, maximum at ${maximum.top}", minimum.top >= maximum.bottom)

            compose.onNodeWithContentDescription("Increase maximum").performScrollTo().performClick()
            compose.onNodeWithContentDescription("Increase minimum").performScrollTo().performClick()
            assertEquals(165, Settings(app).maximumHeartRate)
            assertEquals(125, Settings(app).minimumHeartRate)
            assertEquals(setOf(Feature.HEART_RATE), RunService.active)
        }
    }

    @Test
    fun `each limit shows its value with both buttons on the right`() {
        Settings(app).minimumEnabled = true
        ActivityScenario.launch(MainActivity::class.java).use {
            compose.onNodeWithText("Heart rate").performClick()
            listOf("maximum" to "160", "minimum" to "120").forEach { (limit, value) ->
                val decrease = compose.onNodeWithContentDescription("Decrease $limit").getUnclippedBoundsInRoot()
                val number = compose.onNodeWithText(value).getUnclippedBoundsInRoot()
                val increase = compose.onNodeWithContentDescription("Increase $limit").getUnclippedBoundsInRoot()
                assertTrue("$number $decrease", number.right <= decrease.left)
                assertTrue("$decrease $increase", decrease.right <= increase.left)
            }
        }
    }

    @Test
    fun `setup stays out of the way until settings are opened`() {
        Settings(app).bandAddress = BAND
        ActivityScenario.launch(MainActivity::class.java).use {
            compose.onNodeWithText("Heart rate").performClick()
            val setup = listOf("Minimum heart rate", "Band 4455", "Start with Mi Fitness workouts")
            setup.forEach { compose.onNodeWithText(it).assertDoesNotExist() }
            compose.onNodeWithText("Settings").performScrollTo().performClick()
            setup.forEach { compose.onNodeWithText(it).assertIsDisplayed() }

            compose.onNodeWithText("Forget band").performClick()
            compose.onNodeWithText("No band chosen").assertIsDisplayed()
            assertEquals(null, Settings(app).bandAddress)
        }
    }

    @Test
    fun `monitoring alone plays no clicks and survives a headphone disconnect`() {
        startMonitoring()
        assertEquals(setOf(Feature.HEART_RATE), RunService.active)
        assertTrue(Thread.getAllStackTraces().keys.none { it.name == "metronome" })
        app.sendBroadcast(Intent(AudioManager.ACTION_AUDIO_BECOMING_NOISY))
        broadcast(seconds = 3, heartRate = 120)
        assertEquals(120, RunService.heartRate)
    }

    @Test
    fun `stopping one feature leaves the other running`() {
        startMonitoring(Feature.METRONOME, Feature.HEART_RATE)
        RunService.stop(app, setOf(Feature.METRONOME))
        deliver()
        assertEquals(setOf(Feature.HEART_RATE), RunService.active)
        assertEquals(1, callbacks().size)

        RunService.start(app, setOf(Feature.METRONOME))
        deliver()
        RunService.stop(app, setOf(Feature.HEART_RATE))
        deliver()
        assertEquals(setOf(Feature.METRONOME), RunService.active)
        assertTrue(callbacks().isEmpty())
    }

    @Test
    fun `starting without a band asks for one and then starts monitoring only`() {
        ActivityScenario.launch(MainActivity::class.java).use {
            compose.onNodeWithText("Heart rate").performClick()
            compose.onNodeWithText("Start").performClick()
            compose.waitForIdle()
            advertise(81, BAND)
            compose.onNodeWithText("Band 4455").performClick()
            compose.waitForIdle()
            deliver()
            assertEquals(setOf(Feature.HEART_RATE), RunService.active)
            compose.onNodeWithText("Stop").assertIsDisplayed()
            compose.onNodeWithText("Metronome").performClick()
            compose.onNodeWithText("Start").assertIsDisplayed()
        }
    }

    @Test
    fun `an enabled minimum is spoken`() {
        Settings(app).minimumEnabled = true
        startMonitoring()
        broadcast(seconds = 5, heartRate = 140)
        broadcast(seconds = 15, heartRate = 100)
        assertEquals(listOf("Speed up"), spoken())
    }

    @Test
    fun `the minimum is optional, adjustable and stays under the maximum`() {
        Settings(app).maximumHeartRate = 130
        ActivityScenario.launch(MainActivity::class.java).use {
            compose.onNodeWithText("Heart rate").performClick()
            compose.onNodeWithContentDescription("Minimum 120").assertDoesNotExist()
            compose.onNodeWithText("Settings").performScrollTo().performClick()
            compose.onNodeWithText("Minimum heart rate").performClick()
            Espresso.pressBack()
            compose.waitForIdle()
            compose.onNodeWithContentDescription("Minimum 120").assertIsDisplayed()
            compose.onNodeWithContentDescription("Increase minimum").assertIsNotEnabled()
            compose.onNodeWithContentDescription("Decrease maximum").assertIsNotEnabled()
            compose.onNodeWithContentDescription("Decrease minimum").performClick()
            compose.onNodeWithContentDescription("Minimum 115").assertIsDisplayed()
            compose.onNodeWithContentDescription("Decrease maximum").assertIsEnabled()
            assertEquals(115, Settings(app).minimumHeartRate)
            assertTrue(Settings(app).minimumEnabled)
        }
    }

    @Test
    fun `the maximum goes up to 220`() {
        Settings(app).maximumHeartRate = 200
        ActivityScenario.launch(MainActivity::class.java).use {
            compose.onNodeWithText("Heart rate").performClick()
            repeat(4) { compose.onNodeWithContentDescription("Increase maximum").performClick() }
            compose.onNodeWithContentDescription("Maximum 220").assertIsDisplayed()
            compose.onNodeWithContentDescription("Increase maximum").assertIsNotEnabled()
            assertEquals(220, Settings(app).maximumHeartRate)
        }
    }

    @Test
    fun `the screen names the current phase`() {
        Settings(app).minimumEnabled = true
        ActivityScenario.launch(MainActivity::class.java).use {
            compose.onNodeWithText("Heart rate").performClick()
            startMonitoring()
            compose.onNodeWithText("Waiting for a reading").assertIsDisplayed()
            broadcast(seconds = 3, heartRate = 100)
            compose.onNodeWithText("Below minimum").assertIsDisplayed()
            broadcast(seconds = 3, heartRate = 140)
            compose.onNodeWithText("In range").assertIsDisplayed()
            broadcast(seconds = 3, heartRate = 170)
            compose.onNodeWithText("Above maximum").assertIsDisplayed()
        }
    }

    private fun deliver() {
        run.deliver()
        compose.waitForIdle()
    }

    private fun startMonitoring(vararg features: Feature = arrayOf(Feature.HEART_RATE)) {
        Settings(app).bandAddress = BAND
        RunService.start(app, features.toSet())
        deliver()
        ShadowTextToSpeech.getLastTextToSpeechInstance()?.let {
            shadowOf(it).onInitListener.onInit(TextToSpeech.SUCCESS)
        }
    }

    private fun logs() = SessionLog.directory(app)?.listFiles().orEmpty().sorted()

    private fun newSessionLog(): File {
        startMonitoring()
        idle(seconds = 2)
        run.destroy()
        assertTrue("no log was written", logs().isNotEmpty())
        return logs().last()
    }

    private fun broadcast(
        seconds: Int,
        heartRate: Int,
        address: String = BAND,
        frozen: Boolean = false,
    ) = repeat(seconds) {
        // The band repeats its last value when it is not measuring, so a live one has to vary.
        advertise(if (!frozen && heartRate in 1..254) heartRate - it % 2 else heartRate, address)
        idle(seconds = 1)
    }

    private fun idle(seconds: Long) = shadowOf(app.mainLooper).idleFor(Duration.ofSeconds(seconds))

    private fun callbacks(): Set<ScanCallback> = shadowOf(adapter.bluetoothLeScanner).scanCallbacks

    /** Replays a broadcast captured from a Xiaomi Smart Band 7. */
    private fun advertise(heartRate: Int, address: String) {
        val payload = "1bff5701020201%02xffffffffffffffffffffffffff02001122334455".format(heartRate)
        val record = ReflectionHelpers.callStaticMethod<ScanRecord>(
            ScanRecord::class.java, "parseFromBytes",
            ClassParameter.from(ByteArray::class.java, payload.hexToByteArray()),
        )
        val result = ScanResult(adapter.getRemoteDevice(address), 0, 1, 0, 255, 127, -60, 0, record, 0L)
        callbacks().toList().forEach { it.onScanResult(ScanSettings.CALLBACK_TYPE_ALL_MATCHES, result) }
    }

    private fun spoken(): List<String> =
        shadowOf(ShadowTextToSpeech.getLastTextToSpeechInstance()).spokenTextList

    private companion object {
        const val BAND = "00:11:22:33:44:55"
        const val OTHER_BAND = "00:11:22:33:44:66"
    }
}
