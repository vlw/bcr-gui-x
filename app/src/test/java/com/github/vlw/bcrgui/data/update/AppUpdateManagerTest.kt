package com.github.vlw.bcrgui.data.update

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AppUpdateManagerTest {

    @Test
    fun semVerComparisonHandlesStandardAndDebugVersions() {
        assertTrue(UpdateVersionUtils.isNewerVersion("v2.0.1", "2.0.0"))
        assertTrue(UpdateVersionUtils.isNewerVersion("v2.1.0", "2.0.9"))
        assertTrue(UpdateVersionUtils.isNewerVersion("v2.10.0", "2.9.0"))
        assertTrue(UpdateVersionUtils.isNewerVersion("v3.0.0", "2.9.9"))
        assertTrue(UpdateVersionUtils.isNewerVersion("v2.0.0", "2.0.0-rc1"))

        assertFalse(UpdateVersionUtils.isNewerVersion("v2.0.0", "2.0.0"))
        assertFalse(UpdateVersionUtils.isNewerVersion("v2.0.0", "2.0.0-debug"))
        assertFalse(UpdateVersionUtils.isNewerVersion("v1.9.9", "2.0.0"))
        assertFalse(UpdateVersionUtils.isNewerVersion("v2.0.0-rc1", "2.0.0"))
    }

    @Test
    fun parseReleaseJsonExtractsApkAndSha256Sums() {
        val sample = """
            {
              "tag_name": "v2.1.0",
              "name": "BCR GUI X v2.1.0",
              "body": "## Highlights\n- Auto updates\n- Better performance",
              "html_url": "https://github.com/vlw/bcr-gui-x/releases/tag/v2.1.0",
              "published_at": "2026-12-11T10:00:00Z",
              "draft": false,
              "prerelease": false,
              "assets": [
                {
                  "name": "BCR-GUI-X-v2.1.0-release.apk",
                  "browser_download_url": "https://github.com/vlw/bcr-gui-x/releases/download/v2.1.0/BCR-GUI-X-v2.1.0-release.apk",
                  "size": 5444054
                },
                {
                  "name": "SHA256SUMS.txt",
                  "browser_download_url": "https://github.com/vlw/bcr-gui-x/releases/download/v2.1.0/SHA256SUMS.txt",
                  "size": 95
                }
              ]
            }
        """.trimIndent()

        val release = UpdateVersionUtils.parseReleaseJson(sample)
        assertNotNull(release)
        assertEquals("v2.1.0", release!!.tagName)
        assertEquals("BCR GUI X v2.1.0", release.title)
        assertEquals("BCR-GUI-X-v2.1.0-release.apk", release.apkName)
        assertEquals(5444054L, release.apkSizeBytes)
        assertEquals(
            "https://github.com/vlw/bcr-gui-x/releases/download/v2.1.0/SHA256SUMS.txt",
            release.sha256SumsUrl,
        )
        assertTrue(release.changelog.contains("Auto updates"))
    }

    @Test
    fun parseExpectedSha256MatchesExactFilename() {
        val sums = """
            e248e6f4b546cb02e39cbc1549e1f8b744c74233a07ae36cbaa704f61adbc3ec  BCR-GUI-X-v2.0.0-release.apk
            0123456789abcdef0123456789abcdef0123456789abcdef0123456789abcdef *other.apk
        """.trimIndent()

        assertEquals(
            "e248e6f4b546cb02e39cbc1549e1f8b744c74233a07ae36cbaa704f61adbc3ec",
            UpdateVersionUtils.parseExpectedSha256(sums, "BCR-GUI-X-v2.0.0-release.apk"),
        )
        assertEquals(
            "0123456789abcdef0123456789abcdef0123456789abcdef0123456789abcdef",
            UpdateVersionUtils.parseExpectedSha256(sums, "other.apk"),
        )
        assertNull(UpdateVersionUtils.parseExpectedSha256(sums, "missing.apk"))
    }
}
