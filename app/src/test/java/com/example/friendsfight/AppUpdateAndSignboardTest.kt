package com.example.friendsfight

import com.example.friendsfight.game.BanglaLocationCatalog
import com.example.friendsfight.game.CityType
import com.example.friendsfight.game.LocationStyle
import com.example.friendsfight.update.*
import org.junit.Assert.*
import org.junit.Test

class AppUpdateAndSignboardTest {

    private fun releaseJson(
        tag: String,
        name: String = "Release $tag",
        body: String = "Bug fixes and improvements",
        draft: Boolean = false,
        prerelease: Boolean = false,
        includeApk: Boolean = true,
        apkName: String = "BanglaCityProtector.apk"
    ): String {
        val assets = if (includeApk) {
            """[{"name":"$apkName","browser_download_url":"https://github.com/Fardinbiswas/Bangla-run-Fight/releases/download/$tag/$apkName"}]"""
        } else {
            "[]"
        }
        return """
            {
              "tag_name": "$tag",
              "name": "$name",
              "body": "$body",
              "published_at": "2026-12-23T12:00:00Z",
              "html_url": "https://github.com/Fardinbiswas/Bangla-run-Fight/releases/tag/$tag",
              "draft": $draft,
              "prerelease": $prerelease,
              "assets": $assets
            }
        """.trimIndent()
    }

    @Test
    fun testUpdateScenarios1To8() {
        // Test 1: Installed 1.0.1, latest 1.0.1 -> No popup
        val r1 = GitHubReleaseParser.evaluateLatestRelease("1.0.1", 2L, releaseJson("v1.0.1"))
        assertTrue(r1 is UpdateCheckResult.UpToDate)

        // Test 1b: Installed 2.0, latest 2.0 -> No popup (current version compatibility)
        val r1b = GitHubReleaseParser.evaluateLatestRelease("2.0", 2L, releaseJson("v2.0.0"))
        assertTrue(r1b is UpdateCheckResult.UpToDate)

        // Test 1c: Installed 2.0 (build 2), latest 3.0 / v3.0.0 -> Update popup appears
        val r3From2 = GitHubReleaseParser.evaluateLatestRelease("2.0", 2L, releaseJson("v3.0"))
        assertTrue(r3From2 is UpdateCheckResult.UpdateAvailable)
        assertEquals("v3.0", (r3From2 as UpdateCheckResult.UpdateAvailable).release.tagName)
        assertTrue(GitHubReleaseParser.evaluateLatestRelease("2.0", 2L, releaseJson("v3.0.0")) is UpdateCheckResult.UpdateAvailable)

        // Test 1d: Installed 3.0 (build 3), latest v3.0 or v3.0.0 -> UpToDate (no popup)
        assertTrue(GitHubReleaseParser.evaluateLatestRelease("3.0", 3L, releaseJson("v3.0")) is UpdateCheckResult.UpToDate)
        assertTrue(GitHubReleaseParser.evaluateLatestRelease("3.0", 3L, releaseJson("v3.0.0")) is UpdateCheckResult.UpToDate)

        // Test 2: Installed 1.0.1, latest 1.0.2 -> Update popup appears
        val r2 = GitHubReleaseParser.evaluateLatestRelease("1.0.1", 2L, releaseJson("v1.0.2"))
        assertTrue(r2 is UpdateCheckResult.UpdateAvailable)
        val avail2 = r2 as UpdateCheckResult.UpdateAvailable
        assertEquals("v1.0.2", avail2.release.tagName)
        assertEquals("BanglaCityProtector.apk", avail2.release.apkAssetName)
        assertNotNull(avail2.release.apkDownloadUrl)

        // Test 3: User presses SKIP -> hidden during current session
        UpdateSessionState.resetForTest()
        assertTrue(UpdateSessionState.shouldShowPopup(avail2))
        UpdateSessionState.markSkipped(avail2.release.tagName)
        assertFalse(UpdateSessionState.shouldShowPopup(avail2))

        // Test 4: User closes and reopens app without updating -> popup appears again
        UpdateSessionState.resetForTest()
        val r4 = GitHubReleaseParser.evaluateLatestRelease("1.0.1", 2L, releaseJson("v1.0.2")) as UpdateCheckResult.UpdateAvailable
        assertTrue(UpdateSessionState.shouldShowPopup(r4))

        // Test 5: User successfully installs 1.0.2 -> old notification disappears
        val r5 = GitHubReleaseParser.evaluateLatestRelease("1.0.2", 3L, releaseJson("v1.0.2"))
        assertTrue(r5 is UpdateCheckResult.UpToDate)

        // Test 6: New 1.0.3 release published -> popup appears again
        val r6 = GitHubReleaseParser.evaluateLatestRelease("1.0.2", 3L, releaseJson("v1.0.3"))
        assertTrue(r6 is UpdateCheckResult.UpdateAvailable)
        assertTrue(UpdateSessionState.shouldShowPopup(r6 as UpdateCheckResult.UpdateAvailable))

        // Test 7: Invalid JSON / empty body -> handled safely without crashing
        assertTrue(GitHubReleaseParser.evaluateLatestRelease("2.0", 2L, "") is UpdateCheckResult.Error)
        assertTrue(GitHubReleaseParser.evaluateLatestRelease("2.0", 2L, "{broken") is UpdateCheckResult.Error)
        // Legacy non-semver tag "Bangla-City-Protector" safely rejected
        assertTrue(GitHubReleaseParser.evaluateLatestRelease("2.0", 2L, releaseJson("Bangla-City-Protector")) is UpdateCheckResult.Error)

        // Test 8: Latest release is prerelease or draft -> Ignored
        assertTrue(GitHubReleaseParser.evaluateLatestRelease("1.0.1", 2L, releaseJson("v1.0.9", prerelease = true)) is UpdateCheckResult.IgnoredNonStable)
        assertTrue(GitHubReleaseParser.evaluateLatestRelease("1.0.1", 2L, releaseJson("v1.0.9", draft = true)) is UpdateCheckResult.IgnoredNonStable)

        // Missing APK asset reported safely with null download URL
        val missingApk = GitHubReleaseParser.evaluateLatestRelease("2.0", 2L, releaseJson("v2.0.1", includeApk = false)) as UpdateCheckResult.UpdateAvailable
        assertNull(missingApk.release.apkDownloadUrl)
    }

    @Test
    fun testSemanticVersionComparison() {
        assertTrue(SemanticVersion.parse("2.0")!! == SemanticVersion.parse("v2.0.0")!!)
        assertTrue(SemanticVersion.parse("3.0")!! == SemanticVersion.parse("v3.0.0")!!)
        assertTrue(SemanticVersion.parse("v3.0")!! > SemanticVersion.parse("2.0")!!)
        assertTrue(SemanticVersion.parse("v2.0.1")!! > SemanticVersion.parse("2.0")!!)
        assertTrue(SemanticVersion.parse("v2.1.0")!! > SemanticVersion.parse("v2.0.9")!!)
        assertTrue(SemanticVersion.parse("v10.0.0")!! > SemanticVersion.parse("v2.9.9")!!)
        assertNull(SemanticVersion.parse("Bangla-City-Protector"))
    }

    @Test
    fun testRailwayStationSignboardsShortBengaliNameOnly() {
        val allStations = (
            BanglaLocationCatalog.locationsFor(CityType.RAJBARI) +
                BanglaLocationCatalog.locationsFor(CityType.GAZIPUR)
            ).filter { it.style == LocationStyle.RAILWAY_STATION }

        assertTrue(allStations.size >= 10)
        val forbiddenFragments = listOf("রেলওয়ে", "স্টেশন", "জংশন", "Railway", "Station", "Junction")
        for (st in allStations) {
            assertEquals("Station banner must equal short name for ${st.id}", st.banglaName, st.fullBannerBn)
            assertEquals("Station subtitle must be blank for ${st.id}", "", st.boardSubtitleBn)
            for (bad in forbiddenFragments) {
                assertFalse("Station signboard '${st.boardTitleBn}' must not contain '$bad'", st.boardTitleBn.contains(bad))
            }
        }

        // Verify exact requested names appear
        val names = allStations.map { it.boardTitleBn }.toSet()
        for (expected in listOf("রাজবাড়ী", "খানখানাপুর", "পাচুরিয়া", "কালুখালী", "পাংশা", "গোয়ালন্দঘাট")) {
            assertTrue("Expected station '$expected' in $names", expected in names)
        }

        // Village special houses still keep individual clean Bengali boards
        val vg = BanglaLocationCatalog.locationsFor(CityType.BANGLADESHI_VILLAGE)
        assertEquals("কাটাখালি বাজার", vg[0].boardTitleBn)
        assertEquals("বিশ্বাস বাড়ি", vg[1].boardTitleBn)
        assertEquals("ছব্দার ভিলা", vg[2].boardTitleBn)
        assertEquals("আব্দুল ভিলা", vg[2].isTwinHouseSecondBoard)
    }
}
