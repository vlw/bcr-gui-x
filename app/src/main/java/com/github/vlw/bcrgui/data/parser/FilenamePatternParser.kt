package com.github.vlw.bcrgui.data.parser

import com.github.vlw.bcrgui.data.model.BcrCallParty
import com.github.vlw.bcrgui.data.model.BcrRecordingMetadata
import java.time.LocalDateTime
import java.time.OffsetDateTime
import java.time.ZoneId
import java.time.ZoneOffset
import java.util.regex.Matcher
import java.util.regex.Pattern

data class FilenamePatternTemplate(
    val name: String,
    val pattern: String,
    val sampleFilename: String,
)

object FilenamePatternParser {

    val supportedVars: Set<String> = setOf(
        "date",
        "date:year",
        "date:year2",
        "date:month",
        "date:day",
        "date:hours",
        "date:minutes",
        "date:seconds",
        "date:ampm",
        "date:tzHours",
        "date:tzMinutes",
        "direction",
        "sim_slot",
        "phone_number",
        "caller_name",
        "contact_name",
        "call_log_name",
    )

    val templates: List<FilenamePatternTemplate> = listOf(
        FilenamePatternTemplate(
            name = "BCR (Basic Call Recorder)",
            pattern = "^{date}(_{direction})?(_sim{sim_slot})?_{phone_number}(_{contact_name})?",
            sampleFilename = "20260412_143522.125+0300_in_sim1_+79991234567_Alex.oga"
        ),
        FilenamePatternTemplate(
            name = "ColorOS Call Recorder",
            pattern = "^{contact_name}-{date:year2}{date:month}{date:day}{date:hours}{date:minutes}",
            sampleFilename = "Alex-2604121435.amr"
        ),
        FilenamePatternTemplate(
            name = "GrapheneOS Call Recorder",
            pattern = "^CallRecord_{date:year}{date:month}{date:day}-{date:hours}{date:minutes}{date:seconds}_{phone_number}",
            sampleFilename = "CallRecord_20260412-143522_+79991234567.ogg"
        ),
        FilenamePatternTemplate(
            name = "Huawei Call Recorder",
            pattern = "^{contact_name}@{phone_number}_{date:year}{date:month}{date:day}{date:hours}{date:minutes}{date:seconds}",
            sampleFilename = "Alex@+79991234567_20260412143522.amr"
        ),
        FilenamePatternTemplate(
            name = "LineageOS Call App",
            pattern = "^{phone_number}_{date:year2}{date:month}{date:day}_{date:hours}{date:minutes}{date:seconds}",
            sampleFilename = "+79991234567_260412_143522.ogg"
        ),
        FilenamePatternTemplate(
            name = "ShizuCallRecorder",
            pattern = "^{date}_{direction}_{phone_number}",
            sampleFilename = "20260412_143522.000+0300_out_+79991234567.m4a"
        ),
        FilenamePatternTemplate(
            name = "True Phone Dialer & Contacts",
            pattern = """^({contact_name} \()?(?<phone_number>\+?[\d\s\-\,\;]+).*[\)\@] {date:year}\-{date:month}\-{date:day}_{date:hours}{date:minutes}{date:seconds}_{direction}""",
            sampleFilename = "Alex (+79991234567) 2026-04-12_143522_in.m4a"
        ),
        FilenamePatternTemplate(
            name = "MIUI / HyperOS Call Recorder",
            pattern = """^{contact_name}\({phone_number}\)_{date:year}{date:month}{date:day}{date:hours}{date:minutes}{date:seconds}""",
            sampleFilename = "Alex(+79991234567)_20260412143522.mp3"
        ),
        FilenamePatternTemplate(
            name = "Samsung Call Recorder",
            pattern = """^(?:Call recording|Запись вызова) {contact_name}_{date:year2}{date:month}{date:day}_{date:hours}{date:minutes}{date:seconds}""",
            sampleFilename = "Call recording Alex_260412_143522.m4a"
        ),
    )

    val defaultPattern: String = templates.first().pattern

    // Extra True Phone variant where only contact name precedes " @ YYYY-MM-DD_HHMMSS_dir" (no phone digits)
    private val truePhoneNameAtPattern: Pattern by lazy {
        compile("""^{contact_name} @ {date:year}\-{date:month}\-{date:day}_{date:hours}{date:minutes}{date:seconds}_{direction}""")
    }

    // Compiled built-in patterns ordered from most specific to least specific for auto-detection fallback
    private val fallbackPatterns: List<Pattern> by lazy {
        val orderedTemplates = listOf(
            "True Phone Dialer & Contacts",
            "GrapheneOS Call Recorder",
            "Huawei Call Recorder",
            "MIUI / HyperOS Call Recorder",
            "Samsung Call Recorder",
            "ShizuCallRecorder",
            "BCR (Basic Call Recorder)",
            "LineageOS Call App",
            "ColorOS Call Recorder",
        )
        buildList {
            for (name in orderedTemplates) {
                templates.firstOrNull { it.name == name }?.let { tpl ->
                    runCatching { compile(tpl.pattern) }.getOrNull()?.let(::add)
                }
                if (name == "True Phone Dialer & Contacts") {
                    add(truePhoneNameAtPattern)
                }
            }
        }
    }

    // Strict token-bounded direction & SIM heuristics when filename doesn't match any full template
    private val fallbackDirectionOutRegex = Regex(
        """(?iu)(?:^|[_\-\s(\[.])(out|outgoing|исходящий|исх)(?:$|[_\-\s)\].])"""
    )
    private val fallbackDirectionInRegex = Regex(
        """(?iu)(?:^|[_\-\s(\[.])(in|inc|incoming|входящий|вх)(?:$|[_\-\s)\].])"""
    )
    private val fallbackDirectionConfRegex = Regex(
        """(?iu)(?:^|[_\-\s(\[.])(conf|conference|конференция)(?:$|[_\-\s)\].])"""
    )
    private val fallbackSimSlotRegex = Regex(
        """(?i)(?:^|[_\-\s(\[.])sim([12])(?:$|[_\-\s)\].])"""
    )

    private val varRegex = Regex("""\{([\w:]+?)\}""")

    fun extractVars(pattern: String): List<String> =
        varRegex.findAll(pattern).map { it.groupValues[1] }.toList()

    fun validate(pattern: String): String? {
        val vars = extractVars(pattern)
        if (vars.isEmpty()) {
            return "Add at least one {variable} placeholder"
        }
        val unknown = vars.firstOrNull { it !in supportedVars }
        if (unknown != null) {
            return "Unsupported variable {$unknown}"
        }
        return try {
            compile(pattern)
            null
        } catch (e: Exception) {
            e.message ?: "Invalid regular expression"
        }
    }

    fun buildRegexPattern(pattern: String): String {
        var result = pattern
        for (variable in extractVars(pattern)) {
            val replacement = when (variable) {
                "date" -> buildRegexPattern(
                    "{date:year}{date:month}{date:day}_{date:hours}{date:minutes}{date:seconds}{date:tzHours}{date:tzMinutes}"
                )
                "date:year" -> """(?<dateYear>\d{4})"""
                "date:year2" -> """(?<dateYear2>\d{2})"""
                "date:month" -> """(?<dateMonth>\d{2})"""
                "date:day" -> """(?<dateDay>\d{2})"""
                "date:hours" -> """(?<dateHours>\d{2})"""
                "date:minutes" -> """(?<dateMinutes>\d{2})"""
                "date:seconds" -> """(?<dateSeconds>\d{2}(?:\.\d{1,3})?)"""
                "date:tzHours" -> """(?<dateTzHours>[+\-]?\d{2})"""
                "date:tzMinutes" -> """(?<dateTzMinutes>\d{2})"""
                "date:ampm" -> """(?<dateAmpm>AM|PM)"""
                "direction" -> """(?<direction>incoming|inc|in|outgoing|out|conference|conf)"""
                "phone_number" -> """(?<phoneNumber>[\d+\- ]+|unknown)"""
                "sim_slot" -> """(?<simSlot>\d+)"""
                "caller_name", "contact_name", "call_log_name" -> """(?<callerName>.*)"""
                else -> continue
            }
            result = result.replace("{$variable}", replacement)
        }
        // Normalize snake_case named group used in True Phone template for Java Pattern compatibility
        result = result.replace("(?<phone_number>", "(?<phoneNumber>")
        return result
    }

    fun compile(pattern: String): Pattern =
        Pattern.compile(buildRegexPattern(pattern), Pattern.CASE_INSENSITIVE)

    fun hasExtractedInfo(meta: BcrRecordingMetadata): Boolean =
        meta.timestampUnixMs != null ||
            !meta.direction.isNullOrBlank() ||
            meta.simSlot != null ||
            meta.calls.isNotEmpty()

    /**
     * Tries [preferredPattern] first; if nothing matches, automatically falls back across all
     * built-in recorder templates (True Phone, GrapheneOS, Huawei, MIUI/HyperOS, Samsung,
     * ShizuCallRecorder, BCR, LineageOS, ColorOS) and finally bounded direction/SIM heuristics.
     */
    fun extractMetadataWithFallback(filename: String, preferredPattern: Pattern): BcrRecordingMetadata {
        val primary = extractMetadata(filename, preferredPattern)
        var best = if (hasExtractedInfo(primary)) {
            primary
        } else {
            var matched: BcrRecordingMetadata? = null
            for (pattern in fallbackPatterns) {
                val candidate = extractMetadata(filename, pattern)
                if (hasExtractedInfo(candidate)) {
                    matched = candidate
                    break
                }
            }
            matched ?: BcrRecordingMetadata()
        }

        // Fill missing direction or SIM slot via safe bounded-token heuristics
        val baseName = stripExtension(filename)
        val fallbackDir = if (best.direction.isNullOrBlank()) detectDirectionToken(baseName) else null
        val fallbackSim = if (best.simSlot == null) detectSimSlotToken(baseName) else null
        if (fallbackDir != null || fallbackSim != null) {
            best = best.copy(
                direction = best.direction ?: fallbackDir,
                simSlot = best.simSlot ?: fallbackSim,
            )
        }
        return best
    }

    internal fun detectDirectionToken(baseName: String): String? = when {
        fallbackDirectionOutRegex.containsMatchIn(baseName) -> "out"
        fallbackDirectionInRegex.containsMatchIn(baseName) -> "in"
        fallbackDirectionConfRegex.containsMatchIn(baseName) -> "conference"
        else -> null
    }

    internal fun detectSimSlotToken(baseName: String): Int? =
        fallbackSimSlotRegex.find(baseName)?.groupValues?.getOrNull(1)?.toIntOrNull()

    private fun normalizeDirection(raw: String?): String? = when (raw?.lowercase()) {
        "in", "inc", "incoming" -> "in"
        "out", "outgoing" -> "out"
        "conference", "conf" -> "conference"
        else -> null
    }

    fun extractMetadata(filename: String, compiledPattern: Pattern): BcrRecordingMetadata {
        val baseName = stripExtension(filename)
        val matcher = compiledPattern.matcher(baseName)
        if (!matcher.find()) {
            return BcrRecordingMetadata()
        }

        val yearStr = matcher.safeGroup("dateYear")
            ?: matcher.safeGroup("dateYear2")?.let { "20$it" }
        val monthStr = matcher.safeGroup("dateMonth")
        val dayStr = matcher.safeGroup("dateDay")
        val hoursStr = matcher.safeGroup("dateHours")
        val minutesStr = matcher.safeGroup("dateMinutes")
        val secondsRaw = matcher.safeGroup("dateSeconds") ?: "00"

        val timestampMs = parseTimestampMs(
            yearStr = yearStr,
            monthStr = monthStr,
            dayStr = dayStr,
            hoursStr = hoursStr,
            minutesStr = minutesStr,
            secondsRaw = secondsRaw,
            ampm = matcher.safeGroup("dateAmpm"),
            tzHours = matcher.safeGroup("dateTzHours"),
            tzMinutes = matcher.safeGroup("dateTzMinutes"),
        )

        val direction = normalizeDirection(matcher.safeGroup("direction"))
        val simSlot = matcher.safeGroup("simSlot")?.toIntOrNull()
        val phoneNumber = matcher.safeGroup("phoneNumber")?.trim()?.takeIf { it.isNotEmpty() }
        val callerName = matcher.safeGroup("callerName")?.trim()?.takeIf { it.isNotEmpty() }

        val effectiveName = callerName ?: phoneNumber
        val calls = if (phoneNumber != null || effectiveName != null) {
            listOf(
                BcrCallParty(
                    phoneNumber = phoneNumber,
                    phoneNumberFormatted = phoneNumber,
                    callerName = effectiveName,
                    contactName = effectiveName,
                )
            )
        } else {
            emptyList()
        }

        return BcrRecordingMetadata(
            timestampUnixMs = timestampMs,
            direction = direction,
            simSlot = simSlot,
            calls = calls,
        )
    }

    private fun parseTimestampMs(
        yearStr: String?,
        monthStr: String?,
        dayStr: String?,
        hoursStr: String?,
        minutesStr: String?,
        secondsRaw: String,
        ampm: String?,
        tzHours: String?,
        tzMinutes: String?,
    ): Long? {
        if (yearStr == null || monthStr == null || dayStr == null || hoursStr == null || minutesStr == null) {
            return null
        }
        return runCatching {
            val year = yearStr.toInt()
            val month = monthStr.toInt()
            val day = dayStr.toInt()
            var hour = hoursStr.toInt()
            val minute = minutesStr.toInt()

            if (!ampm.isNullOrBlank()) {
                val isPm = ampm.equals("PM", ignoreCase = true)
                hour = (hour % 12) + if (isPm) 12 else 0
            }

            val secParts = secondsRaw.split('.')
            val second = secParts[0].toInt()
            val millis = secParts.getOrNull(1)?.padEnd(3, '0')?.take(3)?.toIntOrNull() ?: 0
            val localDateTime = LocalDateTime.of(year, month, day, hour, minute, second, millis * 1_000_000)

            if (tzHours != null && tzMinutes != null) {
                val normalizedTzHours = if (tzHours.startsWith("+") || tzHours.startsWith("-")) tzHours else "+$tzHours"
                val offset = ZoneOffset.of("$normalizedTzHours:$tzMinutes")
                OffsetDateTime.of(localDateTime, offset).toInstant().toEpochMilli()
            } else {
                localDateTime.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
            }
        }.getOrNull()
    }

    private fun Matcher.safeGroup(name: String): String? =
        try {
            group(name)
        } catch (_: IllegalArgumentException) {
            null
        } catch (_: IllegalStateException) {
            null
        }

    fun stripExtension(filename: String): String {
        val lastDot = filename.lastIndexOf('.')
        return if (lastDot > 0) filename.substring(0, lastDot) else filename
    }

    fun replaceExtension(filename: String, newExtension: String): String =
        stripExtension(filename) + newExtension
}
