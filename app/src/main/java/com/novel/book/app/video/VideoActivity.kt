package com.novel.book.app.video

import android.app.PictureInPictureParams
import android.content.Context
import android.content.Intent
import android.content.pm.ActivityInfo
import android.content.pm.PackageManager
import android.content.res.Configuration
import android.os.Bundle
import android.util.Rational
import android.view.WindowManager
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.runtime.*
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.launch
import com.novel.book.app.NovelBookApplication
import com.novel.book.app.presentation.ReaderOverlayHost
import com.novel.book.app.presentation.LocalReaderBlurEnabled
import com.novel.book.app.presentation.SettingsStore
import com.novel.book.app.presentation.collectAsStateSafe
import com.novel.book.app.presentation.theme.ReaderTheme

class VideoActivity : ComponentActivity() {
    companion object {
        internal fun open(context: Context, source: String? = null, shelf: String = "home") {
            context.startActivity(Intent(context, VideoActivity::class.java)
                .addFlags(Intent.FLAG_ACTIVITY_REORDER_TO_FRONT)
                .putExtra("source", source).putExtra("shelf", shelf))
        }
        internal fun openEpisode(context: Context, source: String, titleId: String, episodeId: String) {
            context.startActivity(Intent(context, VideoActivity::class.java)
                .addFlags(Intent.FLAG_ACTIVITY_REORDER_TO_FRONT)
                .putExtra("source", source).putExtra("title", titleId).putExtra("episode", episodeId))
        }
    }

    private val vm by viewModels<VideoViewModel>()
    private var pip by mutableStateOf(false)
    private var full by mutableStateOf(false)
    private var unlocked by mutableStateOf(false)
    private var started = false
    private var resumed = false

    private fun route(intent: Intent) {
        val shelf = when (intent.getStringExtra("shelf")) {
            "history" -> VideoShelf.HISTORY
            "saved" -> VideoShelf.SAVED
            else -> VideoShelf.HOME
        }
        vm.open(intent.getStringExtra("source"), shelf, intent.getStringExtra("title"), intent.getStringExtra("episode"))
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        if (unlocked) route(intent)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val reader = (application as NovelBookApplication).getPlayerViewModel()
        // Do not start the browser/player from a stale internal intent while
        // the optional feature is locked. The persistent bit is authoritative.
        lifecycleScope.launch {
            val allowed = runCatching { SettingsStore(applicationContext).isVideoUnlocked() }.getOrDefault(false)
            if (!allowed) {
                finish()
                return@launch
            }
            unlocked = true
            if (savedInstanceState == null || vm.state.value == VideoState()) route(intent)
        }
        val supportsPip = packageManager.hasSystemFeature(PackageManager.FEATURE_PICTURE_IN_PICTURE)
        setContent {
            if (!unlocked) return@setContent
            val app by reader.contentUi.collectAsStateSafe()
            val state by vm.state.collectAsStateSafe()
            val watching = state.episode != null
            LaunchedEffect(watching) {
                full = watching
                if (!watching) requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
            }
            LaunchedEffect(full, pip, watching) {
                val bars = WindowCompat.getInsetsController(window, window.decorView)
                bars.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
                if (watching && (full || pip)) bars.hide(WindowInsetsCompat.Type.systemBars())
                else bars.show(WindowInsetsCompat.Type.systemBars())
            }
            LaunchedEffect(state.playing) {
                if (state.playing) window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                else window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
            }
            val back = { if (intent.hasExtra("episode")) { vm.back(); finish() } else if (!vm.back()) finish() }
            BackHandler { back() }
            ReaderTheme(
                uiTheme = app.uiTheme, colorMode = app.colorMode, seedColor = reader.currentSeedColor(),
                uiStyle = app.uiStyle, amoledDark = app.amoledDark, coverRadius = app.coverRadius,
                smoothAnimations = app.smoothAnimations, appBlurDp = app.appBlur, appearance = app.miuixAppearance,
            ) {
                // VideoStage supplies its own safe capture for the video controls.
                CompositionLocalProvider(LocalReaderBlurEnabled provides (app.appBlur > 0)) {
                    ReaderOverlayHost(blurEnabled = app.appBlur > 0) {
                        if (watching) {
                            VideoStage(vm, state, pip, full, supportsPip, back,
                                onFullscreen = { full = !full },
                                onRotate = {
                                    requestedOrientation = if (resources.configuration.orientation == Configuration.ORIENTATION_LANDSCAPE)
                                        ActivityInfo.SCREEN_ORIENTATION_SENSOR_PORTRAIT else ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
                                },
                                onPip = {
                                    val entered = runCatching {
                                        enterPictureInPictureMode(PictureInPictureParams.Builder()
                                            .setAspectRatio(Rational(16, 9)).build())
                                    }.getOrDefault(false)
                                    if (!entered) Toast.makeText(this, "Không mở được cửa sổ nổi", Toast.LENGTH_SHORT).show()
                                },
                            )
                        } else VideoBrowser(vm, state, back)
                    }
                }
            }
        }
    }

    private fun sync() = vm.lifecycle(started, resumed, pip || isInPictureInPictureMode)

    override fun onStart() {
        super.onStart()
        started = true
        sync()
    }

    override fun onResume() {
        super.onResume()
        resumed = true
        pip = isInPictureInPictureMode
        sync()
    }

    override fun onPause() {
        resumed = false
        sync()
        super.onPause()
    }

    override fun onStop() {
        started = false
        sync()
        super.onStop()
    }

    override fun onPictureInPictureModeChanged(isInPictureInPictureMode: Boolean, newConfig: Configuration) {
        super.onPictureInPictureModeChanged(isInPictureInPictureMode, newConfig)
        pip = isInPictureInPictureMode
        sync()
    }
}
