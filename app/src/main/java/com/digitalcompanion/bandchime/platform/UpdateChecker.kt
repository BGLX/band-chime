package com.digitalcompanion.bandchime.platform

import android.content.Context
import android.os.Build
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import kotlin.concurrent.thread

/**
 * 手动检查 GitHub Releases 更新（平时报时完全不联网，仅点击「检查更新」时触发一次）。
 */
object UpdateChecker {

    private const val RELEASE_API_URL =
        "https://api.github.com/repos/BGLX/band-chime/releases/tags/latest-apk"
    const val RELEASES_PAGE_URL =
        "https://github.com/BGLX/band-chime/releases"

    sealed class CheckResult {
        data class UpdateAvailable(
            val remoteVersionName: String,
            val remoteVersionCode: Int,
            val currentVersionName: String,
            val downloadUrl: String
        ) : CheckResult()

        data class UpToDate(val currentVersionName: String) : CheckResult()
        data class Failed(val message: String) : CheckResult()
    }

    fun checkAsync(context: Context, onResult: (CheckResult) -> Unit) {
        val pkgInfo = context.packageManager.getPackageInfo(context.packageName, 0)
        val currentCode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            pkgInfo.longVersionCode.toInt()
        } else {
            @Suppress("DEPRECATION")
            pkgInfo.versionCode
        }
        val currentName = pkgInfo.versionName ?: "unknown"

        thread(name = "band-chime-update-check") {
            val result = try {
                val conn = (URL(RELEASE_API_URL).openConnection() as HttpURLConnection).apply {
                    requestMethod = "GET"
                    connectTimeout = 8000
                    readTimeout = 8000
                    setRequestProperty("Accept", "application/vnd.github+json")
                    setRequestProperty("User-Agent", "band-chime-android/$currentName")
                }
                val code = conn.responseCode
                if (code !in 200..299) {
                    CheckResult.Failed("请求失败（HTTP $code），可打开 Releases 页面查看")
                } else {
                    val text = conn.inputStream.bufferedReader().use { it.readText() }
                    val json = JSONObject(text)
                    val body = json.optString("body", "")

                    // build.gradle.kts 中 versionCode = GITHUB_RUN_NUMBER + 1
                    val runNum = Regex("""versionCode=(\d+)""").find(body)?.groupValues?.get(1)?.toIntOrNull()
                    val remoteCode = runNum?.plus(1) ?: 0
                    val remoteName = Regex("""versionName=([^\s\r\n]+)""").find(body)?.groupValues?.get(1)
                        ?: json.optString("name", "latest")

                    var apkUrl = RELEASES_PAGE_URL
                    val assets = json.optJSONArray("assets")
                    if (assets != null) {
                        for (i in 0 until assets.length()) {
                            val asset = assets.getJSONObject(i)
                            val name = asset.optString("name", "")
                            if (name.endsWith(".apk")) {
                                apkUrl = asset.optString("browser_download_url", RELEASES_PAGE_URL)
                                break
                            }
                        }
                    }

                    if (remoteCode > currentCode) {
                        CheckResult.UpdateAvailable(remoteName, remoteCode, currentName, apkUrl)
                    } else {
                        CheckResult.UpToDate(currentName)
                    }
                }
            } catch (e: Exception) {
                CheckResult.Failed("网络异常或直连超时：${e.javaClass.simpleName}")
            }
            onResult(result)
        }
    }
}
