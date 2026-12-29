package com.dipti.ariwall

import com.dipti.ariwall.data.remote.GitHubUpdateChecker
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class GitHubUpdateCheckerTest {

    @Test
    fun `normalizeVersion strips v prefix and debug suffix`() {
        assertEquals("2.0.0", GitHubUpdateChecker.normalizeVersion("v2.0.0"))
        assertEquals("1.3.0", GitHubUpdateChecker.normalizeVersion("1.3.0-debug"))
        assertEquals("2.1.4", GitHubUpdateChecker.normalizeVersion("V2.1.4+build.12"))
    }

    @Test
    fun `isNewerVersion compares semantic version tuples accurately`() {
        assertTrue(GitHubUpdateChecker.isNewerVersion("v2.0.0", "1.3.0"))
        assertTrue(GitHubUpdateChecker.isNewerVersion("v1.3.1", "1.3.0"))
        assertTrue(GitHubUpdateChecker.isNewerVersion("v1.10.0", "1.9.9"))
        assertFalse(GitHubUpdateChecker.isNewerVersion("v1.3.0", "1.3.0"))
        assertFalse(GitHubUpdateChecker.isNewerVersion("v1.3.0", "1.3.0-debug"))
        assertFalse(GitHubUpdateChecker.isNewerVersion("v1.2.9", "1.3.0"))
    }

    @Test
    fun `parseLatestReleaseJson prefers release apk over debug apk`() {
        val sampleJson = """
            {
              "tag_name": "v2.0.0",
              "body": "### Highlights\n- Studio Editor",
              "html_url": "https://github.com/Dipti926/AriWall/releases/tag/v2.0.0",
              "assets": [
                {
                  "name": "AriWall-v2.0.0-debug.apk",
                  "browser_download_url": "https://example.com/AriWall-v2.0.0-debug.apk"
                },
                {
                  "name": "AriWall-v2.0.0-release.apk",
                  "browser_download_url": "https://example.com/AriWall-v2.0.0-release.apk"
                }
              ]
            }
        """.trimIndent()

        val release = GitHubUpdateChecker.parseLatestReleaseJson(sampleJson)
        assertEquals("v2.0.0", release.tagName)
        assertEquals("2.0.0", release.versionName)
        assertEquals("AriWall-v2.0.0-release.apk", release.apkFileName)
        assertEquals("https://example.com/AriWall-v2.0.0-release.apk", release.apkDownloadUrl)
    }
}
