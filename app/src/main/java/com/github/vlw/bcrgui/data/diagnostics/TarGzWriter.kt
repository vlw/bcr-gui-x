package com.github.vlw.bcrgui.data.diagnostics

import java.io.BufferedOutputStream
import java.io.OutputStream
import java.nio.charset.StandardCharsets
import java.util.zip.Deflater
import java.util.zip.GZIPOutputStream

data class TarEntry(
    val name: String,
    val content: ByteArray,
    val modifiedTimeSeconds: Long = System.currentTimeMillis() / 1000L,
) {
    companion object {
        fun utf8(name: String, text: String, modifiedTimeSeconds: Long = System.currentTimeMillis() / 1000L): TarEntry =
            TarEntry(
                name = name,
                content = text.toByteArray(StandardCharsets.UTF_8),
                modifiedTimeSeconds = modifiedTimeSeconds,
            )
    }
}

/**
 * Pure-Kotlin POSIX USTAR .tar.gz writer with maximum gzip compression and zero native dependencies.
 */
object TarGzWriter {

    private const val BLOCK_SIZE = 512

    fun write(output: OutputStream, entries: List<TarEntry>) {
        val gzipOut = object : GZIPOutputStream(BufferedOutputStream(output), 8192) {
            init {
                def.setLevel(Deflater.BEST_COMPRESSION)
            }
        }
        gzipOut.use { tarOut ->
            val zeroPadding = ByteArray(BLOCK_SIZE)
            for (entry in entries) {
                val header = buildHeader(
                    rawName = entry.name,
                    size = entry.content.size.toLong(),
                    mtimeSeconds = entry.modifiedTimeSeconds.coerceAtLeast(0L),
                )
                tarOut.write(header)
                tarOut.write(entry.content)
                val remainder = entry.content.size % BLOCK_SIZE
                if (remainder != 0) {
                    tarOut.write(zeroPadding, 0, BLOCK_SIZE - remainder)
                }
            }
            // Two 512-byte zero blocks mark end-of-archive in USTAR
            tarOut.write(zeroPadding)
            tarOut.write(zeroPadding)
            tarOut.flush()
        }
    }

    private fun buildHeader(rawName: String, size: Long, mtimeSeconds: Long): ByteArray {
        val header = ByteArray(BLOCK_SIZE)
        val safeName = rawName.trimStart('/').replace('\\', '/')
        val nameBytes = safeName.toByteArray(StandardCharsets.UTF_8)
        require(nameBytes.size <= 100) { "TAR entry name exceeds 100 bytes: $safeName" }

        // Name [0..99]
        System.arraycopy(nameBytes, 0, header, 0, nameBytes.size)
        // Mode [100..107]
        writeAscii(header, 100, "0000644\u0000")
        // UID [108..115]
        writeAscii(header, 108, "0000000\u0000")
        // GID [116..123]
        writeAscii(header, 116, "0000000\u0000")
        // Size [124..135] (11 octal digits + NUL)
        writeOctal(header, 124, 12, size)
        // Mtime [136..147] (11 octal digits + NUL)
        writeOctal(header, 136, 12, mtimeSeconds)
        // Checksum placeholder [148..155]: 8 spaces
        for (i in 148 until 156) {
            header[i] = ' '.code.toByte()
        }
        // Typeflag [156]: '0' regular file
        header[156] = '0'.code.toByte()
        // USTAR magic [257..262] + version [263..264]
        writeAscii(header, 257, "ustar\u0000")
        writeAscii(header, 263, "00")

        var checksum = 0L
        for (b in header) {
            checksum += (b.toInt() and 0xFF)
        }
        // 6 octal digits + NUL + space
        val checksumStr = checksum.toString(8).padStart(6, '0')
        writeAscii(header, 148, checksumStr)
        header[154] = 0
        header[155] = ' '.code.toByte()
        return header
    }

    private fun writeAscii(buffer: ByteArray, offset: Int, text: String) {
        for (i in text.indices) {
            buffer[offset + i] = text[i].code.toByte()
        }
    }

    private fun writeOctal(buffer: ByteArray, offset: Int, length: Int, value: Long) {
        val digits = length - 1
        val octal = value.toString(8).padStart(digits, '0')
        require(octal.length <= digits) { "Octal value overflow: $value" }
        writeAscii(buffer, offset, octal)
        buffer[offset + digits] = 0
    }
}
