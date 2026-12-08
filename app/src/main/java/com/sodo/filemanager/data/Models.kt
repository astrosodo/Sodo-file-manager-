package com.sodo.filemanager.data

import java.io.File

/** عنصر ملف أو مجلد معروض في الواجهة. */
data class FileItem(
    val file: File,
    val name: String,
    val isDirectory: Boolean,
    val size: Long,
    val lastModified: Long,
    val isHidden: Boolean,
) {
    val path: String get() = file.absolutePath

    val extension: String
        get() = if (isDirectory) "" else name.substringAfterLast('.', "").lowercase()
}

enum class SortKey(val label: String) {
    NAME("الاسم"),
    SIZE("الحجم"),
    DATE("التاريخ"),
    TYPE("النوع"),
}

enum class ClipMode { COPY, CUT }

/** محتوى الحافظة الداخلية للنسخ/النقل. */
data class Clip(
    val mode: ClipMode,
    val paths: List<String>,
)

/** تفضيلات المستخدم المحفوظة. */
data class AppPrefs(
    val showHidden: Boolean = false,
    val grid: Boolean = true,
    val sortKey: SortKey = SortKey.NAME,
    val sortAsc: Boolean = true,
    /** null = اتبع النظام، false = فاتح، true = داكن */
    val darkTheme: Boolean? = null,
    /** 0 = Material You الديناميكي، وإلا لون ARGB */
    val seedColor: Long = 0L,
    /** وضع الروت الاختياري */
    val rootEnabled: Boolean = false,
)

enum class Screen { BROWSER, TRASH, SETTINGS }

/** عنصر محفوظ في سلة المحذوفات. */
data class TrashEntry(
    val storedName: String,
    val originalPath: String,
    val deletedAt: Long,
    val isDirectory: Boolean,
) {
    val displayName: String get() = File(originalPath).name
}
