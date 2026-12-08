package com.sodo.filemanager.data

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.IOException

/**
 * سلة محذوفات بسيطة: تُنقل العناصر إلى مجلد خاص بالتطبيق مع فهرس JSON
 * يحفظ المسار الأصلي حتى يمكن الاسترجاع. تعمل مع ملفات النظام عبر الروت
 * عند توفره.
 */
class TrashRepository(context: Context) {

    private val root: File = File(context.getExternalFilesDir(null) ?: context.filesDir, "trash")
    private val indexFile = File(root, "index.json")
    private val lock = Any()

    init {
        root.mkdirs()
    }

    fun entries(): List<TrashEntry> = synchronized(lock) { readIndex() }

    fun put(file: File, isDirectoryHint: Boolean? = null): TrashEntry = synchronized(lock) {
        root.mkdirs()
        val stored = FileOps.uniqueChild(root, file.name)

        val moved = runCatching { FileOps.moveTo(file, stored) }.isSuccess ||
            (RootShell.isGranted() && RootShell.move(file.path, stored.path))
        if (!moved) throw IOException("تعذر نقل العنصر إلى السلة")

        val entry = TrashEntry(
            storedName = stored.name,
            originalPath = file.absolutePath,
            deletedAt = System.currentTimeMillis(),
            isDirectory = isDirectoryHint ?: file.isDirectory,
        )
        val list = readIndex().toMutableList()
        list.add(0, entry)
        writeIndex(list)
        entry
    }

    fun restore(entry: TrashEntry): File = synchronized(lock) {
        val stored = File(root, entry.storedName)
        if (!stored.exists()) throw IOException("العنصر غير موجود في السلة")
        val original = File(entry.originalPath)
        val parent = original.parentFile ?: throw IOException("مسار غير صالح")
        if (!parent.exists()) RootShell.mkdir(parent.path)
        val dest = uniqueDestination(parent, original.name)

        val restored = runCatching { FileOps.moveTo(stored, dest) }.isSuccess ||
            (RootShell.isGranted() && RootShell.move(stored.path, dest.path))
        if (!restored) throw IOException("تعذر الاسترجاع")

        writeIndex(readIndex().filter { it.storedName != entry.storedName })
        dest
    }

    private fun uniqueDestination(parent: File, name: String): File {
        if (parent.canRead()) return FileOps.uniqueChild(parent, name)

        var candidate = File(parent, name)
        if (!RootShell.exists(candidate.path)) return candidate
        val base = name.substringBeforeLast('.', name)
        val ext = name.substringAfterLast('.', "")
        var i = 1
        while (true) {
            val newName = if (ext.isEmpty()) "$base ($i)" else "$base ($i).$ext"
            candidate = File(parent, newName)
            if (!RootShell.exists(candidate.path)) return candidate
            i++
        }
    }

    fun removePermanently(entry: TrashEntry) = synchronized(lock) {
        val stored = File(root, entry.storedName)
        FileOps.deleteRecursive(stored)
        if (stored.exists() && RootShell.isGranted()) RootShell.delete(stored.path)
        writeIndex(readIndex().filter { it.storedName != entry.storedName })
    }

    fun clear() = synchronized(lock) {
        readIndex().forEach { entry ->
            val stored = File(root, entry.storedName)
            FileOps.deleteRecursive(stored)
            if (stored.exists() && RootShell.isGranted()) RootShell.delete(stored.path)
        }
        writeIndex(emptyList())
    }

    private fun readIndex(): List<TrashEntry> {
        if (!indexFile.exists()) return emptyList()
        return try {
            val array = JSONArray(indexFile.readText())
            buildList {
                for (i in 0 until array.length()) {
                    val obj = array.getJSONObject(i)
                    add(
                        TrashEntry(
                            storedName = obj.getString("stored"),
                            originalPath = obj.getString("original"),
                            deletedAt = obj.optLong("deletedAt"),
                            isDirectory = obj.optBoolean("dir"),
                        )
                    )
                }
            }.filter { File(root, it.storedName).exists() }
        } catch (e: Exception) {
            emptyList()
        }
    }

    private fun writeIndex(list: List<TrashEntry>) {
        val array = JSONArray()
        list.forEach { entry ->
            array.put(
                JSONObject()
                    .put("stored", entry.storedName)
                    .put("original", entry.originalPath)
                    .put("deletedAt", entry.deletedAt)
                    .put("dir", entry.isDirectory)
            )
        }
        runCatching { indexFile.writeText(array.toString()) }
    }
}
