package com.vaultgallery.app.download

import com.vaultgallery.app.media.VaultFfmpegTool
import org.junit.Assert.assertEquals
import org.junit.Test

class CookieHealthAndFfmpegTest {

    @Test
    fun inspectSiteCookieHealth_detectsHealthyExpiringAndExpired() {
        val now = 1_800_000_000L
        val sampleCookies = """
            # Netscape HTTP Cookie File
            .x.com	TRUE	/	TRUE	${now + 60L * 86_400L}	auth_token	tok_123
            .douyin.com	TRUE	/	TRUE	${now + 2L * 86_400L}	sessionid	dy_soon
            .bilibili.com	TRUE	/	TRUE	${now - 100L}	SESSDATA	bili_old
        """.trimIndent()

        val report = WebViewCookieExtractor.inspectSiteCookieHealth(sampleCookies, nowEpochSec = now)
        val bySite = report.associateBy { it.siteName }

        assertEquals(CookieHealthStatus.HEALTHY, bySite["X / Twitter"]?.status)
        assertEquals(CookieHealthStatus.EXPIRING_SOON, bySite["抖音"]?.status)
        assertEquals(CookieHealthStatus.EXPIRED, bySite["B站"]?.status)
        assertEquals(CookieHealthStatus.MISSING, bySite["YouTube"]?.status)
    }

    @Test
    fun ffmpegProgressAndTimestampFormatting_areAccurate() {
        assertEquals("00:01:23.450", VaultFfmpegTool.formatFfmpegTimestamp(83_450L))
        assertEquals(
            65_420L,
            VaultFfmpegTool.parseFfmpegTimeMs("frame= 1962 fps=120 q=26.0 size= 4096kB time=00:01:05.42 bitrate= 512.0kbits/s"),
        )
    }
}
