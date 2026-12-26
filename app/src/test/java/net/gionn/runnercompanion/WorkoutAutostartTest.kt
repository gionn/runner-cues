package net.gionn.runnercompanion

import android.app.Application
import android.app.Notification
import android.content.ComponentName
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Process
import android.service.notification.StatusBarNotification
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.After
import org.junit.Assert.assertEquals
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

@RunWith(AndroidJUnit4::class)
class WorkoutAutostartTest {
    @get:Rule
    val compose = createEmptyComposeRule()

    private val app = ApplicationProvider.getApplicationContext<Application>()
    private val listener = Robolectric.buildService(WorkoutListener::class.java).create().get()
    private val workout = notification()
    private var metronome: ServiceController<MetronomeService>? = null

    @Before
    fun setUp() {
        Settings(app).autostart = true
    }

    @After
    fun tearDown() {
        metronome?.destroy()
    }

    @Test
    fun `metronome runs for the duration of a workout`() {
        listener.onNotificationPosted(workout)
        runMetronome(requestedStart())
        listener.onNotificationRemoved(workout)
        assertNotNull("metronome was not stopped", shadowOf(app).nextStoppedService)
    }

    @Test
    fun `notification updates do not restart a metronome the runner stopped`() {
        listener.onNotificationPosted(workout)
        requestedStart()
        listener.onNotificationPosted(workout)
        assertNull(shadowOf(app).nextStartedService)
    }

    @Test
    fun `each new workout starts the metronome`() {
        repeat(2) {
            listener.onNotificationPosted(workout)
            requestedStart()
            listener.onNotificationRemoved(workout)
        }
    }

    @Test
    fun `the end of a workout leaves a manually started metronome running`() {
        runMetronome(Intent(app, MetronomeService::class.java))
        listener.onNotificationPosted(workout)
        shadowOf(app).nextStartedService?.let { metronome!!.get().onStartCommand(it, 0, 2) }
        listener.onNotificationRemoved(workout)
        assertNull(shadowOf(app).nextStoppedService)
        assertTrue(MetronomeService.running)
    }

    @Test
    fun `only the workout notification counts`() {
        listener.onNotificationPosted(notification(channel = "com.xiaomi.wearable-keepaliveservice"))
        listener.onNotificationPosted(notification(packageName = "com.example.other"))
        listener.onNotificationPosted(notification(ongoing = false))
        assertNull(shadowOf(app).nextStartedService)
        listener.onNotificationPosted(workout)
        requestedStart()
    }

    @Test
    fun `nothing starts until autostart is enabled`() {
        Settings(app).autostart = false
        listener.onNotificationPosted(workout)
        assertNull(shadowOf(app).nextStartedService)
        listener.onNotificationRemoved(workout)

        Settings(app).autostart = true
        listener.onNotificationPosted(workout)
        requestedStart()
    }

    @Test
    fun `workout notifications pass the listener's system filter`() {
        val service = app.packageManager.getServiceInfo(
            ComponentName(app, WorkoutListener::class.java), PackageManager.GET_META_DATA,
        )
        // Android classifies notifications by importance only and never as "ongoing".
        assertEquals(
            setOf("alerting", "silent"),
            service.metaData.getString("android.service.notification.default_filter_types")!!.split("|").toSet(),
        )
    }

    @Test
    fun `enabling autostart without notification access opens the system setting`() {
        Settings(app).autostart = false
        ActivityScenario.launch(MainActivity::class.java).use {
            compose.onNodeWithText("Start with Mi Fitness workouts").performScrollTo().performClick()
            compose.waitForIdle()
            assertEquals(
                "android.settings.NOTIFICATION_LISTENER_DETAIL_SETTINGS",
                generateSequence { shadowOf(app).nextStartedActivity }
                    .first { it.component?.className != MainActivity::class.java.name }.action,
            )
            assertTrue(Settings(app).autostart)
        }
    }

    private fun requestedStart(): Intent {
        val intent = shadowOf(app).nextStartedService
        assertNotNull("metronome was not started", intent)
        assertEquals(MetronomeService::class.java.name, intent.component?.className)
        return intent
    }

    private fun runMetronome(intent: Intent) {
        metronome = Robolectric.buildService(MetronomeService::class.java, intent).create()
        metronome!!.get().onStartCommand(intent, 0, 1)
    }

    @Suppress("DEPRECATION")
    private fun notification(
        packageName: String = "com.xiaomi.wearable",
        channel: String = "com.xiaomi.wearable-location",
        ongoing: Boolean = true,
    ) = StatusBarNotification(
        packageName, packageName, 110, null, 10_000, 0, 0,
        Notification.Builder(app, channel).setOngoing(ongoing).build(),
        Process.myUserHandle(), 0L,
    )
}
