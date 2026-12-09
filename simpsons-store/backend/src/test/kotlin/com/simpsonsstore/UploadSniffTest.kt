package com.simpsonsstore

import com.simpsonsstore.service.UploadService
import org.junit.jupiter.api.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class UploadSniffTest {
    private fun bytes(vararg v: Int) = ByteArray(v.size) { v[it].toByte() }

    @Test
    fun `recognises png jpeg and webp by content`() {
        assertEquals("png", UploadService.detectExtension(bytes(0x89, 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A)))
        assertEquals("jpg", UploadService.detectExtension(bytes(0xFF, 0xD8, 0xFF, 0xE0)))
        assertEquals("webp", UploadService.detectExtension("RIFF1234WEBP".toByteArray(Charsets.US_ASCII)))
    }

    @Test
    fun `rejects scripts, svg and empty files regardless of their file name`() {
        assertNull(UploadService.detectExtension("<svg onload=alert(1)>".toByteArray()))
        assertNull(UploadService.detectExtension("<?php echo 1;".toByteArray()))
        assertNull(UploadService.detectExtension(ByteArray(0)))
    }
}
