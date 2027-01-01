package com.nitc.slotone.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.draw.clip
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale
import com.nitc.slotone.viewmodel.NavTab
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

private val dayFormat = DateTimeFormatter.ofPattern("EEEE, d MMM", Locale.ENGLISH)

@Composable
internal fun PageHeader(
    tab: NavTab,
    selectedDate: String,
    user: CloudUserProfile?,
    updateVersion: String?,
    onOpenUpdate: () -> Unit,
    onProfile: () -> Unit,
    onSettings: () -> Unit,
    onToday: () -> Unit,
    onEditDay: () -> Unit,
) {
    val c = SlotOneColors
    Row(
        modifier = Modifier.fillMaxWidth().statusBarsPadding()
            .padding(horizontal = 18.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        BrandMark(22.dp)
        Spacer(Modifier.width(14.dp))
        Box(Modifier.weight(1f)) {
            if (tab == NavTab.TODAY) {
                var expanded by remember { mutableStateOf(false) }
                val date = remember(selectedDate) { LocalDate.parse(selectedDate) }
                Row(
                    Modifier.clip(CircleShape).background(c.Toolbar)
                        .clickable(role = Role.Button) { expanded = true }
                        .heightIn(min = 40.dp).padding(start = 15.dp, end = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                ) {
                    Text(
                        date.format(dayFormat), Modifier.weight(1f, fill = false),
                        color = c.InkPrimary, fontSize = 14.sp, fontWeight = FontWeight.Medium,
                        maxLines = 1, overflow = TextOverflow.Ellipsis,
                    )
                    Icon(Icons.Rounded.KeyboardArrowDown, null, Modifier.size(17.dp), tint = c.InkMuted)
                }
                DropdownMenu(expanded, { expanded = false }, containerColor = c.SurfaceElevated) {
                    DropdownMenuItem(text = { Text("Go to today") }, onClick = { expanded = false; onToday() })
                    DropdownMenuItem(
                        text = { Text("Edit ${date.dayOfMonth} ${date.format(DateTimeFormatter.ofPattern("MMM yyyy", Locale.ENGLISH))}") },
                        onClick = { expanded = false; onEditDay() },
                    )
                }
            } else {
                val title = when (tab) {
                    NavTab.TIMETABLE -> "Timetable"
                    NavTab.CALENDAR -> "Planner"
                    NavTab.ATTENDANCE -> "Attendance"
                    NavTab.TOOLS -> "Campus"
                    NavTab.TODAY -> "Today"
                }
                Text(title, style = MaterialTheme.typography.titleLarge, color = c.InkPrimary)
            }
        }
        Spacer(Modifier.width(8.dp))
        if (updateVersion != null) {
            HeaderShortcut("Update to v$updateVersion", onOpenUpdate, CircleShape) {
                Icon(Icons.Rounded.SystemUpdate, null, Modifier.size(19.dp), tint = c.Accent)
            }
            Spacer(Modifier.width(6.dp))
        }
        HeaderShortcut("Settings", onSettings, RoundedCornerShape(22.dp, 5.dp, 5.dp, 22.dp)) {
            Icon(Icons.Outlined.Settings, null, Modifier.size(19.dp), tint = c.InkSecondary)
        }
        Spacer(Modifier.width(2.dp))
        HeaderShortcut("Profile", onProfile, RoundedCornerShape(5.dp, 22.dp, 22.dp, 5.dp)) {
            val initial = user?.displayName?.trim()?.take(1).orEmpty()
            if (initial.isEmpty()) {
                Icon(Icons.Outlined.PersonOutline, null, Modifier.size(20.dp), tint = c.InkSecondary)
            } else {
                Text(initial.uppercase(), color = c.InkPrimary, fontSize = 15.sp, fontWeight = FontWeight.Medium)
            }
        }
    }
}

@Composable
private fun HeaderShortcut(
    description: String,
    onClick: () -> Unit,
    shape: androidx.compose.ui.graphics.Shape,
    content: @Composable () -> Unit,
) {
    Box(
        modifier = Modifier.size(46.dp, 40.dp).clip(shape).background(SlotOneColors.Toolbar)
            .semantics(mergeDescendants = true) { contentDescription = description }
            .clickable(role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        content()
    }
}

@Composable
internal fun SheetTitle(title: String, onClose: () -> Unit) {
    val c = SlotOneColors
    Box(Modifier.fillMaxWidth().heightIn(min = 52.dp), contentAlignment = Alignment.Center) {
        Text(title, Modifier.padding(horizontal = 42.dp), style = MaterialTheme.typography.titleMedium, color = c.InkPrimary)
        Box(
            Modifier.align(Alignment.CenterEnd).size(36.dp).clip(CircleShape)
                .background(c.Toolbar).clickable(role = Role.Button, onClick = onClose),
            contentAlignment = Alignment.Center,
        ) {
            Icon(Icons.Rounded.Close, "Close", Modifier.size(18.dp), tint = c.InkPrimary)
        }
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
        containerColor = c.Sheet,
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
            SheetTitle("Profile", onDismiss)
            Spacer(Modifier.height(12.dp))
            user?.displayName?.takeIf { it.isNotBlank() }?.let {
                Text(it, style = MaterialTheme.typography.titleLarge, color = c.InkPrimary)
                Spacer(Modifier.height(4.dp))
            }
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

            Spacer(Modifier.height(16.dp))
            Column(Modifier.clip(RoundedCornerShape(16.dp)).background(c.SurfaceElevated)) {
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

            }
            Spacer(Modifier.height(18.dp))

            if (user == null) {
                Button(
                    onClick = onSignIn,
                    enabled = !pending,
                    shape = CircleShape,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = c.AccentButton,
                        contentColor = c.OnAccent,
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
            .heightIn(min = 54.dp).padding(horizontal = 14.dp),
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
