package com.novel.book.app.presentation.theme

import android.content.Context
import android.graphics.Typeface
import android.net.Uri
import android.provider.OpenableColumns
import android.util.LruCache
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.novel.book.app.R
import com.novel.book.app.model.ReaderFontFamily
import java.io.DataInputStream
import java.io.File
import java.io.IOException
import java.security.MessageDigest
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.mapLatest
import kotlinx.coroutines.withContext

private val Context.fontPreferences by preferencesDataStore(name = "app_fonts")
private val selectedFontKey = stringPreferencesKey("selected_font")
private const val IMPORTED_PREFIX = "imported_"
private const val MAX_FONT_BYTES = 20L * 1024L * 1024L
private val fontDigest = Regex("[0-9a-f]{64}")
private val importedFamilies = LruCache<String, FontFamily>(3)

internal data class AppFontChoice(val id: String, val label: String)

internal enum class BuiltInAppFont(val choice: AppFontChoice, val family: FontFamily?) {
    SYSTEM(AppFontChoice("system", "Phông hệ thống"), null),
    BE_VIETNAM_PRO(
        AppFontChoice("be-vietnam-pro", "Be Vietnam Pro"),
        FontFamily(
            Font(R.font.be_vietnam_pro_regular, FontWeight.Normal),
            Font(R.font.be_vietnam_pro_bold, FontWeight.Bold),
        ),
    ),
    SOURCE_SERIF(
        AppFontChoice("source-serif", "Source Serif 4"),
        FontFamily(
            Font(R.font.source_serif_regular, FontWeight.Normal),
            Font(R.font.source_serif_bold, FontWeight.Bold),
        ),
    ),
}

internal data class AppFontSettings(
    val selectedId: String = BuiltInAppFont.SYSTEM.choice.id,
    val imported: List<AppFontChoice> = emptyList(),
) {
    val choices: List<AppFontChoice> get() = BuiltInAppFont.entries.map { it.choice } + imported
    val selection: AppFontChoice get() = choices.firstOrNull { it.id == selectedId } ?: BuiltInAppFont.SYSTEM.choice
}

internal class AppFontStore(private val context: Context) {
    private val directory = File(context.filesDir, "imported-fonts")
    private val preferences = context.fontPreferences

    private val fontData = preferences.data.catch { error ->
        if (error is IOException) emit(emptyPreferences()) else throw error
    }

    val settings = fontData.map { values ->
        val imported = values.asMap().mapNotNull { (key, value) ->
            if (!key.name.startsWith(IMPORTED_PREFIX) || value !is String) return@mapNotNull null
            val id = key.name.removePrefix(IMPORTED_PREFIX)
            AppFontChoice(id, value).takeIf { fontDigest.matches(id) }
        }.sortedBy { it.label.lowercase() }
        AppFontSettings(values[selectedFontKey] ?: BuiltInAppFont.SYSTEM.choice.id, imported)
    }

    // Keep the last rendered family until the new font is ready.
    @OptIn(ExperimentalCoroutinesApi::class)
    val selectedFamily = fontData
        .map { it[selectedFontKey] ?: BuiltInAppFont.SYSTEM.choice.id }
        .distinctUntilChanged()
        .mapLatest { id ->
            val builtIn = BuiltInAppFont.entries.firstOrNull { it.choice.id == id }
            if (builtIn != null) builtIn.family else loadImported(id)
        }

    suspend fun select(choice: AppFontChoice) {
        preferences.edit { it[selectedFontKey] = choice.id }
    }

    suspend fun importFont(uri: Uri) = withContext(Dispatchers.IO) {
        val resolver = context.contentResolver
        val fileName = resolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
            ?.use { cursor -> if (cursor.moveToFirst()) cursor.getString(0) else null }
        val label = fileName?.substringBeforeLast('.')?.trim()?.take(80)?.takeIf { it.isNotEmpty() } ?: "Phông đã nhập"
        if (!directory.isDirectory && !directory.mkdirs()) throw IOException("Không tạo được thư mục lưu phông chữ.")
        val temporary = File.createTempFile("font-", ".tmp", directory)
        try {
            val digest = MessageDigest.getInstance("SHA-256")
            resolver.openInputStream(uri)?.use { input ->
                temporary.outputStream().buffered().use { output ->
                    val buffer = ByteArray(16 * 1024)
                    var total = 0L
                    while (true) {
                        val count = input.read(buffer)
                        if (count < 0) break
                        total += count
                        require(total <= MAX_FONT_BYTES) { "Tệp phông chữ vượt quá 20 MB." }
                        digest.update(buffer, 0, count)
                        output.write(buffer, 0, count)
                    }
                }
            } ?: throw IOException("Không đọc được tệp phông chữ.")
            require(isSupportedFont(temporary)) { "Tệp phông chữ không hợp lệ. Hãy chọn tệp TTF hoặc OTF." }
            val id = digest.digest().joinToString("") { "%02x".format(it) }
            val destination = fileFor(id)
            if (!destination.isFile && !temporary.renameTo(destination)) {
                throw IOException("Không lưu được phông chữ.")
            }
            val nameKey = stringPreferencesKey(IMPORTED_PREFIX + id)
            preferences.edit {
                if (it[nameKey] == null) it[nameKey] = label
                it[selectedFontKey] = id
            }
        } finally {
            temporary.delete()
        }
    }

    private suspend fun loadImported(id: String): FontFamily? {
        if (!fontDigest.matches(id)) return null
        importedFamilies.get(id)?.let { return it }
        return withContext(Dispatchers.IO) {
            val file = fileFor(id)
            // Import already validates the file. Constructing the Compose font loads it again.
            if (!file.isFile) return@withContext null
            runCatching { FontFamily(Font(file, FontWeight.Normal)) }
                .getOrNull()?.also { importedFamilies.put(id, it) }
        }
    }

    private fun fileFor(id: String): File = File(directory, id)

    private fun isSupportedFont(file: File): Boolean = runCatching {
        val sfnt = DataInputStream(file.inputStream()).use { it.readInt() }
        // TrueType or OpenType with CFF outlines, excluding font collections.
        when (sfnt) {
            0x00010000, 0x4f54544f, 0x74727565 -> Typeface.Builder(file).build() != null
            else -> false
        }
    }.getOrDefault(false)
}

@Composable
internal fun rememberAppFontStore(): AppFontStore {
    val context = LocalContext.current.applicationContext
    return remember(context) { AppFontStore(context) }
}

@Composable
internal fun AppFontStore.collectFontSettings(): State<AppFontSettings> =
    settings.collectAsState(initial = AppFontSettings())

@Composable
internal fun rememberAppFontFamily(): FontFamily? =
    rememberAppFontStore().selectedFamily.collectAsState(initial = null).value

internal val ReaderFontFamily.overrideFamily: FontFamily?
    get() = when (this) {
        ReaderFontFamily.SYSTEM -> null
        ReaderFontFamily.SERIF -> FontFamily.Serif
        ReaderFontFamily.SANS -> FontFamily.SansSerif
    }
