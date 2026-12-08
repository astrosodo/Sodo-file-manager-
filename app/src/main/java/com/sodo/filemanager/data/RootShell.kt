package com.sodo.filemanager.data

import android.os.Process
import java.io.File
import java.util.concurrent.TimeUnit

/**
 * جسر اختياري إلى صلاحية الروت (Superuser).
 * لا يفعل شيئًا إن لم تكن الصلاحية ممنوحة أو إن لم يوجد su.
 */
object RootShell {

    private val suBinary: String by lazy {
        listOf(
            "/system/bin/su",
            "/system/xbin/su",
            "/sbin/su",
            "/su/bin/su",
            "/debug_ramdisk/su",
        ).firstOrNull { File(it).exists() } ?: "su"
    }

    @Volatile
    private var granted = false

    data class Result(val exitCode: Int, val output: String) {
        val ok: Boolean get() = exitCode == 0
    }

    data class Entry(
        val name: String,
        val isDirectory: Boolean,
        val size: Long,
        val modified: Long,
    )

    fun isGranted(): Boolean = granted

    fun reset() {
        granted = false
    }

    /** يطلب الصلاحية (قد يظهر حوار Superuser). */
    fun request(): Boolean {
        val result = run("id")
        granted = result.ok && result.output.contains("uid=0")
        return granted
    }

    @Synchronized
    fun run(command: String): Result {
        return try {
            val process = ProcessBuilder(suBinary, "-c", command)
                .redirectErrorStream(true)
                .start()

            val output = StringBuilder()
            val reader = Thread {
                runCatching {
                    process.inputStream.bufferedReader().use { stream ->
                        val text = stream.readText()
                        synchronized(output) { output.append(text) }
                    }
                }
            }
            reader.isDaemon = true
            reader.start()

            val finished = process.waitFor(30, TimeUnit.SECONDS)
            if (!finished) {
                process.destroy()
                reader.join(1000)
                Result(-1, output.toString())
            } else {
                reader.join(2000)
                Result(process.exitValue(), output.toString())
            }
        } catch (e: Exception) {
            Result(-1, e.message ?: "root error")
        }
    }

    /** يسرد محتويات مجلد عبر الروت، أو null عند الفشل. */
    fun list(dir: File): List<Entry>? {
        if (!granted) return null
        val command = "cd ${quote(dir.path)} && " +
            "find . -mindepth 1 -maxdepth 1 -exec stat -c '%s|%Y|%F|%n' {} +"
        val result = run(command)
        if (!result.ok && result.output.isBlank()) return null

        return result.output.lineSequence()
            .filter { it.isNotBlank() }
            .mapNotNull { line ->
                val parts = line.split('|', limit = 4)
                if (parts.size < 4) return@mapNotNull null
                val name = parts[3].removePrefix("./")
                if (name.isEmpty() || name == "." || name == "..") return@mapNotNull null
                Entry(
                    name = name,
                    isDirectory = parts[2].contains("directory"),
                    size = parts[0].toLongOrNull() ?: 0L,
                    modified = (parts[1].toLongOrNull() ?: 0L) * 1000L,
                )
            }
            .take(5000)
            .toList()
    }

    fun exists(path: String): Boolean =
        run("[ -e ${quote(path)} ]").ok

    fun mkdir(path: String): Boolean =
        run("mkdir -p -- ${quote(path)}").ok

    fun delete(path: String): Boolean =
        run("rm -rf -- ${quote(path)}").ok

    fun move(source: String, destination: String): Boolean =
        run("mv -f -- ${quote(source)} ${quote(destination)}").ok

    fun copy(source: String, destination: String): Boolean =
        run("cp -a -- ${quote(source)} ${quote(destination)}").ok

    /** ينسخ ملفًا محميًا إلى ذاكرة التطبيق المؤقتة لفتحه. */
    fun copyToCache(source: File, cacheDir: File): File? {
        if (!granted) return null
        cacheDir.mkdirs()
        val destination = File(cacheDir, source.name)
        if (destination.exists()) destination.delete()

        val uid = Process.myUid()
        val command = "cp -a -- ${quote(source.path)} ${quote(destination.path)}" +
            " && chmod 600 ${quote(destination.path)}" +
            " && chown $uid:$uid ${quote(destination.path)}"

        val result = run(command)
        return if (result.ok && destination.exists()) destination else null
    }

    private fun quote(value: String): String =
        "'" + value.replace("'", "'\\''") + "'"
}
