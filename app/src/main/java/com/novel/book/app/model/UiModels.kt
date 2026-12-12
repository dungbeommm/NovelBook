package com.novel.book.app.model

import androidx.compose.runtime.Immutable

enum class UiStyle(
    val id: String,
    val title: String,
    val subtitle: String,
    val badge: String,
) {
    MIUIX(
        id = "md3",
        title = "Miuix",
        subtitle = "Thẻ bo góc, tiêu đề lớn và điều khiển theo kiểu Miuix",
        badge = "Mặc định",
    ),
    MINIMALIST(
        id = "minimalist",
        title = "Minimalist",
        subtitle = "Siêu tối giản nét mực mảnh, tập trung 100% vào nội dung",
        badge = "Tối giản",
    ),
    ;

    companion object {
        fun fromId(raw: String?): UiStyle =
            entries.firstOrNull { it.id == raw || it.name == raw || (it == MIUIX && raw == "MD3") } ?: MIUIX
    }
}

enum class TaskbarStyle(
    val id: String,
    val title: String,
    val subtitle: String,
) {
    FIXED(
        id = "fixed",
        title = "Cố định (Mặc định)",
        subtitle = "Mini Player nằm ngay phía trên thanh điều hướng",
    ),
    FLOATING_PILL(
        id = "floating_pill",
        title = "Nổi đầy đủ",
        subtitle = "Kéo thanh điều khiển có bìa, tên truyện và danh sách chương",
    ),
    PILL_CD(
        id = "pill_cd",
        title = "Nổi thu gọn",
        subtitle = "Kéo thanh gọn với nút phát, chương trước và chương sau",
    ),
    ;

    companion object {
        fun fromId(raw: String?): TaskbarStyle =
            entries.firstOrNull { it.id == raw || it.name == raw } ?: FIXED
    }
}

enum class CoverRadiusStyle(
    val id: String,
    val label: String,
    val cornerDp: Int,
) {
    SOFT("soft", "Bo vừa", 20),
    ROUND("round", "Bo tròn", 28),
    SHARP("sharp", "Vuông nhẹ", 8),
    ;

    companion object {
        fun fromId(raw: String?): CoverRadiusStyle =
            entries.firstOrNull { it.id == raw || it.name == raw } ?: SOFT
    }
}

enum class PlayerLayoutStyle(
    val id: String,
    val label: String,
    val description: String,
) {
    FULL("full", "Bìa lớn", "Ảnh bìa trung tâm lớn & các nút điều khiển nổi bật"),
    KARAOKE("karaoke", "Karaoke", "Thu gọn bìa, mở rộng danh sách câu lời đọc trực tiếp"),
    NIGHT("night", "Tối giản hiện đại", "Bìa trung tâm gọn hơn, giữ đầy đủ các nút điều khiển"),
    ;

    companion object {
        fun fromId(raw: String?): PlayerLayoutStyle =
            entries.firstOrNull { it.id == raw || it.name == raw } ?: FULL
    }
}

enum class PlayerSeekStyle(
    val id: String,
    val label: String,
    val description: String,
) {
    LINEAR("linear", "Bìa truyện", "Hiển thị ảnh bìa truyện"),
    VINYL("vinyl", "Đĩa xoay", "Bìa đĩa xoay cổ điển"),
    ;

    companion object {
        fun fromId(raw: String?): PlayerSeekStyle =
            entries.firstOrNull { it.id == raw || it.name == raw } ?: LINEAR
    }
}

enum class PlayerBackdropStyle(
    val id: String,
    val label: String,
    val description: String,
) {
    BLURRED("blurred", "Nền mờ", "Ảnh bìa được làm mờ"),
    DYNAMIC_FLOW("dynamic_flow", "Nền động (Dynamic Flow)", "Màu ảnh bìa chuyển động khi đang phát");

    companion object {
        fun fromId(raw: String?): PlayerBackdropStyle =
            entries.firstOrNull { it.id == raw } ?: BLURRED
    }
}

enum class DynamicFlowColorMode(val id: String, val label: String) {
    SYSTEM("system", "Theo hệ thống"),
    LIGHT("light", "Sáng"),
    DARK("dark", "Tối"),
    ADAPTIVE("adaptive", "Thích ứng theo ảnh bìa");

    fun isDark(systemDark: Boolean, appDark: Boolean, artworkDark: Boolean?): Boolean = when (this) {
        SYSTEM -> systemDark
        LIGHT -> false
        DARK -> true
        ADAPTIVE -> artworkDark ?: appDark
    }

    companion object {
        fun fromId(raw: String?): DynamicFlowColorMode = entries.firstOrNull { it.id == raw } ?: DARK
    }
}

enum class ReaderFontFamily(
    val id: String,
    val label: String,
) {
    SYSTEM("system", "Theo ứng dụng"),
    SERIF("serif", "Serif"),
    SANS("sans", "Sans"),
    ;

    companion object {
        fun fromId(raw: String?): ReaderFontFamily =
            entries.firstOrNull { it.id == raw || it.name == raw } ?: SYSTEM
    }
}

@Immutable
data class GoogleProfile(
    val signedIn: Boolean = false,
    val name: String = "",
    val email: String = "",
    val photoUrl: String = "",
    val avatarColor: String = "#1A73E8",
    val lastSignedInAt: Long = 0L,
)

@Immutable
data class BrowserAccountSession(
    val id: String,
    val siteName: String,
    val domain: String,
    val username: String = "",
    val signedIn: Boolean = true,
    val updatedAt: Long = 0L,
)

@Immutable
data class DriveBackupEntry(
    val id: String,
    val name: String,
    val kind: String = "backup",
    val sizeBytes: Long = 0L,
    val updatedAt: Long = 0L,
    val jsonPayload: String = "",
)

@Immutable
data class ReadingStatsSummary(
    val totalStories: Int = 0,
    val listeningStories: Int = 0,
    val completedChapters: Int = 0,
    val epubCount: Int = 0,
    val webCount: Int = 0,
    val estimatedMinutes: Int = 0,
    val streakDays: Int = 1,
    val recentDomains: List<Pair<String, Int>> = emptyList(),
    val topStories: List<Story> = emptyList(),
)

@Immutable
data class StorageStatsSummary(
    val epubBytes: Long = 0L,
    val audioCacheBytes: Long = 0L,
    val coverCacheBytes: Long = 0L,
    val voiceModelBytes: Long = 0L,
    val browserDataBytes: Long = 0L,
    val databaseBytes: Long = 0L,
    val driveUsedBytes: Long = 0L,
    val driveQuotaBytes: Long = 15L * 1024L * 1024L * 1024L,
) {
    val totalLocalBytes: Long
        get() = epubBytes + audioCacheBytes + coverCacheBytes + voiceModelBytes + browserDataBytes + databaseBytes
}

@Immutable
data class ExtensionStatusSummary(
    val adBlockInstalled: Boolean = false,
    val adBlockVersion: String? = null,
    val adBlockRuleCount: Int = 0,
    val dnsLabel: String = "Cloudflare · 1.1.1.1",
    val novelbookInstalledCount: Int = 0,
    val novelbookEnabledCount: Int = 0,
    val novelbookRepoCount: Int = 0,
)


enum class BackPreviewStyle(val label: String) {
    MIUIX("Miuix"),
    AOSP("AOSP"),
    OFF("Tắt");

    companion object {
        fun fromId(value: String?): BackPreviewStyle = entries.firstOrNull { it.name == value } ?: MIUIX
    }
}
