package com.fabbixmb.app.presentation

import android.graphics.drawable.Animatable
import android.os.Bundle
import android.view.View
import android.view.ViewGroup
import android.view.ViewGroup.LayoutParams.MATCH_PARENT
import android.view.ViewTreeObserver
import android.widget.ImageView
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
        // Only on a real launch, not on a rotation.
        val splash = if (savedInstanceState == null) addSplash() else null
        holdFirstFrame({ ready }) { splash?.play() }
    }

    /** Drawn by the app: not every phone shows the splash of the system, and Android 11 and older cannot animate it. */
    private fun addSplash() = ImageView(this).also {
        it.setImageResource(R.drawable.splash_logo)
        it.setBackgroundResource(R.color.window_background)
        it.scaleType = ImageView.ScaleType.CENTER
        it.isClickable = true // Taps must not reach the screen behind it.
        addContentView(it, ViewGroup.LayoutParams(MATCH_PARENT, MATCH_PARENT))
    }

    private fun ImageView.play() = postOnAnimation {
        (drawable as Animatable).start()
        animate().alpha(0f).setStartDelay(SPLASH_MILLIS).setDuration(200).withEndAction { (parent as ViewGroup).removeView(this) }
    }

    private fun holdFirstFrame(isReady: () -> Boolean, onReady: () -> Unit) {
        val content = findViewById<View>(android.R.id.content)
        content.viewTreeObserver.addOnPreDrawListener(object : ViewTreeObserver.OnPreDrawListener {
            override fun onPreDraw(): Boolean {
                if (!isReady()) return false
                content.viewTreeObserver.removeOnPreDrawListener(this)
                onReady()
                return true
            }
        })
    }
}

/** The animation in splash_logo.xml takes 600 ms, the finished logo stays a little longer. */
private const val SPLASH_MILLIS = 700L
