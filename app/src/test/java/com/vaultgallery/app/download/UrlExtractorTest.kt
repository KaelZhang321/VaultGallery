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
}
