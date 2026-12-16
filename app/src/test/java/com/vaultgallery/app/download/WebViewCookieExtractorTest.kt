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
    fun parsesHttpOnlyBomCrlfFloatExpiryAndMergesImportedCookies() {
        val existing = WebViewCookieExtractor.NETSCAPE_HEADER +
            ".douyin.com\tTRUE\t/\tTRUE\t1799999999\tttwid\told_ttwid\n"
        val imported = "\uFEFF# Netscape HTTP Cookie File\r\n" +
            "#HttpOnly_.douyin.com\tTRUE\t/\tTRUE\t1800000000.5\tttwid\tfresh_ttwid\r\n" +
            "#HttpOnly_.x.com\tTRUE\t/\tTRUE\t1800000000\tauth_token\tx_secret\n"

        val merged = WebViewCookieExtractor.mergeNetscapeCookieTexts(existing, imported).getOrThrow()
        assertEquals(2, merged.cookieCount)
        assertEquals(listOf("douyin.com", "x.com"), merged.domains)
        assertTrue(merged.netscapeContent.contains("#HttpOnly_.douyin.com\tTRUE\t/\tTRUE\t1800000000\tttwid\tfresh_ttwid\n"))
        assertTrue(merged.netscapeContent.contains("#HttpOnly_.x.com\tTRUE\t/\tTRUE\t1800000000\tauth_token\tx_secret\n"))
    }

    @Test
    fun mirrorsXAuthCookiesToDotXComForApiSubdomain() {
        val imported = "# Netscape HTTP Cookie File\n" +
            "#HttpOnly_twitter.com\tFALSE\t/\tTRUE\t1800000000\tauth_token\ttok123\n" +
            "x.com\tFALSE\t/\tTRUE\t1800000000\tct0\tcsrf456\n"
        val merged = WebViewCookieExtractor.mergeNetscapeCookieTexts("", imported).getOrThrow()
        assertTrue(merged.netscapeContent.contains("#HttpOnly_.x.com\tTRUE\t/\tTRUE\t1800000000\tauth_token\ttok123\n"))
        assertTrue(merged.netscapeContent.contains(".x.com\tTRUE\t/\tTRUE\t1800000000\tct0\tcsrf456\n"))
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
