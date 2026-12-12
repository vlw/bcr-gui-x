package com.github.vlw.bcrgui.data.diagnostics

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.nio.charset.StandardCharsets
import java.util.zip.GZIPInputStream

class TarGzWriterTest {

    @Test
    fun writesValidUstarTarGzWithMultipleEntries() {
        val entries = listOf(
            TarEntry.utf8("README.txt", "BCR GUI X diagnostic archive\n", 1700000000L),
            TarEntry.utf8("app_session.log", "2026-12-12 11:45:00.000 [I/Player] Проверка кириллицы и звука\n".repeat(40), 1700000000L),
            TarEntry.utf8("empty.txt", "", 1700000000L),
        )

        val compressed = ByteArrayOutputStream()
        TarGzWriter.write(compressed, entries)
        val gzBytes = compressed.toByteArray()

        // GZIP magic bytes 0x1F 0x8B
        assertTrue(gzBytes.size > 20)
        assertEquals(0x1F, gzBytes[0].toInt() and 0xFF)
        assertEquals(0x8B, gzBytes[1].toInt() and 0xFF)

        // Decompress and parse USTAR blocks
        val tarBytes = GZIPInputStream(ByteArrayInputStream(gzBytes)).use { it.readBytes() }
        assertEquals(0, tarBytes.size % 512)

        val extracted = LinkedHashMap<String, String>()
        var offset = 0
        while (offset + 512 <= tarBytes.size) {
            val header = tarBytes.copyOfRange(offset, offset + 512)
            offset += 512
            if (header.all { it == 0.toByte() }) {
                break
            }

            // Verify USTAR magic
            val magic = String(header, 257, 5, StandardCharsets.US_ASCII)
            assertEquals("ustar", magic)

            // Verify USTAR header checksum
            val storedChecksum = String(header, 148, 8, StandardCharsets.US_ASCII)
                .trim { it <= ' ' || it == '\u0000' }
                .toLong(8)
            var computed = 0L
            for (i in 0 until 512) {
                val b = if (i in 148 until 156) ' '.code else (header[i].toInt() and 0xFF)
                computed += b
            }
            assertEquals(storedChecksum, computed)

            val name = String(header, 0, 100, StandardCharsets.UTF_8).substringBefore('\u0000')
            val size = String(header, 124, 12, StandardCharsets.US_ASCII)
                .trim { it <= ' ' || it == '\u0000' }
                .toLong(8)
                .toInt()

            val payload = tarBytes.copyOfRange(offset, offset + size)
            extracted[name] = String(payload, StandardCharsets.UTF_8)

            val paddedSize = ((size + 511) / 512) * 512
            offset += paddedSize
        }

        assertEquals(entries.size, extracted.size)
        for (entry in entries) {
            assertEquals(String(entry.content, StandardCharsets.UTF_8), extracted[entry.name])
        }
        // Compressed size should be dramatically smaller than raw tar payload
        assertTrue(gzBytes.size < tarBytes.size / 3)
    }
}
