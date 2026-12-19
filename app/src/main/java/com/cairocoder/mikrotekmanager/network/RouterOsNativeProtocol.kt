package com.cairocoder.mikrotekmanager.network

import java.io.ByteArrayOutputStream
import java.io.EOFException
import java.io.InputStream
import java.io.OutputStream
import java.nio.charset.StandardCharsets
import java.security.MessageDigest

object RouterOsNativeProtocol {

    fun encodeLength(length: Int): ByteArray {
        require(length >= 0) { "Word length cannot be negative: $length" }
        return when {
            length < 0x80 -> byteArrayOf(length.toByte())
            length < 0x4000 -> {
                val v = length or 0x8000
                byteArrayOf(((v shr 8) and 0xFF).toByte(), (v and 0xFF).toByte())
            }
            length < 0x200000 -> {
                val v = length or 0xC00000
                byteArrayOf(
                    ((v shr 16) and 0xFF).toByte(),
                    ((v shr 8) and 0xFF).toByte(),
                    (v and 0xFF).toByte()
                )
            }
            length < 0x10000000 -> {
                val v = length or 0xE0000000.toInt()
                byteArrayOf(
                    ((v shr 24) and 0xFF).toByte(),
                    ((v shr 16) and 0xFF).toByte(),
                    ((v shr 8) and 0xFF).toByte(),
                    (v and 0xFF).toByte()
                )
            }
            else -> byteArrayOf(
                0xF0.toByte(),
                ((length shr 24) and 0xFF).toByte(),
                ((length shr 16) and 0xFF).toByte(),
                ((length shr 8) and 0xFF).toByte(),
                (length and 0xFF).toByte()
            )
        }
    }

    fun encodeWord(word: String): ByteArray {
        val bytes = word.toByteArray(StandardCharsets.UTF_8)
        val lenBytes = encodeLength(bytes.size)
        return lenBytes + bytes
    }

    fun encodeSentence(words: List<String>): ByteArray {
        val out = ByteArrayOutputStream()
        for (w in words) {
            out.write(encodeWord(w))
        }
        out.write(0)
        return out.toByteArray()
    }

    fun writeSentence(output: OutputStream, words: List<String>) {
        output.write(encodeSentence(words))
        output.flush()
    }

    fun readLength(input: InputStream): Int {
        val b0 = input.read()
        if (b0 == -1) throw EOFException("Connection closed by MikroTik router")
        return when {
            (b0 and 0x80) == 0 -> b0
            (b0 and 0xC0) == 0x80 -> {
                val b1 = readByteOrEof(input)
                ((b0 and 0x3F) shl 8) or b1
            }
            (b0 and 0xE0) == 0xC0 -> {
                val b1 = readByteOrEof(input)
                val b2 = readByteOrEof(input)
                ((b0 and 0x1F) shl 16) or (b1 shl 8) or b2
            }
            (b0 and 0xF0) == 0xE0 -> {
                val b1 = readByteOrEof(input)
                val b2 = readByteOrEof(input)
                val b3 = readByteOrEof(input)
                ((b0 and 0x0F) shl 24) or (b1 shl 16) or (b2 shl 8) or b3
            }
            else -> {
                val b1 = readByteOrEof(input)
                val b2 = readByteOrEof(input)
                val b3 = readByteOrEof(input)
                val b4 = readByteOrEof(input)
                (b1 shl 24) or (b2 shl 16) or (b3 shl 8) or b4
            }
        }
    }

    fun readWord(input: InputStream): String {
        val len = readLength(input)
        if (len == 0) return ""
        val buf = ByteArray(len)
        var offset = 0
        while (offset < len) {
            val read = input.read(buf, offset, len - offset)
            if (read == -1) throw EOFException("Unexpected EOF while reading API word")
            offset += read
        }
        return String(buf, StandardCharsets.UTF_8)
    }

    fun readSentence(input: InputStream): List<String> {
        val words = mutableListOf<String>()
        while (true) {
            val word = readWord(input)
            if (word.isEmpty()) break
            words.add(word)
        }
        return words
    }

    fun parseAttributes(sentence: List<String>): Map<String, String> {
        val map = LinkedHashMap<String, String>()
        for (word in sentence) {
            if (!word.startsWith("=")) continue
            val secondEq = word.indexOf('=', 1)
            if (secondEq > 1) {
                val key = word.substring(1, secondEq)
                val value = word.substring(secondEq + 1)
                map[key] = value
            }
        }
        return map
    }

    fun computeLegacyChallengeResponse(password: String, challengeHex: String): String {
        val md5 = MessageDigest.getInstance("MD5")
        md5.update(0.toByte())
        md5.update(password.toByteArray(StandardCharsets.UTF_8))
        md5.update(hexToBytes(challengeHex))
        val digest = md5.digest()
        return "00" + digest.joinToString("") { "%02x".format(it) }
    }

    private fun hexToBytes(hex: String): ByteArray {
        val clean = hex.trim()
        val len = clean.length
        val data = ByteArray(len / 2)
        var i = 0
        while (i < len - 1) {
            data[i / 2] = ((Character.digit(clean[i], 16) shl 4) + Character.digit(clean[i + 1], 16)).toByte()
            i += 2
        }
        return data
    }

    private fun readByteOrEof(input: InputStream): Int {
        val b = input.read()
        if (b == -1) throw EOFException("Unexpected EOF in API length")
        return b
    }
}
