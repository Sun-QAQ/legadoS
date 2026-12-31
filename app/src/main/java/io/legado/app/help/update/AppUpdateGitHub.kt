package io.legado.app.help.update

import android.os.Build
import androidx.annotation.Keep
import io.legado.app.constant.AppConst
import io.legado.app.exception.NoStackTraceException
import io.legado.app.help.coroutine.Coroutine
import io.legado.app.help.http.newCallResponse
import io.legado.app.help.http.okHttpClient
import io.legado.app.help.http.text
import io.legado.app.utils.GSON
import io.legado.app.utils.fromJsonObject
import kotlinx.coroutines.CoroutineScope
import org.jsoup.Jsoup
import org.jsoup.nodes.Document
import java.net.URLDecoder

@Keep
@Suppress("unused")
object AppUpdateGitHub : AppUpdate.AppUpdateInterface {

    private const val REPO_PATH = "Sun-QAQ/legadoS"
    private const val API_LATEST_RELEASE_URL =
        "https://api.github.com/repos/$REPO_PATH/releases/latest"
    private const val WEB_LATEST_RELEASE_URL =
        "https://github.com/$REPO_PATH/releases/latest"
    private const val WEB_EXPANDED_ASSETS_PREFIX =
        "https://github.com/$REPO_PATH/releases/expanded_assets/"
    private const val GITHUB_HOST = "https://github.com"

    private val apkHrefRegex =
        Regex("""href="(/${Regex.escape(REPO_PATH)}/releases/download/[^"]+\.apk)"""", RegexOption.IGNORE_CASE)

    private suspend fun getLatestRelease(): List<AppReleaseInfo> {
        val body = okHttpClient.newCallResponse {
            url(API_LATEST_RELEASE_URL)
            addHeader("Accept", "application/vnd.github+json")
            addHeader("User-Agent", "Legado/${AppConst.appInfo.versionName}")
        }.use { res ->
            if (res.code == 403 || res.code == 429) {
                return getLatestReleaseFromWeb()
            }
            if (!res.isSuccessful) {
                throw NoStackTraceException("获取新版本出错(${res.code})")
            }
            res.body.text()
        }
        if (body.isBlank()) {
            throw NoStackTraceException("获取新版本出错")
        }
        return GSON.fromJsonObject<GithubRelease>(body)
            .getOrElse {
                throw NoStackTraceException("获取新版本出错 " + it.localizedMessage)
            }
            .gitReleaseToAppReleaseInfo()
            .sortedByDescending { it.createdAt }
    }

    /**
     * 当 GitHub API 触发匿名限流（403/429）时，回退到网页版 Releases 页面与 expanded_assets 解析。
     */
    private suspend fun getLatestReleaseFromWeb(): List<AppReleaseInfo> {
        val (tag, note) = okHttpClient.newCallResponse {
            url(WEB_LATEST_RELEASE_URL)
            addHeader("User-Agent", "Legado/${AppConst.appInfo.versionName}")
        }.use { latestRes ->
            if (!latestRes.isSuccessful) {
                throw NoStackTraceException("获取新版本出错(${latestRes.code})")
            }
            val finalUrl = latestRes.request.url.toString()
            val resolvedTag = extractTagFromReleaseUrl(finalUrl)
                ?: throw NoStackTraceException("获取新版本出错")
            val releaseHtml = latestRes.body.text()
            resolvedTag to parseReleaseNoteFromHtml(releaseHtml)
        }

        val assetsHtml = okHttpClient.newCallResponse {
            url("$WEB_EXPANDED_ASSETS_PREFIX$tag")
            addHeader("User-Agent", "Legado/${AppConst.appInfo.versionName}")
        }.use { assetsRes ->
            if (!assetsRes.isSuccessful) {
                throw NoStackTraceException("获取新版本出错(${assetsRes.code})")
            }
            assetsRes.body.text()
        }
        val releases = parseExpandedAssetsHtml(assetsHtml, note)
        if (releases.isEmpty()) {
            throw NoStackTraceException("获取新版本出错")
        }
        return releases
    }

    internal fun extractTagFromReleaseUrl(url: String): String? {
        val marker = "/releases/tag/"
        val idx = url.indexOf(marker)
        if (idx < 0) return null
        val rawTag = url.substring(idx + marker.length)
            .substringBefore('?')
            .substringBefore('#')
            .trim('/')
        return rawTag.takeIf { it.isNotBlank() }
    }

    internal fun parseReleaseNoteFromHtml(html: String): String {
        if (html.isBlank()) return ""
        val doc = Jsoup.parse(html)
        val body = doc.selectFirst(".markdown-body") ?: return ""
        body.select("br").append("\\n")
        body.select("p, li, h1, h2, h3, h4, h5, h6").forEach { el ->
            el.append("\\n")
        }
        val settings = Document.OutputSettings().prettyPrint(false)
        return Jsoup.clean(body.html(), "", org.jsoup.safety.Safelist.none(), settings)
            .replace("\\n", "\n")
            .lines()
            .map { it.trimEnd() }
            .joinToString("\n")
            .replace(Regex("\n{3,}"), "\n\n")
            .trim()
    }

    internal fun parseExpandedAssetsHtml(html: String, note: String): List<AppReleaseInfo> {
        if (html.isBlank()) return emptyList()
        return apkHrefRegex.findAll(html)
            .map { it.groupValues[1] }
            .distinct()
            .mapNotNull { relativePath ->
                val rawName = relativePath.substringAfterLast('/')
                val fileName = kotlin.runCatching {
                    URLDecoder.decode(rawName, "UTF-8")
                }.getOrDefault(rawName)
                if (fileName.isBlank()) return@mapNotNull null
                val downloadUrl = "$GITHUB_HOST$relativePath"
                AppReleaseInfo(
                    appVariant = AppVariant.OFFICIAL,
                    createdAt = 0L,
                    note = note,
                    name = fileName,
                    downloadUrl = downloadUrl,
                    assetUrl = downloadUrl
                )
            }
            .toList()
    }

    internal fun selectUpdate(
        releases: List<AppReleaseInfo>,
        currentVersionName: String,
        supportedAbis: List<String>
    ): AppUpdate.UpdateInfo {
        val newerReleases = releases
            .filter { it.name.startsWith("legado_app_") && it.name.endsWith(".apk") }
            .filter { it.versionName.isNotBlank() && it.versionName > currentVersionName }

        if (newerReleases.isEmpty()) {
            throw NoStackTraceException("已是最新版本")
        }

        val latestVersion = newerReleases.maxOf { it.versionName }
        val candidates = newerReleases.filter { it.versionName == latestVersion }
        val selected = selectBestAbiRelease(candidates, supportedAbis)
            ?: throw NoStackTraceException("未找到适配当前设备的安装包")

        return AppUpdate.UpdateInfo(
            selected.versionName,
            selected.note,
            selected.downloadUrl,
            selected.name
        )
    }

    private fun selectBestAbiRelease(
        candidates: List<AppReleaseInfo>,
        supportedAbis: List<String>
    ): AppReleaseInfo? {
        // 1. 优先匹配设备首选架构对应的专用包
        val primaryAbi = supportedAbis.firstOrNull()
        if (primaryAbi != null) {
            candidates.firstOrNull { it.abi == primaryAbi }?.let { return it }
        }
        // 2. 其次回退到通用包（universal），兼顾 x86/x86_64 模拟器及未单独构建的架构
        candidates.firstOrNull { it.abi == null }?.let { return it }
        // 3. 最后按设备支持的其余架构顺序尝试兼容包（例如 64 位设备回退至 armeabi-v7a）
        for (abi in supportedAbis.drop(1)) {
            candidates.firstOrNull { it.abi == abi }?.let { return it }
        }
        return null
    }

    override fun check(
        scope: CoroutineScope,
    ): Coroutine<AppUpdate.UpdateInfo> {
        return Coroutine.async(scope) {
            selectUpdate(
                releases = getLatestRelease(),
                currentVersionName = AppConst.appInfo.versionName,
                supportedAbis = Build.SUPPORTED_ABIS.toList()
            )
        }.timeout(15000)
    }
}
