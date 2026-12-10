package com.github.vlw.bcrgui.data.repository

import android.content.Context
import android.media.MediaMetadataRetriever
import android.net.Uri
import com.github.vlw.bcrgui.data.contacts.ContactsManager
import com.github.vlw.bcrgui.data.model.BcrRecordingMetadata
import com.github.vlw.bcrgui.data.model.DB_FILENAME
import com.github.vlw.bcrgui.data.model.DB_SCHEMA_VERSION
import com.github.vlw.bcrgui.data.model.DbContent
import com.github.vlw.bcrgui.data.model.Recording
import com.github.vlw.bcrgui.data.model.UNKNOWN_NAME_OR_NUMBER
import com.github.vlw.bcrgui.data.parser.FilenamePatternParser
import com.github.vlw.bcrgui.data.saf.SafFileEntry
import com.github.vlw.bcrgui.data.saf.SafStorageManager
import com.github.vlw.bcrgui.data.settings.SettingsRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.util.concurrent.atomic.AtomicInteger
import java.util.regex.Pattern
import kotlin.math.roundToInt

data class ScanProgress(
    val processed: Int = 0,
    val total: Int = 0,
) {
    val fraction: Float
        get() = if (total > 0) (processed.toFloat() / total.toFloat()).coerceIn(0f, 1f) else 0f
}

class RecordingsRepository(
    private val context: Context,
    private val saf: SafStorageManager,
    private val contacts: ContactsManager,
    private val settingsRepo: SettingsRepository,
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val refreshMutex = Mutex()
    private val saveMutex = Mutex()
    private var durationJob: Job? = null

    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    private val _recordings = MutableStateFlow<List<Recording>>(emptyList())
    val recordings: StateFlow<List<Recording>> = _recordings.asStateFlow()

    private val _scanProgress = MutableStateFlow<ScanProgress?>(null)
    val scanProgress: StateFlow<ScanProgress?> = _scanProgress.asStateFlow()

    private var lastUpdateMs: Long = 0L
    private var hasLoadedCache = false

    suspend fun initializeIfReady(): Boolean = withContext(Dispatchers.IO) {
        val settings = settingsRepo.current()
        if (settings.recordingsDirectoryUri.isBlank()) {
            _recordings.value = emptyList()
            hasLoadedCache = false
            return@withContext false
        }

        if (!saf.hasValidTreeAccess(settings.recordingsDirectoryUri)) {
            return@withContext false
        }

        if (!hasLoadedCache) {
            val loaded = loadFromDb(settings.recordingsDirectoryUri, settings.dbFileUri)
            hasLoadedCache = true
            if (!loaded || shouldRefresh(settings.recordingsDirectoryUri)) {
                refresh(forceFilenameParse = false)
            }
        } else if (shouldRefresh(settings.recordingsDirectoryUri)) {
            refresh(forceFilenameParse = false)
        }
        true
    }

    suspend fun shouldRefresh(directoryUri: String): Boolean {
        if (directoryUri.isBlank()) return false
        val lastModified = saf.getDirectoryLastModified(directoryUri)
        return lastModified > lastUpdateMs
    }

    suspend fun refresh(forceFilenameParse: Boolean = false): Result<Unit> = withContext(Dispatchers.IO) {
        if (refreshMutex.isLocked) return@withContext Result.success(Unit)
        refreshMutex.withLock {
            runCatching {
                val settings = settingsRepo.current()
                val dirUri = settings.recordingsDirectoryUri
                if (dirUri.isBlank() || !saf.hasValidTreeAccess(dirUri)) {
                    return@runCatching
                }

                _scanProgress.value = ScanProgress(0, 0)
                durationJob?.cancel()

                val contactsDeferred = async { contacts.getContactsByE164() }
                val filesDeferred = async { saf.listFiles(dirUri) }

                val allEntries = filesDeferred.await().filter { !it.isDirectory }
                val contactsMap = contactsDeferred.await()

                val audioFiles = allEntries.filter { isSupportedAudio(it) }
                val metadataByName = allEntries
                    .filter { it.displayName.endsWith(".json", ignoreCase = true) && it.displayName != DB_FILENAME }
                    .associateBy { it.displayName }

                val existingByName = _recordings.value.associateBy { it.audioDisplayName }
                val compiledPattern = runCatching {
                    FilenamePatternParser.compile(settings.filenamePattern)
                }.getOrElse {
                    FilenamePatternParser.compile(FilenamePatternParser.defaultPattern)
                }

                val total = audioFiles.size
                val processedCounter = AtomicInteger(0)
                _scanProgress.value = ScanProgress(0, total)

                val semaphore = Semaphore(16)
                val updatedList = coroutineScope {
                    audioFiles.map { file ->
                        async(Dispatchers.IO) {
                            semaphore.withPermit {
                                val metaName = FilenamePatternParser.replaceExtension(file.displayName, ".json")
                                val metaEntry = metadataByName[metaName]
                                val existing = existingByName[file.displayName]

                                var record = if (existing != null) {
                                    var updated = existing.copy(
                                        audioUri = file.uri,
                                        metadataUri = metaEntry?.uri,
                                        filesize = file.size,
                                        mimeType = file.mimeType.ifBlank { existing.mimeType },
                                    )
                                    if (updated.metadataUri == null && forceFilenameParse) {
                                        val parsed = FilenamePatternParser.extractMetadata(file.displayName, compiledPattern)
                                        updated = applyMetadata(updated, parsed)
                                    }
                                    updated
                                } else {
                                    buildRecording(file, metaEntry, compiledPattern)
                                }

                                // Enrich contact display name if unknown or raw phone number
                                if (contactsMap.isNotEmpty() && needsContactLookup(record)) {
                                    val e164 = contacts.formatToE164(record.opNumber)
                                    val match = contactsMap[e164]?.displayName
                                    if (!match.isNullOrBlank()) {
                                        record = record.copy(opName = match)
                                    }
                                }

                                val done = processedCounter.incrementAndGet()
                                if (done % 10 == 0 || done == total) {
                                    _scanProgress.value = ScanProgress(done, total)
                                }
                                record
                            }
                        }
                    }.awaitAll()
                }

                lastUpdateMs = System.currentTimeMillis()
                _recordings.value = updatedList
                saveDbInternal(dirUri, updatedList)

                // Kick off asynchronous duration filling for files missing duration
                startBackgroundDurationExtraction(dirUri)
            }.also {
                _scanProgress.value = null
            }
        }
    }

    suspend fun deleteRecordings(
        targets: List<Recording>,
        onProgress: (deleted: Int, total: Int) -> Unit = { _, _ -> },
    ): Int = withContext(Dispatchers.IO) {
        val dirUri = settingsRepo.current().recordingsDirectoryUri
        val deletedUris = HashSet<String>(targets.size)
        var done = 0
        for (item in targets) {
            val audioDeleted = saf.deleteFile(item.audioUri)
            if (audioDeleted) {
                if (!item.metadataUri.isNullOrBlank()) {
                    saf.deleteFile(item.metadataUri)
                }
                deletedUris.add(item.audioUri)
            }
            done++
            onProgress(done, targets.size)
        }

        if (deletedUris.isNotEmpty()) {
            val remaining = _recordings.value.filterNot { it.audioUri in deletedUris }
            _recordings.value = remaining
            if (dirUri.isNotBlank()) {
                saveDbInternal(dirUri, remaining)
            }
        }
        deletedUris.size
    }

    suspend fun renameRecording(
        recording: Recording,
        newName: String,
        applyToSameNumber: Boolean,
    ) = withContext(Dispatchers.IO) {
        val effectiveName = newName.trim().ifBlank { recording.opNumber.ifBlank { recording.audioDisplayName } }
        val updated = _recordings.value.map { item ->
            val matches = if (applyToSameNumber && recording.opNumber.isNotBlank() && recording.opNumber != UNKNOWN_NAME_OR_NUMBER) {
                item.opNumber == recording.opNumber
            } else {
                item.audioUri == recording.audioUri
            }
            if (matches) item.copy(opName = effectiveName) else item
        }
        _recordings.value = updated
        val dirUri = settingsRepo.current().recordingsDirectoryUri
        if (dirUri.isNotBlank()) {
            saveDbInternal(dirUri, updated)
        }
    }

    suspend fun updateDuration(audioUri: String, durationSeconds: Int) = withContext(Dispatchers.IO) {
        if (durationSeconds <= 0) return@withContext
        val current = _recordings.value
        val idx = current.indexOfFirst { it.audioUri == audioUri }
        if (idx < 0 || current[idx].duration == durationSeconds) return@withContext
        val mutable = current.toMutableList()
        mutable[idx] = mutable[idx].copy(duration = durationSeconds)
        _recordings.value = mutable
        val dirUri = settingsRepo.current().recordingsDirectoryUri
        if (dirUri.isNotBlank()) {
            saveDbInternal(dirUri, mutable)
        }
    }

    fun onDirectoryChanged() {
        hasLoadedCache = false
        lastUpdateMs = 0L
        durationJob?.cancel()
        _recordings.value = emptyList()
    }

    private suspend fun loadFromDb(directoryUri: String, cachedDbUri: String): Boolean {
        var dbUri = cachedDbUri
        if (dbUri.isBlank()) {
            dbUri = saf.findFileUri(directoryUri, DB_FILENAME) ?: return false
            settingsRepo.setDbFileUri(dbUri)
        }

        val raw = saf.readText(dbUri) ?: run {
            val refound = saf.findFileUri(directoryUri, DB_FILENAME) ?: return false
            settingsRepo.setDbFileUri(refound)
            saf.readText(refound) ?: return false
        }

        return runCatching {
            val content = json.decodeFromString<DbContent>(raw)
            val migrated = if (content.schemaVersion < DB_SCHEMA_VERSION) {
                content.data.map { rec ->
                    if (rec.audioDisplayName.isBlank() && !rec.audioFile.isNullOrBlank()) {
                        rec.copy(audioDisplayName = rec.audioFile, audioFile = null)
                    } else rec
                }
            } else {
                content.data
            }
            lastUpdateMs = content.lastUpdate
            _recordings.value = migrated
            if (content.schemaVersion < DB_SCHEMA_VERSION) {
                saveDbInternal(directoryUri, migrated)
            }
            true
        }.getOrDefault(false)
    }

    private suspend fun saveDbInternal(directoryUri: String, list: List<Recording>) {
        saveMutex.withLock {
            runCatching {
                val payload = json.encodeToString(
                    DbContent(
                        schemaVersion = DB_SCHEMA_VERSION,
                        data = list,
                        lastUpdate = lastUpdateMs,
                    )
                )
                val existingUri = settingsRepo.current().dbFileUri
                val savedUri = saf.writeOrCreateTextFile(
                    directoryUriStr = directoryUri,
                    existingFileUriStr = existingUri,
                    filename = DB_FILENAME,
                    content = payload,
                )
                if (!savedUri.isNullOrBlank() && savedUri != existingUri) {
                    settingsRepo.setDbFileUri(savedUri)
                }
            }
        }
    }

    private suspend fun buildRecording(
        file: SafFileEntry,
        metaFile: SafFileEntry?,
        compiledPattern: Pattern,
    ): Recording {
        val base = Recording(
            audioUri = file.uri,
            audioDisplayName = file.displayName,
            metadataUri = metaFile?.uri,
            opName = file.displayName,
            opNumber = file.displayName,
            date = file.lastModified,
            filesize = file.size,
            mimeType = file.mimeType,
        )

        val parsedMeta: BcrRecordingMetadata? = if (metaFile != null) {
            saf.readText(metaFile.uri)?.let { rawJson ->
                runCatching { json.decodeFromString<BcrRecordingMetadata>(rawJson) }.getOrNull()
            }
        } else {
            null
        }

        val effectiveMeta = parsedMeta
            ?: FilenamePatternParser.extractMetadata(file.displayName, compiledPattern)

        return applyMetadata(base, effectiveMeta)
    }

    private fun applyMetadata(base: Recording, meta: BcrRecordingMetadata): Recording {
        val firstCall = meta.calls.firstOrNull()
        val opNumber = firstCall?.let { call ->
            call.phoneNumberFormatted?.takeIf { it.isNotBlank() }
                ?: call.phoneNumber?.takeIf { it.isNotBlank() }
                ?: UNKNOWN_NAME_OR_NUMBER
        } ?: base.opNumber

        val opName = firstCall?.let { call ->
            call.contactName?.takeIf { it.isNotBlank() }
                ?: meta.callLogName?.takeIf { it.isNotBlank() }
                ?: call.callerName?.takeIf { it.isNotBlank() }
                ?: opNumber
        } ?: base.opName

        val durationSec = meta.output?.recording?.durationSecsTotal?.roundToInt()
            ?: meta.output?.recording?.durationSecsEncoded?.roundToInt()
            ?: base.duration

        return base.copy(
            direction = meta.direction ?: "",
            simSlot = meta.simSlot ?: 0,
            duration = durationSec,
            date = meta.timestampUnixMs?.takeIf { it > 0L } ?: base.date,
            opNumber = opNumber,
            opName = opName,
        )
    }

    private fun needsContactLookup(record: Recording): Boolean {
        if (record.opNumber.isBlank() || record.opNumber == UNKNOWN_NAME_OR_NUMBER) return false
        return record.opName.isBlank() ||
            record.opName == UNKNOWN_NAME_OR_NUMBER ||
            ContactsManager.isPhoneNumber(record.opName)
    }

    private fun startBackgroundDurationExtraction(directoryUri: String) {
        durationJob?.cancel()
        durationJob = scope.launch {
            val missing = _recordings.value.filter { it.duration <= 0 }
            if (missing.isEmpty()) return@launch

            val updatedDurations = HashMap<String, Int>()
            var batchCount = 0
            for (item in missing) {
                val secs = extractAudioDurationSeconds(item.audioUri)
                if (secs > 0) {
                    updatedDurations[item.audioUri] = secs
                    batchCount++
                }
                if (batchCount >= 15) {
                    applyDurationBatch(updatedDurations, directoryUri, persist = false)
                    updatedDurations.clear()
                    batchCount = 0
                }
            }
            if (updatedDurations.isNotEmpty()) {
                applyDurationBatch(updatedDurations, directoryUri, persist = true)
            } else {
                saveDbInternal(directoryUri, _recordings.value)
            }
        }
    }

    private suspend fun applyDurationBatch(
        durationsByUri: Map<String, Int>,
        directoryUri: String,
        persist: Boolean,
    ) {
        if (durationsByUri.isEmpty()) return
        val updated = _recordings.value.map { rec ->
            val d = durationsByUri[rec.audioUri]
            if (d != null && d > 0) rec.copy(duration = d) else rec
        }
        _recordings.value = updated
        if (persist) {
            saveDbInternal(directoryUri, updated)
        }
    }

    fun extractAudioDurationSeconds(fileUriStr: String): Int {
        return runCatching {
            MediaMetadataRetriever().use { retriever ->
                retriever.setDataSource(context, Uri.parse(fileUriStr))
                val ms = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 0L
                (ms / 1000.0).roundToInt()
            }
        }.getOrDefault(0)
    }

    companion object {
        private val supportedMimeTypes = setOf(
            "audio/flac",
            "audio/mp4",
            "audio/m4a",
            "audio/x-m4a",
            "audio/mpeg",
            "audio/ogg",
            "audio/opus",
            "audio/x-wav",
            "audio/wav",
            "audio/amr",
            "audio/amr-wb",
            "audio/amr-wb+",
            "audio/3gpp",
            "audio/aac",
        )

        private val supportedExtensions = setOf(
            "oga", "ogg", "opus", "m4a", "mp4", "mp3", "flac", "wav", "amr", "3gp", "aac"
        )

        fun isSupportedAudio(entry: SafFileEntry): Boolean {
            if (entry.mimeType.lowercase() in supportedMimeTypes) return true
            val ext = entry.displayName.substringAfterLast('.', "").lowercase()
            return ext in supportedExtensions
        }
    }
}
