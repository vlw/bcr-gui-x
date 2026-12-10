package com.github.vlw.bcrgui.ui.util

import android.content.Context
import android.text.format.DateFormat
import com.github.vlw.bcrgui.R
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.util.Locale

object Formatters {

    fun formatDurationSeconds(totalSeconds: Int): String {
        val safe = totalSeconds.coerceAtLeast(0)
        val hours = safe / 3600
        val minutes = (safe % 3600) / 60
        val seconds = safe % 60
        return if (hours > 0) {
            String.format(Locale.US, "%d:%02d:%02d", hours, minutes, seconds)
        } else {
            String.format(Locale.US, "%02d:%02d", minutes, seconds)
        }
    }

    fun formatDurationMs(ms: Long): String =
        formatDurationSeconds((ms / 1000L).toInt())

    fun formatFileSize(bytes: Long): String {
        if (bytes <= 0L) return "0 B"
        val units = arrayOf("B", "KB", "MB", "GB")
        var value = bytes.toDouble()
        var unitIdx = 0
        while (value >= 1024.0 && unitIdx < units.lastIndex) {
            value /= 1024.0
            unitIdx++
        }
        return if (unitIdx == 0) {
            "${bytes} B"
        } else {
            String.format(Locale.getDefault(), "%.1f %s", value, units[unitIdx])
        }
    }

    fun formatTime(context: Context, epochMs: Long): String {
        if (epochMs <= 0L) return ""
        val zdt = Instant.ofEpochMilli(epochMs).atZone(ZoneId.systemDefault())
        val is24h = DateFormat.is24HourFormat(context)
        val pattern = if (is24h) "HH:mm" else "h:mm a"
        return zdt.format(DateTimeFormatter.ofPattern(pattern, Locale.getDefault()))
    }

    fun formatDateAndTime(context: Context, epochMs: Long): String {
        if (epochMs <= 0L) return ""
        val zdt = Instant.ofEpochMilli(epochMs).atZone(ZoneId.systemDefault())
        val datePart = zdt.format(DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM))
        val timePart = formatTime(context, epochMs)
        return "$datePart, $timePart"
    }

    fun formatShortDateAndTime(context: Context, epochMs: Long): String {
        if (epochMs <= 0L) return ""
        val zdt = Instant.ofEpochMilli(epochMs).atZone(ZoneId.systemDefault())
        val today = LocalDate.now()
        val recDate = zdt.toLocalDate()
        val timePart = formatTime(context, epochMs)
        return when (recDate) {
            today -> timePart
            today.minusDays(1) -> "${context.getString(R.string.group_yesterday)}, $timePart"
            else -> {
                val pattern = if (recDate.year == today.year) "d MMM" else "d MMM yyyy"
                "${zdt.format(DateTimeFormatter.ofPattern(pattern, Locale.getDefault()))}, $timePart"
            }
        }
    }

    fun dateSectionKey(epochMs: Long, today: LocalDate): String {
        if (epochMs <= 0L) return "UNKNOWN"
        val recDate = Instant.ofEpochMilli(epochMs).atZone(ZoneId.systemDefault()).toLocalDate()
        return when {
            recDate == today -> "TODAY"
            recDate == today.minusDays(1) -> "YESTERDAY"
            recDate.isAfter(today.minusDays(7)) -> "THIS_WEEK"
            else -> String.format(Locale.US, "MONTH_%04d_%02d", recDate.year, recDate.monthValue)
        }
    }

    fun formatSectionTitle(context: Context, key: String): String {
        return when (key) {
            "TODAY" -> context.getString(R.string.group_today)
            "YESTERDAY" -> context.getString(R.string.group_yesterday)
            "THIS_WEEK" -> context.getString(R.string.group_this_week)
            "UNKNOWN" -> context.getString(R.string.group_unknown_date)
            "ALL" -> ""
            else -> {
                val parts = key.removePrefix("MONTH_").split('_')
                val year = parts.getOrNull(0)?.toIntOrNull()
                val month = parts.getOrNull(1)?.toIntOrNull()
                if (year != null && month != null) {
                    val date = LocalDate.of(year, month, 1)
                    val formatted = date.format(DateTimeFormatter.ofPattern("LLLL yyyy", Locale.getDefault()))
                    formatted.replaceFirstChar { it.titlecase(Locale.getDefault()) }
                } else {
                    key
                }
            }
        }
    }

    fun formatSpeed(speed: Float): String {
        return when {
            speed == speed.toInt().toFloat() -> "${speed.toInt()}×"
            (speed * 10f) == (speed * 10f).toInt().toFloat() -> String.format(Locale.US, "%.1f×", speed)
            else -> String.format(Locale.US, "%.2f×", speed)
        }
    }
}
