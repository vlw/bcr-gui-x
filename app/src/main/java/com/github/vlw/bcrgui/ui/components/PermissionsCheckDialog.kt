package com.github.vlw.bcrgui.ui.components

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.github.vlw.bcrgui.R
import com.github.vlw.bcrgui.data.permissions.PermissionAction
import com.github.vlw.bcrgui.data.permissions.PermissionCheckItem
import com.github.vlw.bcrgui.data.permissions.PermissionId
import com.github.vlw.bcrgui.data.permissions.PermissionsSummary

@Composable
fun PermissionsCheckDialog(
    summary: PermissionsSummary,
    onActionClick: (PermissionCheckItem) -> Unit,
    onOpenAppSettings: () -> Unit,
    onDismiss: () -> Unit,
) {
    val isDark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    val grantedContainer = if (isDark) Color(0xFF133A22) else Color(0xFFD4F5DF)
    val grantedContent = if (isDark) Color(0xFF81E6A2) else Color(0xFF146C2E)
    val deniedContainer = MaterialTheme.colorScheme.errorContainer
    val deniedContent = MaterialTheme.colorScheme.error

    val summaryContainer = when {
        summary.allGranted -> grantedContainer
        summary.hasMissingRequired -> deniedContainer
        else -> MaterialTheme.colorScheme.secondaryContainer
    }
    val summaryContent = when {
        summary.allGranted -> grantedContent
        summary.hasMissingRequired -> deniedContent
        else -> MaterialTheme.colorScheme.onSecondaryContainer
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 24.dp)
                .widthIn(max = 440.dp),
            shape = RoundedCornerShape(28.dp),
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            tonalElevation = 6.dp,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 20.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Surface(
                        shape = CircleShape,
                        color = summaryContainer,
                        modifier = Modifier.size(40.dp),
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Rounded.VerifiedUser,
                                contentDescription = null,
                                tint = summaryContent,
                                modifier = Modifier.size(22.dp),
                            )
                        }
                    }

                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(R.string.permissions_dialog_title),
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = summaryContainer,
                        ) {
                            Text(
                                text = if (summary.allGranted) {
                                    stringResource(
                                        R.string.about_permissions_summary_all,
                                        summary.grantedCount,
                                        summary.totalCount,
                                    )
                                } else {
                                    stringResource(
                                        R.string.about_permissions_summary_partial,
                                        summary.grantedCount,
                                        summary.totalCount,
                                    )
                                },
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = summaryContent,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp),
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))

                Text(
                    text = stringResource(R.string.permissions_dialog_subtitle),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )

                Spacer(modifier = Modifier.height(14.dp))

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f, fill = false)
                        .heightIn(max = 460.dp)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(3.dp),
                ) {
                    summary.items.forEachIndexed { index, item ->
                        PermissionItemCard(
                            item = item,
                            shape = expressiveListItemShape(index, summary.items.size),
                            grantedContainer = grantedContainer,
                            grantedContent = grantedContent,
                            deniedContainer = deniedContainer,
                            deniedContent = deniedContent,
                            onActionClick = { onActionClick(item) },
                        )
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    TextButton(onClick = onOpenAppSettings) {
                        Text(stringResource(R.string.permissions_action_app_settings))
                    }
                    Button(onClick = onDismiss) {
                        Text(stringResource(R.string.cd_close))
                    }
                }
            }
        }
    }
}

@Composable
private fun PermissionItemCard(
    item: PermissionCheckItem,
    shape: Shape,
    grantedContainer: Color,
    grantedContent: Color,
    deniedContainer: Color,
    deniedContent: Color,
    onActionClick: () -> Unit,
) {
    val badgeContainer = if (item.isGranted) grantedContainer else deniedContainer
    val badgeContent = if (item.isGranted) grantedContent else deniedContent

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = shape,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.Top,
        ) {
            Surface(
                shape = CircleShape,
                color = badgeContainer,
                modifier = Modifier
                    .padding(top = 1.dp)
                    .size(32.dp),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = if (item.isGranted) Icons.Rounded.Check else Icons.Rounded.Close,
                        contentDescription = stringResource(
                            if (item.isGranted) R.string.permissions_status_granted
                            else R.string.permissions_status_denied
                        ),
                        tint = badgeContent,
                        modifier = Modifier.size(18.dp),
                    )
                }
            }

            Spacer(modifier = Modifier.width(12.dp))

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = stringResource(item.id.titleRes()),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.weight(1f),
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = stringResource(
                            if (item.isGranted) R.string.permissions_status_granted
                            else R.string.permissions_status_denied
                        ),
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = badgeContent,
                    )
                }

                Text(
                    text = stringResource(item.id.descriptionRes()),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )

                if (!item.isGranted) {
                    Spacer(modifier = Modifier.height(2.dp))
                    FilledTonalButton(
                        onClick = onActionClick,
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                        modifier = Modifier.height(32.dp),
                    ) {
                        Text(
                            text = stringResource(item.action.actionLabelRes()),
                            style = MaterialTheme.typography.labelMedium,
                        )
                    }
                }
            }
        }
    }
}

@StringRes
private fun PermissionId.titleRes(): Int = when (this) {
    PermissionId.RECORDINGS_FOLDER -> R.string.perm_recordings_folder_title
    PermissionId.READ_CONTACTS -> R.string.perm_contacts_title
    PermissionId.READ_PHONE_STATE -> R.string.perm_phone_state_title
    PermissionId.POST_NOTIFICATIONS -> R.string.perm_notifications_title
    PermissionId.REQUEST_INSTALL_PACKAGES -> R.string.perm_install_packages_title
    PermissionId.MODIFY_AUDIO_SETTINGS -> R.string.perm_modify_audio_title
    PermissionId.INTERNET -> R.string.perm_internet_title
}

@StringRes
private fun PermissionId.descriptionRes(): Int = when (this) {
    PermissionId.RECORDINGS_FOLDER -> R.string.perm_recordings_folder_desc
    PermissionId.READ_CONTACTS -> R.string.perm_contacts_desc
    PermissionId.READ_PHONE_STATE -> R.string.perm_phone_state_desc
    PermissionId.POST_NOTIFICATIONS -> R.string.perm_notifications_desc
    PermissionId.REQUEST_INSTALL_PACKAGES -> R.string.perm_install_packages_desc
    PermissionId.MODIFY_AUDIO_SETTINGS -> R.string.perm_modify_audio_desc
    PermissionId.INTERNET -> R.string.perm_internet_desc
}

@StringRes
private fun PermissionAction.actionLabelRes(): Int = when (this) {
    PermissionAction.PICK_FOLDER -> R.string.permissions_action_select_folder
    PermissionAction.REQUEST_RUNTIME -> R.string.permissions_action_grant
    PermissionAction.OPEN_NOTIFICATION_SETTINGS,
    PermissionAction.OPEN_UNKNOWN_SOURCES,
    PermissionAction.OPEN_APP_SETTINGS -> R.string.permissions_action_open_settings
}
