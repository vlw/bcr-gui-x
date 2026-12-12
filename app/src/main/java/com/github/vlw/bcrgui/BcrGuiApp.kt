package com.github.vlw.bcrgui

import android.app.Application
import android.os.Build
import com.github.vlw.bcrgui.data.contacts.ContactsManager
import com.github.vlw.bcrgui.data.diagnostics.AppDiagnosticsLog
import com.github.vlw.bcrgui.data.repository.RecordingsRepository
import com.github.vlw.bcrgui.data.saf.SafStorageManager
import com.github.vlw.bcrgui.data.settings.SettingsRepository
import com.github.vlw.bcrgui.data.sim.SimSlotManager
import com.github.vlw.bcrgui.data.update.AppUpdateManager
import com.github.vlw.bcrgui.player.PlaybackController

class BcrGuiApp : Application() {

    lateinit var settingsRepository: SettingsRepository
        private set
    lateinit var safStorageManager: SafStorageManager
        private set
    lateinit var contactsManager: ContactsManager
        private set
    lateinit var simSlotManager: SimSlotManager
        private set
    lateinit var recordingsRepository: RecordingsRepository
        private set
    lateinit var playbackController: PlaybackController
        private set
    lateinit var appUpdateManager: AppUpdateManager
        private set

    override fun onCreate() {
        super.onCreate()
        AppDiagnosticsLog.markAppStart(
            "Launch v${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE}) on " +
                "${Build.MANUFACTURER} ${Build.MODEL} (Android ${Build.VERSION.RELEASE} / API ${Build.VERSION.SDK_INT})"
        )
        settingsRepository = SettingsRepository(this)
        safStorageManager = SafStorageManager(this)
        contactsManager = ContactsManager(this)
        simSlotManager = SimSlotManager(this)
        recordingsRepository = RecordingsRepository(
            context = this,
            saf = safStorageManager,
            contacts = contactsManager,
            settingsRepo = settingsRepository,
        )
        playbackController = PlaybackController(this)
        appUpdateManager = AppUpdateManager(
            context = this,
            settingsRepo = settingsRepository,
        )
    }
}
