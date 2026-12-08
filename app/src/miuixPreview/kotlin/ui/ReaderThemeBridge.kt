package ui

import androidx.compose.runtime.Composable
import com.novel.book.app.presentation.theme.LocalUiStyleConfig

/** Theme input expected by the unchanged Miuix demo component. */
@Composable
fun isInDarkTheme(): Boolean = LocalUiStyleConfig.current.isDark
