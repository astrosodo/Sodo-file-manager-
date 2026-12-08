package com.sodo.filemanager.data

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.IOException

/**
 * سلة محذوفات بسيطة: تُنقل العناصر إلى مجلد خاص بالتطبيق مع فهرس JSON
 * يحفظ المسار الأصلي حتى يمكن الاسترجاع.
 */
class TrashRepository(context: Context) {

    private val root: File = File(context.getExternalFilesDir(null) ?: context.filesDir, "trash")
    private val indexFile = File(root, "index.json")
    private val lock = Any()

    init {
        root.mkdirs()
    }

    fun entries(): List<TrashEntry> = synchronized(lock) { readIndex() }

    fun put(file: File): TrashEntry = synchronized(lock) {
        root.mkdirs()
        val stored = FileOps.uniqueChild(root, file.name)
        FileOps.moveTo(file, stored)
        val entry = TrashEntry(
            storedName = stored.name,
            originalPath = file.absolutePath,
            deletedAt = System.currentTimeMillis(),
            isDirectory = file.isDirectory,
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
        parent.mkdirs()
        val dest = FileOps.uniqueChild(parent, original.name)
        FileOps.moveTo(stored, dest)
        writeIndex(readIndex().filter { it.storedName != entry.storedName })
        dest
    }

    fun removePermanently(entry: TrashEntry) = synchronized(lock) {
        FileOps.deleteRecursive(File(root, entry.storedName))
        writeIndex(readIndex().filter { it.storedName != entry.storedName })
    }

    fun clear() = synchronized(lock) {
        readIndex().forEach { FileOps.deleteRecursive(File(root, it.storedName)) }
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
