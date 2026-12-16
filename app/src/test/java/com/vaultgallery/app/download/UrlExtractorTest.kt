package com.vaultgallery.app.download

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class UrlExtractorTest {

    @Test
    fun extractsDouyinShareCopyUrl() {
        val copy = "7.15 复制打开抖音，看看【某某的作品】精彩合集 https://v.douyin.com/iRNB8x9k/ 复制此链接，打开Dou音搜索！"
        assertEquals("https://v.douyin.com/iRNB8x9k/", UrlExtractor.extractFirstUrl(copy))
    }

    @Test
    fun extractsDouyinShortUrlWithoutTrailingSpaceBeforeChineseText() {
        val copy = "9.82 复制打开抖音https://v.douyin.com/iRNB8x9k/复制此链接打开Dou音"
        assertEquals("https://v.douyin.com/iRNB8x9k/", UrlExtractor.extractFirstUrl(copy))
    }

    @Test
    fun extractsMultipleUrlsAndDeduplicates() {
        val text = "Look at https://x.com/user/status/1234567890。and https://youtu.be/dQw4w9WgXcQ! plus https://x.com/user/status/1234567890"
        assertEquals(
            listOf("https://x.com/user/status/1234567890", "https://youtu.be/dQw4w9WgXcQ"),
            UrlExtractor.extractUrls(text),
        )
    }

    @Test
    fun returnsNullOnPlainTextWithoutUrl() {
        assertNull(UrlExtractor.extractFirstUrl("这里没有任何链接 12345"))
    }

    @Test
    fun prefersDeepXStatusUrlOverBareRootDomainAndStripsInvisibleBidiChars() {
        val bidiShared = "Check this out https://x.com/\u200Eelonmusk/status/1899123456789?s=20&amp;t=abc"
        assertEquals(
            "https://x.com/elonmusk/status/1899123456789?s=20&t=abc",
            UrlExtractor.extractFirstUrl(bidiShared),
        )

        val multiWithRootFirst = "Shared from https://x.com/ — watch https://x.com/user/status/1234567890?s=20"
        assertEquals(
            listOf("https://x.com/user/status/1234567890?s=20"),
            UrlExtractor.extractUrls(multiWithRootFirst),
        )
        assertEquals(
            "https://x.com/user/status/1234567890?s=20&t=9",
            UrlExtractor.extractBestUrl("https://x.com/", "<a href=\"https://x.com/user/status/1234567890?s=20&amp;t=9\">link</a>"),
        )
        assertEquals(
            "https://x.com/miu6945/status/2132974364190507008?t=abcK_s19&s=19",
            UrlExtractor.extractFirstUrl("https://x.com/miu6945/status/2132974364190507008?t=abcK_s19&s=19"),
        )
        assertEquals(
            "https://x.com/lamsk_test/status/1234567890123456789?s=20",
            UrlExtractor.extractFirstUrl("https://x.com/lamsk_test/status/1234567890123456789?s=20"),
        )
    }

    @Test
    fun detectsRootDomainOnlyUrls() {
        assertEquals(true, UrlExtractor.isRootDomainOnly("https://x.com"))
        assertEquals(true, UrlExtractor.isRootDomainOnly("https://x.com/"))
        assertEquals(false, UrlExtractor.isRootDomainOnly("https://x.com/user/status/12345"))
        assertEquals(false, UrlExtractor.isRootDomainOnly("https://v.douyin.com/iRNB8x9k/"))
    }

    @Test
    fun parsesAria2ProgressSpeedAndEta() {
        val parsed = VaultDownloadManager.parseAria2Progress("[#1a2b3c 18MiB/40MiB(45%) CN:8 DL:11.2MiB ETA:2s]")
        assertEquals(0.45f, parsed?.fraction ?: -1f, 0.001f)
        assertEquals("45% · 11.2MiB/s · 剩余 2s", parsed?.displayLine)
        assertNull(VaultDownloadManager.parseAria2Progress("[download] Destination: test.mp4"))
    }
}
