package com.github.vlw.bcrgui.ui.screens

import android.os.Build
import androidx.appcompat.app.AppCompatDelegate
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Sort
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.Contrast
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.FastForward
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.Hearing
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Smartphone
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material.icons.rounded.Update
import androidx.compose.material.icons.rounded.Upload
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.os.LocaleListCompat
import com.github.vlw.bcrgui.BuildConfig
import com.github.vlw.bcrgui.R
import com.github.vlw.bcrgui.data.model.AudioOutputMode
import com.github.vlw.bcrgui.data.model.SortMode
import com.github.vlw.bcrgui.data.model.ThemeMode
import com.github.vlw.bcrgui.data.parser.FilenamePatternParser
import com.github.vlw.bcrgui.data.update.UpdateState
import com.github.vlw.bcrgui.ui.MainUiState
import com.github.vlw.bcrgui.ui.components.expressiveListItemShape
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    uiState: MainUiState,
    snackbarHost: @Composable () -> Unit = {},
    onBack: () -> Unit,
    onSelectFolder: () -> Unit,
    onForceRescan: () -> Unit,
    onThemeModeChange: (ThemeMode) -> Unit,
    onDynamicColorChange: (Boolean) -> Unit,
    onAmoledBlackChange: (Boolean) -> Unit,
    onSortModeChange: (SortMode) -> Unit,
    onSeekTimeChange: (Int) -> Unit,
    onAudioOutputModeChange: (AudioOutputMode) -> Unit,
    onKeepAwakeChange: (Boolean) -> Unit,
    onFilenamePatternSave: (pattern: String, rescan: Boolean) -> Unit,
    onExportSettings: () -> Unit,
    onImportSettings: () -> Unit,
    updateState: UpdateState = UpdateState.Idle,
    onAutoCheckUpdatesChange: (Boolean) -> Unit = {},
    onAutoDownloadUpdatesChange: (Boolean) -> Unit = {},
    onCheckUpdatesClick: () -> Unit = {},
) {
    val scrollBehavior = TopAppBarDefaults.pinnedScrollBehavior()
    val settings = uiState.settings

    var showThemeDialog by remember { mutableStateOf(false) }
    var showLanguageDialog by remember { mutableStateOf(false) }
    var showSortDialog by remember { mutableStateOf(false) }
    var showSeekDialog by remember { mutableStateOf(false) }
    var showOutputModeDialog by remember { mutableStateOf(false) }
    var showPatternDialog by remember { mutableStateOf(false) }

    val currentLocaleTag = remember {
        AppCompatDelegate.getApplicationLocales().toLanguageTags()
    }
    var selectedLangTag by remember { mutableStateOf(currentLocaleTag) }

    Scaffold(
        modifier = Modifier
            .fillMaxSize()
            .nestedScroll(scrollBehavior.nestedScrollConnection),
        containerColor = MaterialTheme.colorScheme.background,
        snackbarHost = snackbarHost,
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.nav_settings), fontWeight = FontWeight.Bold) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = stringResource(R.string.cd_back),
                        )
                    }
                },
                scrollBehavior = scrollBehavior,
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background,
                    scrolledContainerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                ),
            )
        },
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(3.dp),
        ) {
            // Storage & Parsing
            item { SectionLabel(stringResource(R.string.settings_section_storage)) }
            item {
                SettingsRow(
                    icon = Icons.Rounded.FolderOpen,
                    title = stringResource(R.string.settings_recordings_dir),
                    subtitle = uiState.readableDirectoryPath.ifBlank {
                        stringResource(R.string.settings_recordings_dir_empty)
                    },
                    shape = expressiveListItemShape(0, 3),
                    onClick = onSelectFolder,
                )
            }
            item {
                val matchedTemplate = FilenamePatternParser.templates
                    .firstOrNull { it.pattern == settings.filenamePattern }?.name
                SettingsRow(
                    icon = Icons.Rounded.Code,
                    title = stringResource(R.string.settings_filename_pattern),
                    subtitle = matchedTemplate ?: settings.filenamePattern,
                    shape = expressiveListItemShape(1, 3),
                    onClick = { showPatternDialog = true },
                )
            }
            item {
                SettingsRow(
                    icon = Icons.Rounded.Refresh,
                    title = stringResource(R.string.settings_rescan),
                    subtitle = stringResource(R.string.settings_rescan_desc),
                    shape = expressiveListItemShape(2, 3),
                    onClick = {
                        onForceRescan()
                        onBack()
                    },
                )
            }

            // Appearance
            item { SectionLabel(stringResource(R.string.settings_section_appearance)) }
            val appearanceCount = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) 5 else 4
            var appIdx = 0
            item {
                SettingsRow(
                    icon = Icons.Rounded.DarkMode,
                    title = stringResource(R.string.settings_theme),
                    subtitle = when (settings.themeMode) {
                        ThemeMode.SYSTEM -> stringResource(R.string.settings_theme_system)
                        ThemeMode.LIGHT -> stringResource(R.string.settings_theme_light)
                        ThemeMode.DARK -> stringResource(R.string.settings_theme_dark)
                    },
                    shape = expressiveListItemShape(appIdx++, appearanceCount),
                    onClick = { showThemeDialog = true },
                )
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                item {
                    SettingsSwitchRow(
                        icon = Icons.Rounded.Palette,
                        title = stringResource(R.string.settings_dynamic_color),
                        subtitle = stringResource(R.string.settings_dynamic_color_desc),
                        checked = settings.dynamicColor,
                        shape = expressiveListItemShape(appIdx++, appearanceCount),
                        onCheckedChange = onDynamicColorChange,
                    )
                }
            }
            item {
                SettingsSwitchRow(
                    icon = Icons.Rounded.Contrast,
                    title = stringResource(R.string.settings_amoled_black),
                    subtitle = stringResource(R.string.settings_amoled_black_desc),
                    checked = settings.amoledBlack,
                    shape = expressiveListItemShape(appIdx++, appearanceCount),
                    onCheckedChange = onAmoledBlackChange,
                )
            }
            item {
                SettingsRow(
                    icon = Icons.Rounded.Language,
                    title = stringResource(R.string.settings_language),
                    subtitle = when {
                        selectedLangTag.startsWith("ru") -> "Русский"
                        selectedLangTag.startsWith("en") -> "English"
                        else -> stringResource(R.string.settings_language_system)
                    },
                    shape = expressiveListItemShape(appIdx++, appearanceCount),
                    onClick = { showLanguageDialog = true },
                )
            }
            item {
                SettingsRow(
                    icon = Icons.AutoMirrored.Rounded.Sort,
                    title = stringResource(R.string.settings_sort_mode),
                    subtitle = sortModeLabel(settings.sortMode),
                    shape = expressiveListItemShape(appIdx, appearanceCount),
                    onClick = { showSortDialog = true },
                )
            }

            // Player
            item { SectionLabel(stringResource(R.string.settings_section_player)) }
            item {
                SettingsRow(
                    icon = Icons.Rounded.FastForward,
                    title = stringResource(R.string.settings_seek_time),
                    subtitle = "${settings.seekTimeSeconds}s",
                    shape = expressiveListItemShape(0, 3),
                    onClick = { showSeekDialog = true },
                )
            }
            item {
                SettingsRow(
                    icon = Icons.Rounded.Hearing,
                    title = stringResource(R.string.settings_earpiece),
                    subtitle = when (settings.audioOutputMode) {
                        AudioOutputMode.AUTO -> stringResource(R.string.output_auto_desc)
                        AudioOutputMode.SPEAKER -> stringResource(R.string.output_speaker_desc)
                        AudioOutputMode.EARPIECE -> stringResource(R.string.output_earpiece_desc)
                    },
                    shape = expressiveListItemShape(1, 3),
                    onClick = { showOutputModeDialog = true },
                )
            }
            item {
                SettingsSwitchRow(
                    icon = Icons.Rounded.Smartphone,
                    title = stringResource(R.string.settings_keep_awake),
                    subtitle = stringResource(R.string.settings_keep_awake_desc),
                    checked = settings.keepAwakeWhenPlaying,
                    shape = expressiveListItemShape(2, 3),
                    onCheckedChange = onKeepAwakeChange,
                )
            }

            // Backup
            item { SectionLabel(stringResource(R.string.settings_section_backup)) }
            item {
                SettingsRow(
                    icon = Icons.Rounded.Upload,
                    title = stringResource(R.string.settings_export),
                    subtitle = stringResource(R.string.settings_export_desc),
                    shape = expressiveListItemShape(0, 2),
                    onClick = onExportSettings,
                )
            }
            item {
                SettingsRow(
                    icon = Icons.Rounded.Download,
                    title = stringResource(R.string.settings_import),
                    subtitle = stringResource(R.string.settings_import_desc),
                    shape = expressiveListItemShape(1, 2),
                    onClick = onImportSettings,
                )
            }

            // Updates
            item { SectionLabel(stringResource(R.string.settings_section_updates)) }
            item {
                SettingsSwitchRow(
                    icon = Icons.Rounded.Update,
                    title = stringResource(R.string.settings_auto_check_updates),
                    subtitle = stringResource(R.string.settings_auto_check_updates_desc),
                    checked = settings.autoCheckUpdates,
                    shape = expressiveListItemShape(0, 3),
                    onCheckedChange = onAutoCheckUpdatesChange,
                )
            }
            item {
                SettingsSwitchRow(
                    icon = Icons.Rounded.Download,
                    title = stringResource(R.string.settings_auto_download_updates),
                    subtitle = stringResource(R.string.settings_auto_download_updates_desc),
                    checked = settings.autoDownloadUpdates,
                    shape = expressiveListItemShape(1, 3),
                    onCheckedChange = onAutoDownloadUpdatesChange,
                )
            }
            item {
                val updateSubtitle = when (updateState) {
                    is UpdateState.Checking -> stringResource(R.string.update_status_checking)
                    is UpdateState.UpToDate -> stringResource(R.string.update_status_up_to_date, BuildConfig.VERSION_NAME)
                    is UpdateState.Available -> stringResource(R.string.update_available_title, updateState.release.tagName)
                    is UpdateState.Downloading -> {
                        val pct = (updateState.progress * 100f).roundToInt()
                        stringResource(R.string.update_downloading_title, updateState.release.tagName, pct)
                    }
                    is UpdateState.ReadyToInstall -> stringResource(R.string.update_ready_title, updateState.release.tagName)
                    is UpdateState.Error -> stringResource(R.string.update_error_message, updateState.message)
                    UpdateState.Idle -> stringResource(R.string.settings_check_updates_desc, BuildConfig.VERSION_NAME)
                }
                SettingsRow(
                    icon = Icons.Rounded.SystemUpdate,
                    title = stringResource(R.string.settings_check_updates),
                    subtitle = updateSubtitle,
                    shape = expressiveListItemShape(2, 3),
                    onClick = onCheckUpdatesClick,
                )
            }

            item { Spacer(modifier = Modifier.height(32.dp)) }
        }
    }

    if (showThemeDialog) {
        RadioOptionDialog(
            title = stringResource(R.string.settings_theme),
            options = listOf(
                ThemeMode.SYSTEM to stringResource(R.string.settings_theme_system),
                ThemeMode.LIGHT to stringResource(R.string.settings_theme_light),
                ThemeMode.DARK to stringResource(R.string.settings_theme_dark),
            ),
            selected = settings.themeMode,
            onSelect = {
                onThemeModeChange(it)
                showThemeDialog = false
            },
            onDismiss = { showThemeDialog = false },
        )
    }

    if (showLanguageDialog) {
        val langOptions = listOf(
            "" to stringResource(R.string.settings_language_system),
            "ru" to "Русский",
            "en" to "English",
        )
        RadioOptionDialog(
            title = stringResource(R.string.settings_language),
            options = langOptions,
            selected = when {
                selectedLangTag.startsWith("ru") -> "ru"
                selectedLangTag.startsWith("en") -> "en"
                else -> ""
            },
            onSelect = { tag ->
                selectedLangTag = tag
                val locales = if (tag.isEmpty()) {
                    LocaleListCompat.getEmptyLocaleList()
                } else {
                    LocaleListCompat.forLanguageTags(tag)
                }
                AppCompatDelegate.setApplicationLocales(locales)
                showLanguageDialog = false
            },
            onDismiss = { showLanguageDialog = false },
        )
    }

    if (showSortDialog) {
        RadioOptionDialog(
            title = stringResource(R.string.settings_sort_mode),
            options = listOf(
                SortMode.DATE_DESC to stringResource(R.string.sort_date_desc),
                SortMode.DATE_ASC to stringResource(R.string.sort_date_asc),
                SortMode.DURATION_DESC to stringResource(R.string.sort_duration_desc),
                SortMode.DURATION_ASC to stringResource(R.string.sort_duration_asc),
            ),
            selected = settings.sortMode,
            onSelect = {
                onSortModeChange(it)
                showSortDialog = false
            },
            onDismiss = { showSortDialog = false },
        )
    }

    if (showSeekDialog) {
        val seekOptions = listOf(5, 10, 15, 30, 60, 90, 120).map { it to "${it}s" }
        RadioOptionDialog(
            title = stringResource(R.string.settings_seek_time),
            options = seekOptions,
            selected = settings.seekTimeSeconds,
            onSelect = {
                onSeekTimeChange(it)
                showSeekDialog = false
            },
            onDismiss = { showSeekDialog = false },
        )
    }

    if (showOutputModeDialog) {
        RadioOptionDialog(
            title = stringResource(R.string.settings_earpiece),
            options = listOf(
                AudioOutputMode.AUTO to stringResource(R.string.output_auto_desc),
                AudioOutputMode.SPEAKER to stringResource(R.string.output_speaker_desc),
                AudioOutputMode.EARPIECE to stringResource(R.string.output_earpiece_desc),
            ),
            selected = settings.audioOutputMode,
            onSelect = {
                onAudioOutputModeChange(it)
                showOutputModeDialog = false
            },
            onDismiss = { showOutputModeDialog = false },
        )
    }

    if (showPatternDialog) {
        FilenamePatternEditorDialog(
            initialPattern = settings.filenamePattern,
            onDismiss = { showPatternDialog = false },
            onSave = { pattern, rescan ->
                showPatternDialog = false
                onFilenamePatternSave(pattern, rescan)
            },
        )
    }
}

@Composable
private fun sortModeLabel(mode: SortMode): String = when (mode) {
    SortMode.DATE_DESC -> stringResource(R.string.sort_date_desc)
    SortMode.DATE_ASC -> stringResource(R.string.sort_date_asc)
    SortMode.DURATION_DESC -> stringResource(R.string.sort_duration_desc)
    SortMode.DURATION_ASC -> stringResource(R.string.sort_duration_asc)
}

@Composable
private fun SectionLabel(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.titleSmall,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(start = 12.dp, top = 16.dp, bottom = 6.dp),
    )
}

@Composable
private fun SettingsRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    shape: Shape,
    onClick: () -> Unit,
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .clickable(onClick = onClick),
        shape = shape,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
    ) {
        ListItem(
            leadingContent = {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(22.dp),
                )
            },
            headlineContent = {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                )
            },
            supportingContent = {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            },
            colors = ListItemDefaults.colors(containerColor = Color.Transparent),
        )
    }
}

@Composable
private fun SettingsSwitchRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    checked: Boolean,
    shape: Shape,
    onCheckedChange: (Boolean) -> Unit,
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .clickable { onCheckedChange(!checked) },
        shape = shape,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
    ) {
        ListItem(
            leadingContent = {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(22.dp),
                )
            },
            headlineContent = {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                )
            },
            supportingContent = {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            },
            trailingContent = {
                Switch(
                    checked = checked,
                    onCheckedChange = onCheckedChange,
                )
            },
            colors = ListItemDefaults.colors(containerColor = Color.Transparent),
        )
    }
}

@Composable
private fun <T> RadioOptionDialog(
    title: String,
    options: List<Pair<T, String>>,
    selected: T,
    onSelect: (T) -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(28.dp),
        title = { Text(title) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                options.forEach { (value, label) ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .clickable { onSelect(value) }
                            .padding(horizontal = 4.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        RadioButton(
                            selected = value == selected,
                            onClick = { onSelect(value) },
                        )
                        Text(
                            text = label,
                            style = MaterialTheme.typography.bodyLarge,
                            modifier = Modifier.padding(start = 8.dp),
                        )
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.action_cancel))
            }
        },
    )
}

@Composable
private fun FilenamePatternEditorDialog(
    initialPattern: String,
    onDismiss: () -> Unit,
    onSave: (pattern: String, rescan: Boolean) -> Unit,
) {
    var pattern by remember { mutableStateOf(initialPattern) }
    var testFilename by remember {
        mutableStateOf(
            FilenamePatternParser.templates.firstOrNull { it.pattern == initialPattern }?.sampleFilename
                ?: FilenamePatternParser.templates.first().sampleFilename
        )
    }
    var rescanAfterSave by remember { mutableStateOf(true) }

    val validationError = remember(pattern) { FilenamePatternParser.validate(pattern) }
    val previewResult = remember(pattern, testFilename, validationError) {
        if (validationError != null) null
        else runCatching {
            val compiled = FilenamePatternParser.compile(pattern)
            FilenamePatternParser.extractMetadata(testFilename, compiled)
        }.getOrNull()
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(28.dp),
        title = { Text(stringResource(R.string.pattern_editor_title)) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text(
                    text = stringResource(R.string.pattern_presets),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary,
                )
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(FilenamePatternParser.templates.size) { index ->
                        val tpl = FilenamePatternParser.templates[index]
                        FilterChip(
                            selected = pattern == tpl.pattern,
                            onClick = {
                                pattern = tpl.pattern
                                testFilename = tpl.sampleFilename
                            },
                            label = { Text(tpl.name) },
                            shape = CircleShape,
                        )
                    }
                }

                OutlinedTextField(
                    value = pattern,
                    onValueChange = { pattern = it },
                    label = { Text(stringResource(R.string.pattern_regex_label)) },
                    isError = validationError != null,
                    supportingText = validationError?.let { err ->
                        { Text(stringResource(R.string.pattern_invalid, err)) }
                    },
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth(),
                )

                OutlinedTextField(
                    value = testFilename,
                    onValueChange = { testFilename = it },
                    label = { Text(stringResource(R.string.pattern_test_label)) },
                    singleLine = true,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth(),
                )

                if (previewResult != null) {
                    val call = previewResult.calls.firstOrNull()
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerHighest,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Text(
                                text = stringResource(R.string.pattern_test_result),
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.primary,
                            )
                            Text(
                                text = "Name: ${call?.contactName ?: "—"}",
                                style = MaterialTheme.typography.bodyMedium,
                            )
                            Text(
                                text = "Number: ${call?.phoneNumber ?: "—"}",
                                style = MaterialTheme.typography.bodyMedium,
                            )
                            Text(
                                text = "Direction: ${previewResult.direction ?: "—"} • SIM: ${previewResult.simSlot ?: "—"}",
                                style = MaterialTheme.typography.bodyMedium,
                            )
                        }
                    }
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(
                        checked = rescanAfterSave,
                        onCheckedChange = { rescanAfterSave = it },
                    )
                    Text(
                        text = stringResource(R.string.pattern_rescan_prompt),
                        style = MaterialTheme.typography.bodyMedium,
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onSave(pattern, rescanAfterSave) },
                enabled = validationError == null,
            ) {
                Text(stringResource(R.string.action_save))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.action_cancel))
            }
        },
    )
}
