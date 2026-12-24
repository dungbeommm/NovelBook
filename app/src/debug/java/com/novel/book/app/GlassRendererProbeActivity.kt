package com.novel.book.app

import android.os.Bundle
import android.util.Log
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.novel.book.app.presentation.components.ReaderGlassMaterialPreview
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
        val engine = if (intent.getBooleanExtra("kyant", false)) GlassRenderer.Kyant else GlassRenderer.Miuix
        val reported = AtomicBoolean(false)
        GlassRendererDiagnostics.onFrame = { drawn ->
            if (reported.compareAndSet(false, true)) Log.i("GlassRendererProbe", "drawn=${drawn.name}")
        }
        setContent {
            CompositionLocalProvider(LocalGlassRenderer provides engine) {
                MiuixTheme(colors = lightColorScheme()) {
                    Box(
                        Modifier.fillMaxSize().background(MiuixTheme.colorScheme.surface),
                        contentAlignment = Alignment.Center,
                    ) {
                        ReaderGlassMaterialPreview(Modifier.fillMaxWidth().padding(horizontal = 24.dp))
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
