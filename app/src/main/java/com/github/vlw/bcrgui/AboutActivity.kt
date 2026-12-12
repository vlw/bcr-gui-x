package com.github.vlw.bcrgui

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.core.app.ActivityCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.github.vlw.bcrgui.data.permissions.PermissionAction
import com.github.vlw.bcrgui.data.permissions.PermissionId
import com.github.vlw.bcrgui.data.permissions.PermissionStatusChecker
import com.github.vlw.bcrgui.data.settings.AppSettings
import com.github.vlw.bcrgui.ui.screens.AboutScreen
import com.github.vlw.bcrgui.ui.theme.BcrGuiTheme
import kotlinx.coroutines.launch

class AboutActivity : AppCompatActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        val app = application as BcrGuiApp

        setContent {
            val settings by app.settingsRepository.settingsFlow
                .collectAsStateWithLifecycle(initialValue = AppSettings())
            val scope = rememberCoroutineScope()
            var refreshTick by remember { mutableIntStateOf(0) }
            var pendingPermissionId by remember { mutableStateOf<PermissionId?>(null) }
            var pendingRuntimePermission by remember { mutableStateOf<String?>(null) }

            fun openAppSettings() {
                runCatching {
                    startActivity(
                        Intent(
                            Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                            Uri.parse("package:$packageName"),
                        )
                    )
                }
            }

            fun openNotificationSettings() {
                val intent = Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
                    putExtra(Settings.EXTRA_APP_PACKAGE, packageName)
                }
                if (runCatching { startActivity(intent) }.isFailure) {
                    openAppSettings()
                }
            }

            fun openUnknownSourcesSettings() {
                val intent = Intent(
                    Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                    Uri.parse("package:$packageName"),
                )
                if (runCatching { startActivity(intent) }.isFailure) {
                    openAppSettings()
                }
            }

            val folderPickerLauncher = rememberLauncherForActivityResult(
                contract = ActivityResultContracts.OpenDocumentTree(),
            ) { uri ->
                if (uri != null) {
                    scope.launch {
                        app.safStorageManager.persistTreePermission(uri)
                        app.playbackController.unload()
                        app.settingsRepository.setRecordingsDirectoryUri(uri.toString())
                        app.recordingsRepository.onDirectoryChanged()
                        app.recordingsRepository.refresh(forceFilenameParse = false)
                        refreshTick++
                    }
                }
            }

            val runtimePermissionLauncher = rememberLauncherForActivityResult(
                contract = ActivityResultContracts.RequestPermission(),
            ) { granted ->
                val requestedId = pendingPermissionId
                val requestedPerm = pendingRuntimePermission
                pendingPermissionId = null
                pendingRuntimePermission = null
                refreshTick++
                if (!granted && requestedPerm != null) {
                    val canAskAgain = ActivityCompat.shouldShowRequestPermissionRationale(
                        this@AboutActivity,
                        requestedPerm,
                    )
                    if (!canAskAgain) {
                        if (requestedId == PermissionId.POST_NOTIFICATIONS) {
                            openNotificationSettings()
                        } else {
                            openAppSettings()
                        }
                    }
                }
            }

            LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
                refreshTick++
            }

            val permissionsSummary = remember(settings.recordingsDirectoryUri, refreshTick) {
                PermissionStatusChecker.checkAll(
                    context = this@AboutActivity,
                    safStorageManager = app.safStorageManager,
                    recordingsDirectoryUri = settings.recordingsDirectoryUri,
                )
            }

            BcrGuiTheme(
                themeMode = settings.themeMode,
                dynamicColor = settings.dynamicColor,
                amoledBlack = settings.amoledBlack,
            ) {
                AboutScreen(
                    permissionsSummary = permissionsSummary,
                    onPermissionAction = { item ->
                        when (item.action) {
                            PermissionAction.PICK_FOLDER -> {
                                runCatching { folderPickerLauncher.launch(null) }
                            }
                            PermissionAction.REQUEST_RUNTIME -> {
                                val perm = item.runtimePermission
                                if (perm != null) {
                                    pendingPermissionId = item.id
                                    pendingRuntimePermission = perm
                                    runtimePermissionLauncher.launch(perm)
                                } else {
                                    openAppSettings()
                                }
                            }
                            PermissionAction.OPEN_NOTIFICATION_SETTINGS -> openNotificationSettings()
                            PermissionAction.OPEN_UNKNOWN_SOURCES -> openUnknownSourcesSettings()
                            PermissionAction.OPEN_APP_SETTINGS -> openAppSettings()
                        }
                    },
                    onOpenAppSettings = ::openAppSettings,
                    onRefreshPermissions = { refreshTick++ },
                    onBack = { finish() },
                )
            }
        }
    }
}
