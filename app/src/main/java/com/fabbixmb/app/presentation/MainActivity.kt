package com.fabbixmb.app.presentation

import android.animation.ValueAnimator
import android.os.Build
import android.os.Bundle
import android.os.SystemClock
import android.view.View
import android.view.ViewTreeObserver
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.fabbixmb.app.R
import com.fabbixmb.app.data.local.AppPreferences
import com.fabbixmb.app.navigation.AppNavigation
import com.fabbixmb.app.theme.FabbixTheme
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.flow.combine
import javax.inject.Inject

@AndroidEntryPoint
class MainActivity : ComponentActivity() {
    @Inject
    lateinit var appPrefs: AppPreferences

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        var ready = false
        setContent {
            val start by remember {
                combine(appPrefs.activeServerId, appPrefs.dynamicColor) { id, dynamic -> (id != null) to dynamic }
            }.collectAsStateWithLifecycle(null)
            start?.let { (hasActiveServer, dynamicColor) ->
                FabbixTheme(dynamicColor) { AppNavigation(hasActiveServer) }
                SideEffect { ready = true }
            }
        }
        // Only a real launch shows the animated splash: not a rotation, not Android 11 and older.
        val animated = savedInstanceState == null &&
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && ValueAnimator.areAnimatorsEnabled()
        holdSplash(if (animated) resources.getInteger(R.integer.splash_duration) else 0) { ready }
    }

    /** The system removes the splash at the first drawn frame. The app keeps composing and loading behind it. */
    private fun holdSplash(minMillis: Int, isReady: () -> Boolean) {
        val until = SystemClock.uptimeMillis() + minMillis
        val content = findViewById<View>(android.R.id.content)
        content.viewTreeObserver.addOnPreDrawListener(object : ViewTreeObserver.OnPreDrawListener {
            override fun onPreDraw(): Boolean {
                if (!isReady() || SystemClock.uptimeMillis() < until) return false
                content.viewTreeObserver.removeOnPreDrawListener(this)
                return true
            }
        })
    }
}
