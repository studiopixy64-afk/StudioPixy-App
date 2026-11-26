package com.example

import android.content.Context
import android.os.Looper
import androidx.test.core.app.ApplicationProvider
import com.google.firebase.FirebaseApp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.LooperMode

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
@LooperMode(LooperMode.Mode.PAUSED)
class ExampleRobolectricTest {

    @Test
    fun `read string from context`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val appName = context.getString(R.string.app_name)
        assertEquals("Studio Pixy", appName)
    }

    @Test
    fun `main activity launches cleanly when firebase is not initialized`() {
        FirebaseApp.clearInstancesForTest()
        val mainLooper = shadowOf(Looper.getMainLooper())
        val controller = Robolectric.buildActivity(MainActivity::class.java).create().start().resume()
        mainLooper.idle()
        val activity = controller.get()
        assertNotNull(activity)
        controller.pause().stop().destroy()
        mainLooper.idle()
    }
}
