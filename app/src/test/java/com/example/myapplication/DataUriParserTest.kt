package com.example.myapplication

import com.example.myapplication.ui.components.parseDataUri
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Test
import java.util.Base64

class DataUriParserTest {
    @Test
    fun parseBase64ImageDataUriExtractsMimeAndBytes() {
        val sampleBytes = byteArrayOf(1, 2, 3, 4, 5)
        val encoded = Base64.getEncoder().encodeToString(sampleBytes)
        val uri = "data:image/jpeg;base64,$encoded"

        val parsed = parseDataUri(uri) { payload -> Base64.getDecoder().decode(payload) }

        assertEquals("image/jpeg", parsed.mimeType)
        assertArrayEquals(sampleBytes, parsed.bytes)
    }

    @Test(expected = IllegalArgumentException::class)
    fun parseInvalidDataUriThrows() {
        parseDataUri("https://example.com/photo.jpg")
    }
}
