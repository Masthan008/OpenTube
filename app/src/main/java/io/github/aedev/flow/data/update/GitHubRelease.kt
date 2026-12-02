package io.github.aedev.flow.data.update

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.time.Instant

private val ReleaseJson = Json { ignoreUnknownKeys = true }
private const val SHA256_PREFIX = "sha256:"
private const val APK_SUFFIX = ".apk"
private val NightlyApk = Regex("""flow-nightly-(\d+)\.apk""", RegexOption.IGNORE_CASE)
private val KnownAbis = listOf("arm64-v8a", "armeabi-v7a", "x86_64", "x86")

private fun matchesAbi(
    assetName: String,
    abi: String,
): Boolean {
    val lower = assetName.lowercase()
    return when (abi.lowercase()) {
        "arm64-v8a" -> lower.contains("arm64-v8a") || lower.contains("arm64")
        "armeabi-v7a" -> lower.contains("armeabi-v7a") || lower.contains("armv7") || (lower.contains("armeabi") && !lower.contains("arm64"))
        "x86_64" -> lower.contains("x86_64") || lower.contains("x86-64")
        "x86" -> (lower.contains("x86") || lower.contains("i686")) && !lower.contains("x86_64") && !lower.contains("x86-64")
        else -> lower.contains(abi.lowercase())
    }
}

private fun isUniversalApk(assetName: String): Boolean {
    val lower = assetName.lowercase()
    if (!lower.endsWith(".apk")) return false
    if (lower.contains("foss") || lower.contains("nightly")) return false
    if (lower.contains("universal")) return true
    if (lower == "flow.apk" || lower == "opentube.apk") return true
    return KnownAbis.none { matchesAbi(lower, it) }
}

@Serializable
internal data class GitHubRelease(
    @SerialName("tag_name") val tagName: String = "",
    val body: String? = null,
    @SerialName("html_url") val htmlUrl: String = "",
    @SerialName("published_at") val publishedAt: String? = null,
    val assets: List<GitHubAsset> = emptyList(),
)

@Serializable
internal data class GitHubAsset(
    val name: String = "",
    @SerialName("browser_download_url") val downloadUrl: String = "",
    val size: Long = 0,
    val digest: String? = null,
    @SerialName("updated_at") val updatedAt: String? = null,
)

internal fun parseGitHubRelease(json: String): GitHubRelease = ReleaseJson.decodeFromString(GitHubRelease.serializer(), json)

/** [release] as an [AppRelease] when it is newer than [currentVersion], otherwise null. */
internal fun GitHubRelease.toAppReleaseIfNewer(
    currentVersion: String,
    supportedAbis: List<String>,
): AppRelease? {
    if (tagName.isBlank() || !AppVersions.isNewer(tagName, currentVersion)) return null
    return AppRelease(
        version = AppVersions.normalize(tagName),
        tag = tagName,
        notes = body.orEmpty(),
        publishedAt = publishedAt?.let { runCatching { Instant.parse(it) }.getOrNull() },
        pageUrl = htmlUrl,
        apk = selectApk(assets, supportedAbis)?.toReleaseApk(),
    )
}

/**
 * The rolling nightly release as an [AppRelease] when its build is newer than [currentRun]. Nightly
 * builds are told apart by their CI run number, which the APK's name carries, so a local build
 * (run 0) never offers one.
 */
internal fun GitHubRelease.toNightlyReleaseIfNewer(currentRun: Int): AppRelease? {
    if (currentRun <= 0) return null
    val (apk, run) =
        assets
            .firstNotNullOfOrNull { asset -> NightlyApk.matchEntire(asset.name)?.let { asset to it.groupValues[1].toInt() } }
            ?: return null
    if (run <= currentRun) return null
    return AppRelease(
        version = AppVersions.nightly(run),
        tag = tagName,
        notes = filterNightlyNotes(body.orEmpty(), installedRun = currentRun),
        // The rolling release is edited in place, so its published_at never moves; the APK is new each run.
        publishedAt = (apk.updatedAt ?: publishedAt)?.let { runCatching { Instant.parse(it) }.getOrNull() },
        pageUrl = htmlUrl,
        apk = apk.toReleaseApk(),
    )
}

/**
 * The github-flavour APK for this device: the split build matching its preferred ABI, else the universal
 * APK, else any github APK. Foss builds and nightlies are never picked for stable updates.
 */
internal fun selectApk(
    assets: List<GitHubAsset>,
    supportedAbis: List<String>,
): GitHubAsset? {
    val github =
        assets.filter {
            it.name.endsWith(APK_SUFFIX, ignoreCase = true) &&
                !it.name.contains("foss", ignoreCase = true) &&
                !NightlyApk.containsMatchIn(it.name)
        }
    if (github.isEmpty()) return null

    // 1. Preferred split matching device's supported ABIs in order
    val split =
        supportedAbis.firstNotNullOfOrNull { abi ->
            github.firstOrNull { matchesAbi(it.name, abi) }
        }
    if (split != null) return split

    val hasSplits =
        github.any { asset ->
            KnownAbis.any { matchesAbi(asset.name, it) }
        }

    // 2. Universal build fallback
    val universal = github.firstOrNull { isUniversalApk(it.name) }
    if (universal != null) return universal

    // 3. If splits were published and none match device ABI, do not install an incompatible architecture
    if (hasSplits) return null

    return github.firstOrNull()
}

private fun GitHubAsset.toReleaseApk(): ReleaseApk =
    ReleaseApk(
        name = name,
        url = downloadUrl,
        sizeBytes = size,
        sha256 = digest?.takeIf { it.startsWith(SHA256_PREFIX) }?.removePrefix(SHA256_PREFIX)?.lowercase(),
    )
