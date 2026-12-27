package com.example

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.pm.ActivityInfo
import android.os.Build
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import com.example.ui.GameScreen
import com.example.ui.MainMenuScreen
import com.example.ui.theme.MyApplicationTheme
import com.example.viewmodel.GameScreenState
import com.example.viewmodel.GameViewModel

tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

class MainActivity : ComponentActivity() {
    private val viewModel: GameViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            window.attributes.layoutInDisplayCutoutMode =
                WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
        }
        hideSystemBars()
        setContent {
            MyApplicationTheme {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = Color(0xFF020617)
                ) {
                    ScorchedTanksApp(viewModel = viewModel)
                }
            }
        }
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) {
            hideSystemBars()
        }
    }

    private fun hideSystemBars() {
        WindowCompat.setDecorFitsSystemWindows(window, false)
        val controller = WindowInsetsControllerCompat(window, window.decorView)
        controller.systemBarsBehavior =
            WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        controller.hide(WindowInsetsCompat.Type.systemBars())
    }
}

@Composable
fun ScorchedTanksApp(
    viewModel: GameViewModel,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val screenState by viewModel.screenState.collectAsState()
    val settings by viewModel.settings.collectAsState()

    // Force landscape mode when in game, restore auto/unspecified orientation at main menu
    DisposableEffect(screenState) {
        val activity = context.findActivity()
        if (activity != null) {
            if (screenState != GameScreenState.MENU) {
                activity.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
            } else {
                activity.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
            }
        }
        onDispose {
            activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
        }
    }

    if (screenState == GameScreenState.MENU) {
        MainMenuScreen(
            currentSettings = settings,
            onStartGame = { newSettings ->
                viewModel.updateSettings(newSettings)
                viewModel.startMatch()
            },
            onLoadCorrespondenceCode = { code ->
                viewModel.loadCorrespondenceTurn(code)
            },
            onPlaySlot = { slotNumber, matchId, turnCode, p1Name, p2Name ->
                if (turnCode != null) {
                    viewModel.loadCorrespondenceSlot(slotNumber, matchId, turnCode, p1Name, p2Name)
                } else {
                    viewModel.startCorrespondenceSlot(slotNumber, matchId, p1Name, p2Name)
                }
            },
            modifier = modifier.safeDrawingPadding()
        )
    } else {
        BackHandler {
            viewModel.returnToMenu()
        }
        GameScreen(
            viewModel = viewModel,
            modifier = modifier.fillMaxSize()
        )
    }
}
