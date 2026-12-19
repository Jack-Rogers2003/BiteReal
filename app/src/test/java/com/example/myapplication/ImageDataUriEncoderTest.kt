package com.example.myapplication

import com.example.myapplication.data.repository.ImageDataUriEncoder
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ImageDataUriEncoderTest {
    @Test
    fun isRemoteOrDataUri_recognizesRemoteAndDataSchemes() {
        assertTrue(ImageDataUriEncoder.isRemoteOrDataUri("https://example.com/photo.jpg"))
        assertTrue(ImageDataUriEncoder.isRemoteOrDataUri("HTTP://example.com/photo.jpg"))
        assertTrue(ImageDataUriEncoder.isRemoteOrDataUri("data:image/jpeg;base64,/9j/4AAQ"))
    }

    @Test
    fun isRemoteOrDataUri_rejectsLocalAndEmptyUris() {
        assertFalse(ImageDataUriEncoder.isRemoteOrDataUri(""))
        assertFalse(ImageDataUriEncoder.isRemoteOrDataUri("content://media/external/images/media/1"))
        assertFalse(ImageDataUriEncoder.isRemoteOrDataUri("file:///data/user/0/app/cache/photo.jpg"))
    }

    @Test
    fun computeSampleSize_returnsPowerOfTwoForOversizedImages() {
        assertEquals(1, ImageDataUriEncoder.computeSampleSize(800, 600, 768))
        assertEquals(2, ImageDataUriEncoder.computeSampleSize(2000, 1500, 768))
        assertEquals(4, ImageDataUriEncoder.computeSampleSize(4000, 3000, 768))
    }

    @Test
    fun computeSampleSize_handlesInvalidDimensionsSafely() {
        assertEquals(1, ImageDataUriEncoder.computeSampleSize(0, 1000, 768))
        assertEquals(1, ImageDataUriEncoder.computeSampleSize(1000, -1, 768))
        assertEquals(1, ImageDataUriEncoder.computeSampleSize(1000, 1000, 0))
    }
}
