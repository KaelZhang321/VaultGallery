package com.vaultgallery.app.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class MediaOrganizeUtilsTest {

    @Test
    fun cleanVideoTitle_stripsYtDlpIdsAndNoise() {
        assertEquals(
            "东京夜景实拍.mp4",
            MediaOrganizeUtils.cleanVideoTitle("东京夜景实拍 [1892736451029384756].mp4"),
        )
        assertEquals(
            "Ocean Sunset Drone",
            MediaOrganizeUtils.cleanVideoTitle("Ocean_Sunset_Drone_(1080p)_[dQw4w9WgXcQ]"),
        )
        assertEquals(
            "街拍视频.mp4",
            MediaOrganizeUtils.cleanVideoTitle("街拍视频.f137 [BV1xx411c7mD].mp4"),
        )
    }

    @Test
    fun applyTagOperation_supportsAddRemoveReplace() {
        assertEquals(
            "夜景, 4K, 旅行",
            MediaOrganizeUtils.applyTagOperation("夜景, 4K", "4k, 旅行", BatchTagMode.ADD),
        )
        assertEquals(
            "夜景, 旅行",
            MediaOrganizeUtils.applyTagOperation("夜景, 4K, 旅行", "4k", BatchTagMode.REMOVE),
        )
        assertEquals(
            "精选, 收藏",
            MediaOrganizeUtils.applyTagOperation("夜景, 4K", "#精选，#收藏", BatchTagMode.REPLACE),
        )
    }

    @Test
    fun detectSourcePlatformTag_identifiesMajorSites() {
        assertEquals("X", MediaOrganizeUtils.detectSourcePlatformTag("https://x.com/user/status/1234567890"))
        assertEquals("抖音", MediaOrganizeUtils.detectSourcePlatformTag("https://v.douyin.com/abcdef/"))
        assertEquals("YouTube", MediaOrganizeUtils.detectSourcePlatformTag("https://youtu.be/dQw4w9WgXcQ"))
        assertEquals("B站", MediaOrganizeUtils.detectSourcePlatformTag("https://www.bilibili.com/video/BV1xx411c7mD"))
        assertEquals("TikTok", MediaOrganizeUtils.detectSourcePlatformTag("https://vm.tiktok.com/ZM8abc/"))
        assertNull(MediaOrganizeUtils.detectSourcePlatformTag("https://example.org/video.mp4"))
    }
}
