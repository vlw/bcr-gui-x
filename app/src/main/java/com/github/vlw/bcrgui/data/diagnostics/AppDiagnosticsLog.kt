package com.github.vlw.bcrgui.data.diagnostics

import android.util.Log
import java.io.PrintWriter
import java.io.StringWriter
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

/**
 * Lightweight, thread-safe in-memory ring buffer capturing diagnostic events
 * from the moment the application process launches.
 */
object AppDiagnosticsLog {

    private const val MAX_ENTRIES = 4000
    private val timestampFormatter: DateTimeFormatter =
        DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss.SSS", Locale.US)

    private val lock = Any()
    private val entries = ArrayDeque<String>(256)
    @Volatile
    var processStartTimeMs: Long = System.currentTimeMillis()
        private set

    fun markAppStart(message: String) {
        processStartTimeMs = System.currentTimeMillis()
        record("I", "App", message, null, mirrorToLogcat = true)
    }

    fun d(tag: String, message: String) {
        record("D", tag, message, null, mirrorToLogcat = true)
    }

    fun i(tag: String, message: String) {
        record("I", tag, message, null, mirrorToLogcat = true)
    }

    fun w(tag: String, message: String, throwable: Throwable? = null) {
        record("W", tag, message, throwable, mirrorToLogcat = true)
    }

    fun e(tag: String, message: String, throwable: Throwable? = null) {
        record("E", tag, message, throwable, mirrorToLogcat = true)
    }

    internal fun recordForTest(level: String, tag: String, message: String) {
        record(level, tag, message, null, mirrorToLogcat = false)
    }

    internal fun clearForTest() {
        synchronized(lock) {
            entries.clear()
        }
    }

    fun entryCount(): Int = synchronized(lock) { entries.size }

    fun dumpText(): String = synchronized(lock) {
        if (entries.isEmpty()) {
            "(no diagnostic events recorded yet)\n"
        } else {
            buildString(entries.size * 96) {
                for (line in entries) {
                    append(line).append('\n')
                }
            }
        }
    }

    private fun record(
        level: String,
        tag: String,
        message: String,
        throwable: Throwable?,
        mirrorToLogcat: Boolean,
    ) {
        val ts = timestampFormatter.format(
            Instant.ofEpochMilli(System.currentTimeMillis()).atZone(ZoneId.systemDefault())
        )
        val formatted = buildString {
            append(ts)
            append(" [")
            append(level)
            append('/')
            append(tag)
            append("] ")
            append(message)
            if (throwable != null) {
                append('\n')
                val sw = StringWriter()
                throwable.printStackTrace(PrintWriter(sw))
                append(sw.toString().trimEnd())
            }
        }

        synchronized(lock) {
            while (entries.size >= MAX_ENTRIES) {
                entries.removeFirst()
            }
            entries.addLast(formatted)
        }

        if (mirrorToLogcat) {
            runCatching {
                val logTag = "BcrGuiX/$tag".take(23)
                when (level) {
                    "D" -> Log.d(logTag, message, throwable)
                    "I" -> Log.i(logTag, message, throwable)
                    "W" -> Log.w(logTag, message, throwable)
                    "E" -> Log.e(logTag, message, throwable)
                    else -> Log.v(logTag, message, throwable)
                }
            }
        }
    }
}
