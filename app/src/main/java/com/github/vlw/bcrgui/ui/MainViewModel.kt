package com.github.vlw.bcrgui.ui

import android.app.Application
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.SystemClock
import androidx.compose.runtime.Immutable
import androidx.core.content.FileProvider
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.github.vlw.bcrgui.BcrGuiApp
import com.github.vlw.bcrgui.R
import com.github.vlw.bcrgui.data.contacts.ContactPhotoLookup
import com.github.vlw.bcrgui.data.diagnostics.AppDiagnosticsLog
import com.github.vlw.bcrgui.data.model.AudioOutputMode
import com.github.vlw.bcrgui.data.model.CallDirection
import com.github.vlw.bcrgui.data.model.Recording
import com.github.vlw.bcrgui.data.model.SortMode
import com.github.vlw.bcrgui.data.model.ThemeMode
import com.github.vlw.bcrgui.data.parser.ShareIntentParser
import com.github.vlw.bcrgui.data.repository.ScanProgress
import com.github.vlw.bcrgui.data.settings.AppSettings
import com.github.vlw.bcrgui.player.PlaybackState
import com.github.vlw.bcrgui.ui.util.Formatters
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.time.LocalDate

enum class DirectionFilter {
    ALL,
    INCOMING,
    OUTGOING,
    CONFERENCE,
}

@Immutable
data class RecordingSection(
    val key: String,
    val items: List<Recording>,
)

@Immutable
data class DeleteProgress(
    val done: Int,
    val total: Int,
)

@Immutable
data class ContactLookupResult(
    val recording: Recording,
    val foundDisplayName: String?,
)

@Immutable
data class MainUiState(
    val settings: AppSettings = AppSettings(),
    val readableDirectoryPath: String = "",
    val hasDirectory: Boolean = false,
    val sections: List<RecordingSection> = emptyList(),
    val flatItems: List<Recording> = emptyList(),
    val totalCount: Int = 0,
    val totalSizeBytes: Long = 0L,
    val searchQuery: String = "",
    val searchQueryExternalSeq: Int = 0,
    val directionFilter: DirectionFilter = DirectionFilter.ALL,
    val selectedRecordingUri: String? = null,
    val isMultiSelect: Boolean = false,
    val multiSelectedUris: Set<String> = emptySet(),
    val scanProgress: ScanProgress? = null,
    val deleteProgress: DeleteProgress? = null,
    val playbackState: PlaybackState = PlaybackState(),
    val simSlotNames: Map<Int, String> = emptyMap(),
    val contactPhotos: ContactPhotoLookup = ContactPhotoLookup(),
) {
    val activeRecording: Recording?
        get() = selectedRecordingUri?.let { uri -> flatItems.firstOrNull { it.audioUri == uri } }

    val activeIndex: Int
        get() = selectedRecordingUri?.let { uri -> flatItems.indexOfFirst { it.audioUri == uri } } ?: -1
}

sealed interface UiEvent {
    data class Snackbar(val message: String) : UiEvent
    data class LaunchShareIntent(val intent: Intent) : UiEvent
    data class LaunchCreateEditContact(val intent: Intent, val recording: Recording) : UiEvent
    data class ContactLookupDialog(val result: ContactLookupResult) : UiEvent
    data class RequestContactsPermission(val pendingAction: () -> Unit) : UiEvent
    data object ShowContactsPermissionRationale : UiEvent
}

class MainViewModel(application: Application) : AndroidViewModel(application) {

    private val app = application as BcrGuiApp
    private val settingsRepo = app.settingsRepository
    private val saf = app.safStorageManager
    private val contacts = app.contactsManager
    private val simSlotManager = app.simSlotManager
    private val recordingsRepo = app.recordingsRepository
    private val player = app.playbackController

    private val _searchQuery = MutableStateFlow(SearchQueryState())
    private val _directionFilter = MutableStateFlow(DirectionFilter.ALL)
    private val _selectedUri = MutableStateFlow<String?>(null)
    private val _multiSelectedUris = MutableStateFlow<Set<String>>(emptySet())
    private val _isMultiSelect = MutableStateFlow(false)
    private val _deleteProgress = MutableStateFlow<DeleteProgress?>(null)
    private val _simSlotNames = MutableStateFlow<Map<Int, String>>(emptyMap())
    private val _contactPhotos = MutableStateFlow(ContactPhotoLookup())

    private var lastSimRefreshMs: Long = 0L
    private var lastContactsRefreshMs: Long = 0L
    private var contactPhotosJob: Job? = null

    private val _events = MutableSharedFlow<UiEvent>(extraBufferCapacity = 8)
    val events: SharedFlow<UiEvent> = _events.asSharedFlow()

    private val computedListFlow = combine(
        settingsRepo.settingsFlow,
        recordingsRepo.recordings,
        _searchQuery,
        _directionFilter,
    ) { settings, allRecordings, queryState, dirFilter ->
        val rawQuery = queryState.text
        val query = rawQuery.trim()
        val filtered = allRecordings.asSequence()
            .filter { rec ->
                when (dirFilter) {
                    DirectionFilter.ALL -> true
                    DirectionFilter.INCOMING -> rec.callDirection == CallDirection.INCOMING
                    DirectionFilter.OUTGOING -> rec.callDirection == CallDirection.OUTGOING
                    DirectionFilter.CONFERENCE -> rec.callDirection == CallDirection.CONFERENCE
                }
            }
            .filter { rec ->
                ShareIntentParser.matchesRecordingQuery(
                    query = query,
                    opName = rec.opName,
                    opNumber = rec.opNumber,
                    audioDisplayName = rec.audioDisplayName,
                )
            }
            .toList()

        val sorted = when (settings.sortMode) {
            SortMode.DATE_ASC -> filtered.sortedBy { it.date }
            SortMode.DATE_DESC -> filtered.sortedByDescending { it.date }
            SortMode.DURATION_ASC -> filtered.sortedBy { it.duration }
            SortMode.DURATION_DESC -> filtered.sortedByDescending { it.duration }
        }

        val sections = if (settings.sortMode == SortMode.DATE_DESC || settings.sortMode == SortMode.DATE_ASC) {
            val today = LocalDate.now()
            val grouped = LinkedHashMap<String, MutableList<Recording>>()
            for (rec in sorted) {
                val key = Formatters.dateSectionKey(rec.date, today)
                grouped.getOrPut(key) { ArrayList() }.add(rec)
            }
            grouped.map { (key, list) -> RecordingSection(key = key, items = list) }
        } else if (sorted.isNotEmpty()) {
            listOf(RecordingSection(key = "ALL", items = sorted))
        } else {
            emptyList()
        }

        ComputedListState(
            settings = settings,
            readableDirectoryPath = saf.formatReadableDirectoryName(settings.recordingsDirectoryUri),
            hasDirectory = settings.recordingsDirectoryUri.isNotBlank(),
            sections = sections,
            flatItems = sorted,
            totalCount = allRecordings.size,
            totalSizeBytes = allRecordings.sumOf { it.filesize },
            searchQuery = rawQuery,
            searchQueryExternalSeq = queryState.externalSeq,
            directionFilter = dirFilter,
        )
    }.flowOn(Dispatchers.Default)

    private val selectionInputs = combine(
        _selectedUri,
        _isMultiSelect,
        _multiSelectedUris,
        _simSlotNames,
        _contactPhotos,
    ) { selUri, multi, multiSet, simNames, photos ->
        SelectionState(selUri, multi, multiSet, simNames, photos)
    }

    val uiState: StateFlow<MainUiState> = combine(
        computedListFlow,
        selectionInputs,
        recordingsRepo.scanProgress,
        _deleteProgress,
        player.state,
    ) { listState, sel, scanProgress, deleteProgress, playbackState ->
        MainUiState(
            settings = listState.settings,
            readableDirectoryPath = listState.readableDirectoryPath,
            hasDirectory = listState.hasDirectory,
            sections = listState.sections,
            flatItems = listState.flatItems,
            totalCount = listState.totalCount,
            totalSizeBytes = listState.totalSizeBytes,
            searchQuery = listState.searchQuery,
            searchQueryExternalSeq = listState.searchQueryExternalSeq,
            directionFilter = listState.directionFilter,
            selectedRecordingUri = sel.selectedUri,
            isMultiSelect = sel.isMultiSelect,
            multiSelectedUris = sel.multiSelectedUris,
            scanProgress = scanProgress,
            deleteProgress = deleteProgress,
            playbackState = playbackState,
            simSlotNames = sel.simSlotNames,
            contactPhotos = sel.contactPhotos,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = MainUiState(),
    )

    init {
        player.ensureBound()
        refreshSimNames()
        refreshContactPhotos()
        viewModelScope.launch {
            recordingsRepo.initializeIfReady()
        }
        viewModelScope.launch {
            player.state.collect { pb ->
                if (pb.isReady && pb.durationMs > 0L && pb.currentUri != null) {
                    val rec = recordingsRepo.recordings.value.firstOrNull { it.audioUri == pb.currentUri }
                    if (rec != null && rec.duration <= 0) {
                        recordingsRepo.updateDuration(pb.currentUri, (pb.durationMs / 1000L).toInt())
                    }
                }
            }
        }
    }

    fun refreshSimNames(force: Boolean = false) {
        val now = SystemClock.elapsedRealtime()
        if (!force && lastSimRefreshMs != 0L && now - lastSimRefreshMs < METADATA_REFRESH_COOLDOWN_MS) {
            return
        }
        lastSimRefreshMs = now
        _simSlotNames.value = simSlotManager.getSimSlotNames()
    }

    fun refreshContactPhotos(force: Boolean = false) {
        val now = SystemClock.elapsedRealtime()
        if (!force && (contactPhotosJob?.isActive == true ||
                (lastContactsRefreshMs != 0L && now - lastContactsRefreshMs < METADATA_REFRESH_COOLDOWN_MS))
        ) {
            return
        }
        lastContactsRefreshMs = now
        contactPhotosJob?.cancel()
        contactPhotosJob = viewModelScope.launch {
            _contactPhotos.value = contacts.getContactPhotoLookup()
        }
    }

    fun onAppResumed() {
        refreshSimNames(force = false)
        refreshContactPhotos(force = false)
        viewModelScope.launch {
            recordingsRepo.initializeIfReady()
        }
    }

    fun onDirectorySelected(treeUri: Uri) {
        viewModelScope.launch {
            saf.persistTreePermission(treeUri)
            player.unload()
            clearSelection()
            settingsRepo.setRecordingsDirectoryUri(treeUri.toString())
            recordingsRepo.onDirectoryChanged()
            recordingsRepo.refresh(forceFilenameParse = false)
        }
    }

    fun refresh(forceFilenameParse: Boolean = false) {
        viewModelScope.launch {
            recordingsRepo.refresh(forceFilenameParse = forceFilenameParse)
        }
    }

    fun setSearchQuery(query: String) {
        _searchQuery.update { it.copy(text = query) }
    }

    fun setDirectionFilter(filter: DirectionFilter) {
        _directionFilter.value = filter
    }

    fun clearFilters() {
        _searchQuery.update { SearchQueryState(text = "", externalSeq = it.externalSeq + 1) }
        _directionFilter.value = DirectionFilter.ALL
    }

    fun handleSharedIntent(intent: Intent) {
        viewModelScope.launch {
            val target = withContext(Dispatchers.IO) {
                ShareIntentParser.extractFromIntent(app, intent)
            }
            if (target == null || target.isEmpty) {
                AppDiagnosticsLog.w("Share", "Received ACTION_SEND (${intent.type}) but could not extract phone or name")
                return@launch
            }

            if (recordingsRepo.recordings.value.isEmpty()) {
                recordingsRepo.initializeIfReady()
            }
            val currentRecordings = recordingsRepo.recordings.value

            val chosenQuery = target.phoneNumbers.firstOrNull { candidate ->
                currentRecordings.any { rec ->
                    ShareIntentParser.matchesRecordingQuery(
                        query = candidate,
                        opName = rec.opName,
                        opNumber = rec.opNumber,
                        audioDisplayName = rec.audioDisplayName,
                    )
                }
            } ?: target.phoneNumbers.firstOrNull()
                ?: target.displayName.orEmpty()

            if (chosenQuery.isNotBlank()) {
                clearSelection()
                _directionFilter.value = DirectionFilter.ALL
                _searchQuery.update { SearchQueryState(text = chosenQuery, externalSeq = it.externalSeq + 1) }
                AppDiagnosticsLog.i(
                    "Share",
                    "Applied shared search query from ACTION_SEND (${intent.type}): candidates=${target.phoneNumbers.size}, hasName=${!target.displayName.isNullOrBlank()}"
                )
            }
        }
    }

    fun onRecordingClick(recording: Recording) {
        if (_isMultiSelect.value) {
            toggleMultiSelectItem(recording.audioUri)
            return
        }

        if (_selectedUri.value == recording.audioUri) {
            player.unload()
            _selectedUri.value = null
        } else {
            selectAndLoad(recording, autoPlay = false)
        }
    }

    fun onRecordingPlayButtonClick(recording: Recording) {
        if (_isMultiSelect.value) {
            toggleMultiSelectItem(recording.audioUri)
            return
        }
        val pb = player.state.value
        if (pb.currentUri == recording.audioUri) {
            player.togglePlayPause()
        } else {
            selectAndLoad(recording, autoPlay = true)
        }
    }

    fun onRecordingLongPress(recording: Recording) {
        if (!_isMultiSelect.value) {
            player.pause()
            _selectedUri.value = null
            _isMultiSelect.value = true
            _multiSelectedUris.value = setOf(recording.audioUri)
        } else {
            toggleMultiSelectItem(recording.audioUri)
        }
    }

    private fun toggleMultiSelectItem(uri: String) {
        _multiSelectedUris.update { current ->
            val next = if (uri in current) current - uri else current + uri
            if (next.isEmpty()) {
                _isMultiSelect.value = false
            }
            next
        }
    }

    fun selectAllVisible() {
        val visibleUris = uiState.value.flatItems.map { it.audioUri }.toSet()
        if (visibleUris.isNotEmpty()) {
            _isMultiSelect.value = true
            _multiSelectedUris.value = visibleUris
        }
    }

    fun clearSelection() {
        _isMultiSelect.value = false
        _multiSelectedUris.value = emptySet()
        _selectedUri.value = null
    }

    private fun selectAndLoad(recording: Recording, autoPlay: Boolean) {
        _selectedUri.value = recording.audioUri
        if (!recording.hasAudioTechDetails || recording.duration <= 0) {
            viewModelScope.launch {
                recordingsRepo.ensureAudioTechDetails(recording)
            }
        }
        val settings = uiState.value.settings
        val subtitle = Formatters.formatShortDateAndTime(app, recording.date)
        player.load(
            uriStr = recording.audioUri,
            title = recording.effectiveDisplayName,
            subtitle = subtitle,
            playbackSpeed = settings.playbackSpeed,
            audioOutputMode = settings.audioOutputMode,
            keepAwake = settings.keepAwakeWhenPlaying,
            autoPlay = autoPlay,
        )
    }

    fun togglePlayPause() = player.togglePlayPause()

    fun seekTo(positionMs: Long) = player.seekTo(positionMs)

    fun seekRewind() {
        val stepMs = uiState.value.settings.seekTimeSeconds * 1000L
        player.seekBy(-stepMs)
    }

    fun seekForward() {
        val stepMs = uiState.value.settings.seekTimeSeconds * 1000L
        player.seekBy(stepMs)
    }

    fun skipPrevious() = skipRelative(-1)

    fun skipNext() = skipRelative(+1)

    private fun skipRelative(delta: Int) {
        val state = uiState.value
        val currentIdx = state.activeIndex
        if (currentIdx < 0) return
        val next = state.flatItems.getOrNull(currentIdx + delta) ?: return
        selectAndLoad(next, autoPlay = state.playbackState.isPlaying)
    }

    fun setPlaybackSpeed(speed: Float) {
        val clamped = (kotlin.math.round(speed * 100f) / 100f).coerceIn(0.5f, 2.5f)
        player.setPlaybackSpeed(clamped)
        viewModelScope.launch {
            settingsRepo.setPlaybackSpeed(clamped)
        }
    }

    fun setAudioOutputMode(mode: AudioOutputMode) {
        player.setAudioOutputMode(mode)
        viewModelScope.launch {
            settingsRepo.setAudioOutputMode(mode)
        }
    }

    fun closePlayer() {
        player.unload()
        _selectedUri.value = null
    }

    fun handleBcrViewIntent(intentUri: Uri) {
        val orig = intentUri.getQueryParameter("orig") ?: return
        viewModelScope.launch {
            _searchQuery.update { SearchQueryState(text = "", externalSeq = it.externalSeq + 1) }
            _directionFilter.value = DirectionFilter.ALL
            clearSelection()
            recordingsRepo.initializeIfReady()
            var target = recordingsRepo.recordings.value.firstOrNull { it.audioUri == orig }
            if (target == null) {
                recordingsRepo.refresh(forceFilenameParse = false)
                target = recordingsRepo.recordings.value.firstOrNull { it.audioUri == orig }
            }
            if (target != null) {
                selectAndLoad(target, autoPlay = true)
            } else {
                _events.tryEmit(UiEvent.Snackbar(app.getString(R.string.snack_intent_not_found)))
            }
        }
    }

    fun copyPhoneNumber(recording: Recording) {
        val clipboard = app.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        clipboard.setPrimaryClip(ClipData.newPlainText("Phone number", recording.opNumber))
        _events.tryEmit(UiEvent.Snackbar(app.getString(R.string.snack_copied)))
    }

    fun shareRecordings(recordings: List<Recording>) {
        if (recordings.isEmpty()) return
        player.pause()
        val intent = if (recordings.size == 1) {
            val rec = recordings.first()
            val uri = Uri.parse(rec.audioUri)
            val mime = app.contentResolver.getType(uri) ?: rec.mimeType.ifBlank { "audio/*" }
            val text = buildString {
                append(rec.effectiveDisplayName)
                append('\n')
                append(Formatters.formatDateAndTime(app, rec.date))
                if (rec.duration > 0) {
                    append('\n')
                    append(Formatters.formatDurationSeconds(rec.duration))
                }
            }
            Intent(Intent.ACTION_SEND).apply {
                type = mime
                putExtra(Intent.EXTRA_STREAM, uri)
                putExtra(Intent.EXTRA_TEXT, text)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
        } else {
            val uris = ArrayList(recordings.map { Uri.parse(it.audioUri) })
            Intent(Intent.ACTION_SEND_MULTIPLE).apply {
                type = "audio/*"
                putParcelableArrayListExtra(Intent.EXTRA_STREAM, uris)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
        }
        _events.tryEmit(UiEvent.LaunchShareIntent(Intent.createChooser(intent, app.getString(R.string.action_share))))
    }

    fun deleteRecordings(targets: List<Recording>) {
        if (targets.isEmpty()) return
        viewModelScope.launch {
            val activeUri = _selectedUri.value
            if (activeUri != null && targets.any { it.audioUri == activeUri }) {
                player.unload()
                _selectedUri.value = null
            }
            _deleteProgress.value = DeleteProgress(0, targets.size)
            val deleted = recordingsRepo.deleteRecordings(targets) { done, total ->
                _deleteProgress.value = DeleteProgress(done, total)
            }
            _deleteProgress.value = null
            clearSelection()
            _events.tryEmit(UiEvent.Snackbar(app.getString(R.string.snack_deleted, deleted)))
        }
    }

    fun renameRecording(recording: Recording, newName: String, applyToSameNumber: Boolean) {
        viewModelScope.launch {
            recordingsRepo.renameRecording(recording, newName, applyToSameNumber)
        }
    }

    fun lookupContact(recording: Recording) {
        if (!contacts.hasReadContactsPermission()) {
            _events.tryEmit(UiEvent.RequestContactsPermission { performContactLookup(recording) })
            return
        }
        performContactLookup(recording)
    }

    private fun performContactLookup(recording: Recording) {
        viewModelScope.launch {
            val foundName = contacts.lookupDisplayName(recording.opNumber)
            _events.tryEmit(UiEvent.ContactLookupDialog(ContactLookupResult(recording, foundName)))
        }
    }

    fun addOrEditContact(recording: Recording) {
        player.pause()
        val intent = contacts.buildCreateOrEditContactIntent(
            phoneNumber = recording.opNumber,
            displayName = recording.opName,
        )
        _events.tryEmit(UiEvent.LaunchCreateEditContact(intent, recording))
    }

    fun onContactActivityResult(contactUri: Uri?, recording: Recording) {
        refreshContactPhotos(force = true)
        if (contactUri == null) return
        viewModelScope.launch {
            val name = withContext(Dispatchers.IO) {
                contacts.getContactDisplayNameFromUri(contactUri)
            }
            if (!name.isNullOrBlank()) {
                _events.tryEmit(UiEvent.ContactLookupDialog(ContactLookupResult(recording, name)))
            }
        }
    }

    fun onContactsPermissionDenied() {
        _events.tryEmit(UiEvent.ShowContactsPermissionRationale)
    }

    // Settings updates
    fun setThemeMode(mode: ThemeMode) = viewModelScope.launch { settingsRepo.setThemeMode(mode) }
    fun setDynamicColor(enabled: Boolean) = viewModelScope.launch { settingsRepo.setDynamicColor(enabled) }
    fun setAmoledBlack(enabled: Boolean) = viewModelScope.launch { settingsRepo.setAmoledBlack(enabled) }
    fun setSortMode(mode: SortMode) = viewModelScope.launch { settingsRepo.setSortMode(mode) }
    fun setSeekTimeSeconds(seconds: Int) = viewModelScope.launch { settingsRepo.setSeekTimeSeconds(seconds) }

    fun setKeepAwakeWhenPlaying(enabled: Boolean) = viewModelScope.launch {
        settingsRepo.setKeepAwakeWhenPlaying(enabled)
        player.updatePreferences(uiState.value.settings.audioOutputMode, enabled)
    }

    fun setFilenamePattern(pattern: String, rescanNow: Boolean) = viewModelScope.launch {
        settingsRepo.setFilenamePattern(pattern)
        if (rescanNow) {
            recordingsRepo.refresh(forceFilenameParse = true)
        }
    }

    fun exportSettings() {
        viewModelScope.launch {
            val json = settingsRepo.exportToJson()
            val file = withContext(Dispatchers.IO) {
                File(app.cacheDir, "bcr-gui.settings.json").apply { writeText(json) }
            }
            val uri = FileProvider.getUriForFile(app, "${app.packageName}.fileprovider", file)
            val intent = Intent(Intent.ACTION_SEND).apply {
                type = "application/json"
                putExtra(Intent.EXTRA_STREAM, uri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            _events.tryEmit(UiEvent.LaunchShareIntent(Intent.createChooser(intent, app.getString(R.string.settings_export))))
        }
    }

    fun importSettings(uri: Uri) {
        viewModelScope.launch {
            val raw = withContext(Dispatchers.IO) { saf.readText(uri.toString()) }
            if (raw.isNullOrBlank()) {
                _events.tryEmit(UiEvent.Snackbar(app.getString(R.string.snack_import_error)))
                return@launch
            }
            val result = settingsRepo.importFromJson(raw)
            if (result.isSuccess) {
                _events.tryEmit(UiEvent.Snackbar(app.getString(R.string.snack_imported)))
            } else {
                _events.tryEmit(UiEvent.Snackbar(app.getString(R.string.snack_import_error)))
            }
        }
    }

    private data class SearchQueryState(
        val text: String = "",
        val externalSeq: Int = 0,
    )

    private data class ComputedListState(
        val settings: AppSettings,
        val readableDirectoryPath: String,
        val hasDirectory: Boolean,
        val sections: List<RecordingSection>,
        val flatItems: List<Recording>,
        val totalCount: Int,
        val totalSizeBytes: Long,
        val searchQuery: String,
        val searchQueryExternalSeq: Int,
        val directionFilter: DirectionFilter,
    )

    private data class SelectionState(
        val selectedUri: String?,
        val isMultiSelect: Boolean,
        val multiSelectedUris: Set<String>,
        val simSlotNames: Map<Int, String>,
        val contactPhotos: ContactPhotoLookup,
    )

    companion object {
        private const val METADATA_REFRESH_COOLDOWN_MS = 1_000L
    }
}
