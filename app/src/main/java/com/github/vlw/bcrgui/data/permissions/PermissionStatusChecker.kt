package com.github.vlw.bcrgui.data.permissions

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.compose.runtime.Immutable
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.github.vlw.bcrgui.data.saf.SafStorageManager

enum class PermissionId {
    RECORDINGS_FOLDER,
    READ_CONTACTS,
    READ_PHONE_STATE,
    POST_NOTIFICATIONS,
    REQUEST_INSTALL_PACKAGES,
    MODIFY_AUDIO_SETTINGS,
    INTERNET,
}

enum class PermissionAction {
    PICK_FOLDER,
    REQUEST_RUNTIME,
    OPEN_NOTIFICATION_SETTINGS,
    OPEN_UNKNOWN_SOURCES,
    OPEN_APP_SETTINGS,
}

@Immutable
data class PermissionCheckItem(
    val id: PermissionId,
    val runtimePermission: String? = null,
    val isGranted: Boolean,
    val isRequired: Boolean,
    val action: PermissionAction,
)

@Immutable
data class PermissionsSummary(
    val items: List<PermissionCheckItem>,
) {
    val totalCount: Int get() = items.size
    val grantedCount: Int get() = items.count { it.isGranted }
    val allGranted: Boolean get() = items.isNotEmpty() && grantedCount == totalCount
    val hasMissingRequired: Boolean get() = items.any { it.isRequired && !it.isGranted }
}

object PermissionStatusChecker {

    fun checkAll(
        context: Context,
        safStorageManager: SafStorageManager,
        recordingsDirectoryUri: String,
    ): PermissionsSummary {
        val sdkInt = Build.VERSION.SDK_INT
        val hasFolder = safStorageManager.hasValidTreeAccess(recordingsDirectoryUri)
        val hasContacts = hasPermission(context, Manifest.permission.READ_CONTACTS)
        val hasPhoneState = hasPermission(context, Manifest.permission.READ_PHONE_STATE)
        val notificationsEnabled = runCatching {
            NotificationManagerCompat.from(context).areNotificationsEnabled()
        }.getOrDefault(true)
        val hasPostNotificationsRuntime = if (sdkInt >= Build.VERSION_CODES.TIRAMISU) {
            hasPermission(context, Manifest.permission.POST_NOTIFICATIONS)
        } else {
            true
        }
        val canInstallPackages = runCatching {
            context.packageManager.canRequestPackageInstalls()
        }.getOrDefault(false)
        val hasAudioSettings = hasPermission(context, Manifest.permission.MODIFY_AUDIO_SETTINGS)
        val hasInternet = hasPermission(context, Manifest.permission.INTERNET)

        return evaluate(
            sdkInt = sdkInt,
            hasFolderAccess = hasFolder,
            hasContactsPermission = hasContacts,
            hasPhoneStatePermission = hasPhoneState,
            hasPostNotificationsRuntime = hasPostNotificationsRuntime,
            areNotificationsEnabled = notificationsEnabled,
            canInstallPackages = canInstallPackages,
            hasModifyAudioSettings = hasAudioSettings,
            hasInternetPermission = hasInternet,
        )
    }

    internal fun evaluate(
        sdkInt: Int,
        hasFolderAccess: Boolean,
        hasContactsPermission: Boolean,
        hasPhoneStatePermission: Boolean,
        hasPostNotificationsRuntime: Boolean,
        areNotificationsEnabled: Boolean,
        canInstallPackages: Boolean,
        hasModifyAudioSettings: Boolean,
        hasInternetPermission: Boolean,
    ): PermissionsSummary {
        val needsRuntimeNotifications = sdkInt >= Build.VERSION_CODES.TIRAMISU
        val notificationsGranted = if (needsRuntimeNotifications) {
            hasPostNotificationsRuntime && areNotificationsEnabled
        } else {
            areNotificationsEnabled
        }
        val notificationsAction = if (needsRuntimeNotifications && !hasPostNotificationsRuntime) {
            PermissionAction.REQUEST_RUNTIME
        } else {
            PermissionAction.OPEN_NOTIFICATION_SETTINGS
        }

        val items = listOf(
            PermissionCheckItem(
                id = PermissionId.RECORDINGS_FOLDER,
                isGranted = hasFolderAccess,
                isRequired = true,
                action = PermissionAction.PICK_FOLDER,
            ),
            PermissionCheckItem(
                id = PermissionId.READ_CONTACTS,
                runtimePermission = Manifest.permission.READ_CONTACTS,
                isGranted = hasContactsPermission,
                isRequired = false,
                action = PermissionAction.REQUEST_RUNTIME,
            ),
            PermissionCheckItem(
                id = PermissionId.READ_PHONE_STATE,
                runtimePermission = Manifest.permission.READ_PHONE_STATE,
                isGranted = hasPhoneStatePermission,
                isRequired = false,
                action = PermissionAction.REQUEST_RUNTIME,
            ),
            PermissionCheckItem(
                id = PermissionId.POST_NOTIFICATIONS,
                runtimePermission = if (needsRuntimeNotifications) Manifest.permission.POST_NOTIFICATIONS else null,
                isGranted = notificationsGranted,
                isRequired = false,
                action = notificationsAction,
            ),
            PermissionCheckItem(
                id = PermissionId.REQUEST_INSTALL_PACKAGES,
                isGranted = canInstallPackages,
                isRequired = false,
                action = PermissionAction.OPEN_UNKNOWN_SOURCES,
            ),
            PermissionCheckItem(
                id = PermissionId.MODIFY_AUDIO_SETTINGS,
                isGranted = hasModifyAudioSettings,
                isRequired = true,
                action = PermissionAction.OPEN_APP_SETTINGS,
            ),
            PermissionCheckItem(
                id = PermissionId.INTERNET,
                isGranted = hasInternetPermission,
                isRequired = false,
                action = PermissionAction.OPEN_APP_SETTINGS,
            ),
        )
        return PermissionsSummary(items = items)
    }

    private fun hasPermission(context: Context, permission: String): Boolean =
        ContextCompat.checkSelfPermission(context, permission) == PackageManager.PERMISSION_GRANTED
}
