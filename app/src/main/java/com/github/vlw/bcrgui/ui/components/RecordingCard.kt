package com.github.vlw.bcrgui.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.CallMade
import androidx.compose.material.icons.automirrored.rounded.CallReceived
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.github.vlw.bcrgui.R
import com.github.vlw.bcrgui.data.model.CallDirection
import com.github.vlw.bcrgui.data.model.Recording
import com.github.vlw.bcrgui.data.model.UNKNOWN_NAME_OR_NUMBER
import com.github.vlw.bcrgui.ui.util.Formatters

@OptIn(
    ExperimentalFoundationApi::class,
    ExperimentalMaterial3ExpressiveApi::class,
    ExperimentalLayoutApi::class,
)
@Composable
fun RecordingCard(
    recording: Recording,
    simName: String?,
    shape: Shape,
    isExpanded: Boolean,
    isCurrentlyPlaying: Boolean,
    isMultiSelect: Boolean,
    isMultiSelected: Boolean,
    onClick: () -> Unit,
    onPlayClick: () -> Unit,
    onLongClick: () -> Unit,
    onEditClick: () -> Unit,
    onShareClick: () -> Unit,
    onCopyNumberClick: () -> Unit,
    onDeleteClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val motionScheme = MaterialTheme.motionScheme

    val highlighted = isExpanded || isMultiSelected
    val containerColor by animateColorAsState(
        targetValue = when {
            isMultiSelected -> MaterialTheme.colorScheme.secondaryContainer
            isExpanded -> MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
            else -> MaterialTheme.colorScheme.surfaceContainerLow
        },
        animationSpec = motionScheme.fastEffectsSpec(),
        label = "cardColor",
    )

    val cardShape = if (isExpanded) RoundedCornerShape(24.dp) else shape

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .clip(cardShape)
            .combinedClickable(
                onClick = onClick,
                onLongClick = onLongClick,
            ),
        color = containerColor,
        shape = cardShape,
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                DirectionAvatarBadge(
                    direction = recording.callDirection,
                    isSelected = isMultiSelected,
                    isActive = isExpanded,
                )

                Spacer(modifier = Modifier.width(14.dp))

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(3.dp),
                ) {
                    Text(
                        text = recording.effectiveDisplayName,
                        style = MaterialTheme.typography.titleMedium,
                        color = if (highlighted) {
                            MaterialTheme.colorScheme.onPrimaryContainer
                        } else {
                            MaterialTheme.colorScheme.onSurface
                        },
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Text(
                            text = Formatters.formatShortDateAndTime(context, recording.date),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )

                        if (recording.simSlot > 0) {
                            MetaBadge(
                                text = simName?.takeIf { it.isNotBlank() }
                                    ?: stringResource(R.string.detail_sim, recording.simSlot),
                            )
                        }

                        if (recording.duration > 0) {
                            MetaBadge(
                                text = Formatters.formatDurationSeconds(recording.duration),
                                emphasized = isExpanded,
                            )
                        }
                    }
                }

                if (!isMultiSelect) {
                    Spacer(modifier = Modifier.width(8.dp))
                    val playCorner by animateDpAsState(
                        targetValue = if (isCurrentlyPlaying) 14.dp else 22.dp,
                        animationSpec = motionScheme.fastSpatialSpec(),
                        label = "rowPlayCorner",
                    )
                    FilledTonalIconButton(
                        onClick = onPlayClick,
                        modifier = Modifier.size(42.dp),
                        shape = RoundedCornerShape(playCorner),
                        colors = IconButtonDefaults.filledTonalIconButtonColors(
                            containerColor = if (isCurrentlyPlaying) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.surfaceContainerHighest
                            },
                            contentColor = if (isCurrentlyPlaying) {
                                MaterialTheme.colorScheme.onPrimary
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                        ),
                    ) {
                        Icon(
                            imageVector = if (isCurrentlyPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                            contentDescription = stringResource(
                                if (isCurrentlyPlaying) R.string.cd_pause else R.string.cd_play
                            ),
                            modifier = Modifier.size(22.dp),
                        )
                    }
                }
            }

            AnimatedVisibility(
                visible = isExpanded && !isMultiSelect,
                enter = expandVertically(
                    animationSpec = motionScheme.defaultSpatialSpec(),
                    expandFrom = Alignment.Top,
                ) + fadeIn(animationSpec = motionScheme.fastEffectsSpec()),
                exit = shrinkVertically(
                    animationSpec = motionScheme.defaultSpatialSpec(),
                    shrinkTowards = Alignment.Top,
                ) + fadeOut(animationSpec = motionScheme.fastEffectsSpec()),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 14.dp, end = 14.dp, bottom = 14.dp),
                ) {
                    HorizontalDivider(
                        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f),
                        modifier = Modifier.padding(bottom = 10.dp),
                    )

                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        if (recording.opNumber.isNotBlank() &&
                            recording.opNumber != UNKNOWN_NAME_OR_NUMBER &&
                            recording.opNumber != recording.opName
                        ) {
                            DetailChip(
                                label = stringResource(R.string.detail_phone_number),
                                value = recording.opNumber,
                            )
                        }
                        DetailValuePill(value = recording.shortFormatLabel)
                        Formatters.formatChannels(context, recording.channelCount)?.let {
                            DetailValuePill(value = it)
                        }
                        Formatters.formatBitrate(context, recording.bitrate)?.let {
                            DetailValuePill(value = it)
                        }
                        Formatters.formatSampleRate(context, recording.sampleRate)?.let {
                            DetailValuePill(value = it)
                        }
                        DetailValuePill(value = Formatters.formatFileSize(recording.filesize))
                    }

                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = recording.audioDisplayName,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )

                    Spacer(modifier = Modifier.height(12.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        FilledTonalButton(
                            onClick = onEditClick,
                            modifier = Modifier.weight(1f),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                            shape = RoundedCornerShape(14.dp),
                        ) {
                            Icon(Icons.Rounded.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = stringResource(R.string.action_edit),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }

                        FilledTonalButton(
                            onClick = onShareClick,
                            modifier = Modifier.weight(1f),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                            shape = RoundedCornerShape(14.dp),
                        ) {
                            Icon(Icons.Rounded.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = stringResource(R.string.action_share),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }

                        if (recording.opNumber.isNotBlank() && recording.opNumber != UNKNOWN_NAME_OR_NUMBER) {
                            FilledTonalIconButton(
                                onClick = onCopyNumberClick,
                                shape = RoundedCornerShape(14.dp),
                            ) {
                                Icon(
                                    Icons.Rounded.ContentCopy,
                                    contentDescription = stringResource(R.string.action_copy_number),
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                        }

                        FilledTonalIconButton(
                            onClick = onDeleteClick,
                            shape = RoundedCornerShape(14.dp),
                            colors = IconButtonDefaults.filledTonalIconButtonColors(
                                containerColor = MaterialTheme.colorScheme.errorContainer,
                                contentColor = MaterialTheme.colorScheme.onErrorContainer,
                            ),
                        ) {
                            Icon(
                                Icons.Rounded.DeleteOutline,
                                contentDescription = stringResource(R.string.action_delete),
                                modifier = Modifier.size(19.dp),
                            )
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun DirectionAvatarBadge(
    direction: CallDirection,
    isSelected: Boolean,
    isActive: Boolean,
) {
    val bgColor by animateColorAsState(
        targetValue = when {
            isSelected -> MaterialTheme.colorScheme.primary
            direction == CallDirection.INCOMING -> MaterialTheme.colorScheme.primaryContainer
            direction == CallDirection.OUTGOING -> MaterialTheme.colorScheme.tertiaryContainer
            direction == CallDirection.CONFERENCE -> MaterialTheme.colorScheme.secondaryContainer
            else -> MaterialTheme.colorScheme.surfaceContainerHighest
        },
        animationSpec = MaterialTheme.motionScheme.fastEffectsSpec(),
        label = "avatarBg",
    )

    val fgColor by animateColorAsState(
        targetValue = when {
            isSelected -> MaterialTheme.colorScheme.onPrimary
            direction == CallDirection.INCOMING -> MaterialTheme.colorScheme.onPrimaryContainer
            direction == CallDirection.OUTGOING -> MaterialTheme.colorScheme.onTertiaryContainer
            direction == CallDirection.CONFERENCE -> MaterialTheme.colorScheme.onSecondaryContainer
            else -> MaterialTheme.colorScheme.onSurfaceVariant
        },
        animationSpec = MaterialTheme.motionScheme.fastEffectsSpec(),
        label = "avatarFg",
    )

    val cornerRadius by animateDpAsState(
        targetValue = if (isSelected || isActive) 14.dp else 22.dp,
        animationSpec = MaterialTheme.motionScheme.fastSpatialSpec(),
        label = "avatarCorner",
    )

    Box(
        modifier = Modifier
            .size(44.dp)
            .clip(RoundedCornerShape(cornerRadius))
            .background(bgColor),
        contentAlignment = Alignment.Center,
    ) {
        AnimatedContent(
            targetState = isSelected,
            transitionSpec = {
                (scaleIn(initialScale = 0.6f) + fadeIn()) togetherWith (scaleOut(targetScale = 0.6f) + fadeOut())
            },
            label = "avatarIcon",
        ) { selected ->
            val icon = if (selected) {
                Icons.Rounded.Check
            } else {
                when (direction) {
                    CallDirection.INCOMING -> Icons.AutoMirrored.Rounded.CallReceived
                    CallDirection.OUTGOING -> Icons.AutoMirrored.Rounded.CallMade
                    CallDirection.CONFERENCE -> Icons.Rounded.Groups
                    CallDirection.UNKNOWN -> Icons.Rounded.Call
                }
            }
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = fgColor,
                modifier = Modifier.size(22.dp),
            )
        }
    }
}

@Composable
private fun MetaBadge(
    text: String,
    emphasized: Boolean = false,
) {
    Surface(
        shape = CircleShape,
        color = if (emphasized) {
            MaterialTheme.colorScheme.primary.copy(alpha = 0.16f)
        } else {
            MaterialTheme.colorScheme.surfaceContainerHighest
        },
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = if (emphasized) FontWeight.SemiBold else FontWeight.Medium,
            color = if (emphasized) {
                MaterialTheme.colorScheme.primary
            } else {
                MaterialTheme.colorScheme.onSurfaceVariant
            },
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
        )
    }
}

@Composable
private fun DetailValuePill(value: String) {
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLowest.copy(alpha = 0.85f),
    ) {
        Text(
            text = value,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
        )
    }
}

@Composable
private fun DetailChip(label: String, value: String) {
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLowest.copy(alpha = 0.85f),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "$label:",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                text = value,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface,
            )
        }
    }
}
