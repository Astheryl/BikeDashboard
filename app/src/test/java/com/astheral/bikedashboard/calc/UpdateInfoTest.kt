package com.astheral.bikedashboard.calc

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class UpdateInfoTest {
    @Test
    fun comparesEachNumberInTurn() {
        assertTrue(isNewerVersion("1.0.7", "1.0.6"))
        assertTrue(isNewerVersion("1.0.10", "1.0.9"))
        assertTrue(isNewerVersion("1.1", "1.0.6"))
        assertTrue(isNewerVersion("v2.0", "1.9.9"))
        assertFalse(isNewerVersion("1.0.6", "1.0.6"))
        assertFalse(isNewerVersion("1.0", "1.0.0"))
        assertFalse(isNewerVersion("1.0.5", "1.0.6"))
    }

    @Test
    fun readsGitHubsLatestRelease() {
        val json = """
            {"tag_name":"v1.0.7","html_url":"https://github.com/Astheryl/BikeDashboard/releases/tag/v1.0.7",
             "draft":false,"prerelease":false,"name":"Bike Dashboard 1.0.7","id":1,
             "assets":[{"name":"notes.txt","browser_download_url":"https://x/notes.txt"},
                       {"name":"BikeDashboard-1.0.7.apk","browser_download_url":"https://x/BikeDashboard-1.0.7.apk","size":4}]}
        """.trimIndent()
        val release = parseLatestRelease(json)!!
        assertEquals("1.0.7", release.version)
        assertEquals("https://x/BikeDashboard-1.0.7.apk", release.apkUrl)
        assertEquals("https://github.com/Astheryl/BikeDashboard/releases/tag/v1.0.7", release.pageUrl)
    }

    @Test
    fun releaseWithoutApkFallsBackToItsPage() {
        val release = parseLatestRelease("""{"tag_name":"1.0.7","html_url":"https://p"}""")!!
        assertEquals("1.0.7", release.version)
        assertNull(release.apkUrl)
    }

    @Test
    fun ignoresPreReleasesAndNonsense() {
        assertNull(parseLatestRelease("""{"tag_name":"v2.0","html_url":"https://p","prerelease":true}"""))
        assertNull(parseLatestRelease("""{"message":"Not Found"}"""))
        assertNull(parseLatestRelease("not json"))
    }
}
