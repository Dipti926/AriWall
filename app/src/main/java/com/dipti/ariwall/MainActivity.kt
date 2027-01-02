package com.dipti.ariwall

import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.dipti.ariwall.domain.model.UserSettings
import com.dipti.ariwall.ui.navigation.AriWallNavHost
import com.dipti.ariwall.ui.theme.AriWallTheme
import com.dipti.ariwall.ui.theme.ProvideHaptics
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        installSplashScreen()
        super.onCreate(savedInstanceState)

        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
        )

        val container = (application as AriWallApplication).container

        // Runs periodic wallpaper sync strictly while AriWall is visible in the foreground;
        // automatically cancels when the app moves to the background (ON_STOP).
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                container.foregroundAutoSyncController.runWhileInForeground()
            }
        }

        setContent {
            val settings by container.userPreferencesRepository.settingsFlow
                .collectAsState(initial = UserSettings())

            AriWallTheme(
                dynamicColor = settings.dynamicColorEnabled,
                trueOledDark = settings.trueOledDarkEnabled,
            ) {
                ProvideHaptics {
                    AriWallNavHost(
                        container = container,
                        trueOledDark = settings.trueOledDarkEnabled,
                    )
                }
            }
        }
    }

    override fun onStop() {
        super.onStop()
        // Halt background palette analysis whenever the app leaves the foreground
        (application as AriWallApplication).container.thumbnailPaletteAnalyzer.cancelPending()
    }
}
