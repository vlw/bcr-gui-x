package com.github.vlw.bcrgui.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.clearText
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.CallMade
import androidx.compose.material.icons.automirrored.rounded.CallReceived
import androidx.compose.material.icons.automirrored.rounded.Sort
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.PersonAdd
import androidx.compose.material.icons.rounded.PersonSearch
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SearchOff
import androidx.compose.material.icons.rounded.SelectAll
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearWavyProgressIndicator
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import kotlinx.coroutines.flow.drop
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.github.vlw.bcrgui.R
import com.github.vlw.bcrgui.data.model.AudioOutputMode
import com.github.vlw.bcrgui.data.model.Recording
import com.github.vlw.bcrgui.data.model.SortMode
import com.github.vlw.bcrgui.data.model.UNKNOWN_NAME_OR_NUMBER
import com.github.vlw.bcrgui.data.update.ReleaseInfo
import com.github.vlw.bcrgui.data.update.UpdateState
import com.github.vlw.bcrgui.ui.DirectionFilter
import com.github.vlw.bcrgui.ui.MainUiState
import com.github.vlw.bcrgui.ui.components.ExpressivePlayerSheet
import com.github.vlw.bcrgui.ui.components.RecordingCard
import com.github.vlw.bcrgui.ui.components.UpdateBanner
import com.github.vlw.bcrgui.ui.components.expressiveListItemShape
import com.github.vlw.bcrgui.ui.util.Formatters

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun RecordingsScreen(
    uiState: MainUiState,
    snackbarHostState: SnackbarHostState,
    onSelectFolder: () -> Unit,
    onRefresh: () -> Unit,
    onSearchQueryChange: (String) -> Unit,
    onDirectionFilterChange: (DirectionFilter) -> Unit,
    onClearFilters: () -> Unit,
    onSortModeChange: (SortMode) -> Unit,
    onRecordingClick: (Recording) -> Unit,
    onRecordingPlayClick: (Recording) -> Unit,
    onRecordingLongPress: (Recording) -> Unit,
    onSelectAll: () -> Unit,
    onClearSelection: () -> Unit,
    onDeleteConfirm: (List<Recording>) -> Unit,
    onShare: (List<Recording>) -> Unit,
    onCopyNumber: (Recording) -> Unit,
    onRename: (Recording, String, Boolean) -> Unit,
    onLookupContact: (Recording) -> Unit,
    onAddEditContact: (Recording) -> Unit,
    onTogglePlayPause: () -> Unit,
    onSeekTo: (Long) -> Unit,
    onRewind: () -> Unit,
    onForward: () -> Unit,
    onSkipPrev: () -> Unit,
    onSkipNext: () -> Unit,
    onSpeedChange: (Float) -> Unit,
    onAudioOutputModeChange: (AudioOutputMode) -> Unit,
    onClosePlayer: () -> Unit,
    onNavigateSettings: () -> Unit,
    onNavigateAbout: () -> Unit,
    updateState: UpdateState = UpdateState.Idle,
    onOpenUpdateDetails: () -> Unit = {},
    onDownloadUpdate: (ReleaseInfo) -> Unit = {},
    onInstallUpdate: (String) -> Unit = {},
    onOpenUpdateChangelog: (String) -> Unit = {},
    onDismissUpdateBanner: (String) -> Unit = {},
) {
    val context = LocalContext.current
    val scrollBehavior = TopAppBarDefaults.pinnedScrollBehavior()
    val listState = rememberLazyListState()

    var sortMenuExpanded by remember { mutableStateOf(false) }
    var editSheetRecording by remember { mutableStateOf<Recording?>(null) }
    var renameDialogRecording by remember { mutableStateOf<Recording?>(null) }
    var deleteConfirmTargets by remember { mutableStateOf<List<Recording>?>(null) }

    BackHandler(enabled = uiState.isMultiSelect || uiState.searchQuery.isNotEmpty()) {
        if (uiState.isMultiSelect) {
            onClearSelection()
        } else {
            onSearchQueryChange("")
        }
    }

    Scaffold(
        modifier = Modifier
            .fillMaxSize()
            .nestedScroll(scrollBehavior.nestedScrollConnection),
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
        topBar = {
            AnimatedContent(
                targetState = uiState.isMultiSelect,
                transitionSpec = { fadeIn() togetherWith fadeOut() },
                label = "topBarMode",
            ) { multiSelect ->
                if (multiSelect) {
                    TopAppBar(
                        title = {
                            Text(
                                text = stringResource(R.string.selected_count, uiState.multiSelectedUris.size),
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold,
                            )
                        },
                        navigationIcon = {
                            IconButton(onClick = onClearSelection) {
                                Icon(Icons.Rounded.Close, contentDescription = stringResource(R.string.cd_close))
                            }
                        },
                        actions = {
                            IconButton(onClick = onSelectAll) {
                                Icon(Icons.Rounded.SelectAll, contentDescription = stringResource(R.string.action_select_all))
                            }
                        },
                        colors = TopAppBarDefaults.topAppBarColors(
                            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                        ),
                    )
                } else {
                    TopAppBar(
                        title = {
                            Column {
                                Text(
                                    text = stringResource(R.string.app_name),
                                    style = MaterialTheme.typography.titleLarge,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                if (uiState.hasDirectory && uiState.totalCount > 0) {
                                    Text(
                                        text = stringResource(
                                            R.string.recordings_count_summary,
                                            uiState.totalCount,
                                            Formatters.formatFileSize(uiState.totalSizeBytes),
                                        ),
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                        },
                        actions = {
                            if (uiState.hasDirectory) {
                                Box {
                                    IconButton(onClick = { sortMenuExpanded = true }) {
                                        Icon(
                                            imageVector = Icons.AutoMirrored.Rounded.Sort,
                                            contentDescription = stringResource(R.string.settings_sort_mode),
                                        )
                                    }
                                    SortDropdownMenu(
                                        expanded = sortMenuExpanded,
                                        currentSort = uiState.settings.sortMode,
                                        onDismiss = { sortMenuExpanded = false },
                                        onSelect = {
                                            sortMenuExpanded = false
                                            onSortModeChange(it)
                                        },
                                    )
                                }
                            }
                            IconButton(onClick = onNavigateSettings) {
                                Icon(
                                    imageVector = Icons.Rounded.Settings,
                                    contentDescription = stringResource(R.string.nav_settings),
                                )
                            }
                            IconButton(onClick = onNavigateAbout) {
                                Icon(
                                    imageVector = Icons.Rounded.Info,
                                    contentDescription = stringResource(R.string.nav_about),
                                )
                            }
                        },
                        scrollBehavior = scrollBehavior,
                        colors = TopAppBarDefaults.topAppBarColors(
                            containerColor = MaterialTheme.colorScheme.background,
                            scrolledContainerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                        ),
                    )
                }
            }
        },
        bottomBar = {
            Column(modifier = Modifier.fillMaxWidth()) {
                // Multi-select Expressive Floating Toolbar
                AnimatedVisibility(
                    visible = uiState.isMultiSelect && uiState.multiSelectedUris.isNotEmpty(),
                    enter = slideInVertically(
                        animationSpec = MaterialTheme.motionScheme.defaultSpatialSpec(),
                        initialOffsetY = { it },
                    ) + fadeIn(),
                    exit = slideOutVertically(
                        animationSpec = MaterialTheme.motionScheme.fastSpatialSpec(),
                        targetOffsetY = { it },
                    ) + fadeOut(),
                ) {
                    val selectedItems = remember(uiState.flatItems, uiState.multiSelectedUris) {
                        uiState.flatItems.filter { it.audioUri in uiState.multiSelectedUris }
                    }
                    MultiSelectFloatingToolbar(
                        selectedCount = selectedItems.size,
                        onSelectAll = onSelectAll,
                        onShare = { onShare(selectedItems) },
                        onDelete = { deleteConfirmTargets = selectedItems },
                    )
                }

                // Docked Expressive Audio Player
                val activeRecording = uiState.activeRecording
                AnimatedVisibility(
                    visible = activeRecording != null && !uiState.isMultiSelect,
                    enter = slideInVertically(
                        animationSpec = MaterialTheme.motionScheme.defaultSpatialSpec(),
                        initialOffsetY = { it },
                    ) + fadeIn(),
                    exit = slideOutVertically(
                        animationSpec = MaterialTheme.motionScheme.fastSpatialSpec(),
                        targetOffsetY = { it },
                    ) + fadeOut(),
                ) {
                    if (activeRecording != null) {
                        ExpressivePlayerSheet(
                            recording = activeRecording,
                            playbackState = uiState.playbackState,
                            audioOutputMode = uiState.settings.audioOutputMode,
                            seekStepSeconds = uiState.settings.seekTimeSeconds,
                            canSkipPrev = uiState.activeIndex > 0,
                            canSkipNext = uiState.activeIndex in 0 until (uiState.flatItems.lastIndex),
                            onTogglePlayPause = onTogglePlayPause,
                            onSeekTo = onSeekTo,
                            onRewind = onRewind,
                            onForward = onForward,
                            onSkipPrev = onSkipPrev,
                            onSkipNext = onSkipNext,
                            onSpeedChange = onSpeedChange,
                            onAudioOutputModeChange = onAudioOutputModeChange,
                            onClose = onClosePlayer,
                        )
                    }
                }
            }
        },
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
        ) {
            if (!uiState.hasDirectory) {
                SelectFolderEmptyState(
                    onSelectFolder = onSelectFolder,
                    modifier = Modifier.fillMaxSize(),
                )
            } else {
                val isScanning = uiState.scanProgress != null

                PullToRefreshBox(
                    isRefreshing = isScanning,
                    onRefresh = onRefresh,
                    modifier = Modifier.fillMaxSize(),
                ) {
                    Column(modifier = Modifier.fillMaxSize()) {
                        // Expressive pill search bar + direction filter chips
                        SearchAndFiltersBar(
                            searchQuery = uiState.searchQuery,
                            externalQuerySeq = uiState.searchQueryExternalSeq,
                            directionFilter = uiState.directionFilter,
                            onSearchQueryChange = onSearchQueryChange,
                            onDirectionFilterChange = onDirectionFilterChange,
                        )

                        // App update banner (shown when a newer GitHub release is found/downloading/ready)
                        val bannerReleaseTag = when (updateState) {
                            is UpdateState.Available -> updateState.release.tagName
                            is UpdateState.Downloading -> updateState.release.tagName
                            is UpdateState.ReadyToInstall -> updateState.release.tagName
                            else -> null
                        }
                        val showUpdateBanner = bannerReleaseTag != null &&
                            bannerReleaseTag != uiState.settings.dismissedUpdateTag
                        AnimatedVisibility(visible = showUpdateBanner) {
                            UpdateBanner(
                                updateState = updateState,
                                onOpenDetails = onOpenUpdateDetails,
                                onDownload = onDownloadUpdate,
                                onInstall = onInstallUpdate,
                                onOpenChangelogUrl = onOpenUpdateChangelog,
                                onDismiss = onDismissUpdateBanner,
                            )
                        }

                        // Scanning progress banner
                        AnimatedVisibility(visible = uiState.scanProgress != null) {
                            uiState.scanProgress?.let { progress ->
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 16.dp, vertical = 6.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp),
                                ) {
                                    if (progress.total > 0) {
                                        Text(
                                            text = stringResource(R.string.scanning_progress, progress.processed, progress.total),
                                            style = MaterialTheme.typography.labelMedium,
                                            color = MaterialTheme.colorScheme.primary,
                                        )
                                        LinearWavyProgressIndicator(
                                            progress = { progress.fraction },
                                            modifier = Modifier.fillMaxWidth(),
                                        )
                                    } else {
                                        LinearWavyProgressIndicator(modifier = Modifier.fillMaxWidth())
                                    }
                                }
                            }
                        }

                        if (uiState.sections.isEmpty() && !isScanning) {
                            val hasActiveFilter = uiState.searchQuery.isNotBlank() || uiState.directionFilter != DirectionFilter.ALL
                            EmptyListState(
                                hasActiveFilter = hasActiveFilter,
                                onClearFilters = onClearFilters,
                                onRefresh = onRefresh,
                                modifier = Modifier
                                    .fillMaxSize()
                                    .imePadding(),
                            )
                        } else {
                            val motionScheme = MaterialTheme.motionScheme
                            LazyColumn(
                                state = listState,
                                modifier = Modifier
                                    .fillMaxSize()
                                    .imePadding(),
                                contentPadding = PaddingValues(
                                    start = 12.dp,
                                    end = 12.dp,
                                    top = 4.dp,
                                    bottom = 96.dp,
                                ),
                            ) {
                                uiState.sections.forEach { section ->
                                    val sectionTitle = Formatters.formatSectionTitle(context, section.key)
                                    if (sectionTitle.isNotEmpty()) {
                                        item(key = "header_${section.key}") {
                                            Text(
                                                text = sectionTitle,
                                                style = MaterialTheme.typography.titleSmall,
                                                color = MaterialTheme.colorScheme.primary,
                                                modifier = Modifier
                                                    .animateItem(
                                                        fadeInSpec = motionScheme.defaultEffectsSpec(),
                                                        placementSpec = null,
                                                        fadeOutSpec = motionScheme.fastEffectsSpec(),
                                                    )
                                                    .padding(
                                                        start = 12.dp,
                                                        top = 14.dp,
                                                        bottom = 6.dp,
                                                    ),
                                            )
                                        }
                                    }

                                    itemsIndexed(
                                        items = section.items,
                                        key = { _, rec -> rec.audioUri },
                                    ) { index, rec ->
                                        val isExpanded = uiState.selectedRecordingUri == rec.audioUri
                                        val isMultiSelected = rec.audioUri in uiState.multiSelectedUris
                                        val isPlayingThis = uiState.playbackState.currentUri == rec.audioUri &&
                                            uiState.playbackState.isPlaying

                                        val contactPhotoUri = remember(rec.opName, rec.opNumber, uiState.contactPhotos) {
                                            uiState.contactPhotos.resolve(rec.opName, rec.opNumber)
                                        }

                                        RecordingCard(
                                            recording = rec,
                                            simName = uiState.simSlotNames[rec.simSlot],
                                            contactPhotoUri = contactPhotoUri,
                                            shape = expressiveListItemShape(index, section.items.size),
                                            isExpanded = isExpanded,
                                            isCurrentlyPlaying = isPlayingThis,
                                            isMultiSelect = uiState.isMultiSelect,
                                            isMultiSelected = isMultiSelected,
                                            onClick = { onRecordingClick(rec) },
                                            onPlayClick = { onRecordingPlayClick(rec) },
                                            onLongClick = { onRecordingLongPress(rec) },
                                            onEditClick = { editSheetRecording = rec },
                                            onShareClick = { onShare(listOf(rec)) },
                                            onCopyNumberClick = { onCopyNumber(rec) },
                                            onDeleteClick = { deleteConfirmTargets = listOf(rec) },
                                            modifier = Modifier
                                                .animateItem(
                                                    fadeInSpec = motionScheme.defaultEffectsSpec(),
                                                    placementSpec = null,
                                                    fadeOutSpec = motionScheme.fastEffectsSpec(),
                                                )
                                                .padding(vertical = 1.5.dp),
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Delete progress modal overlay
            uiState.deleteProgress?.let { del ->
                Surface(
                    color = MaterialTheme.colorScheme.scrim.copy(alpha = 0.45f),
                    modifier = Modifier.fillMaxSize(),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Surface(
                            shape = RoundedCornerShape(28.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerHigh,
                            tonalElevation = 8.dp,
                        ) {
                            Column(
                                modifier = Modifier.padding(horizontal = 32.dp, vertical = 24.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                LoadingIndicator()
                                Text(
                                    text = stringResource(R.string.deleting_progress, del.done, del.total),
                                    style = MaterialTheme.typography.titleMedium,
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    // Recording actions bottom sheet
    editSheetRecording?.let { rec ->
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { editSheetRecording = null },
            sheetState = sheetState,
            shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Text(
                    text = rec.effectiveDisplayName,
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp),
                )
                if (rec.opNumber.isNotBlank() && rec.opNumber != UNKNOWN_NAME_OR_NUMBER) {
                    Text(
                        text = rec.opNumber,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(start = 12.dp, end = 12.dp, bottom = 8.dp),
                    )
                }

                SheetActionItem(
                    icon = Icons.Rounded.Edit,
                    title = stringResource(R.string.edit_rename_caller),
                    onClick = {
                        editSheetRecording = null
                        renameDialogRecording = rec
                    },
                )
                if (rec.opNumber.isNotBlank() && rec.opNumber != UNKNOWN_NAME_OR_NUMBER) {
                    SheetActionItem(
                        icon = Icons.Rounded.ContentCopy,
                        title = stringResource(R.string.edit_copy_phone),
                        onClick = {
                            editSheetRecording = null
                            onCopyNumber(rec)
                        },
                    )
                    SheetActionItem(
                        icon = Icons.Rounded.PersonSearch,
                        title = stringResource(R.string.edit_search_contact),
                        onClick = {
                            editSheetRecording = null
                            onLookupContact(rec)
                        },
                    )
                    SheetActionItem(
                        icon = Icons.Rounded.PersonAdd,
                        title = stringResource(R.string.edit_add_edit_contact),
                        onClick = {
                            editSheetRecording = null
                            onAddEditContact(rec)
                        },
                    )
                }
                Spacer(modifier = Modifier.height(12.dp))
            }
        }
    }

    // Rename dialog
    renameDialogRecording?.let { rec ->
        var text by remember(rec.audioUri) { mutableStateOf(rec.opName) }
        var applyAll by remember(rec.audioUri) { mutableStateOf(true) }
        val hasRealNumber = rec.opNumber.isNotBlank() && rec.opNumber != UNKNOWN_NAME_OR_NUMBER

        AlertDialog(
            onDismissRequest = { renameDialogRecording = null },
            shape = RoundedCornerShape(28.dp),
            title = { Text(stringResource(R.string.rename_dialog_title)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    OutlinedTextField(
                        value = text,
                        onValueChange = { text = it },
                        label = { Text(stringResource(R.string.rename_dialog_label)) },
                        singleLine = true,
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.fillMaxWidth(),
                    )
                    if (hasRealNumber) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Checkbox(
                                checked = applyAll,
                                onCheckedChange = { applyAll = it },
                            )
                            Text(
                                text = stringResource(R.string.rename_apply_all),
                                style = MaterialTheme.typography.bodyMedium,
                            )
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onRename(rec, text, hasRealNumber && applyAll)
                        renameDialogRecording = null
                    },
                ) {
                    Text(stringResource(R.string.action_save))
                }
            },
            dismissButton = {
                TextButton(onClick = { renameDialogRecording = null }) {
                    Text(stringResource(R.string.action_cancel))
                }
            },
        )
    }

    // Delete confirmation dialog
    deleteConfirmTargets?.let { targets ->
        val title = if (targets.size == 1) {
            stringResource(R.string.delete_confirm_title)
        } else {
            stringResource(R.string.delete_confirm_title_plural, targets.size)
        }
        AlertDialog(
            onDismissRequest = { deleteConfirmTargets = null },
            shape = RoundedCornerShape(28.dp),
            icon = {
                Icon(
                    Icons.Rounded.DeleteOutline,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.error,
                )
            },
            title = { Text(title) },
            text = { Text(stringResource(R.string.delete_confirm_text)) },
            confirmButton = {
                Button(
                    onClick = {
                        val toDelete = targets
                        deleteConfirmTargets = null
                        onDeleteConfirm(toDelete)
                    },
                ) {
                    Text(stringResource(R.string.action_delete))
                }
            },
            dismissButton = {
                TextButton(onClick = { deleteConfirmTargets = null }) {
                    Text(stringResource(R.string.action_cancel))
                }
            },
        )
    }
}

@Composable
private fun SearchAndFiltersBar(
    searchQuery: String,
    externalQuerySeq: Int,
    directionFilter: DirectionFilter,
    onSearchQueryChange: (String) -> Unit,
    onDirectionFilterChange: (DirectionFilter) -> Unit,
) {
    val textFieldState = rememberTextFieldState(initialText = searchQuery)

    LaunchedEffect(textFieldState) {
        snapshotFlow { textFieldState.text.toString() }
            .drop(1)
            .collect { current ->
                onSearchQueryChange(current)
            }
    }

    LaunchedEffect(externalQuerySeq) {
        if (externalQuerySeq > 0 && textFieldState.text.toString() != searchQuery) {
            textFieldState.setTextAndPlaceCursorAtEnd(searchQuery)
        }
    }

    LaunchedEffect(searchQuery) {
        if (searchQuery.isEmpty() && textFieldState.text.isNotEmpty()) {
            textFieldState.clearText()
        }
    }

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp),
            shape = CircleShape,
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .padding(start = 16.dp, end = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    imageVector = Icons.Rounded.Search,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(20.dp),
                )
                Spacer(modifier = Modifier.width(12.dp))
                Box(
                    modifier = Modifier.weight(1f),
                    contentAlignment = Alignment.CenterStart,
                ) {
                    if (textFieldState.text.isEmpty()) {
                        Text(
                            text = stringResource(R.string.search_placeholder),
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    BasicTextField(
                        state = textFieldState,
                        lineLimits = TextFieldLineLimits.SingleLine,
                        textStyle = MaterialTheme.typography.bodyLarge.copy(
                            color = MaterialTheme.colorScheme.onSurface,
                        ),
                        cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
                AnimatedVisibility(
                    visible = textFieldState.text.isNotEmpty(),
                    enter = fadeIn() + scaleIn(initialScale = 0.7f),
                    exit = fadeOut() + scaleOut(targetScale = 0.7f),
                ) {
                    IconButton(
                        onClick = {
                            textFieldState.clearText()
                            onSearchQueryChange("")
                        },
                        modifier = Modifier.size(36.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = stringResource(R.string.cd_close),
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }
            }
        }

        val filters = listOf(
            Triple(DirectionFilter.ALL, R.string.filter_all, Icons.Rounded.Call),
            Triple(DirectionFilter.INCOMING, R.string.filter_incoming, Icons.AutoMirrored.Rounded.CallReceived),
            Triple(DirectionFilter.OUTGOING, R.string.filter_outgoing, Icons.AutoMirrored.Rounded.CallMade),
            Triple(DirectionFilter.CONFERENCE, R.string.filter_conference, Icons.Rounded.Groups),
        )
        LazyRow(
            contentPadding = PaddingValues(horizontal = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            items(filters.size) { index ->
                val (filter, labelRes, icon) = filters[index]
                val selected = directionFilter == filter
                FilterChip(
                    selected = selected,
                    onClick = { onDirectionFilterChange(filter) },
                    label = { Text(stringResource(labelRes)) },
                    leadingIcon = {
                        Icon(
                            imageVector = icon,
                            contentDescription = null,
                            modifier = Modifier.size(17.dp),
                        )
                    },
                    shape = CircleShape,
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = MaterialTheme.colorScheme.secondaryContainer,
                        selectedLabelColor = MaterialTheme.colorScheme.onSecondaryContainer,
                        selectedLeadingIconColor = MaterialTheme.colorScheme.onSecondaryContainer,
                    ),
                )
            }
        }
    }
}

@Composable
private fun MultiSelectFloatingToolbar(
    selectedCount: Int,
    onSelectAll: () -> Unit,
    onShare: () -> Unit,
    onDelete: () -> Unit,
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(horizontal = 16.dp, vertical = 12.dp),
        contentAlignment = Alignment.Center,
    ) {
        Surface(
            shape = CircleShape,
            color = MaterialTheme.colorScheme.primaryContainer,
            tonalElevation = 8.dp,
            shadowElevation = 8.dp,
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = selectedCount.toString(),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.padding(horizontal = 10.dp),
                )
                IconButton(onClick = onSelectAll) {
                    Icon(
                        Icons.Rounded.SelectAll,
                        contentDescription = stringResource(R.string.action_select_all),
                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                    )
                }
                IconButton(onClick = onShare) {
                    Icon(
                        Icons.Rounded.Share,
                        contentDescription = stringResource(R.string.action_share),
                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                    )
                }
                IconButton(onClick = onDelete) {
                    Icon(
                        Icons.Rounded.DeleteOutline,
                        contentDescription = stringResource(R.string.action_delete),
                        tint = MaterialTheme.colorScheme.error,
                    )
                }
            }
        }
    }
}

@Composable
private fun SortDropdownMenu(
    expanded: Boolean,
    currentSort: SortMode,
    onDismiss: () -> Unit,
    onSelect: (SortMode) -> Unit,
) {
    val options = listOf(
        SortMode.DATE_DESC to R.string.sort_date_desc,
        SortMode.DATE_ASC to R.string.sort_date_asc,
        SortMode.DURATION_DESC to R.string.sort_duration_desc,
        SortMode.DURATION_ASC to R.string.sort_duration_asc,
    )
    DropdownMenu(
        expanded = expanded,
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(20.dp),
    ) {
        options.forEach { (mode, labelRes) ->
            DropdownMenuItem(
                text = { Text(stringResource(labelRes)) },
                trailingIcon = if (mode == currentSort) {
                    { Icon(Icons.Rounded.Check, contentDescription = null) }
                } else null,
                onClick = { onSelect(mode) },
            )
        }
    }
}

@Composable
private fun SheetActionItem(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    onClick: () -> Unit,
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(18.dp),
        color = Color.Transparent,
    ) {
        ListItem(
            headlineContent = { Text(title, style = MaterialTheme.typography.bodyLarge) },
            leadingContent = {
                Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
            },
            colors = ListItemDefaults.colors(containerColor = Color.Transparent),
        )
    }
}

@Composable
private fun SelectFolderEmptyState(
    onSelectFolder: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier.padding(24.dp),
        contentAlignment = Alignment.Center,
    ) {
        Surface(
            shape = RoundedCornerShape(32.dp),
            color = MaterialTheme.colorScheme.surfaceContainerLow,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(
                modifier = Modifier.padding(28.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                Surface(
                    shape = RoundedCornerShape(24.dp),
                    color = MaterialTheme.colorScheme.primaryContainer,
                    modifier = Modifier.size(72.dp),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Rounded.FolderOpen,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.size(36.dp),
                        )
                    }
                }
                Text(
                    text = stringResource(R.string.empty_select_folder_title),
                    style = MaterialTheme.typography.headlineSmall,
                    textAlign = TextAlign.Center,
                )
                Text(
                    text = stringResource(R.string.empty_select_folder_desc),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                )
                Spacer(modifier = Modifier.height(4.dp))
                Button(
                    onClick = onSelectFolder,
                    shape = CircleShape,
                    contentPadding = PaddingValues(horizontal = 24.dp, vertical = 14.dp),
                ) {
                    Icon(Icons.Rounded.FolderOpen, contentDescription = null)
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(stringResource(R.string.action_select_folder))
                }
            }
        }
    }
}

@Composable
private fun EmptyListState(
    hasActiveFilter: Boolean,
    onClearFilters: () -> Unit,
    onRefresh: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier.padding(24.dp),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Surface(
                shape = RoundedCornerShape(24.dp),
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                modifier = Modifier.size(64.dp),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = if (hasActiveFilter) Icons.Rounded.SearchOff else Icons.Rounded.GraphicEq,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(32.dp),
                    )
                }
            }
            Text(
                text = stringResource(
                    if (hasActiveFilter) R.string.empty_no_matches_title else R.string.empty_no_recordings_title
                ),
                style = MaterialTheme.typography.titleLarge,
                textAlign = TextAlign.Center,
            )
            Text(
                text = stringResource(
                    if (hasActiveFilter) R.string.empty_no_matches_desc else R.string.empty_no_recordings_desc
                ),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
            FilledTonalButton(
                onClick = if (hasActiveFilter) onClearFilters else onRefresh,
                shape = CircleShape,
            ) {
                if (!hasActiveFilter) {
                    Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                }
                Text(
                    stringResource(
                        if (hasActiveFilter) R.string.action_clear_filters else R.string.action_refresh
                    )
                )
            }
        }
    }
}
