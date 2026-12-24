package com.fabbixmb.app

import android.os.Bundle
import android.view.ViewGroup
import android.widget.ImageView
import androidx.core.view.children
import com.fabbixmb.app.presentation.MainActivity
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.shadows.ShadowChoreographer
import java.time.Duration

@RunWith(RobolectricTestRunner::class)
class SplashTest {
    @Test
    fun `the logo covers a launch, then leaves, and does not return on rotation`() {
        ShadowChoreographer.setPaused(true)
        ShadowChoreographer.setFrameDelay(Duration.ofMillis(16))
        val activity = Robolectric.buildActivity(MainActivity::class.java).setup()

        assertEquals(1, activity.get().splashes())
        runFor(400)
        assertEquals(1, activity.get().splashes())
        runFor(3_000)
        assertEquals(0, activity.get().splashes())

        val restored = Robolectric.buildActivity(MainActivity::class.java).setup(Bundle())
        assertEquals(0, restored.get().splashes())
    }

    private fun MainActivity.splashes() =
        findViewById<ViewGroup>(android.R.id.content).children.count { it is ImageView }

    private fun runFor(millis: Long) = repeat((millis / 16).toInt()) {
        shadowOf(android.os.Looper.getMainLooper()).idleFor(Duration.ofMillis(16))
        Thread.sleep(2) // DataStore reads on a real thread.
    }
}
