package com.vaultgallery.app.download

import com.vaultgallery.app.ui.player.shiftSrtOrVttTimestamps
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class WebViewCookieExtractorTest {

    @Test
    fun roundTripsNetscapeCookieFileAndSummarizesDomains() {
        val entries = listOf(
            NetscapeCookieEntry(
                domain = ".x.com",
                path = "/",
                secure = true,
                expiryEpochSec = 1_800_000_000L,
                name = "auth_token",
                value = "abc123",
            ),
            NetscapeCookieEntry(
                domain = "douyin.com",
                path = "/",
                secure = true,
                expiryEpochSec = 1_800_000_000L,
                name = "ttwid",
                value = "xyz789",
            ),
        )
        val raw = WebViewCookieExtractor.buildNetscapeFileContent(entries)
        assertTrue(raw.startsWith("# Netscape HTTP Cookie File"))
        val (count, domains) = WebViewCookieExtractor.summarizeCookiesText(raw)
        assertEquals(2, count)
        assertEquals(listOf("douyin.com", "x.com"), domains)
    }

    @Test
    fun convertsChromeMicrosecondsToUnixEpochSeconds() {
        // 2026-01-01T00:00:00Z = 1767225600 Unix sec -> Chrome microsec = (1767225600 + 11644473600) * 1_000_000
        val chromeMicros = (1_767_225_600L + 11_644_473_600L) * 1_000_000L
        assertEquals(1_767_225_600L, WebViewCookieExtractor.chromeExpiryToUnixSec(chromeMicros))
        assertEquals(0L, WebViewCookieExtractor.chromeExpiryToUnixSec(0L))
    }

    @Test
    fun shiftsSrtAndVttTimestampsAccurately() {
        val srt = "1\n00:00:01,500 --> 00:00:03,200\nHello\n"
        val forward = shiftSrtOrVttTimestamps(srt, 500L)
        assertTrue(forward.contains("00:00:02,000 --> 00:00:03,700"))
        val clamped = shiftSrtOrVttTimestamps(srt, -2_000L)
        assertTrue(clamped.contains("00:00:00,000 --> 00:00:01,200"))
    }
}
