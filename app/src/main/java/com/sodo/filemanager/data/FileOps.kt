package com.sodo.filemanager.data

import java.io.File
import java.io.IOException

/** عمليات الملفات الأساسية مع حماية من الأخطاء الشائعة. */
object FileOps {

    fun isSameOrInside(child: File, parent: File): Boolean {
        val c = child.absoluteFile.normalize().path
        val p = parent.absoluteFile.normalize().path
        return c == p || c.startsWith(p + File.separator)
    }

    /** يعيد ملفًا غير موجود بنفس الاسم، ويضيف (1) (2)... عند التعارض. */
    fun uniqueChild(dir: File, name: String): File {
        var candidate = File(dir, name)
        if (!candidate.exists()) return candidate

        val base = name.substringBeforeLast('.', name)
        val ext = name.substringAfterLast('.', "")
        var i = 1
        while (true) {
            val newName = if (ext.isEmpty()) "$base ($i)" else "$base ($i).$ext"
            candidate = File(dir, newName)
            if (!candidate.exists()) return candidate
            i++
        }
    }

    fun deleteRecursive(file: File) {
        if (file.isDirectory) {
            file.listFiles()?.forEach { deleteRecursive(it) }
        }
        file.delete()
    }

    fun copyRecursive(src: File, dest: File) {
        if (src.isDirectory) {
            if (!dest.exists() && !dest.mkdirs()) throw IOException("تعذر إنشاء مجلد")
            src.listFiles()?.forEach { child ->
                copyRecursive(child, File(dest, child.name))
            }
        } else {
            dest.parentFile?.mkdirs()
            src.inputStream().use { input ->
                dest.outputStream().use { output ->
                    input.copyTo(output)
                }
            }
            dest.setLastModified(src.lastModified())
        }
    }

    /** ينقل ملفًا/مجلدًا، ويعود إلى النسخ ثم الحذف عند فشل النقل المباشر. */
    fun moveTo(src: File, dest: File) {
        if (src.renameTo(dest)) return
        copyRecursive(src, dest)
        deleteRecursive(src)
    }

    /** يعيد رسالة خطأ إن كان الاسم غير صالح، أو null إن كان صالحًا. */
    fun validateName(name: String): String? {
        val trimmed = name.trim()
        return when {
            trimmed.isEmpty() -> "الاسم فارغ"
            trimmed == "." || trimmed == ".." -> "اسم غير صالح"
            trimmed.contains('/') || trimmed.contains('\u0000') -> "الاسم يحتوي رموزًا غير مسموحة"
            trimmed.length > 255 -> "الاسم طويل جدًا"
            else -> null
        }
    }
}
