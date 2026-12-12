package com.github.vlw.bcrgui.data.permissions

import android.Manifest
import android.os.Build
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PermissionStatusCheckerTest {

    @Test
    fun allGrantedReportsCompleteSummary() {
        val summary = PermissionStatusChecker.evaluate(
            sdkInt = Build.VERSION_CODES.TIRAMISU,
            hasFolderAccess = true,
            hasContactsPermission = true,
            hasPhoneStatePermission = true,
            hasPostNotificationsRuntime = true,
            areNotificationsEnabled = true,
            canInstallPackages = true,
            hasModifyAudioSettings = true,
            hasInternetPermission = true,
        )

        assertEquals(7, summary.totalCount)
        assertEquals(7, summary.grantedCount)
        assertTrue(summary.allGranted)
        assertFalse(summary.hasMissingRequired)
    }

    @Test
    fun missingOptionalPermissionsDoesNotFlagRequired() {
        val summary = PermissionStatusChecker.evaluate(
            sdkInt = Build.VERSION_CODES.TIRAMISU,
            hasFolderAccess = true,
            hasContactsPermission = false,
            hasPhoneStatePermission = false,
            hasPostNotificationsRuntime = true,
            areNotificationsEnabled = true,
            canInstallPackages = false,
            hasModifyAudioSettings = true,
            hasInternetPermission = true,
        )

        assertEquals(4, summary.grantedCount)
        assertFalse(summary.allGranted)
        assertFalse(summary.hasMissingRequired)
    }

    @Test
    fun missingFolderOrAudioSettingsFlagsMissingRequired() {
        val noFolder = PermissionStatusChecker.evaluate(
            sdkInt = Build.VERSION_CODES.TIRAMISU,
            hasFolderAccess = false,
            hasContactsPermission = true,
            hasPhoneStatePermission = true,
            hasPostNotificationsRuntime = true,
            areNotificationsEnabled = true,
            canInstallPackages = true,
            hasModifyAudioSettings = true,
            hasInternetPermission = true,
        )
        assertTrue(noFolder.hasMissingRequired)
        assertEquals(PermissionAction.PICK_FOLDER, noFolder.items.first { it.id == PermissionId.RECORDINGS_FOLDER }.action)

        val noAudio = PermissionStatusChecker.evaluate(
            sdkInt = Build.VERSION_CODES.TIRAMISU,
            hasFolderAccess = true,
            hasContactsPermission = true,
            hasPhoneStatePermission = true,
            hasPostNotificationsRuntime = true,
            areNotificationsEnabled = true,
            canInstallPackages = true,
            hasModifyAudioSettings = false,
            hasInternetPermission = true,
        )
        assertTrue(noAudio.hasMissingRequired)
    }

    @Test
    fun notificationsBehaviourDiffersByApiLevel() {
        val api33RuntimeDenied = PermissionStatusChecker.evaluate(
            sdkInt = Build.VERSION_CODES.TIRAMISU,
            hasFolderAccess = true,
            hasContactsPermission = true,
            hasPhoneStatePermission = true,
            hasPostNotificationsRuntime = false,
            areNotificationsEnabled = true,
            canInstallPackages = true,
            hasModifyAudioSettings = true,
            hasInternetPermission = true,
        ).items.first { it.id == PermissionId.POST_NOTIFICATIONS }

        assertFalse(api33RuntimeDenied.isGranted)
        assertEquals(PermissionAction.REQUEST_RUNTIME, api33RuntimeDenied.action)
        assertEquals(Manifest.permission.POST_NOTIFICATIONS, api33RuntimeDenied.runtimePermission)

        val api33ChannelDisabled = PermissionStatusChecker.evaluate(
            sdkInt = Build.VERSION_CODES.TIRAMISU,
            hasFolderAccess = true,
            hasContactsPermission = true,
            hasPhoneStatePermission = true,
            hasPostNotificationsRuntime = true,
            areNotificationsEnabled = false,
            canInstallPackages = true,
            hasModifyAudioSettings = true,
            hasInternetPermission = true,
        ).items.first { it.id == PermissionId.POST_NOTIFICATIONS }

        assertFalse(api33ChannelDisabled.isGranted)
        assertEquals(PermissionAction.OPEN_NOTIFICATION_SETTINGS, api33ChannelDisabled.action)

        val api31Disabled = PermissionStatusChecker.evaluate(
            sdkInt = Build.VERSION_CODES.S,
            hasFolderAccess = true,
            hasContactsPermission = true,
            hasPhoneStatePermission = true,
            hasPostNotificationsRuntime = false,
            areNotificationsEnabled = false,
            canInstallPackages = true,
            hasModifyAudioSettings = true,
            hasInternetPermission = true,
        ).items.first { it.id == PermissionId.POST_NOTIFICATIONS }

        assertFalse(api31Disabled.isGranted)
        assertEquals(PermissionAction.OPEN_NOTIFICATION_SETTINGS, api31Disabled.action)
        assertNull(api31Disabled.runtimePermission)
    }
}
