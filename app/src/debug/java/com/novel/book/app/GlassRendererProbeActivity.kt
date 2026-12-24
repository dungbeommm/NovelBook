package com.novel.book.app

import android.os.Bundle
import android.util.Log
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.novel.book.app.presentation.components.ReaderGlassMaterialPreview
import com.novel.book.app.presentation.components.WallpaperCard
import com.novel.book.app.presentation.MiuixAppearance
import com.novel.book.app.presentation.ReaderInterfaceMode
import com.novel.book.app.presentation.theme.LocalMiuixAppearance
import top.yukonga.miuix.kmp.glass.GlassRenderer
import top.yukonga.miuix.kmp.glass.GlassRendererDiagnostics
import top.yukonga.miuix.kmp.glass.LocalGlassRenderer
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.theme.lightColorScheme
import java.util.concurrent.atomic.AtomicBoolean

/** A data-independent real Miuix glass scene, launched only by debug tests. */
class GlassRendererProbeActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val testMode = intent.getStringExtra("mode")?.let { runCatching { ReaderInterfaceMode.valueOf(it) }.getOrNull() }
        val mode = testMode ?: if (intent.getBooleanExtra("kyant", false)) ReaderInterfaceMode.KYANT_GLASS else ReaderInterfaceMode.MIUIX_GLASS
        val engine = when (mode) {
            ReaderInterfaceMode.KYANT_GLASS -> GlassRenderer.Kyant
            ReaderInterfaceMode.FROSTED_GLASS -> GlassRenderer.Frosted
            else -> GlassRenderer.Miuix
        }
        Log.i("GlassRendererProbe", "mode=${mode.name}")
        val reported = AtomicBoolean(false)
        GlassRendererDiagnostics.onFrame = { drawn ->
            if (reported.compareAndSet(false, true)) Log.i("GlassRendererProbe", "drawn=${drawn.name}")
        }
        setContent {
            CompositionLocalProvider(
                LocalGlassRenderer provides engine,
                LocalMiuixAppearance provides MiuixAppearance().withInterfaceMode(mode),
            ) {
                MiuixTheme(colors = lightColorScheme()) {
                    Box(
                        Modifier.fillMaxSize().background(MiuixTheme.colorScheme.surface),
                        contentAlignment = Alignment.Center,
                    ) {
                        if (testMode == null) {
                            ReaderGlassMaterialPreview(Modifier.fillMaxWidth().padding(horizontal = 24.dp))
                        } else {
                            Column(Modifier.fillMaxWidth().padding(horizontal = 24.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                ReaderGlassMaterialPreview(Modifier.fillMaxWidth(), cardMaterial = true)
                                // No LocalReaderWallpaper, no page or fixed backdrop.
                                WallpaperCard(Modifier.fillMaxWidth(), insideMargin = PaddingValues(0.dp)) {
                                    Box(Modifier.fillMaxWidth().height(96.dp))
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    override fun onDestroy() {
        GlassRendererDiagnostics.onFrame = null
        super.onDestroy()
    }
}
