package com.mt.wish

import com.mt.wish.data.update.AppUpdateApi
import com.mt.wish.data.update.AppUpdateCheckResult
import com.mt.wish.data.update.AppVersion
import com.mt.wish.data.update.UpdatePlatform
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue

class AppUpdateTest {
    @Test
    fun parsesAndOrdersVersions() {
        val current = AppVersion.parse("0.1.0")!!
        val newer = AppVersion.parse("v0.2.0")!!
        val beta = AppVersion.parse("Wish-0.2.0-beta.1")!!

        assertTrue(newer > current)
        assertEquals("0.2.0", newer.displayName)
        assertEquals("0.2.0-beta.1", beta.displayName)
        assertTrue(beta < newer)
        assertEquals(0, AppVersion.parse("v0.1.0")!!.compareTo(current))
        assertNull(AppVersion.parse("no version here"))
    }

    @Test
    fun parsesNewerReleaseFromGitHubJson() {
        val api = AppUpdateApi()
        val body = """
            {
              "tag_name": "v0.2.0",
              "name": "Wish 0.2.0",
              "body": "新增常见问题与更新检查",
              "html_url": "https://github.com/hugedog233/Wish/releases/tag/v0.2.0",
              "published_at": "2026-12-20T10:00:00Z",
              "draft": false,
              "prerelease": false,
              "assets": [
                {
                  "name": "wish-0.2.0.apk",
                  "size": 1234,
                  "browser_download_url": "https://github.com/hugedog233/Wish/releases/download/v0.2.0/wish-0.2.0.apk"
                },
                {
                  "name": "wish-0.2.0-debug.apk",
                  "size": 1234,
                  "browser_download_url": "https://github.com/hugedog233/Wish/releases/download/v0.2.0/wish-0.2.0-debug.apk"
                }
              ]
            }
        """.trimIndent()
        val result = api.parseRelease(body, AppVersion.parse("0.1.0")!!, UpdatePlatform.ANDROID)
        val available = assertIs<AppUpdateCheckResult.Available>(result)
        assertEquals("0.2.0", available.info.versionName)
        assertEquals(200, available.info.versionCode)
        assertEquals("新增常见问题与更新检查", available.info.changelog)
        assertEquals("2026-12-20", available.info.publishedAt)
        assertEquals(
            listOf(
                "https://gitee.com/hugedog233/Wish/releases/download/v0.2.0/wish-0.2.0.apk",
                "https://github.com/hugedog233/Wish/releases/download/v0.2.0/wish-0.2.0.apk",
            ),
            available.info.downloadUrls,
        )
        assertEquals(
            "https://gitee.com/hugedog233/Wish/releases/tag/v0.2.0",
            available.info.releaseUrl,
        )
    }

    @Test
    fun picksPlatformSpecificReleaseAsset() {
        val api = AppUpdateApi()
        val body = """
            {
              "tag_name": "v0.2.0",
              "body": "",
              "html_url": "https://github.com/hugedog233/Wish/releases/tag/v0.2.0",
              "draft": false,
              "prerelease": false,
              "assets": [
                {"name":"Wish-0.2.0.apk","browser_download_url":"https://github.com/hugedog233/Wish/releases/download/v0.2.0/Wish-0.2.0.apk"},
                {"name":"Wish-0.2.0.dmg","browser_download_url":"https://github.com/hugedog233/Wish/releases/download/v0.2.0/Wish-0.2.0.dmg"},
                {"name":"Wish-0.2.0.msi","browser_download_url":"https://github.com/hugedog233/Wish/releases/download/v0.2.0/Wish-0.2.0.msi"},
                {"name":"Wish-0.2.0.exe","browser_download_url":"https://github.com/hugedog233/Wish/releases/download/v0.2.0/Wish-0.2.0.exe"},
                {"name":"Wish-0.2.0.deb","browser_download_url":"https://github.com/hugedog233/Wish/releases/download/v0.2.0/Wish-0.2.0.deb"},
                {"name":"Wish-0.2.0.AppImage","browser_download_url":"https://github.com/hugedog233/Wish/releases/download/v0.2.0/Wish-0.2.0.AppImage"},
                {"name":"Wish-0.2.0.ipa","browser_download_url":"https://github.com/hugedog233/Wish/releases/download/v0.2.0/Wish-0.2.0.ipa"}
              ]
            }
        """.trimIndent()
        fun urlsFor(platform: UpdatePlatform): List<String> =
            assertIs<AppUpdateCheckResult.Available>(
                api.parseRelease(body, AppVersion.parse("0.1.0")!!, platform),
            ).info.downloadUrls

        assertEquals(
            listOf(
                "https://gitee.com/hugedog233/Wish/releases/download/v0.2.0/Wish-0.2.0.dmg",
                "https://github.com/hugedog233/Wish/releases/download/v0.2.0/Wish-0.2.0.dmg",
            ),
            urlsFor(UpdatePlatform.MACOS),
        )
        assertEquals(
            listOf(
                "https://gitee.com/hugedog233/Wish/releases/download/v0.2.0/Wish-0.2.0.msi",
                "https://github.com/hugedog233/Wish/releases/download/v0.2.0/Wish-0.2.0.msi",
            ),
            urlsFor(UpdatePlatform.WINDOWS),
        )
        assertEquals(
            listOf(
                "https://gitee.com/hugedog233/Wish/releases/download/v0.2.0/Wish-0.2.0.deb",
                "https://github.com/hugedog233/Wish/releases/download/v0.2.0/Wish-0.2.0.deb",
            ),
            urlsFor(UpdatePlatform.LINUX),
        )
        assertEquals(
            listOf(
                "https://gitee.com/hugedog233/Wish/releases/download/v0.2.0/Wish-0.2.0.ipa",
                "https://github.com/hugedog233/Wish/releases/download/v0.2.0/Wish-0.2.0.ipa",
            ),
            urlsFor(UpdatePlatform.IOS),
        )
    }

    @Test
    fun sameOrOlderReleaseIsUpToDateAndInvalidJsonFails() {
        val api = AppUpdateApi()
        val same = """
            {"tag_name":"0.1.0","body":"","html_url":"","draft":false,"prerelease":false}
        """.trimIndent()
        assertEquals(
            AppUpdateCheckResult.UpToDate,
            api.parseRelease(same, AppVersion.parse("0.1.0")!!),
        )
        assertIs<AppUpdateCheckResult.Failed>(
            api.parseRelease("not json", AppVersion.parse("0.1.0")!!),
        )
    }

    @Test
    fun betaChannelPicksHighestPreReleaseFromReleaseList() {
        val api = AppUpdateApi()
        val body = """
            [
              {
                "tag_name": "v0.2.0",
                "body": "稳定版",
                "html_url": "https://github.com/hugedog233/Wish/releases/tag/v0.2.0",
                "draft": false,
                "prerelease": false,
                "assets": [
                  {"name":"Wish-0.2.0.apk","size":100,"browser_download_url":"https://github.com/hugedog233/Wish/releases/download/v0.2.0/Wish-0.2.0.apk"}
                ]
              },
              {
                "tag_name": "v0.3.0-beta.1",
                "body": "测试版",
                "html_url": "https://github.com/hugedog233/Wish/releases/tag/v0.3.0-beta.1",
                "draft": false,
                "prerelease": true,
                "assets": [
                  {"name":"Wish-0.3.0-beta.1.apk","size":200,"browser_download_url":"https://github.com/hugedog233/Wish/releases/download/v0.3.0-beta.1/Wish-0.3.0-beta.1.apk"}
                ]
              },
              {
                "tag_name": "v0.4.0-beta.1",
                "body": "草稿",
                "html_url": "",
                "draft": true,
                "prerelease": true,
                "assets": []
              }
            ]
        """.trimIndent()
        val result = api.parseReleases(body, AppVersion.parse("0.1.0")!!, UpdatePlatform.ANDROID)
        val available = assertIs<AppUpdateCheckResult.Available>(result)
        assertEquals("0.3.0-beta.1", available.info.versionName)
        assertTrue(available.info.isPreRelease)
        assertEquals("0.3.0-beta.1#beta", available.info.promptKey)
        assertEquals(200L, available.info.fileSize)
        assertEquals(
            AppUpdateCheckResult.UpToDate,
            api.parseReleases(body, AppVersion.parse("0.4.0")!!, UpdatePlatform.ANDROID),
        )
    }
}
