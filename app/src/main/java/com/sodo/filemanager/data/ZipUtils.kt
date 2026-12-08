package com.sodo.filemanager.data

import java.io.BufferedInputStream
import java.io.BufferedOutputStream
import java.io.File
import java.io.IOException
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

/** ضغط وفك ضغط ملفات ZIP مع حماية من Zip Slip. */
object ZipUtils {

    fun zip(sources: List<File>, destination: File) {
        if (sources.isEmpty()) throw IOException("لا توجد عناصر للضغط")
        ZipOutputStream(BufferedOutputStream(destination.outputStream())).use { out ->
            sources.forEach { addEntry(it, it.name, out) }
        }
    }

    private fun addEntry(file: File, entryName: String, out: ZipOutputStream) {
        if (file.isDirectory) {
            out.putNextEntry(ZipEntry("$entryName/"))
            out.closeEntry()
            file.listFiles()?.forEach { child ->
                addEntry(child, "$entryName/${child.name}", out)
            }
        } else {
            out.putNextEntry(ZipEntry(entryName))
            file.inputStream().use { input -> input.copyTo(out) }
            out.closeEntry()
        }
    }

    fun unzip(zipFile: File, destination: File) {
        destination.mkdirs()
        val destRoot = destination.canonicalPath
        val destPrefix = destRoot + File.separator

        ZipInputStream(BufferedInputStream(zipFile.inputStream())).use { input ->
            var entry: ZipEntry? = input.nextEntry
            while (entry != null) {
                val target = File(destination, entry.name)
                val targetPath = target.canonicalPath
                if (targetPath != destRoot && !targetPath.startsWith(destPrefix)) {
                    throw IOException("ملف ZIP غير آمن")
                }
                if (entry.isDirectory) {
                    target.mkdirs()
                } else {
                    target.parentFile?.mkdirs()
                    target.outputStream().use { output -> input.copyTo(output) }
                }
                input.closeEntry()
                entry = input.nextEntry
            }
        }
    }
}
