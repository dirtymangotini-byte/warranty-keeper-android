package com.mangotini.warranty

import com.mangotini.warranty.domain.UpdateCheck
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class UpdateCheckTest {
    private fun release(tag: String, version: String, build: Int, asset: String? = null): String {
        val apk = asset ?: "warranty-keeper-$version-debug.apk"
        return """
            {
              "tag_name": "$tag",
              "html_url": "https://github.com/example/releases/tag/$tag",
              "body": "Version $version · build $build\n\nWhat is new:\n- A new feature.\n\nAPK: $apk",
              "assets": [
                {"name": "$apk", "browser_download_url": "https://example.com/$apk"}
              ]
            }
        """.trimIndent()
    }

    @Test
    fun readsNewestVersionedReleaseAndIgnoresLatestPage() {
        val json = "[${release("android-latest", "1.2.0", 9)},${release("v1.0.0", "1.0.0", 1)},${release("v1.1.0", "1.1.0", 3)}]"
        val info = UpdateCheck.parseReleasesJson(json)
        assertNotNull(info)
        assertEquals("1.1.0", info!!.versionName)
        assertEquals(3, info.buildNumber)
        assertEquals("https://example.com/warranty-keeper-1.1.0-debug.apk", info.apkUrl)
        assertTrue(info.notes.contains("A new feature."))
        assertFalse(info.notes.contains("Version 1.1.0"))
    }

    @Test
    fun comparesVersionThenBuildNumber() {
        val current = UpdateCheck.parseReleasesJson("[${release("v1.0.0", "1.0.0", 1)}]")!!
        val sameVersionNewerBuild = UpdateCheck.parseReleasesJson("[${release("v1.0.0", "1.0.0", 2)}]")!!
        val newerVersion = UpdateCheck.parseReleasesJson("[${release("v1.1.0", "1.1.0", 1)}]")!!
        val olderVersion = UpdateCheck.parseReleasesJson("[${release("v0.9.0", "0.9.0", 99)}]")!!
        assertFalse(UpdateCheck.isNewer(current, "1.0.0", 1))
        assertTrue(UpdateCheck.isNewer(sameVersionNewerBuild, "1.0.0", 1))
        assertTrue(UpdateCheck.isNewer(newerVersion, "1.0.0", 1))
        assertFalse(UpdateCheck.isNewer(olderVersion, "1.0.0", 1))
        assertTrue(UpdateCheck.compareVersions("1.1.0", "1.0.9") > 0)
        assertTrue(UpdateCheck.compareVersions("1.0", "1.0.0") == 0)
    }

    @Test
    fun buildsReleaseNamesAndTags() {
        assertEquals("v1.0.0", UpdateCheck.releaseTagFor("v1.0.0"))
        assertEquals("v1.0.0", UpdateCheck.releaseTagFor("1.0.0"))
        assertEquals("warranty-keeper-1.0.0-debug.apk", UpdateCheck.assetNameFor("1.0.0"))
        assertEquals("Warranty Keeper", "Warranty Keeper")
    }

    @Test
    fun offersDebugApkWhenBothDebugAndReleaseApksArePublished() {
        val json = """
            [
              {
                "tag_name": "android-latest",
                "html_url": "https://github.com/example/releases/tag/android-latest",
                "body": "Version 1.0.1 · build 2\n",
                "assets": [
                  {"name": "warranty-keeper-1.0.1.apk", "browser_download_url": "https://example.com/warranty-keeper-1.0.1.apk"},
                  {"name": "warranty-keeper-1.0.1-debug.apk", "browser_download_url": "https://example.com/warranty-keeper-1.0.1-debug.apk"}
                ]
              },
              {
                "tag_name": "v1.0.1",
                "html_url": "https://github.com/example/releases/tag/v1.0.1",
                "body": "Version 1.0.1 · build 2\n\nWhat changed:\n- Two APKs per release.\n",
                "assets": [
                  {"name": "warranty-keeper-1.0.1.apk", "browser_download_url": "https://example.com/warranty-keeper-1.0.1.apk"},
                  {"name": "warranty-keeper-1.0.1-debug.apk", "browser_download_url": "https://example.com/warranty-keeper-1.0.1-debug.apk"}
                ]
              }
            ]
        """.trimIndent()
        val info = UpdateCheck.parseReleasesJson(json)
        assertNotNull(info)
        assertEquals("1.0.1", info!!.versionName)
        assertEquals(2, info.buildNumber)
        assertEquals("warranty-keeper-1.0.1-debug.apk", UpdateCheck.assetNameFor("1.0.1"))
        assertEquals("https://example.com/warranty-keeper-1.0.1-debug.apk", info.apkUrl)
        assertTrue(info.notes.contains("Two APKs per release."))
    }

    @Test
    fun rejectsDamagedOrUnmarkedReleases() {
        assertNull(UpdateCheck.parseReleaseJson("{not json"))
        assertNull(UpdateCheck.parseReleaseJson("""{"tag_name":"v1.0.0","body":"No marker","assets":[]}"""))
        assertNull(UpdateCheck.parseReleasesJson("[]"))
    }
}
