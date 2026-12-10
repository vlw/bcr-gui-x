package com.github.vlw.bcrgui

import android.Manifest
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.github.vlw.bcrgui.data.model.Recording
import com.github.vlw.bcrgui.ui.ContactLookupResult
import com.github.vlw.bcrgui.ui.MainViewModel
import com.github.vlw.bcrgui.ui.UiEvent
import com.github.vlw.bcrgui.ui.screens.AboutScreen
import com.github.vlw.bcrgui.ui.screens.RecordingsScreen
import com.github.vlw.bcrgui.ui.screens.SettingsScreen
import com.github.vlw.bcrgui.ui.theme.BcrGuiTheme

private object Routes {
    const val RECORDINGS = "recordings"
    const val SETTINGS = "settings"
    const val ABOUT = "about"
}

class MainActivity : AppCompatActivity() {

    private val viewModel: MainViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        installSplashScreen()
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        handleIncomingIntent(intent)

        setContent {
            val uiState by viewModel.uiState.collectAsStateWithLifecycle()

            // Keep screen on when playing if setting enabled
            DisposableEffect(uiState.playbackState.isPlaying, uiState.settings.keepAwakeWhenPlaying) {
                val keepOn = uiState.playbackState.isPlaying && uiState.settings.keepAwakeWhenPlaying
                if (keepOn) {
                    window.addFlags(android.view.WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                } else {
                    window.clearFlags(android.view.WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                }
                onDispose {
                    window.clearFlags(android.view.WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                }
            }

            BcrGuiTheme(
                themeMode = uiState.settings.themeMode,
                dynamicColor = uiState.settings.dynamicColor,
                amoledBlack = uiState.settings.amoledBlack,
            ) {
                BcrGuiNavRoot(viewModel = viewModel)
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleIncomingIntent(intent)
    }

    override fun onResume() {
        super.onResume()
        viewModel.onAppResumed()
    }

    private fun handleIncomingIntent(intent: Intent?) {
        if (intent?.action == Intent.ACTION_VIEW) {
            intent.data?.let { uri ->
                if (uri.scheme == "content") {
                    viewModel.handleBcrViewIntent(uri)
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun BcrGuiNavRoot(viewModel: MainViewModel) {
    val context = LocalContext.current
    val navController = rememberNavController()
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }

    var pendingContactAction by remember { mutableStateOf<(() -> Unit)?>(null) }
    var activeContactEditRecording by remember { mutableStateOf<Recording?>(null) }
    var contactLookupDialog by remember { mutableStateOf<ContactLookupResult?>(null) }
    var showContactsRationale by remember { mutableStateOf(false) }

    val folderPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocumentTree(),
    ) { uri ->
        if (uri != null) {
            viewModel.onDirectorySelected(uri)
        }
    }

    val importSettingsLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri != null) {
            viewModel.importSettings(uri)
        }
    }

    val contactsPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { granted ->
        if (granted) {
            pendingContactAction?.invoke()
        } else {
            viewModel.onContactsPermissionDenied()
        }
        pendingContactAction = null
    }

    val startupPermissionsLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions(),
    ) { results ->
        if (results[Manifest.permission.READ_PHONE_STATE] == true) {
            viewModel.refreshSimNames()
        }
        if (results[Manifest.permission.READ_CONTACTS] == true) {
            viewModel.refreshContactPhotos()
        }
    }

    val createEditContactLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult(),
    ) { result ->
        val rec = activeContactEditRecording
        activeContactEditRecording = null
        if (rec != null && result.resultCode == android.app.Activity.RESULT_OK) {
            viewModel.onContactActivityResult(result.data?.data, rec)
        }
    }

    LaunchedEffect(Unit) {
        val perms = buildList {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                add(Manifest.permission.POST_NOTIFICATIONS)
            }
            add(Manifest.permission.READ_PHONE_STATE)
            add(Manifest.permission.READ_CONTACTS)
        }
        startupPermissionsLauncher.launch(perms.toTypedArray())
    }

    LaunchedEffect(viewModel) {
        viewModel.events.collect { event ->
            when (event) {
                is UiEvent.Snackbar -> snackbarHostState.showSnackbar(event.message)
                is UiEvent.LaunchShareIntent -> runCatching { context.startActivity(event.intent) }
                is UiEvent.LaunchCreateEditContact -> {
                    activeContactEditRecording = event.recording
                    runCatching { createEditContactLauncher.launch(event.intent) }
                }
                is UiEvent.ContactLookupDialog -> contactLookupDialog = event.result
                is UiEvent.RequestContactsPermission -> {
                    pendingContactAction = event.pendingAction
                    contactsPermissionLauncher.launch(Manifest.permission.READ_CONTACTS)
                }
                UiEvent.ShowContactsPermissionRationale -> showContactsRationale = true
            }
        }
    }

    val motionScheme = MaterialTheme.motionScheme

    NavHost(
        navController = navController,
        startDestination = Routes.RECORDINGS,
        enterTransition = {
            slideIntoContainer(
                towards = AnimatedContentTransitionScope.SlideDirection.Start,
                animationSpec = motionScheme.defaultSpatialSpec(),
            ) + fadeIn(motionScheme.defaultEffectsSpec())
        },
        exitTransition = {
            slideOutOfContainer(
                towards = AnimatedContentTransitionScope.SlideDirection.Start,
                animationSpec = motionScheme.defaultSpatialSpec(),
            ) + fadeOut(motionScheme.fastEffectsSpec())
        },
        popEnterTransition = {
            slideIntoContainer(
                towards = AnimatedContentTransitionScope.SlideDirection.End,
                animationSpec = motionScheme.defaultSpatialSpec(),
            ) + fadeIn(motionScheme.defaultEffectsSpec())
        },
        popExitTransition = {
            slideOutOfContainer(
                towards = AnimatedContentTransitionScope.SlideDirection.End,
                animationSpec = motionScheme.defaultSpatialSpec(),
            ) + fadeOut(motionScheme.fastEffectsSpec())
        },
    ) {
        composable(Routes.RECORDINGS) {
            RecordingsScreen(
                uiState = uiState,
                snackbarHostState = snackbarHostState,
                onSelectFolder = { folderPickerLauncher.launch(null) },
                onRefresh = { viewModel.refresh(forceFilenameParse = false) },
                onSearchQueryChange = viewModel::setSearchQuery,
                onDirectionFilterChange = viewModel::setDirectionFilter,
                onClearFilters = viewModel::clearFilters,
                onSortModeChange = viewModel::setSortMode,
                onRecordingClick = viewModel::onRecordingClick,
                onRecordingPlayClick = viewModel::onRecordingPlayButtonClick,
                onRecordingLongPress = viewModel::onRecordingLongPress,
                onSelectAll = viewModel::selectAllVisible,
                onClearSelection = viewModel::clearSelection,
                onDeleteConfirm = viewModel::deleteRecordings,
                onShare = viewModel::shareRecordings,
                onCopyNumber = viewModel::copyPhoneNumber,
                onRename = viewModel::renameRecording,
                onLookupContact = viewModel::lookupContact,
                onAddEditContact = viewModel::addOrEditContact,
                onTogglePlayPause = viewModel::togglePlayPause,
                onSeekTo = viewModel::seekTo,
                onRewind = viewModel::seekRewind,
                onForward = viewModel::seekForward,
                onSkipPrev = viewModel::skipPrevious,
                onSkipNext = viewModel::skipNext,
                onSpeedChange = viewModel::setPlaybackSpeed,
                onAudioOutputModeChange = viewModel::setAudioOutputMode,
                onClosePlayer = viewModel::closePlayer,
                onNavigateSettings = { navController.navigate(Routes.SETTINGS) },
                onNavigateAbout = { navController.navigate(Routes.ABOUT) },
            )
        }

        composable(Routes.SETTINGS) {
            SettingsScreen(
                uiState = uiState,
                onBack = { navController.popBackStack() },
                onSelectFolder = { folderPickerLauncher.launch(null) },
                onForceRescan = { viewModel.refresh(forceFilenameParse = true) },
                onThemeModeChange = viewModel::setThemeMode,
                onDynamicColorChange = viewModel::setDynamicColor,
                onAmoledBlackChange = viewModel::setAmoledBlack,
                onSortModeChange = viewModel::setSortMode,
                onSeekTimeChange = viewModel::setSeekTimeSeconds,
                onAudioOutputModeChange = viewModel::setAudioOutputMode,
                onKeepAwakeChange = viewModel::setKeepAwakeWhenPlaying,
                onFilenamePatternSave = viewModel::setFilenamePattern,
                onExportSettings = viewModel::exportSettings,
                onImportSettings = {
                    importSettingsLauncher.launch(arrayOf("application/json", "*/*"))
                },
            )
        }

        composable(Routes.ABOUT) {
            AboutScreen(onBack = { navController.popBackStack() })
        }
    }

    // Contact lookup result dialog
    contactLookupDialog?.let { lookup ->
        if (lookup.foundDisplayName != null) {
            AlertDialog(
                onDismissRequest = { contactLookupDialog = null },
                shape = RoundedCornerShape(28.dp),
                title = { Text(stringResource(R.string.contact_found_title)) },
                text = {
                    Text(
                        stringResource(
                            R.string.contact_found_message,
                            lookup.foundDisplayName,
                            lookup.recording.opNumber,
                        )
                    )
                },
                confirmButton = {
                    Button(
                        onClick = {
                            viewModel.renameRecording(
                                recording = lookup.recording,
                                newName = lookup.foundDisplayName,
                                applyToSameNumber = true,
                            )
                            contactLookupDialog = null
                        },
                    ) {
                        Text(stringResource(R.string.action_ok))
                    }
                },
                dismissButton = {
                    TextButton(onClick = { contactLookupDialog = null }) {
                        Text(stringResource(R.string.action_cancel))
                    }
                },
            )
        } else {
            AlertDialog(
                onDismissRequest = { contactLookupDialog = null },
                shape = RoundedCornerShape(28.dp),
                title = { Text(stringResource(R.string.contact_not_found_title)) },
                text = { Text(stringResource(R.string.contact_not_found_message)) },
                confirmButton = {
                    Button(
                        onClick = {
                            val rec = lookup.recording
                            contactLookupDialog = null
                            viewModel.addOrEditContact(rec)
                        },
                    ) {
                        Text(stringResource(R.string.contact_create))
                    }
                },
                dismissButton = {
                    TextButton(onClick = { contactLookupDialog = null }) {
                        Text(stringResource(R.string.action_cancel))
                    }
                },
            )
        }
    }

    // Contacts permission rationale
    if (showContactsRationale) {
        AlertDialog(
            onDismissRequest = { showContactsRationale = false },
            shape = RoundedCornerShape(28.dp),
            title = { Text(stringResource(R.string.contacts_perm_title)) },
            text = { Text(stringResource(R.string.contacts_perm_message)) },
            confirmButton = {
                Button(
                    onClick = {
                        showContactsRationale = false
                        val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                            data = Uri.fromParts("package", context.packageName, null)
                        }
                        runCatching { context.startActivity(intent) }
                    },
                ) {
                    Text(stringResource(R.string.contacts_open_settings))
                }
            },
            dismissButton = {
                TextButton(onClick = { showContactsRationale = false }) {
                    Text(stringResource(R.string.action_cancel))
                }
            },
        )
    }
}
