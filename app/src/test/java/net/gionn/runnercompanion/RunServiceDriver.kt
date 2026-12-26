package net.gionn.runnercompanion

import android.app.Application
import android.app.Service
import android.content.Intent
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.robolectric.Robolectric
import org.robolectric.Shadows.shadowOf
import org.robolectric.android.controller.ServiceController

/** Robolectric records service starts without running them, so tests deliver them through this. */
class RunServiceDriver {
    private val app = ApplicationProvider.getApplicationContext<Application>()
    private var controller: ServiceController<RunService>? = null

    val service: RunService get() = controller!!.get()

    fun deliver(intent: Intent? = shadowOf(app).nextStartedService) {
        assertNotNull("no service start was requested", intent)
        val running = controller
            ?: Robolectric.buildService(RunService::class.java, intent).create().also { controller = it }
        assertEquals(Service.START_NOT_STICKY, running.get().onStartCommand(intent, 0, 1))
    }

    fun destroy() {
        controller?.destroy()
        controller = null
    }
}
