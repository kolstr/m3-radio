package com.kolstr.m3radio.playback

import androidx.media3.common.C
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class IcyMetadataDataSourceTest {
    @Test
    fun detectsIcyMetaintCaseInsensitivelyAndRejectsInvalidValues() {
        assertEquals(16000, icyMetadataInterval(mapOf("icy-metaint" to listOf("16000"))))
        assertEquals(8192, icyMetadataInterval(mapOf("Icy-MetaInt" to listOf(" 8192 "))))
        assertNull(icyMetadataInterval(mapOf("icy-metaint" to listOf("not-a-number"))))
        assertNull(icyMetadataInterval(mapOf("icy-metaint" to listOf("0"))))
        assertNull(icyMetadataInterval(emptyMap()))
    }

    @Test
    fun stripsOnlyIcyMetaintFromExposedHeaders() {
        val headers = mapOf(
            "icy-metaint" to listOf("16000"),
            "icy-name" to listOf("Test FM"),
            "Content-Type" to listOf("audio/mpeg"),
        )

        val exposed = withoutIcyMetaint(headers)

        assertFalse(exposed.containsKey("icy-metaint"))
        assertEquals(listOf("Test FM"), exposed["icy-name"])
        assertEquals(listOf("audio/mpeg"), exposed["content-type"])
    }

    @Test
    fun stripsMetadataBlocksAndDeliversThemImmediately() {
        val metadata = "StreamTitle='Artist - Title';".toByteArray()
        val body = audio("AUDIO123") +
            metadataBlock(metadata) +
            audio("AUDIO456") +
            metadataBlock(null) +
            audio("AUDIO789")
        val received = mutableListOf<ByteArray>()
        val splitter = IcyStreamSplitter(
            metadataInterval = 8,
            readUpstream = byteReader(body, maxRead = 3),
            onMetadata = { received += it },
        )

        assertEquals("AUDIO123AUDIO456AUDIO789", splitter.readAll(chunkSize = 2).decodeToString())
        assertEquals(1, received.size)
        assertEquals("StreamTitle='Artist - Title';", received.single().decodeToString())
    }

    @Test
    fun handlesMetadataBlockSplitAcrossUpstreamReads() {
        val metadata = "StreamTitle='A - B';".toByteArray()
        val body = audio("1234") + metadataBlock(metadata) + audio("5678")
        val received = mutableListOf<ByteArray>()
        val splitter = IcyStreamSplitter(
            metadataInterval = 4,
            readUpstream = byteReader(body, maxRead = 1),
            onMetadata = { received += it },
        )

        assertEquals("12345678", splitter.readAll(chunkSize = 1).decodeToString())
        assertEquals("StreamTitle='A - B';", received.single().decodeToString())
    }

    @Test
    fun returnsEndOfInputWhenStreamEndsInsideMetadata() {
        val body = audio("1234") + byteArrayOf(1, 'A'.code.toByte())
        val splitter = IcyStreamSplitter(
            metadataInterval = 4,
            readUpstream = byteReader(body, maxRead = 1),
            onMetadata = { error("No metadata expected") },
        )

        assertEquals("1234", splitter.readAll(chunkSize = 4).decodeToString())
        assertEquals(C.RESULT_END_OF_INPUT, splitter.read(ByteArray(4), 0, 4))
    }

    private fun audio(text: String): ByteArray = text.toByteArray()

    private fun metadataBlock(metadata: ByteArray?): ByteArray {
        if (metadata == null) return byteArrayOf(0)
        val paddedLength = ((metadata.size + 15) / 16) * 16
        val lengthByte = (paddedLength / 16).toByte()
        return byteArrayOf(lengthByte) + metadata.copyOf(paddedLength)
    }

    private fun byteReader(body: ByteArray, maxRead: Int): (ByteArray, Int, Int) -> Int {
        var position = 0
        return { buffer, offset, length ->
            if (position >= body.size) {
                C.RESULT_END_OF_INPUT
            } else {
                val count = minOf(length, maxRead, body.size - position)
                body.copyInto(buffer, destinationOffset = offset, startIndex = position, endIndex = position + count)
                position += count
                count
            }
        }
    }

    private fun IcyStreamSplitter.readAll(chunkSize: Int): ByteArray {
        val result = ArrayList<Byte>()
        val buffer = ByteArray(chunkSize)
        while (true) {
            val read = read(buffer, 0, buffer.size)
            if (read == C.RESULT_END_OF_INPUT) break
            assertTrue(read > 0)
            for (index in 0 until read) result += buffer[index]
        }
        return result.toByteArray()
    }
}
