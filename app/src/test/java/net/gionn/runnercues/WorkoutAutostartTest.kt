package net.gionn.runnercues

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

@RunWith(AndroidJUnit4::class)
class WorkoutAutostartTest {
    @get:Rule
    val compose = createEmptyComposeRule()

    private val app = ApplicationProvider.getApplicationContext<Application>()
    private val listener = Robolectric.buildService(WorkoutListener::class.java).create().get()
    private val workout = notification()
    private val run = RunServiceDriver()

    @Before
    fun setUp() {
        Settings(app).setStartsWithWorkout(Feature.METRONOME, true)
    }

    @After
    fun tearDown() {
        run.destroy()
    }

    @Test
    fun `metronome runs for the duration of a workout`() {
        listener.onNotificationPosted(workout)
        run.deliver(requestedStart())
        listener.onNotificationRemoved(workout)
        run.deliver()
        assertTrue(RunService.active.isEmpty())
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
        RunService.start(app, setOf(Feature.METRONOME))
        run.deliver()
        listener.onNotificationPosted(workout)
        shadowOf(app).nextStartedService?.let { run.deliver(it) }
        listener.onNotificationRemoved(workout)
        assertNull(shadowOf(app).nextStartedService)
        assertEquals(setOf(Feature.METRONOME), RunService.active)
    }

    @Test
    fun `each feature follows workouts only if it is set to`() {
        Settings(app).bandAddress = "00:11:22:33:44:55"
        Settings(app).setStartsWithWorkout(Feature.METRONOME, false)
        Settings(app).setStartsWithWorkout(Feature.HEART_RATE, true)
        listener.onNotificationPosted(workout)
        run.deliver(requestedStart())
        assertEquals(setOf(Feature.HEART_RATE), RunService.active)
    }

    @Test
    fun `heart rate does not follow workouts without a band`() {
        Settings(app).setStartsWithWorkout(Feature.METRONOME, false)
        Settings(app).setStartsWithWorkout(Feature.HEART_RATE, true)
        listener.onNotificationPosted(workout)
        assertNull(shadowOf(app).nextStartedService)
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
        Settings(app).setStartsWithWorkout(Feature.METRONOME, false)
        listener.onNotificationPosted(workout)
        assertNull(shadowOf(app).nextStartedService)
        listener.onNotificationRemoved(workout)

        Settings(app).setStartsWithWorkout(Feature.METRONOME, true)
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
        Settings(app).setStartsWithWorkout(Feature.METRONOME, false)
        ActivityScenario.launch(MainActivity::class.java).use {
            compose.onNodeWithText("Start with Mi Fitness workouts").assertDoesNotExist()
            compose.onNodeWithText("Settings").performScrollTo().performClick()
            compose.onNodeWithText("Start with Mi Fitness workouts").performClick()
            compose.waitForIdle()
            assertEquals(
                "android.settings.NOTIFICATION_LISTENER_DETAIL_SETTINGS",
                generateSequence { shadowOf(app).nextStartedActivity }
                    .first { it.component?.className != MainActivity::class.java.name }.action,
            )
            assertTrue(Settings(app).startsWithWorkout(Feature.METRONOME))
        }
    }

    private fun requestedStart(): Intent {
        val intent = shadowOf(app).nextStartedService
        assertNotNull("metronome was not started", intent)
        assertEquals(RunService::class.java.name, intent.component?.className)
        return intent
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
