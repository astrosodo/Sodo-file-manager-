package com.sodo.filemanager.data

import java.io.File
import java.io.IOException

/** قراءة المجلدات وتنفيذ عمليات الملفات. */
class FileRepository {

    fun toItem(file: File): FileItem = FileItem(
        file = file,
        name = file.name,
        isDirectory = file.isDirectory,
        size = if (file.isDirectory) 0L else file.length(),
        lastModified = file.lastModified(),
        isHidden = file.isHidden || file.name.startsWith("."),
    )

    /**
     * يسرد المجلد. إن فشل الوصول العادي ولم يكن وضع الروت مفعّلًا
     * فستعود القائمة فارغة. مع الروت تُقرأ العناصر المحمية عبر su.
     */
    fun list(
        dir: File,
        showHidden: Boolean,
        sortKey: SortKey,
        asc: Boolean,
        useRoot: Boolean = false,
    ): List<FileItem> {
        val files = dir.listFiles()
        val useSu = useRoot && RootShell.isGranted()
        val items: List<FileItem> = when {
            files != null && (files.isNotEmpty() || !useSu) -> files.map { toItem(it) }
            useSu -> RootShell.list(dir)?.map { entry ->
                FileItem(
                    file = File(dir, entry.name),
                    name = entry.name,
                    isDirectory = entry.isDirectory,
                    size = entry.size,
                    lastModified = entry.modified,
                    isHidden = entry.name.startsWith("."),
                )
            }.orEmpty()

            else -> emptyList()
        }

        return sort(items.filter { showHidden || !it.isHidden }, sortKey, asc)
    }

    private fun sort(items: List<FileItem>, sortKey: SortKey, asc: Boolean): List<FileItem> {
        val comparator = when (sortKey) {
            SortKey.NAME -> compareBy<FileItem> { it.name.lowercase() }
            SortKey.SIZE -> compareBy<FileItem> { it.size }
            SortKey.DATE -> compareBy<FileItem> { it.lastModified }
            SortKey.TYPE -> compareBy<FileItem> { it.extension }.thenBy { it.name.lowercase() }
        }
        val ordered = if (asc) comparator else comparator.reversed()
        return items.sortedWith(
            compareByDescending<FileItem> { it.isDirectory }.then(ordered)
        )
    }

    fun createFolder(parent: File, name: String): File {
        FileOps.validateName(name)?.let { throw IOException(it) }
        val target = File(parent, name.trim())
        if (target.exists()) throw IOException("يوجد عنصر بهذا الاسم")
        if (!target.mkdirs()) throw IOException("تعذر إنشاء المجلد")
        return target
    }

    fun rename(file: File, newName: String): File {
        FileOps.validateName(newName)?.let { throw IOException(it) }
        val trimmed = newName.trim()
        if (trimmed == file.name) return file
        val target = File(file.parentFile ?: throw IOException("مسار غير صالح"), trimmed)
        if (target.exists()) throw IOException("يوجد عنصر بهذا الاسم")
        if (!file.renameTo(target)) throw IOException("تعذر إعادة التسمية")
        return target
    }

    fun copyInto(src: File, destDir: File): File {
        if (FileOps.isSameOrInside(destDir, src)) {
            throw IOException("لا يمكن نسخ مجلد داخل نفسه")
        }
        val dest = FileOps.uniqueChild(destDir, src.name)
        FileOps.copyRecursive(src, dest)
        return dest
    }

    fun moveInto(src: File, destDir: File): File {
        if (FileOps.isSameOrInside(destDir, src)) {
            throw IOException("لا يمكن نقل مجلد داخل نفسه")
        }
        val dest = FileOps.uniqueChild(destDir, src.name)
        FileOps.moveTo(src, dest)
        return dest
    }

    fun search(
        root: File,
        query: String,
        showHidden: Boolean,
        limit: Int = 300,
    ): List<FileItem> {
        val q = query.trim().lowercase()
        if (q.isEmpty()) return emptyList()

        val results = ArrayList<FileItem>()
        val queue = ArrayDeque<File>()
        queue.add(root)
        var visited = 0

        while (queue.isNotEmpty() && results.size < limit && visited < 20000) {
            val dir = queue.removeFirst()
            val children = dir.listFiles() ?: continue
            for (child in children) {
                visited++
                val hidden = child.isHidden || child.name.startsWith(".")
                if (!showHidden && hidden) continue
                if (child.name.lowercase().contains(q)) {
                    results.add(toItem(child))
                    if (results.size >= limit) break
                }
                if (child.isDirectory) queue.add(child)
            }
        }

        return results.sortedWith(
            compareBy<FileItem> { !it.isDirectory }.thenBy { it.name.lowercase() }
        )
    }
}
