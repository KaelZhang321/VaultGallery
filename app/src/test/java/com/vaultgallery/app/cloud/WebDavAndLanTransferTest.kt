package com.vaultgallery.app.cloud

import com.vaultgallery.app.transfer.LanTransferServer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class WebDavAndLanTransferTest {

    @Test
    fun parsePropfindResponse_parsesFilesAndIgnoresSelfDir() {
        val sampleXml = """
            <?xml version="1.0" encoding="utf-8"?>
            <D:multistatus xmlns:D="DAV:">
              <D:response>
                <D:href>/dav/VaultGallery/media/</D:href>
                <D:propstat><D:prop><D:resourcetype><D:collection/></D:resourcetype></D:prop></D:propstat>
              </D:response>
              <D:response>
                <D:href>/dav/VaultGallery/media/abc-123.vlt</D:href>
                <D:propstat><D:prop><D:getcontentlength>1048576</D:getcontentlength><D:resourcetype/></D:prop></D:propstat>
              </D:response>
            </D:multistatus>
        """.trimIndent()

        val entries = WebDavClient.parsePropfindResponse(sampleXml, "media")
        assertEquals(1, entries.size)
        val entry = entries["abc-123.vlt"]!!
        assertEquals(1048576L, entry.sizeBytes)
        assertFalse(entry.isDirectory)
    }

    @Test
    fun lanTransferHelpers_generateSixDigitPinAndSanitizePathTraversal() {
        val pin = LanTransferServer.generateSixDigitPin()
        assertEquals(6, pin.length)
        assertTrue(pin.all { it.isDigit() })

        assertEquals("clip.mp4", LanTransferServer.sanitizeFilename("../../etc/clip.mp4"))
        assertEquals("demo_video.mp4", LanTransferServer.sanitizeFilename("demo%3Avideo.mp4").replace(':', '_'))

        val params = LanTransferServer.parseQueryParams("filename=hello%20world.mp4&token=abc123")
        assertEquals("hello world.mp4", params["filename"])
        assertEquals("abc123", params["token"])
    }
}
