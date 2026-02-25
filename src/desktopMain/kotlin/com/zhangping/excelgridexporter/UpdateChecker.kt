package com.zhangping.excelgridexporter

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.io.File
import java.net.HttpURLConnection
import java.net.URL

/**
 * 通过 GitHub Releases API 检查是否有新版本（无需自建服务器）。
 * 使用前请在 [GITHUB_REPO] 中填写你的仓库「owner/repo」，并在 GitHub 上创建 Release 并打 tag（如 v1.3.0）。
 */
object UpdateChecker {
    /** 填写你的 GitHub 仓库，格式：owner/repo，例如 "zhangping/ExcelGridExporter" */
    private const val GITHUB_REPO = "allenzhangp/ExcelGridExporter"

    private const val API_URL = "https://api.github.com/repos/$GITHUB_REPO/releases/latest"
    private const val USER_AGENT = "ExcelGridExporter/${Version.VERSION}"

    private val json = Json { ignoreUnknownKeys = true }

    @Serializable
    private data class GitHubAsset(
        @SerialName("name") val name: String,
        @SerialName("browser_download_url") val browserDownloadUrl: String,
    )

    @Serializable
    private data class GitHubRelease(
        @SerialName("tag_name") val tagName: String,
        @SerialName("html_url") val htmlUrl: String,
        @SerialName("body") val body: String? = null,
        @SerialName("assets") val assets: List<GitHubAsset> = emptyList(),
    )

    sealed class Result {
        /** @param releaseUrl 发布页地址；@param downloadUrl 首个安装包直接下载地址，无则与 releaseUrl 相同 */
        data class NewVersion(val version: String, val releaseUrl: String, val downloadUrl: String?, val notes: String?) : Result()
        object AlreadyLatest : Result()
        data class Error(val message: String) : Result()
    }

    suspend fun check(currentVersion: String = Version.VERSION): Result = withContext(Dispatchers.IO) {
        try {
            val conn = URL(API_URL).openConnection() as HttpURLConnection
            try {
                conn.requestMethod = "GET"
                conn.setRequestProperty("Accept", "application/vnd.github.v3+json")
                conn.setRequestProperty("User-Agent", USER_AGENT)
                conn.connectTimeout = 10_000
                conn.readTimeout = 10_000
                if (conn.responseCode != 200) {
                    return@withContext Result.Error("请求失败: ${conn.responseCode}")
                }
                val body = conn.inputStream.bufferedReader().readText()
                val release = json.decodeFromString<GitHubRelease>(body)
                val latestVersion = release.tagName.removePrefix("v").trim()
                return@withContext if (isNewerVersion(currentVersion, latestVersion)) {
                    val downloadUrl = release.assets.firstOrNull()?.browserDownloadUrl
                    Result.NewVersion(latestVersion, release.htmlUrl, downloadUrl, release.body)
                } else {
                    Result.AlreadyLatest
                }
            } finally {
                conn.disconnect()
            }
        } catch (e: Exception) {
            Result.Error(e.message ?: e.javaClass.simpleName)
        }
    }

    /**
     * 在程序内将 [url] 下载到 [dest] 文件。
     * @param onProgress 可选进度回调 (已下载字节数, 总字节数或 null)，由 IO 线程调用，如需更新 UI 请在调用方切到 Main
     * @return 成功为 Result.success(Unit)，失败为 Result.failure(Exception)
     */
    suspend fun downloadToFile(
        url: String,
        dest: File,
        onProgress: ((Long, Long?) -> Unit)? = null,
    ): kotlin.Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val conn = URL(url).openConnection() as HttpURLConnection
            conn.requestMethod = "GET"
            conn.setRequestProperty("User-Agent", USER_AGENT)
            conn.connectTimeout = 15_000
            conn.readTimeout = 60_000
            conn.instanceFollowRedirects = true
            conn.connect()
            if (conn.responseCode !in 200..299) {
                throw RuntimeException("下载失败: HTTP ${conn.responseCode}")
            }
            val totalBytes = conn.contentLengthLong.takeIf { it >= 0 }
            onProgress?.invoke(0L, totalBytes)
            conn.inputStream.use { input ->
                dest.outputStream().use { output ->
                    val buffer = ByteArray(8192)
                    var downloaded = 0L
                    var lastReport = 0L
                    while (true) {
                        val n = input.read(buffer)
                        if (n < 0) break
                        output.write(buffer, 0, n)
                        downloaded += n
                        if (onProgress != null && (downloaded - lastReport > 64 * 1024 || totalBytes == null)) {
                            lastReport = downloaded
                            onProgress(downloaded, totalBytes)
                        }
                    }
                    onProgress?.invoke(downloaded, totalBytes)
                }
            }
            Unit
        }
    }

    /** 从下载 URL 中解析出默认文件名（最后一段路径），例如 .../ExcelGridExporter-1.2.0.dmg -> ExcelGridExporter-1.2.0.dmg */
    fun fileNameFromUrl(url: String): String =
        url.substringAfterLast('/').takeIf { it.isNotBlank() } ?: "ExcelGridExporter-latest"

    /** 比较版本号，仅支持 x.y.z 形式，返回 true 表示 latest > current */
    private fun isNewerVersion(current: String, latest: String): Boolean {
        fun parse(s: String): List<Int> = s.split(".").mapNotNull { it.trim().toIntOrNull() }
        val c = parse(current)
        val l = parse(latest)
        for (i in 0 until maxOf(c.size, l.size)) {
            val cv = c.getOrElse(i) { 0 }
            val lv = l.getOrElse(i) { 0 }
            if (lv > cv) return true
            if (lv < cv) return false
        }
        return false
    }
}
