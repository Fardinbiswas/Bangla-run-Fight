package com.example.friendsfight.update

import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import com.squareup.moshi.Moshi
import com.squareup.moshi.Types
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.IOException
import java.util.concurrent.TimeUnit

data class InstalledAppVersion(
    val versionName: String,
    val versionCode: Long
)

data class SemanticVersion(
    val major: Int,
    val minor: Int,
    val patch: Int
) : Comparable<SemanticVersion> {

    override fun compareTo(other: SemanticVersion): Int {
        if (major != other.major) return major.compareTo(other.major)
        if (minor != other.minor) return minor.compareTo(other.minor)
        return patch.compareTo(other.patch)
    }

    override fun toString(): String = "$major.$minor.$patch"

    companion object {
        private val SEMVER_REGEX = Regex("""^[vV]?(\d+)\.(\d+)(?:\.(\d+))?$""")

        /**
         * Parses semantic versions like "2.0", "v2.0", "1.0.1", "v2.1.3".
         * Rejects non-semver legacy tags like "Bangla-City-Protector".
         */
        fun parse(raw: String?): SemanticVersion? {
            if (raw.isNullOrBlank()) return null
            val match = SEMVER_REGEX.matchEntire(raw.trim()) ?: return null
            val major = match.groupValues[1].toIntOrNull() ?: return null
            val minor = match.groupValues[2].toIntOrNull() ?: return null
            val patch = match.groupValues[3].takeIf { it.isNotEmpty() }?.toIntOrNull() ?: 0
            return SemanticVersion(major, minor, patch)
        }
    }
}

data class GitHubReleaseInfo(
    val tagName: String,
    val version: SemanticVersion,
    val title: String,
    val releaseNotes: String,
    val publishedAt: String,
    val releasePageUrl: String,
    val apkAssetName: String?,
    val apkDownloadUrl: String?,
    val isDraft: Boolean,
    val isPrerelease: Boolean
)

sealed class UpdateCheckResult {
    data class UpToDate(val currentVersion: String) : UpdateCheckResult()
    data class UpdateAvailable(
        val currentVersion: String,
        val currentVersionCode: Long,
        val release: GitHubReleaseInfo
    ) : UpdateCheckResult()
    data object IgnoredNonStable : UpdateCheckResult()
    data class Error(val message: String) : UpdateCheckResult()
}

/**
 * In-memory session state ONLY.
 * Pressing SKIP hides the dialog for the current app process session only;
 * closing and reopening the app checks GitHub again without permanently hiding
 * or falsely marking the update as installed.
 */
object UpdateSessionState {
    @Volatile var hasCheckedThisSession: Boolean = false
    @Volatile var skippedTagThisSession: String? = null
    @Volatile var pendingUpdate: UpdateCheckResult.UpdateAvailable? = null

    fun markSkipped(tagName: String) {
        skippedTagThisSession = tagName
    }

    fun shouldShowPopup(update: UpdateCheckResult.UpdateAvailable?): Boolean {
        if (update == null) return false
        return skippedTagThisSession != update.release.tagName
    }

    fun resetForTest() {
        hasCheckedThisSession = false
        skippedTagThisSession = null
        pendingUpdate = null
    }
}

object GitHubReleaseParser {
    private const val EXPECTED_APK_NAME = "BanglaCityProtector.apk"
    private val moshi: Moshi = Moshi.Builder().build()
    private val mapType = Types.newParameterizedType(Map::class.java, String::class.java, Any::class.java)
    private val mapAdapter = moshi.adapter<Map<String, Any?>>(mapType)

    /**
     * Parses GitHub `/releases/latest` JSON safely without Android `org.json` stubs.
     * Returns null when JSON is invalid or empty.
     */
    @Suppress("UNCHECKED_CAST")
    fun parseReleaseJson(jsonBody: String): GitHubReleaseInfo? {
        if (jsonBody.isBlank()) return null
        val map = try {
            mapAdapter.fromJson(jsonBody)
        } catch (_: Exception) {
            return null
        } ?: return null

        val tagName = (map["tag_name"] as? String)?.trim().orEmpty()
        val version = SemanticVersion.parse(tagName) ?: return null
        val isDraft = map["draft"] as? Boolean ?: false
        val isPrerelease = map["prerelease"] as? Boolean ?: false
        val title = (map["name"] as? String)?.takeIf { it.isNotBlank() } ?: tagName
        val notes = (map["body"] as? String)?.trim().orEmpty()
        val publishedAt = (map["published_at"] as? String)?.trim().orEmpty()
        val pageUrl = (map["html_url"] as? String)?.takeIf { it.isNotBlank() }
            ?: GitHubUpdateChecker.LATEST_RELEASE_PAGE_URL

        val assetsRaw = map["assets"] as? List<*> ?: emptyList<Any>()
        var exactApkName: String? = null
        var exactApkUrl: String? = null
        var fallbackApkName: String? = null
        var fallbackApkUrl: String? = null

        for (entry in assetsRaw) {
            val asset = entry as? Map<String, Any?> ?: continue
            val name = (asset["name"] as? String)?.trim().orEmpty()
            val url = (asset["browser_download_url"] as? String)?.trim().orEmpty()
            if (name.isEmpty() || url.isEmpty()) continue
            if (name.equals(EXPECTED_APK_NAME, ignoreCase = true)) {
                exactApkName = name
                exactApkUrl = url
                break
            } else if (fallbackApkUrl == null && name.endsWith(".apk", ignoreCase = true)) {
                fallbackApkName = name
                fallbackApkUrl = url
            }
        }

        return GitHubReleaseInfo(
            tagName = tagName,
            version = version,
            title = title,
            releaseNotes = notes,
            publishedAt = publishedAt,
            releasePageUrl = pageUrl,
            apkAssetName = exactApkName ?: fallbackApkName,
            apkDownloadUrl = exactApkUrl ?: fallbackApkUrl,
            isDraft = isDraft,
            isPrerelease = isPrerelease
        )
    }

    /**
     * Evaluates whether a GitHub release response is strictly newer than the installed semantic version.
     */
    fun evaluateLatestRelease(
        installedVersionName: String,
        installedVersionCode: Long,
        jsonBody: String
    ): UpdateCheckResult {
        val installedSemver = SemanticVersion.parse(installedVersionName)
            ?: return UpdateCheckResult.Error("Invalid installed version: $installedVersionName")

        val release = parseReleaseJson(jsonBody)
            ?: return UpdateCheckResult.Error("Invalid or non-versioned release payload")

        if (release.isDraft || release.isPrerelease) {
            return UpdateCheckResult.IgnoredNonStable
        }

        return if (release.version > installedSemver) {
            UpdateCheckResult.UpdateAvailable(
                currentVersion = installedVersionName,
                currentVersionCode = installedVersionCode,
                release = release
            )
        } else {
            UpdateCheckResult.UpToDate(installedVersionName)
        }
    }
}

object GitHubUpdateChecker {
    const val REPO_OWNER = "Fardinbiswas"
    const val REPO_NAME = "Bangla-run-Fight"
    const val LATEST_RELEASE_API_URL =
        "https://api.github.com/repos/$REPO_OWNER/$REPO_NAME/releases/latest"
    const val LATEST_RELEASE_PAGE_URL =
        "https://github.com/$REPO_OWNER/$REPO_NAME/releases/latest"
    const val EXPECTED_APK_NAME = "BanglaCityProtector.apk"

    private val client: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(8, TimeUnit.SECONDS)
            .readTimeout(10, TimeUnit.SECONDS)
            .callTimeout(14, TimeUnit.SECONDS)
            .build()
    }

    fun getInstalledVersion(context: Context): InstalledAppVersion {
        return try {
            val pm = context.packageManager
            val info = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                pm.getPackageInfo(context.packageName, PackageManager.PackageInfoFlags.of(0))
            } else {
                @Suppress("DEPRECATION")
                pm.getPackageInfo(context.packageName, 0)
            }
            val code = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                info.longVersionCode
            } else {
                @Suppress("DEPRECATION")
                info.versionCode.toLong()
            }
            InstalledAppVersion(info.versionName ?: "2.0", code)
        } catch (_: Exception) {
            InstalledAppVersion("2.0", 2L)
        }
    }

    /**
     * Checks GitHub for the latest stable release strictly on a background thread.
     * Never throws; returns [UpdateCheckResult.Error] if offline, timed out, rate limited, or invalid.
     */
    suspend fun checkForUpdate(context: Context): UpdateCheckResult = withContext(Dispatchers.IO) {
        val installed = getInstalledVersion(context)
        try {
            val request = Request.Builder()
                .url(LATEST_RELEASE_API_URL)
                .header("Accept", "application/vnd.github+json")
                .header("User-Agent", "BanglaCityProtector-Android/${installed.versionName}")
                .build()

            client.newCall(request).execute().use { response ->
                when (response.code) {
                    in 200..299 -> {
                        val body = response.body?.string().orEmpty()
                        GitHubReleaseParser.evaluateLatestRelease(
                            installedVersionName = installed.versionName,
                            installedVersionCode = installed.versionCode,
                            jsonBody = body
                        )
                    }
                    404 -> UpdateCheckResult.Error("No published GitHub release found yet.")
                    403, 429 -> UpdateCheckResult.Error("GitHub API rate limit reached. Try again later.")
                    else -> UpdateCheckResult.Error("Unable to check updates (HTTP ${response.code}).")
                }
            }
        } catch (_: IOException) {
            UpdateCheckResult.Error("No internet connection.")
        } catch (_: Exception) {
            UpdateCheckResult.Error("Update check failed safely.")
        }
    }
}
