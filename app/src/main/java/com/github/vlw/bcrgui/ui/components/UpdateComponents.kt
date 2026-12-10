package com.github.vlw.bcrgui.ui.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.NewReleases
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearWavyProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.github.vlw.bcrgui.BuildConfig
import com.github.vlw.bcrgui.R
import com.github.vlw.bcrgui.data.update.ReleaseInfo
import com.github.vlw.bcrgui.data.update.UpdateState
import com.github.vlw.bcrgui.ui.util.Formatters
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun UpdateBanner(
    updateState: UpdateState,
    onOpenDetails: () -> Unit,
    onDownload: (ReleaseInfo) -> Unit,
    onInstall: (String) -> Unit,
    onOpenChangelogUrl: (String) -> Unit,
    onDismiss: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val release = when (updateState) {
        is UpdateState.Available -> updateState.release
        is UpdateState.Downloading -> updateState.release
        is UpdateState.ReadyToInstall -> updateState.release
        else -> return
    }

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 4.dp)
            .clip(RoundedCornerShape(22.dp))
            .clickable(onClick = onOpenDetails),
        shape = RoundedCornerShape(22.dp),
        color = MaterialTheme.colorScheme.primaryContainer,
        tonalElevation = 2.dp,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(36.dp),
                ) {
                    Icon(
                        imageVector = when (updateState) {
                            is UpdateState.ReadyToInstall -> Icons.Rounded.SystemUpdate
                            is UpdateState.Downloading -> Icons.Rounded.Download
                            else -> Icons.Rounded.NewReleases
                        },
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onPrimary,
                        modifier = Modifier.padding(8.dp),
                    )
                }

                Spacer(modifier = Modifier.width(12.dp))

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = when (updateState) {
                            is UpdateState.ReadyToInstall ->
                                stringResource(R.string.update_ready_title, release.tagName)
                            is UpdateState.Downloading -> {
                                val pct = (updateState.progress * 100f).roundToInt()
                                stringResource(R.string.update_downloading_title, release.tagName, pct)
                            }
                            else ->
                                stringResource(R.string.update_available_title, release.tagName)
                        },
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = when (updateState) {
                            is UpdateState.ReadyToInstall ->
                                if (updateState.sha256Verified) {
                                    stringResource(R.string.update_ready_verified_subtitle)
                                } else {
                                    stringResource(R.string.update_ready_subtitle)
                                }
                            is UpdateState.Downloading -> {
                                if (updateState.totalBytes > 0L) {
                                    "${Formatters.formatFileSize(updateState.bytesDownloaded)} / ${Formatters.formatFileSize(updateState.totalBytes)}"
                                } else {
                                    Formatters.formatFileSize(updateState.bytesDownloaded)
                                }
                            }
                            else -> stringResource(R.string.update_tap_for_changelog)
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }

                IconButton(
                    onClick = { onDismiss(release.tagName) },
                    modifier = Modifier.size(32.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = stringResource(R.string.cd_close),
                        tint = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.75f),
                        modifier = Modifier.size(18.dp),
                    )
                }
            }

            if (updateState is UpdateState.Downloading) {
                if (updateState.totalBytes > 0L) {
                    LinearWavyProgressIndicator(
                        progress = { updateState.progress },
                        modifier = Modifier.fillMaxWidth(),
                    )
                } else {
                    LinearWavyProgressIndicator(modifier = Modifier.fillMaxWidth())
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                when (updateState) {
                    is UpdateState.ReadyToInstall -> {
                        Button(
                            onClick = { onInstall(updateState.apkPath) },
                            shape = CircleShape,
                            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 0.dp),
                            modifier = Modifier.height(36.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.SystemUpdate,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp),
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = stringResource(R.string.update_action_install),
                                style = MaterialTheme.typography.labelLarge,
                            )
                        }
                    }
                    is UpdateState.Available -> {
                        Button(
                            onClick = { onDownload(release) },
                            shape = CircleShape,
                            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 0.dp),
                            modifier = Modifier.height(36.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Download,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp),
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = stringResource(R.string.update_action_download),
                                style = MaterialTheme.typography.labelLarge,
                            )
                        }
                    }
                    else -> Unit
                }

                FilledTonalButton(
                    onClick = { onOpenChangelogUrl(release.htmlUrl) },
                    shape = CircleShape,
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 0.dp),
                    modifier = Modifier.height(36.dp),
                ) {
                    Text(
                        text = stringResource(R.string.update_action_changelog),
                        style = MaterialTheme.typography.labelLarge,
                    )
                    Spacer(modifier = Modifier.width(5.dp))
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.OpenInNew,
                        contentDescription = null,
                        modifier = Modifier.size(15.dp),
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun UpdateReleaseSheet(
    updateState: UpdateState,
    onDismiss: () -> Unit,
    onSkipVersion: (String) -> Unit,
    onDownload: (ReleaseInfo) -> Unit,
    onInstall: (String) -> Unit,
    onOpenGitHubRelease: (String) -> Unit,
) {
    val release = when (updateState) {
        is UpdateState.Available -> updateState.release
        is UpdateState.Downloading -> updateState.release
        is UpdateState.ReadyToInstall -> updateState.release
        is UpdateState.Error -> updateState.release ?: return
        else -> return
    }

    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val cleanedNotes = remember(release.changelog) {
        formatReleaseNotesForDisplay(release.changelog)
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp)
                .padding(bottom = 20.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            // Header
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.primaryContainer,
                    modifier = Modifier.size(48.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.SystemUpdate,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.padding(12.dp),
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = release.title,
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        text = "v${BuildConfig.VERSION_NAME} → ${release.tagName}" +
                            if (release.apkSizeBytes > 0L) {
                                "  •  ${Formatters.formatFileSize(release.apkSizeBytes)}"
                            } else "",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            // Verified SHA-256 pill when downloaded and verified
            if (updateState is UpdateState.ReadyToInstall && updateState.sha256Verified) {
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.secondaryContainer,
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.VerifiedUser,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(16.dp),
                        )
                        Text(
                            text = stringResource(R.string.update_sha256_verified_badge),
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                        )
                    }
                }
            }

            // Changelog preview card
            if (cleanedNotes.isNotBlank()) {
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 260.dp),
                ) {
                    Column(
                        modifier = Modifier
                            .verticalScroll(rememberScrollState())
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Text(
                            text = stringResource(R.string.update_whats_new),
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.Bold,
                        )
                        Text(
                            text = cleanedNotes,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                    }
                }
            }

            // Download progress
            if (updateState is UpdateState.Downloading) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    val pct = (updateState.progress * 100f).roundToInt()
                    Text(
                        text = stringResource(R.string.update_downloading_title, release.tagName, pct) +
                            if (updateState.totalBytes > 0L) {
                                " (${Formatters.formatFileSize(updateState.bytesDownloaded)} / ${Formatters.formatFileSize(updateState.totalBytes)})"
                            } else "",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary,
                    )
                    if (updateState.totalBytes > 0L) {
                        LinearWavyProgressIndicator(
                            progress = { updateState.progress },
                            modifier = Modifier.fillMaxWidth(),
                        )
                    } else {
                        LinearWavyProgressIndicator(modifier = Modifier.fillMaxWidth())
                    }
                }
            }

            // Error notice if download failed
            if (updateState is UpdateState.Error) {
                Text(
                    text = stringResource(R.string.update_error_message, updateState.message),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                )
            }

            // Open full changelog on GitHub button
            FilledTonalButton(
                onClick = { onOpenGitHubRelease(release.htmlUrl) },
                shape = CircleShape,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.OpenInNew,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(text = stringResource(R.string.update_open_github_changelog))
            }

            // Primary install / download button
            when (updateState) {
                is UpdateState.ReadyToInstall -> {
                    Button(
                        onClick = { onInstall(updateState.apkPath) },
                        shape = CircleShape,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.SystemUpdate,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(text = stringResource(R.string.update_action_install))
                    }
                }
                is UpdateState.Available, is UpdateState.Error -> {
                    Button(
                        onClick = { onDownload(release) },
                        shape = CircleShape,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Download,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(text = stringResource(R.string.update_action_download_install))
                    }
                }
                else -> Unit
            }

            // Later button
            TextButton(
                onClick = {
                    onSkipVersion(release.tagName)
                    onDismiss()
                },
                modifier = Modifier.align(Alignment.CenterHorizontally),
            ) {
                Text(text = stringResource(R.string.update_action_later))
            }
        }
    }
}

private fun formatReleaseNotesForDisplay(rawMarkdown: String): String {
    if (rawMarkdown.isBlank()) return ""
    val lines = rawMarkdown.lines()
    val out = StringBuilder()
    var inCodeBlock = false
    for (line in lines) {
        val trimmed = line.trim()
        if (trimmed.startsWith("```")) {
            inCodeBlock = !inCodeBlock
            continue
        }
        if (inCodeBlock) continue
        // Stop before verbose Verification table at bottom of GitHub release notes (full version is on GitHub)
        if (trimmed.startsWith("### Verification", ignoreCase = true)) break
        if (trimmed.startsWith("|")) continue

        val cleaned = trimmed
            .replace(Regex("""^#{1,6}\s*"""), "")
            .replace(Regex("""^[-*]\s+"""), "• ")
            .replace("**", "")
            .replace("`", "")
            .replace(Regex("""\[([^\]]+)]\([^)]+\)"""), "$1")

        if (cleaned.isNotBlank()) {
            if (out.isNotEmpty()) out.append('\n')
            out.append(cleaned)
        }
    }
    return out.toString().trim()
}
