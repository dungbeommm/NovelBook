package com.novel.book.app.model

import androidx.compose.runtime.Immutable

enum class UiStyle(
    val id: String,
    val title: String,
    val subtitle: String,
    val badge: String,
) {
    MORNYE(
        id = "mornye",
        title = "Mornye · Liquid Glass",
        subtitle = "Kính lỏng cho thanh nổi & nút điều khiển, thẻ nội dung sắc nét và lò xo mượt kiểu Apple HIG",
        badge = "Mặc định",
    ),
    MD3(
        id = "md3",
        title = "Material 3 Expressive",
        subtitle = "Màu động Monet theo bìa & hình nền, chuyển cảnh Fade-Through và bo tròn mềm mại",
        badge = "Expressive",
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
            entries.firstOrNull { it.id == raw || it.name == raw } ?: MORNYE
    }
}

enum class TaskbarStyle(
    val id: String,
    val title: String,
    val subtitle: String,
) {
    FLOATING_PILL(
        id = "floating_pill",
        title = "Viên thuốc nổi (Mặc định)",
        subtitle = "Thanh 3 tab nối liền cùng thẻ Mini-Player giọt nước",
    ),
    PILL_CD(
        id = "pill_cd",
        title = "Thanh 3 nút + Đĩa xoay",
        subtitle = "Thanh điều hướng 3 mục trái + nút bìa xoay vòng tiến độ",
    ),
    ;

    companion object {
        fun fromId(raw: String?): TaskbarStyle =
            entries.firstOrNull { it.id == raw || it.name == raw } ?: FLOATING_PILL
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
    NIGHT("night", "Tối giản hiện đại", "Bìa trung tâm cân đối, cụm 5 nút phát và 3 nút chức năng gọn gàng"),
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
    WAVE("wave", "Sóng âm", "Đường sóng uốn lượn sinh động"),
    LINEAR("linear", "Thanh trượt", "Thanh Expressive gọn rõ ràng"),
    VINYL("vinyl", "Đĩa xoay", "Bìa đĩa xoay cổ điển"),
    ;

    companion object {
        fun fromId(raw: String?): PlayerSeekStyle =
            entries.firstOrNull { it.id == raw || it.name == raw } ?: WAVE
    }
}

enum class ReaderFontFamily(
    val id: String,
    val label: String,
) {
    SYSTEM("system", "Hệ thống"),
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
data class VoiceCloneRecording(
    val id: String,
    val name: String,
    val language: String = "vi",
    val gender: String = "Nữ",
    val durationSec: Int = 18,
    val createdAt: Long = System.currentTimeMillis(),
    val audioPath: String? = null,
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
    val warpInstalled: Boolean = false,
    val warpVpnActive: Boolean = false,
    val dnsLabel: String = "Cloudflare · 1.1.1.1",
    val novelbookInstalledCount: Int = 0,
    val novelbookEnabledCount: Int = 0,
    val novelbookRepoCount: Int = 0,
)
