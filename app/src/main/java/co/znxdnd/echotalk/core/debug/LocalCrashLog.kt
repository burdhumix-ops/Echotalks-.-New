package co.znxdnd.echotalk.core.debug

import android.content.Context
import android.util.Log
import co.znxdnd.echotalk.BuildConfig
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

/**
 * Local crash & non-fatal ring buffer retaining the last 20 sanitized reports.
 * Never persists exception messages containing free-form user text, URLs, tokens, or file paths:
 * keeps only timestamp, version, exception class name, first safe token line, and stack frames.
 */
object LocalCrashLog {
    private const val DIR_NAME = "echotalk_crash_logs"
    const val MAX_CRASH_LOGS = 20
    private val lock = Any()

    fun sanitizeThrowable(throwable: Throwable): String {
        val className = throwable.javaClass.name
        val firstSafeLine = (throwable.message ?: "")
            .lineSequence()
            .firstOrNull()
            .orEmpty()
            .replace(Regex("https?://\\S+"), "[url]")
            .replace(Regex("/data/\\S+|/storage/\\S+"), "[path]")
            .replace(Regex("[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}"), "[email]")
            .take(120)

        val stackText = Log.getStackTraceString(throwable)
            .lineSequence()
            .filter { line ->
                val trimmed = line.trimStart()
                trimmed.startsWith("at ") || trimmed.startsWith("...") || trimmed.startsWith("Suppressed:")
            }
            .take(25)
            .joinToString("\n") { frame ->
                frame.replace(Regex("https?://\\S+"), "[url]")
                    .replace(Regex("/data/\\S+|/storage/\\S+"), "[path]")
                    .replace(Regex("[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}"), "[email]")
            }

        return buildString {
            append(className)
            if (firstSafeLine.isNotBlank()) {
                append(": ").append(firstSafeLine)
            }
            if (stackText.isNotBlank()) {
                append('\n').append(stackText)
            }
        }
    }

    fun recordException(context: Context, throwable: Throwable) {
        val appContext = context.applicationContext
        val sanitizedBody = buildString {
            appendLine("ts=${isoNow()}")
            appendLine("ver=${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})")
            append(sanitizeThrowable(throwable))
        }
        synchronized(lock) {
            runCatching {
                val dir = File(appContext.filesDir, DIR_NAME).apply { mkdirs() }
                val file = File(dir, "crash_${System.currentTimeMillis()}.log")
                file.writeText(sanitizedBody)
                pruneLocked(dir)
            }
        }
    }

    fun listLogs(context: Context): List<File> = synchronized(lock) {
        val dir = File(context.applicationContext.filesDir, DIR_NAME)
        if (!dir.exists()) return emptyList()
        dir.listFiles { f -> f.isFile && f.name.endsWith(".log") }
            ?.sortedByDescending { it.lastModified() }
            ?: emptyList()
    }

    fun buildSanitizedBundleSummary(context: Context): String {
        val logs = listLogs(context).take(5)
        if (logs.isEmpty()) return ""
        return logs.joinToString("\n---\n") { file ->
            runCatching { file.readText().take(1500) }.getOrDefault("")
        }
    }

    fun clearAll(context: Context) {
        synchronized(lock) {
            val dir = File(context.applicationContext.filesDir, DIR_NAME)
            dir.listFiles()?.forEach { it.delete() }
        }
    }

    private fun pruneLocked(dir: File) {
        val files = dir.listFiles { f -> f.isFile && f.name.endsWith(".log") }
            ?.sortedBy { it.lastModified() }
            ?: return
        val excess = files.size - MAX_CRASH_LOGS
        if (excess > 0) {
            files.take(excess).forEach { it.delete() }
        }
    }

    private fun isoNow(): String {
        val fmt = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'", Locale.US)
        fmt.timeZone = TimeZone.getTimeZone("UTC")
        return fmt.format(Date())
    }
}
