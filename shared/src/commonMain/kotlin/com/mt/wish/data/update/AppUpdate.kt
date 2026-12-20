package com.mt.wish.data.update

import com.mt.wish.data.net.HttpClient
import kotlinx.coroutines.CancellationException
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/**
 * Release home used by the manual update check in 关于 Wish.
 * Change these constants if the project moves to another owner or repository.
 */
object AppUpdateConfig {
    const val GITHUB_OWNER = "hugedog233"
    const val GITHUB_REPO = "Wish"

    const val GITEE_OWNER = "hugedog233"
    const val GITEE_REPO = "Wish"

    const val PROJECT_URL =
        "https://github.com/$GITHUB_OWNER/$GITHUB_REPO"

    const val LATEST_RELEASE_URL =
        "https://api.github.com/repos/$GITHUB_OWNER/$GITHUB_REPO/releases/latest"

    /** Release-list endpoint used by the Beta channel; `latest` excludes pre-releases. */
    const val RELEASES_URL =
        "https://api.github.com/repos/$GITHUB_OWNER/$GITHUB_REPO/releases?per_page=30"

    const val RELEASES_PAGE_URL =
        "https://github.com/$GITHUB_OWNER/$GITHUB_REPO/releases/latest"

    const val GITEE_RELEASES_PAGE_URL =
        "https://gitee.com/$GITEE_OWNER/$GITEE_REPO/releases"

    private const val GITHUB_RELEASE_DOWNLOAD_PREFIX =
        "https://github.com/$GITHUB_OWNER/$GITHUB_REPO/releases/download/"

    private const val GITEE_RELEASE_DOWNLOAD_PREFIX =
        "https://gitee.com/$GITEE_OWNER/$GITEE_REPO/releases/download/"

    private const val GITHUB_REPO_PREFIX =
        "https://github.com/$GITHUB_OWNER/$GITHUB_REPO/"

    private const val GITEE_REPO_PREFIX =
        "https://gitee.com/$GITEE_OWNER/$GITEE_REPO/"

    /** The same release asset on Gitee, or null when [url] is not this repository's GitHub asset. */
    fun giteeDownloadUrl(url: String): String? =
        if (url.startsWith(GITHUB_RELEASE_DOWNLOAD_PREFIX)) {
            GITEE_RELEASE_DOWNLOAD_PREFIX + url.removePrefix(GITHUB_RELEASE_DOWNLOAD_PREFIX)
        } else {
            null
        }

    /** The mirrored Gitee release page when [githubUrl] belongs to this repository. */
    fun giteeReleaseUrl(githubUrl: String): String? =
        if (githubUrl.startsWith(GITHUB_REPO_PREFIX)) {
            GITEE_REPO_PREFIX + githubUrl.removePrefix(GITHUB_REPO_PREFIX)
        } else {
            null
        }
}

/**
 * A release version parsed from a tag or the app's version name.
 * Finds the first numeric dotted run, treating `-suffix` as a pre-release and `+suffix` as build metadata.
 */
data class AppVersion(
    val parts: List<Int>,
    val preRelease: String? = null,
    val buildMetadata: String? = null,
) : Comparable<AppVersion> {

    val numericKey: String get() = parts.joinToString(".")

    val displayName: String get() = numericKey + (preRelease?.let { "-$it" } ?: "")

    /** The Android versionCode formula MAJOR * 10000 + MINOR * 100 + PATCH. */
    val code: Int?
        get() = if (parts.size == 3 && parts[1] < 100 && parts[2] < 100) {
            parts[0] * 10000 + parts[1] * 100 + parts[2]
        } else {
            null
        }

    override fun compareTo(other: AppVersion): Int {
        val length = maxOf(parts.size, other.parts.size)
        for (index in 0 until length) {
            val left = parts.getOrElse(index) { 0 }
            val right = other.parts.getOrElse(index) { 0 }
            if (left != right) return left.compareTo(right)
        }
        return when {
            preRelease == null && other.preRelease == null -> 0
            preRelease == null -> 1
            other.preRelease == null -> -1
            else -> comparePreRelease(preRelease, other.preRelease)
        }
    }

    companion object {
        private val Pattern = Regex(
            """(\d+(?:\.\d+)*)(?:-([0-9A-Za-z._-]+))?(?:\+([0-9A-Za-z._-]+))?""",
        )

        fun parse(raw: String): AppVersion? {
            val match = Pattern.find(raw.trim()) ?: return null
            val numeric = match.groupValues[1]
            val parts = numeric.split('.').map { it.toIntOrNull() ?: return null }
            if (parts.isEmpty() || parts.any { it < 0 }) return null
            return AppVersion(
                parts = parts,
                preRelease = match.groupValues[2].takeIf { it.isNotBlank() },
                buildMetadata = match.groupValues[3].takeIf { it.isNotBlank() },
            )
        }

        private fun comparePreRelease(left: String, right: String): Int {
            val leftParts = left.split('.', '-', '_').filter { it.isNotEmpty() }
            val rightParts = right.split('.', '-', '_').filter { it.isNotEmpty() }
            val length = maxOf(leftParts.size, rightParts.size)
            for (index in 0 until length) {
                val a = leftParts.getOrNull(index)
                val b = rightParts.getOrNull(index)
                if (a == null) return -1
                if (b == null) return 1
                val aNumber = a.toIntOrNull()
                val bNumber = b.toIntOrNull()
                val comparison = when {
                    aNumber != null && bNumber != null -> aNumber.compareTo(bNumber)
                    aNumber != null -> -1
                    bNumber != null -> 1
                    else -> a.compareTo(b, ignoreCase = true)
                }
                if (comparison != 0) return comparison
            }
            return 0
        }
    }
}

data class AppUpdateInfo(
    val versionName: String,
    val versionCode: Int,
    val tagName: String,
    val changelog: String,
    val publishedAt: String?,
    /** Release page used by platforms without in-app installation and as a fallback. */
    val releaseUrl: String,
    /** Gitee asset URL first, then the fallback GitHub asset URL for the current platform. */
    val downloadUrls: List<String>,
    val fileSize: Long = 0L,
    val isPreRelease: Boolean = false,
) {
    /** Stable and beta releases of the same version are prompted independently. */
    val promptKey: String get() = if (isPreRelease) "$versionName#beta" else versionName
}

sealed interface AppUpdateCheckResult {
    data class Available(val info: AppUpdateInfo) : AppUpdateCheckResult
    data object UpToDate : AppUpdateCheckResult
    data class Failed(val message: String) : AppUpdateCheckResult
}

@Serializable
private data class GitHubReleaseDto(
    @SerialName("tag_name") val tagName: String = "",
    val name: String = "",
    val body: String = "",
    @SerialName("html_url") val htmlUrl: String = "",
    @SerialName("published_at") val publishedAt: String? = null,
    val draft: Boolean = false,
    @SerialName("prerelease") val prerelease: Boolean = false,
    val assets: List<GitHubAssetDto> = emptyList(),
)

@Serializable
private data class GitHubAssetDto(
    val name: String = "",
    val size: Long = 0L,
    @SerialName("browser_download_url") val browserDownloadUrl: String = "",
)

/** Reads this repository's newest non-prerelease GitHub release for the manual About check. */
class AppUpdateApi(
    private val http: HttpClient = HttpClient(),
) {
    private val json = Json {
        ignoreUnknownKeys = true
        isLenient = true
    }

    suspend fun checkForUpdate(
        currentVersion: String,
        platform: UpdatePlatform = currentUpdatePlatform(),
        includePreRelease: Boolean = false,
    ): AppUpdateCheckResult {
        val current = AppVersion.parse(currentVersion)
            ?: return AppUpdateCheckResult.Failed("当前版本号格式无法识别")
        val response = try {
            http.execute(
                method = "GET",
                url = if (includePreRelease) {
                    AppUpdateConfig.RELEASES_URL
                } else {
                    AppUpdateConfig.LATEST_RELEASE_URL
                },
                headers = mapOf(
                    "Accept" to "application/vnd.github+json",
                    "X-GitHub-Api-Version" to "2022-11-28",
                    "User-Agent" to "Wish/$currentVersion",
                ),
            )
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            return AppUpdateCheckResult.Failed("网络连接失败，请稍后重试")
        }
        return when {
            // No published release (or an empty/unpublished repository) means there is nothing
            // newer to install, not that the check itself failed.
            response.code == 404 -> AppUpdateCheckResult.UpToDate
            response.code == 403 || response.code == 429 ->
                AppUpdateCheckResult.Failed("请求过于频繁，请稍后再试")
            response.code !in 200..299 ->
                AppUpdateCheckResult.Failed("检查更新失败（HTTP ${response.code}）")
            includePreRelease -> parseReleases(response.body, current, platform)
            else -> parseRelease(response.body, current, platform)
        }
    }

    internal fun parseRelease(
        body: String,
        current: AppVersion,
        platform: UpdatePlatform = currentUpdatePlatform(),
    ): AppUpdateCheckResult {
        val release = runCatching { json.decodeFromString<GitHubReleaseDto>(body) }.getOrNull()
            ?: return AppUpdateCheckResult.Failed("更新服务返回的数据无法解析")
        if (release.draft || release.prerelease) return AppUpdateCheckResult.UpToDate
        val version = AppVersion.parse(release.tagName)
            ?: return AppUpdateCheckResult.Failed("更新版本标签无法解析")
        if (version <= current) return AppUpdateCheckResult.UpToDate
        return AppUpdateCheckResult.Available(releaseToInfo(release, version, platform))
    }

    /** The Beta channel's list: the highest non-draft release (pre-releases included) wins. */
    internal fun parseReleases(
        body: String,
        current: AppVersion,
        platform: UpdatePlatform = currentUpdatePlatform(),
    ): AppUpdateCheckResult {
        val releases = runCatching { json.decodeFromString<List<GitHubReleaseDto>>(body) }.getOrNull()
            ?: return AppUpdateCheckResult.Failed("更新服务返回的数据无法解析")
        if (releases.isEmpty()) return AppUpdateCheckResult.UpToDate
        var best: Pair<AppVersion, AppUpdateInfo>? = null
        for (release in releases) {
            if (release.draft) continue
            val version = AppVersion.parse(release.tagName) ?: continue
            if (version <= current) continue
            val info = releaseToInfo(release, version, platform)
            if (best == null || version > best.first) best = version to info
        }
        return best?.let { AppUpdateCheckResult.Available(it.second) } ?: AppUpdateCheckResult.UpToDate
    }

    private fun releaseToInfo(
        release: GitHubReleaseDto,
        version: AppVersion,
        platform: UpdatePlatform,
    ): AppUpdateInfo {
        val asset = pickAsset(release.assets, platform)
        val downloadUrls = buildList {
            if (asset != null) {
                AppUpdateConfig.giteeDownloadUrl(asset.browserDownloadUrl)?.let(::add)
                add(asset.browserDownloadUrl)
            }
        }.distinct()
        return AppUpdateInfo(
            versionName = version.displayName,
            versionCode = version.code ?: 0,
            tagName = release.tagName,
            changelog = release.body.trim(),
            publishedAt = release.publishedAt?.take(10),
            releaseUrl = AppUpdateConfig.giteeReleaseUrl(release.htmlUrl)
                ?: AppUpdateConfig.GITEE_RELEASES_PAGE_URL,
            downloadUrls = downloadUrls,
            fileSize = asset?.size ?: 0L,
            isPreRelease = release.prerelease || version.preRelease != null,
        )
    }

    private fun pickAsset(assets: List<GitHubAssetDto>, platform: UpdatePlatform): GitHubAssetDto? {
        val suffixes = when (platform) {
            UpdatePlatform.ANDROID -> listOf(".apk")
            UpdatePlatform.MACOS -> listOf(".dmg")
            UpdatePlatform.WINDOWS -> listOf(".msi", ".exe")
            UpdatePlatform.LINUX -> listOf(".deb", ".appimage")
            UpdatePlatform.IOS -> listOf(".ipa")
        }
        for (suffix in suffixes) {
            val asset = assets.asSequence()
                .filter { it.name.endsWith(suffix, ignoreCase = true) }
                .filterNot { it.name.contains("debug", ignoreCase = true) }
                .firstOrNull { it.browserDownloadUrl.isNotBlank() }
            if (asset != null) return asset
        }
        return null
    }

    fun close() = http.close()
}
