package net.gionn.runnercompanion

import android.Manifest
import android.app.Application
import android.app.Notification
import android.app.NotificationManager
import android.app.Service
import android.content.Intent
import android.media.AudioFormat
import android.media.AudioManager
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performSemanticsAction
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.Shadows.shadowOf
import org.robolectric.android.controller.ServiceController
import org.robolectric.shadows.ShadowAudioTrack
import org.robolectric.shadows.ShadowPowerManager

@RunWith(AndroidJUnit4::class)
class MetronomeAppTest {
    @get:Rule
    val compose = createEmptyComposeRule()

    private val app = ApplicationProvider.getApplicationContext<Application>()
    private val notifications = app.getSystemService(NotificationManager::class.java)
    private var service: ServiceController<MetronomeService>? = null
    private lateinit var activity: ActivityScenario<MainActivity>

    @Before
    fun setUp() {
        shadowOf(app).grantPermissions(Manifest.permission.POST_NOTIFICATIONS)
    }

    @After
    fun tearDown() {
        if (MetronomeService.running) service?.destroy()
        if (::activity.isInitialized) activity.close()
    }

    @Test
    fun `tempo buttons step by five and are disabled at the limits`() {
        open()
        compose.onNodeWithText("120").assertIsDisplayed()
        compose.onNodeWithContentDescription("Decrease BPM").assertIsNotEnabled()
        compose.onNodeWithContentDescription("Increase BPM").performClick()
        compose.onNodeWithText("125").assertIsDisplayed()
        repeat(5) { compose.onNodeWithContentDescription("Increase BPM").performClick() }
        compose.onNodeWithText("150").assertIsDisplayed()
        compose.onNodeWithContentDescription("Increase BPM").assertIsNotEnabled()
    }

    @Test
    fun `tempo and volume are remembered`() {
        open()
        compose.onNodeWithContentDescription("Increase BPM").performClick()
        compose.onNodeWithContentDescription("Click volume")
            .performSemanticsAction(SemanticsActions.SetProgress) { it(0.25f) }
        compose.waitForIdle()
        activity.close()

        open()
        compose.onNodeWithText("125").assertIsDisplayed()
        assertEquals(0.25f, Settings(app).volume, 0.001f)
    }

    @Test
    fun `start plays clicks in a foreground service without taking audio focus`() {
        val heard = CountDownLatch(1)
        ShadowAudioTrack.addAudioDataListener { _, data, format ->
            val samples = ShortArray(data.size / 2)
            ByteBuffer.wrap(data).order(ByteOrder.nativeOrder()).asShortBuffer().get(samples)
            if (format.encoding == AudioFormat.ENCODING_PCM_16BIT && samples.any { it.toInt() != 0 }) heard.countDown()
        }
        open()
        start()

        assertTrue("no click reached the audio output", heard.await(5, TimeUnit.SECONDS))
        assertNotNull(currentNotification())
        assertTrue(ShadowPowerManager.getLatestWakeLock().isHeld)
        assertNull(shadowOf(app.getSystemService(AudioManager::class.java)).lastAudioFocusRequest)
    }

    @Test
    fun `changing tempo while playing updates the notification`() {
        open()
        start()
        assertEquals("Metronome: 120 BPM", currentNotification()!!.title())
        compose.onNodeWithContentDescription("Increase BPM").performClick()
        compose.waitForIdle()
        assertEquals("Metronome: 125 BPM", currentNotification()!!.title())
        assertTrue(MetronomeService.running)
    }

    @Test
    fun `stop button ends playback`() {
        open()
        start()
        compose.onNodeWithText("Stop").performClick()
        compose.waitForIdle()
        assertNotNull(shadowOf(app).nextStoppedService)
        service!!.destroy()
        assertStopped()
    }

    @Test
    fun `notification action ends playback`() {
        open()
        start()
        val action = currentNotification()!!.actions.single()
        assertEquals("Stop", action.title)
        action.actionIntent.send()
        deliverStartCommand()
        assertStoppedItself()
    }

    @Test
    fun `disconnecting headphones ends playback`() {
        open()
        start()
        app.sendBroadcast(Intent(AudioManager.ACTION_AUDIO_BECOMING_NOISY))
        shadowOf(app.mainLooper).idle()
        assertStoppedItself()
    }

    private fun open() {
        activity = ActivityScenario.launch(MainActivity::class.java)
    }

    /** Robolectric records service starts without running them, so the test delivers them. */
    private fun start() {
        compose.onNodeWithText("Start").performClick()
        compose.waitForIdle()
        deliverStartCommand()
        compose.onNodeWithText("Stop").assertIsDisplayed()
    }

    private fun deliverStartCommand() {
        val intent = shadowOf(app).nextStartedService
        assertNotNull("no service start was requested", intent)
        val controller = service
            ?: Robolectric.buildService(MetronomeService::class.java, intent).create().also { service = it }
        assertEquals(Service.START_NOT_STICKY, controller.get().onStartCommand(intent, 0, 1))
        compose.waitForIdle()
    }

    private fun assertStoppedItself() {
        assertTrue("service did not stop itself", shadowOf(service!!.get()).isStoppedBySelf)
        service!!.destroy()
        assertStopped()
    }

    private fun assertStopped() {
        compose.onNodeWithText("Start").assertIsDisplayed()
        assertFalse(MetronomeService.running)
        assertFalse(ShadowPowerManager.getLatestWakeLock().isHeld)
    }

    private fun currentNotification(): Notification? = shadowOf(notifications).allNotifications.singleOrNull()

    private fun Notification.title() = extras.getCharSequence(Notification.EXTRA_TITLE).toString()
}
