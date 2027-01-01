package com.nitc.slotone.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.PersonOutline
import androidx.compose.material.icons.outlined.QrCode2
import androidx.compose.material.icons.outlined.QrCodeScanner
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nitc.slotone.ui.components.BrandMark
import com.nitc.slotone.ui.components.SheetDragHandle
import com.nitc.slotone.ui.theme.SlotOneColors
import com.nitc.slotone.viewmodel.CloudSyncStatus
import com.nitc.slotone.viewmodel.CloudUserProfile
import com.nitc.slotone.viewmodel.NavTab

@Suppress("UNUSED_PARAMETER")
@Composable
internal fun PageHeader(
    tab: NavTab,
    onShare: () -> Unit,
    user: CloudUserProfile?,
    updateVersion: String?,
    onOpenUpdate: () -> Unit,
    onProfile: () -> Unit,
) {
    val c = SlotOneColors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(c.Canvas)
            .statusBarsPadding()
            .heightIn(min = 52.dp)
            .padding(start = 20.dp, end = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(
            modifier = Modifier.weight(1f),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            BrandMark(21.dp)
            Spacer(Modifier.width(8.dp))
            Text(
                text = "SlotOne",
                color = c.InkPrimary,
                fontSize = 15.sp,
                lineHeight = 18.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = (-0.3).sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }

        if (updateVersion != null) {
            HeaderShortcut(
                description = "Update to v$updateVersion",
                onClick = onOpenUpdate,
            ) {
                Icon(
                    imageVector = Icons.Rounded.SystemUpdate,
                    contentDescription = null,
                    modifier = Modifier.size(20.dp),
                    tint = c.Accent,
                )
            }
        }

        HeaderShortcut(
            description = "Share timetable by QR code",
            onClick = onShare,
        ) {
            Icon(
                imageVector = Icons.Outlined.QrCode2,
                contentDescription = null,
                modifier = Modifier.size(21.dp),
                tint = c.InkSecondary,
            )
        }

        val initial = user?.displayName?.trim()?.take(1).orEmpty()
        HeaderShortcut(
            description = if (updateVersion != null) "Profile, update available" else "Profile",
            onClick = onProfile,
        ) {
            if (initial.isEmpty()) {
                Icon(
                    imageVector = Icons.Outlined.PersonOutline,
                    contentDescription = null,
                    modifier = Modifier.size(22.dp),
                    tint = c.InkSecondary,
                )
            } else {
                Text(
                    text = initial.uppercase(),
                    color = c.Accent,
                    fontSize = 15.sp,
                    lineHeight = 18.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                )
            }
        }
    }
}

@Composable
private fun HeaderShortcut(
    description: String,
    onClick: () -> Unit,
    content: @Composable () -> Unit,
) {
    Box(
        modifier = Modifier
            .size(44.dp)
            .semantics(mergeDescendants = true) { contentDescription = description }
            .clickable(role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        content()
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun ProfileSheet(
    user: CloudUserProfile?,
    pending: Boolean,
    syncStatus: CloudSyncStatus,
    error: String?,
    update: String?,
    onSignIn: () -> Unit,
    onSignOut: () -> Unit,
    onShare: () -> Unit,
    onScan: () -> Unit,
    onSettings: () -> Unit,
    onUpdate: () -> Unit,
    onDismiss: () -> Unit,
) {
    val c = SlotOneColors
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = c.Surface,
        scrimColor = c.SheetScrim,
        dragHandle = { SheetDragHandle() },
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .navigationBarsPadding()
                .padding(horizontal = 20.dp)
                .padding(top = 6.dp, bottom = 20.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(7.dp),
            ) {
                BrandMark(16.dp)
                Text(
                    text = "SLOTONE",
                    color = c.InkMuted,
                    fontSize = 11.sp,
                    lineHeight = 14.sp,
                    fontWeight = FontWeight.SemiBold,
                    letterSpacing = 1.1.sp,
                )
            }

            Spacer(Modifier.height(10.dp))

            Text(
                text = user?.displayName?.ifBlank { "My profile" } ?: "My profile",
                style = MaterialTheme.typography.headlineMedium,
                color = c.InkPrimary,
            )

            Spacer(Modifier.height(4.dp))

            val status = when {
                user == null || syncStatus == CloudSyncStatus.LOCAL -> "Saved on this device"
                syncStatus == CloudSyncStatus.SYNCING -> "Syncing…"
                syncStatus == CloudSyncStatus.ERROR -> "Sync failed"
                else -> "Synced"
            }
            Text(
                text = listOfNotNull(user?.email?.takeIf { it.isNotBlank() }, status).joinToString("  ·  "),
                style = MaterialTheme.typography.bodyMedium,
                color = c.InkMuted,
            )

            if (!error.isNullOrBlank()) {
                Text(
                    text = error,
                    modifier = Modifier.padding(top = 8.dp),
                    color = c.Danger,
                    fontSize = 13.sp,
                    lineHeight = 18.sp,
                )
            }

            Spacer(Modifier.height(20.dp))
            HorizontalDivider(color = c.Hairline)

            ProfileAction(Icons.Outlined.QrCode2, "My QR code", onShare)
            HorizontalDivider(color = c.Hairline)
            ProfileAction(Icons.Outlined.QrCodeScanner, "Scan a friend’s QR code", onScan)
            HorizontalDivider(color = c.Hairline)
            ProfileAction(Icons.Outlined.Settings, "Settings", onSettings)

            if (update != null) {
                HorizontalDivider(color = c.Hairline)
                ProfileAction(
                    icon = Icons.Rounded.SystemUpdate,
                    title = "Update to v$update",
                    onClick = onUpdate,
                    tint = c.Accent,
                )
            }

            HorizontalDivider(color = c.Hairline)
            Spacer(Modifier.height(18.dp))

            if (user == null) {
                Button(
                    onClick = onSignIn,
                    enabled = !pending,
                    shape = RoundedCornerShape(10.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = c.Action,
                        contentColor = c.OnAction,
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 50.dp),
                ) {
                    Text(
                        text = if (pending) "Signing in…" else "Sign in with Google",
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold,
                    )
                }
            } else {
                TextButton(
                    onClick = onSignOut,
                    enabled = !pending,
                    contentPadding = PaddingValues(horizontal = 0.dp, vertical = 10.dp),
                ) {
                    Text(
                        text = "Sign out",
                        color = c.InkSecondary,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
            }
        }
    }
}

@Composable
private fun ProfileAction(
    icon: ImageVector,
    title: String,
    onClick: () -> Unit,
    tint: Color = SlotOneColors.InkPrimary,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(role = Role.Button, onClick = onClick)
            .heightIn(min = 54.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            modifier = Modifier.size(21.dp),
            tint = if (tint == SlotOneColors.InkPrimary) SlotOneColors.InkSecondary else tint,
        )
        Text(
            text = title,
            modifier = Modifier
                .weight(1f)
                .padding(horizontal = 14.dp),
            color = tint,
            fontWeight = FontWeight.Medium,
            fontSize = 15.5.sp,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
        Icon(
            imageVector = Icons.Rounded.ChevronRight,
            contentDescription = null,
            modifier = Modifier.size(19.dp),
            tint = SlotOneColors.InkMuted,
        )
    }
}
