package com.github.vlw.bcrgui

import android.app.Application
import com.github.vlw.bcrgui.data.contacts.ContactsManager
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
