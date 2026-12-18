package pl.patrykp.wiatrowka.ui

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import java.io.File
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import pl.patrykp.wiatrowka.BuildConfig
import pl.patrykp.wiatrowka.update.AppUpdate
import pl.patrykp.wiatrowka.update.AppUpdateInfo
import pl.patrykp.wiatrowka.update.downloadProgressPercent

@Composable
fun UpdateBanner() {
    var updateInfo by remember { mutableStateOf<AppUpdateInfo?>(null) }
    LaunchedEffect(Unit) {
        updateInfo = try {
            AppUpdate.checkForUpdate()
        } catch (error: CancellationException) {
            throw error
        } catch (error: Exception) {
            null
        }
    }
    val update = updateInfo ?: return
    AppUpdateBanner(updateInfo = update)
}

@Composable
private fun AppUpdateBanner(updateInfo: AppUpdateInfo) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var isDownloading by remember(updateInfo.latestVersion) {
        mutableStateOf(false)
    }
    var downloadedBytes by remember(updateInfo.latestVersion) {
        mutableStateOf(0L)
    }
    var totalBytes by remember(updateInfo.latestVersion) {
        mutableStateOf<Long?>(updateInfo.apkSizeBytes)
    }
    var downloadedFile by remember(updateInfo.latestVersion) {
        mutableStateOf<File?>(null)
    }
    var needsInstallPermission by remember(updateInfo.latestVersion) {
        mutableStateOf(false)
    }
    var errorMessage by remember(updateInfo.latestVersion) {
        mutableStateOf<String?>(null)
    }
    val progressPercent = downloadProgressPercent(downloadedBytes, totalBytes)

    fun startInstaller(file: File) {
        try {
            context.startActivity(installApkIntent(context, file))
            errorMessage = null
        } catch (error: ActivityNotFoundException) {
            errorMessage = "Nie udało się otworzyć instalatora. " +
                "Spróbuj ponownie."
        } catch (error: Exception) {
            errorMessage = "Nie udało się otworzyć instalatora. " +
                "Spróbuj ponownie."
        }
    }

    fun openInstallPermissionSettings() {
        try {
            context.startActivity(unknownSourcesSettingsIntent(context))
        } catch (error: Exception) {
            errorMessage = "Nie udało się otworzyć ustawień systemowych. " +
                "Zezwól aplikacji na instalowanie w ustawieniach telefonu."
        }
    }

    fun downloadAndInstall() {
        if (isDownloading) return
        val existingFile = downloadedFile
        if (existingFile != null && existingFile.isFile &&
            existingFile.length() > 0
        ) {
            if (canInstallPackages(context)) {
                needsInstallPermission = false
                startInstaller(existingFile)
            } else {
                needsInstallPermission = true
            }
            return
        }
        isDownloading = true
        errorMessage = null
        needsInstallPermission = false
        downloadedBytes = 0L
        totalBytes = updateInfo.apkSizeBytes
        scope.launch {
            try {
                val targetFile = File(
                    File(context.cacheDir, "update"),
                    "wiatrowka-" + updateInfo.latestVersion + ".apk",
                )
                val file = AppUpdate.downloadApk(
                    updateInfo = updateInfo,
                    targetFile = targetFile,
                    onProgress = { downloaded, total ->
                        downloadedBytes = downloaded
                        if (total != null) {
                            totalBytes = total
                        }
                    },
                )
                downloadedFile = file
                if (canInstallPackages(context)) {
                    startInstaller(file)
                } else {
                    needsInstallPermission = true
                }
            } catch (error: CancellationException) {
                throw error
            } catch (error: Exception) {
                errorMessage = "Nie udało się pobrać aktualizacji. " +
                    "Spróbuj ponownie."
            } finally {
                isDownloading = false
            }
        }
    }

    Surface(
        color = MaterialTheme.colorScheme.primaryContainer,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text(
                    text = "Dostępna nowa wersja aplikacji: " +
                        updateInfo.latestVersion +
                        " (masz " + BuildConfig.VERSION_NAME + ")",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.weight(1f),
                )
                Button(
                    onClick = { downloadAndInstall() },
                    enabled = !isDownloading,
                ) {
                    Text(
                        when {
                            isDownloading -> "Pobieranie…"
                            downloadedFile != null ->
                                "Zainstaluj aktualizację"
                            else -> "Pobierz i zainstaluj"
                        },
                    )
                }
            }
            if (isDownloading) {
                if (progressPercent != null) {
                    LinearProgressIndicator(
                        progress = { progressPercent / 100f },
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Text(
                        text = "Pobieranie aktualizacji: $progressPercent%",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                    )
                } else {
                    LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                    Text(
                        text = "Pobieranie aktualizacji…",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                    )
                }
            }
            if (needsInstallPermission) {
                Text(
                    text = "Aktualizacja jest pobrana, ale telefon wymaga " +
                        "zgody na instalowanie aplikacji z tego źródła. " +
                        "Włącz ją w ustawieniach, wróć tutaj i dotknij " +
                        "„Zainstaluj aktualizację”.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                )
                OutlinedButton(onClick = { openInstallPermissionSettings() }) {
                    Text("Otwórz ustawienia instalacji")
                }
            }
            errorMessage?.let { message ->
                Text(
                    text = message,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                )
            }
        }
    }
}

fun canInstallPackages(context: Context): Boolean {
    return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
        context.packageManager.canRequestPackageInstalls()
    } else {
        true
    }
}

fun installApkIntent(context: Context, file: File): Intent {
    val uri = FileProvider.getUriForFile(
        context,
        context.packageName + ".fileprovider",
        file,
    )
    return Intent(Intent.ACTION_VIEW).apply {
        setDataAndType(uri, "application/vnd.android.package-archive")
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }
}

fun unknownSourcesSettingsIntent(context: Context): Intent {
    return Intent(
        Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
        Uri.parse("package:" + context.packageName),
    ).apply {
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }
}
