package com.github.vlw.bcrgui.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.BugReport
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.Gavel
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.NewReleases
import androidx.compose.material.icons.rounded.PhoneInTalk
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.github.vlw.bcrgui.BuildConfig
import com.github.vlw.bcrgui.R
import com.github.vlw.bcrgui.data.diagnostics.DiagnosticArchive
import com.github.vlw.bcrgui.data.permissions.PermissionCheckItem
import com.github.vlw.bcrgui.data.permissions.PermissionsSummary
import com.github.vlw.bcrgui.ui.components.CollectLogsDialog
import com.github.vlw.bcrgui.ui.components.LogCollectionUiState
import com.github.vlw.bcrgui.ui.components.PermissionsCheckDialog
import com.github.vlw.bcrgui.ui.components.expressiveListItemShape

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AboutScreen(
    permissionsSummary: PermissionsSummary,
    logCollectionState: LogCollectionUiState,
    snackbarHostState: SnackbarHostState,
    onPermissionAction: (PermissionCheckItem) -> Unit,
    onOpenAppSettings: () -> Unit,
    onRefreshPermissions: () -> Unit,
    onCollectLogs: () -> Unit,
    onSaveLogsArchive: (DiagnosticArchive) -> Unit,
    onShareLogsArchive: (DiagnosticArchive) -> Unit,
    onDismissLogsDialog: () -> Unit,
    onBack: () -> Unit,
) {
    val context = LocalContext.current
    val scrollBehavior = TopAppBarDefaults.pinnedScrollBehavior()
    var showPermissionsDialog by rememberSaveable { mutableStateOf(false) }

    val isDark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    val grantedContainer = if (isDark) Color(0xFF133A22) else Color(0xFFD4F5DF)
    val grantedContent = if (isDark) Color(0xFF81E6A2) else Color(0xFF146C2E)

    fun openUrl(url: String) {
        runCatching {
            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
        }
    }

    if (showPermissionsDialog) {
        PermissionsCheckDialog(
            summary = permissionsSummary,
            onActionClick = onPermissionAction,
            onOpenAppSettings = onOpenAppSettings,
            onDismiss = { showPermissionsDialog = false },
        )
    }

    if (logCollectionState != LogCollectionUiState.Idle) {
        CollectLogsDialog(
            state = logCollectionState,
            onSaveArchive = onSaveLogsArchive,
            onShareArchive = onShareLogsArchive,
            onRetry = onCollectLogs,
            onDismiss = onDismissLogsDialog,
        )
    }

    Scaffold(
        modifier = Modifier
            .fillMaxSize()
            .nestedScroll(scrollBehavior.nestedScrollConnection),
        containerColor = MaterialTheme.colorScheme.background,
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.nav_about), fontWeight = FontWeight.Bold) },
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
            item {
                Surface(
                    shape = RoundedCornerShape(28.dp),
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 12.dp),
                ) {
                    Column(
                        modifier = Modifier.padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Surface(
                            shape = RoundedCornerShape(22.dp),
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(64.dp),
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Rounded.GraphicEq,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onPrimary,
                                    modifier = Modifier.size(34.dp),
                                )
                            }
                        }
                        Text(
                            text = stringResource(R.string.app_name),
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                        )
                        Text(
                            text = stringResource(R.string.about_tagline),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f),
                            textAlign = TextAlign.Center,
                        )
                    }
                }
            }

            item {
                val badgeContainer = when {
                    permissionsSummary.allGranted -> grantedContainer
                    permissionsSummary.hasMissingRequired -> MaterialTheme.colorScheme.errorContainer
                    else -> MaterialTheme.colorScheme.secondaryContainer
                }
                val badgeContent = when {
                    permissionsSummary.allGranted -> grantedContent
                    permissionsSummary.hasMissingRequired -> MaterialTheme.colorScheme.error
                    else -> MaterialTheme.colorScheme.onSecondaryContainer
                }
                val shape = expressiveListItemShape(0, 2)

                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(shape)
                        .clickable {
                            onRefreshPermissions()
                            showPermissionsDialog = true
                        },
                    shape = shape,
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                ) {
                    ListItem(
                        leadingContent = {
                            Surface(
                                shape = CircleShape,
                                color = badgeContainer,
                                modifier = Modifier.size(40.dp),
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Rounded.VerifiedUser,
                                        contentDescription = null,
                                        tint = badgeContent,
                                        modifier = Modifier.size(22.dp),
                                    )
                                }
                            }
                        },
                        headlineContent = {
                            Text(
                                text = stringResource(R.string.about_permissions_check),
                                style = MaterialTheme.typography.titleMedium,
                            )
                        },
                        supportingContent = {
                            Text(
                                text = if (permissionsSummary.allGranted) {
                                    stringResource(
                                        R.string.about_permissions_summary_all,
                                        permissionsSummary.grantedCount,
                                        permissionsSummary.totalCount,
                                    )
                                } else {
                                    stringResource(
                                        R.string.about_permissions_summary_partial,
                                        permissionsSummary.grantedCount,
                                        permissionsSummary.totalCount,
                                    )
                                },
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        },
                        trailingContent = {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Surface(
                                    shape = RoundedCornerShape(999.dp),
                                    color = badgeContainer,
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(3.dp),
                                    ) {
                                        if (permissionsSummary.allGranted) {
                                            Icon(
                                                imageVector = Icons.Rounded.Check,
                                                contentDescription = null,
                                                tint = badgeContent,
                                                modifier = Modifier.size(14.dp),
                                            )
                                        }
                                        Text(
                                            text = "${permissionsSummary.grantedCount}/${permissionsSummary.totalCount}",
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = FontWeight.SemiBold,
                                            color = badgeContent,
                                        )
                                    }
                                }
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        },
                        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                    )
                }
            }

            item {
                val shape = expressiveListItemShape(1, 2)
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 12.dp)
                        .clip(shape)
                        .clickable(onClick = onCollectLogs),
                    shape = shape,
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                ) {
                    ListItem(
                        leadingContent = {
                            Surface(
                                shape = CircleShape,
                                color = MaterialTheme.colorScheme.tertiaryContainer,
                                modifier = Modifier.size(40.dp),
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Rounded.BugReport,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onTertiaryContainer,
                                        modifier = Modifier.size(22.dp),
                                    )
                                }
                            }
                        },
                        headlineContent = {
                            Text(
                                text = stringResource(R.string.about_collect_logs),
                                style = MaterialTheme.typography.titleMedium,
                            )
                        },
                        supportingContent = {
                            Text(
                                text = stringResource(R.string.about_collect_logs_desc),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        },
                        trailingContent = {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        },
                        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                    )
                }
            }

            item {
                AboutInfoRow(
                    icon = Icons.Rounded.Info,
                    title = stringResource(R.string.about_version),
                    subtitle = "${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})",
                    shape = expressiveListItemShape(0, 6),
                )
            }
            item {
                AboutInfoRow(
                    icon = Icons.Rounded.NewReleases,
                    title = stringResource(R.string.about_releases_changelog),
                    subtitle = stringResource(R.string.about_releases_changelog_desc),
                    shape = expressiveListItemShape(1, 6),
                    onClick = { openUrl("https://github.com/vlw/bcr-gui-x/releases") },
                )
            }
            item {
                AboutInfoRow(
                    icon = Icons.Rounded.Code,
                    title = stringResource(R.string.about_fork_info),
                    subtitle = stringResource(R.string.about_fork_value),
                    shape = expressiveListItemShape(2, 6),
                    onClick = { openUrl("https://github.com/vlw/bcr-gui-x") },
                )
            }
            item {
                AboutInfoRow(
                    icon = Icons.Rounded.Code,
                    title = stringResource(R.string.about_upstream),
                    subtitle = stringResource(R.string.about_upstream_value),
                    shape = expressiveListItemShape(3, 6),
                    onClick = { openUrl("https://github.com/nicorac/bcr-gui") },
                )
            }
            item {
                AboutInfoRow(
                    icon = Icons.Rounded.PhoneInTalk,
                    title = stringResource(R.string.about_bcr),
                    subtitle = stringResource(R.string.about_bcr_value),
                    shape = expressiveListItemShape(4, 6),
                    onClick = { openUrl("https://github.com/chenxiaolong/BCR") },
                )
            }
            item {
                AboutInfoRow(
                    icon = Icons.Rounded.Gavel,
                    title = stringResource(R.string.about_license),
                    subtitle = stringResource(R.string.about_license_value),
                    shape = expressiveListItemShape(5, 6),
                    onClick = { openUrl("https://www.gnu.org/licenses/gpl-3.0.html") },
                )
            }

            item { Spacer(modifier = Modifier.height(24.dp)) }
        }
    }
}

@Composable
private fun AboutInfoRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    shape: Shape,
    onClick: (() -> Unit)? = null,
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier),
        shape = shape,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
    ) {
        ListItem(
            leadingContent = {
                Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
            },
            headlineContent = {
                Text(title, style = MaterialTheme.typography.titleMedium)
            },
            supportingContent = {
                Text(
                    subtitle,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            },
            trailingContent = if (onClick != null) {
                {
                    Icon(
                        Icons.AutoMirrored.Rounded.OpenInNew,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp),
                    )
                }
            } else null,
            colors = ListItemDefaults.colors(containerColor = Color.Transparent),
        )
    }
}
