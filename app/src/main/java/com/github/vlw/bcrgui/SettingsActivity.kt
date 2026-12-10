package com.github.vlw.bcrgui

import android.content.Intent
import android.os.Bundle
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.core.content.FileProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.github.vlw.bcrgui.data.settings.AppSettings
import com.github.vlw.bcrgui.ui.MainUiState
import com.github.vlw.bcrgui.ui.screens.SettingsScreen
import com.github.vlw.bcrgui.ui.theme.BcrGuiTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

class SettingsActivity : AppCompatActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        val app = application as BcrGuiApp

        setContent {
            val settings by app.settingsRepository.settingsFlow
                .collectAsStateWithLifecycle(initialValue = AppSettings())
            val scope = rememberCoroutineScope()
            val snackbarHostState = remember { SnackbarHostState() }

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
                    }
                }
            }

            val importSettingsLauncher = rememberLauncherForActivityResult(
                contract = ActivityResultContracts.OpenDocument(),
            ) { uri ->
                if (uri != null) {
                    scope.launch {
                        val raw = withContext(Dispatchers.IO) {
                            app.safStorageManager.readText(uri.toString())
                        }
                        val res = if (!raw.isNullOrBlank()) {
                            app.settingsRepository.importFromJson(raw)
                        } else {
                            Result.failure(IllegalArgumentException("Empty file"))
                        }
                        snackbarHostState.showSnackbar(
                            getString(if (res.isSuccess) R.string.snack_imported else R.string.snack_import_error)
                        )
                    }
                }
            }

            val readablePath = remember(settings.recordingsDirectoryUri) {
                app.safStorageManager.formatReadableDirectoryName(settings.recordingsDirectoryUri)
            }

            BcrGuiTheme(
                themeMode = settings.themeMode,
                dynamicColor = settings.dynamicColor,
                amoledBlack = settings.amoledBlack,
            ) {
                SettingsScreen(
                    uiState = MainUiState(
                        settings = settings,
                        readableDirectoryPath = readablePath,
                        hasDirectory = settings.recordingsDirectoryUri.isNotBlank(),
                    ),
                    snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
                    onBack = { finish() },
                    onSelectFolder = { folderPickerLauncher.launch(null) },
                    onForceRescan = {
                        scope.launch {
                            app.recordingsRepository.refresh(forceFilenameParse = true)
                        }
                    },
                    onThemeModeChange = { mode ->
                        scope.launch { app.settingsRepository.setThemeMode(mode) }
                    },
                    onDynamicColorChange = { enabled ->
                        scope.launch { app.settingsRepository.setDynamicColor(enabled) }
                    },
                    onAmoledBlackChange = { enabled ->
                        scope.launch { app.settingsRepository.setAmoledBlack(enabled) }
                    },
                    onSortModeChange = { mode ->
                        scope.launch { app.settingsRepository.setSortMode(mode) }
                    },
                    onSeekTimeChange = { seconds ->
                        scope.launch { app.settingsRepository.setSeekTimeSeconds(seconds) }
                    },
                    onAudioOutputModeChange = { mode ->
                        app.playbackController.setAudioOutputMode(mode)
                        scope.launch { app.settingsRepository.setAudioOutputMode(mode) }
                    },
                    onKeepAwakeChange = { enabled ->
                        app.playbackController.updatePreferences(settings.audioOutputMode, enabled)
                        scope.launch { app.settingsRepository.setKeepAwakeWhenPlaying(enabled) }
                    },
                    onFilenamePatternSave = { pattern, rescan ->
                        scope.launch {
                            app.settingsRepository.setFilenamePattern(pattern)
                            if (rescan) {
                                app.recordingsRepository.refresh(forceFilenameParse = true)
                            }
                        }
                    },
                    onExportSettings = {
                        scope.launch {
                            val json = app.settingsRepository.exportToJson()
                            val file = withContext(Dispatchers.IO) {
                                File(cacheDir, "bcr-gui.settings.json").apply { writeText(json) }
                            }
                            val uri = FileProvider.getUriForFile(
                                this@SettingsActivity,
                                "$packageName.fileprovider",
                                file,
                            )
                            val intent = Intent(Intent.ACTION_SEND).apply {
                                type = "application/json"
                                putExtra(Intent.EXTRA_STREAM, uri)
                                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                            }
                            runCatching {
                                startActivity(Intent.createChooser(intent, getString(R.string.settings_export)))
                            }
                        }
                    },
                    onImportSettings = {
                        importSettingsLauncher.launch(arrayOf("application/json", "*/*"))
                    },
                )
            }
        }
    }
}
