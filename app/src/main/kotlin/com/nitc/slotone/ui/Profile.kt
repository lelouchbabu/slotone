package com.nitc.slotone.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.PersonOutline
import androidx.compose.material.icons.outlined.QrCode2
import androidx.compose.material.icons.outlined.QrCodeScanner
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nitc.slotone.R
import com.nitc.slotone.ui.components.BrandMark
import com.nitc.slotone.ui.components.CampusHorizon
import com.nitc.slotone.ui.components.SheetDragHandle
import com.nitc.slotone.ui.theme.SlotOneColors
import com.nitc.slotone.viewmodel.CloudSyncStatus
import com.nitc.slotone.viewmodel.CloudUserProfile
import com.nitc.slotone.viewmodel.NavTab
import java.time.LocalDate
import java.time.format.TextStyle
import java.util.Locale

@Composable
internal fun PageHeader(
    tab: NavTab,
    date: String,
    user: CloudUserProfile?,
    updateVersion: String?,
    onOpenUpdate: () -> Unit,
    onProfile: () -> Unit,
) {
    val title = remember(tab, date) {
        when (tab) {
            NavTab.TODAY -> LocalDate.parse(date).dayOfWeek.getDisplayName(TextStyle.FULL, Locale.ENGLISH)
            NavTab.CALENDAR -> "Planner"
            NavTab.TIMETABLE -> "Timetable"
            NavTab.ATTENDANCE -> "Attendance"
            NavTab.TOOLS -> "Tools"
        }
    }
    val today = tab == NavTab.TODAY
    val showHorizon = today && updateVersion == null
    Box(Modifier.fillMaxWidth().statusBarsPadding(), contentAlignment = Alignment.CenterStart) {
        if (showHorizon) {
            CampusHorizon(Modifier.align(Alignment.BottomEnd).fillMaxWidth(.54f).height(88.dp))
        }
        Row(
            Modifier.fillMaxWidth().heightIn(min = if (today) 88.dp else 68.dp)
                .padding(start = 20.dp, end = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(Modifier.weight(1f)) {
                BasicText(
                    title,
                    Modifier.fillMaxWidth(if (showHorizon) .65f else 1f).semantics { heading() },
                    style = MaterialTheme.typography.headlineLarge.copy(color = SlotOneColors.InkPrimary),
                    maxLines = 1,
                    autoSize = TextAutoSize.StepBased(16.sp, 34.sp, 1.sp),
                )
            }
            if (updateVersion != null) {
                Row(
                    modifier = Modifier
                        .padding(end = 4.dp)
                        .clip(CircleShape)
                        .background(SlotOneColors.AccentSoft)
                        .border(0.85.dp, SlotOneColors.AccentBorder, CircleShape)
                        .clickable(onClick = onOpenUpdate)
                        .padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                ) {
                    Icon(
                        Icons.Rounded.SystemUpdate,
                        contentDescription = "Update available",
                        tint = SlotOneColors.Accent,
                        modifier = Modifier.size(14.dp),
                    )
                    Text(
                        text = "v$updateVersion",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        color = SlotOneColors.Accent,
                    )
                }
            }
            IconButton(
                onClick = onProfile,
                modifier = Modifier.semantics {
                    contentDescription = if (updateVersion != null) "Profile, update available" else "Profile"
                },
            ) {
                Box(
                    Modifier.size(40.dp).background(SlotOneColors.SurfaceElevated, CircleShape)
                        .border(1.dp, SlotOneColors.Hairline, CircleShape),
                    contentAlignment = Alignment.Center,
                ) {
                    val initial = user?.displayName?.trim()?.take(1).orEmpty()
                    if (initial.isEmpty()) Icon(Icons.Outlined.PersonOutline, null, Modifier.size(24.dp))
                    else Text(initial.uppercase(), fontWeight = FontWeight.Bold, fontSize = 17.sp)
                    if (updateVersion != null) Box(
                        Modifier
                            .align(Alignment.TopEnd)
                            .size(9.dp)
                            .background(SlotOneColors.AccentButton, CircleShape),
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun ProfileSheet(
    user: CloudUserProfile?, pending: Boolean, syncStatus: CloudSyncStatus, error: String?, update: String?,
    onSignIn: () -> Unit, onSignOut: () -> Unit, onShare: () -> Unit, onScan: () -> Unit,
    onSettings: () -> Unit, onUpdate: () -> Unit, onDismiss: () -> Unit,
) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = SlotOneColors.Surface,
        scrimColor = SlotOneColors.SheetScrim,
        dragHandle = { SheetDragHandle() },
    ) {
        Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).navigationBarsPadding()
            .padding(horizontal = 21.dp).padding(bottom = 16.dp)) {
            val dark = SlotOneColors.dark
            val posterShape = RoundedCornerShape(18.dp)
            Box(
                Modifier.fillMaxWidth().height(116.dp).clip(posterShape)
                    .then(if (dark) Modifier.border(1.dp, SlotOneColors.Hairline, posterShape) else Modifier),
            ) {
                Image(painterResource(R.drawable.campus_poster), null, Modifier.matchParentSize(),
                    contentScale = ContentScale.Crop)
                if (dark) {
                    Box(
                        Modifier.matchParentSize().background(
                            Brush.verticalGradient(
                                listOf(
                                    SlotOneColors.Canvas.copy(alpha = .84f),
                                    SlotOneColors.AccentSoft.copy(alpha = .55f),
                                    SlotOneColors.Canvas.copy(alpha = .80f),
                                ),
                            ),
                        ),
                    )
                }
                Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                    BrandMark(22.dp)
                    Text("SlotOne", Modifier.padding(start = 7.dp),
                        color = SlotOneColors.InkPrimary,
                        fontWeight = FontWeight.Bold, fontSize = 18.sp)
                }
            }
            Spacer(Modifier.height(18.dp))
            Text(user?.displayName?.ifBlank { "My profile" } ?: "My profile",
                fontSize = 25.sp, letterSpacing = (-0.8).sp, fontWeight = FontWeight.Bold)
            val status = when {
                user == null || syncStatus == CloudSyncStatus.LOCAL -> "Saved on this device"
                syncStatus == CloudSyncStatus.SYNCING -> "Syncing…"
                syncStatus == CloudSyncStatus.ERROR -> "Sync failed"
                else -> "Synced"
            }
            Text(listOfNotNull(user?.email?.takeIf { it.isNotBlank() }, status).joinToString("  ·  "),
                color = SlotOneColors.InkMuted, fontSize = 14.sp)
            if (!error.isNullOrBlank()) Text(error, Modifier.padding(top = 6.dp),
                color = SlotOneColors.Danger, fontSize = 13.sp)
            Spacer(Modifier.height(18.dp))
            HorizontalDivider(color = SlotOneColors.Hairline)
            ProfileAction(Icons.Outlined.QrCode2, "My QR code", onShare)
            ProfileAction(Icons.Outlined.QrCodeScanner, "Scan a friend’s QR code", onScan)
            HorizontalDivider(color = SlotOneColors.Hairline)
            ProfileAction(Icons.Outlined.Settings, "Settings", onSettings)
            if (update != null) ProfileAction(Icons.Rounded.SystemUpdate, "Update to v$update", onUpdate)
            Spacer(Modifier.height(10.dp))
            if (user == null) {
                Button(onClick = onSignIn, enabled = !pending,
                    colors = ButtonDefaults.buttonColors(containerColor = SlotOneColors.Action, contentColor = SlotOneColors.OnAction),
                    modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp)) {
                    Text(if (pending) "Signing in…" else "Sign in with Google", fontWeight = FontWeight.Bold)
                }
            } else {
                TextButton(onClick = onSignOut, enabled = !pending) { Text("Sign out") }
            }
        }
    }
}

@Composable
private fun ProfileAction(icon: ImageVector, title: String, onClick: () -> Unit) {
    Row(Modifier.fillMaxWidth().clickable(onClick = onClick).heightIn(min = 58.dp).padding(horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically) {
        Icon(icon, null, Modifier.size(23.dp))
        Text(title, Modifier.weight(1f).padding(horizontal = 15.dp), fontWeight = FontWeight.Medium,
            fontSize = 17.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
        Icon(Icons.Rounded.ChevronRight, null, Modifier.size(20.dp), tint = SlotOneColors.InkMuted)
    }
}
