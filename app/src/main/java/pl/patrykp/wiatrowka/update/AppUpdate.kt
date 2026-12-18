package pl.patrykp.wiatrowka.update

import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.longOrNull
import pl.patrykp.wiatrowka.BuildConfig

data class AppUpdateInfo(
    val latestVersion: String,
    val apkUrl: String,
    val apkSizeBytes: Long?,
)

object AppUpdate {

    private const val LATEST_RELEASE_URL =
        "https://api.github.com/repos/Patryk360/wiatrowka-app/releases/latest"

    suspend fun checkForUpdate(): AppUpdateInfo? = withContext(Dispatchers.IO) {
        val connection = URL(LATEST_RELEASE_URL).openConnection() as HttpURLConnection
        connection.connectTimeout = 10000
        connection.readTimeout = 15000
        connection.setRequestProperty("Accept", "application/vnd.github+json")
        connection.setRequestProperty(
            "User-Agent",
            "Wiatrowka/" + BuildConfig.VERSION_NAME,
        )
        if (connection.responseCode !in 200..299) {
            return@withContext null
        }
        val text = connection.inputStream.bufferedReader().use { reader ->
            reader.readText()
        }
        parseLatestRelease(text, BuildConfig.VERSION_NAME)
    }

    fun parseLatestRelease(text: String, installedVersion: String): AppUpdateInfo? {
        val root = Json.parseToJsonElement(text).jsonObject
        val tagName = root["tag_name"]?.jsonPrimitive?.content ?: return null
        val latestVersion = tagName.removePrefix("v").trim()
        if (!isNewerVersion(latestVersion, installedVersion)) {
            return null
        }
        val assets = root["assets"]?.jsonArray ?: return null
        val apkAsset = assets
            .map { element -> element.jsonObject }
            .firstOrNull { asset ->
                asset["name"]?.jsonPrimitive?.content
                    ?.endsWith(".apk", ignoreCase = true) == true
            } ?: return null
        val apkUrl = apkAsset["browser_download_url"]
            ?.jsonPrimitive?.content ?: return null
        val apkSizeBytes = apkAsset["size"]?.jsonPrimitive?.longOrNull
            ?.takeIf { size -> size > 0 }
        return AppUpdateInfo(
            latestVersion = latestVersion,
            apkUrl = apkUrl,
            apkSizeBytes = apkSizeBytes,
        )
    }

    fun isNewerVersion(latestVersion: String, installedVersion: String): Boolean {
        val latestParts = versionParts(latestVersion)
        val installedParts = versionParts(installedVersion)
        val length = maxOf(latestParts.size, installedParts.size)
        for (index in 0 until length) {
            val latest = latestParts.getOrElse(index) { 0 }
            val installed = installedParts.getOrElse(index) { 0 }
            if (latest != installed) {
                return latest > installed
            }
        }
        return false
    }

    private fun versionParts(version: String): List<Int> {
        return version.removePrefix("v")
            .split(".")
            .map { part ->
                part.takeWhile { character -> character.isDigit() }
                    .toIntOrNull() ?: 0
            }
    }

    suspend fun downloadApk(
        updateInfo: AppUpdateInfo,
        targetFile: File,
        onProgress: (downloadedBytes: Long, totalBytes: Long?) -> Unit,
    ): File = withContext(Dispatchers.IO) {
        targetFile.parentFile?.mkdirs()
        val connection = URL(updateInfo.apkUrl).openConnection() as HttpURLConnection
        connection.connectTimeout = 15000
        connection.readTimeout = 30000
        connection.instanceFollowRedirects = true
        connection.setRequestProperty(
            "User-Agent",
            "Wiatrowka/" + BuildConfig.VERSION_NAME,
        )
        if (connection.responseCode !in 200..299) {
            throw IllegalStateException(
                "Pobieranie aktualizacji: HTTP " + connection.responseCode,
            )
        }
        val totalBytes = connection.contentLengthLong
            .takeIf { length -> length > 0 }
            ?: updateInfo.apkSizeBytes
        var downloadedBytes = 0L
        connection.inputStream.use { input ->
            targetFile.outputStream().use { output ->
                val buffer = ByteArray(64 * 1024)
                while (true) {
                    val read = input.read(buffer)
                    if (read < 0) {
                        break
                    }
                    output.write(buffer, 0, read)
                    downloadedBytes += read
                    onProgress(downloadedBytes, totalBytes)
                }
            }
        }
        if (downloadedBytes <= 0) {
            throw IllegalStateException("Pobrany plik aktualizacji jest pusty")
        }
        if (updateInfo.apkSizeBytes != null &&
            downloadedBytes != updateInfo.apkSizeBytes
        ) {
            throw IllegalStateException(
                "Pobrany plik aktualizacji ma nieoczekiwany rozmiar",
            )
        }
        targetFile
    }
}

fun downloadProgressPercent(
    downloadedBytes: Long,
    totalBytes: Long?,
): Int? {
    if (totalBytes == null || totalBytes <= 0) {
        return null
    }
    return ((downloadedBytes * 100) / totalBytes)
        .toInt()
        .coerceIn(0, 100)
}
