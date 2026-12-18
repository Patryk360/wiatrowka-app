package pl.patrykp.wiatrowka

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import pl.patrykp.wiatrowka.update.AppUpdate

class AppUpdateTest {

    @Test
    fun comparesVersionsNumerically() {
        assertTrue(AppUpdate.isNewerVersion("0.2.0", "0.1.1"))
        assertTrue(AppUpdate.isNewerVersion("v1.0.0", "0.9.9"))
        assertTrue(AppUpdate.isNewerVersion("0.10.0", "0.9.0"))
        assertFalse(AppUpdate.isNewerVersion("0.2.0", "0.2.0"))
        assertFalse(AppUpdate.isNewerVersion("0.1.9", "0.2.0"))
    }

    @Test
    fun parsesLatestReleaseApkAsset() {
        val update = AppUpdate.parseLatestRelease(
            text = """
                {
                  "tag_name": "v0.3.0",
                  "assets": [
                    {
                      "name": "wiatrowka-0.3.0.apk",
                      "size": 123456,
                      "browser_download_url": "https://example.invalid/wiatrowka-0.3.0.apk"
                    }
                  ]
                }
            """.trimIndent(),
            installedVersion = "0.2.0",
        )
        assertEquals("0.3.0", update?.latestVersion)
        assertEquals(
            "https://example.invalid/wiatrowka-0.3.0.apk",
            update?.apkUrl,
        )
        assertEquals(123456L, update?.apkSizeBytes)
    }

    @Test
    fun ignoresReleaseThatIsNotNewer() {
        val update = AppUpdate.parseLatestRelease(
            text = """
                {
                  "tag_name": "v0.2.0",
                  "assets": [
                    {
                      "name": "wiatrowka-0.2.0.apk",
                      "size": 123456,
                      "browser_download_url": "https://example.invalid/wiatrowka-0.2.0.apk"
                    }
                  ]
                }
            """.trimIndent(),
            installedVersion = "0.2.0",
        )
        assertNull(update)
    }
}
