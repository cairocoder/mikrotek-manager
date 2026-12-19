package com.cairocoder.mikrotekmanager

import com.cairocoder.mikrotekmanager.network.RouterOsNativeProtocol
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Test
import java.io.ByteArrayInputStream

class RouterOsNativeProtocolTest {

    @Test
    fun encodeAndDecodeLengthsAcrossBoundaries() {
        val testLengths = listOf(0, 1, 127, 128, 255, 16383, 16384, 65535, 2097151, 2097152)
        for (len in testLengths) {
            val encoded = RouterOsNativeProtocol.encodeLength(len)
            val decoded = RouterOsNativeProtocol.readLength(ByteArrayInputStream(encoded))
            assertEquals("Failed round-trip for length $len", len, decoded)
        }
    }

    @Test
    fun encodeSingleByteLength() {
        assertArrayEquals(byteArrayOf(0x06), RouterOsNativeProtocol.encodeLength(6))
    }

    @Test
    fun sentenceRoundTripAndAttributeParsing() {
        val words = listOf(
            "!re",
            "=.id=*A1",
            "=address=192.168.88.10",
            "=mac-address=A4:83:E7:21:4C:11",
            "=comment=موبايل سعيد"
        )
        val encoded = RouterOsNativeProtocol.encodeSentence(words)
        val decoded = RouterOsNativeProtocol.readSentence(ByteArrayInputStream(encoded))
        assertEquals(words, decoded)

        val attrs = RouterOsNativeProtocol.parseAttributes(decoded)
        assertEquals("*A1", attrs[".id"])
        assertEquals("192.168.88.10", attrs["address"])
        assertEquals("A4:83:E7:21:4C:11", attrs["mac-address"])
        assertEquals("موبايل سعيد", attrs["comment"])
    }

    @Test
    fun legacyChallengeResponseFormat() {
        val res = RouterOsNativeProtocol.computeLegacyChallengeResponse("secret", "0123456789abcdef0123456789abcdef")
        assertEquals(34, res.length)
        assertEquals("00", res.substring(0, 2))
    }
}
