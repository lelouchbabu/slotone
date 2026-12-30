package com.nitc.slotone.ui.sheets

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nitc.slotone.engine.CampusToolsEngine
import com.nitc.slotone.model.MessCaterer
import com.nitc.slotone.model.MessMenuDataset
import com.nitc.slotone.ui.components.SheetDragHandle
import com.nitc.slotone.ui.components.SheetHeaderBar
import com.nitc.slotone.ui.components.StatusPill
import com.nitc.slotone.ui.theme.SlotOneColors
import java.time.LocalDate
import java.time.ZoneId

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MessPickerSheet(
    dataset: MessMenuDataset,
    selectedCode: String,
    caterers: Map<String, MessCaterer>,
    onSelect: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val today = remember { LocalDate.now(ZoneId.of("Asia/Kolkata")) }
    var filter by remember { mutableStateOf("") }

    val sortedCodes = remember(dataset.messCodes, filter, caterers) {
        val needle = filter.trim()
        dataset.messCodes
            .sorted()
            .filter { code ->
                needle.isEmpty() ||
                    code.contains(needle, ignoreCase = true) ||
                    caterers[code]?.catererName?.contains(needle, ignoreCase = true) == true ||
                    (needle.contains("veg", ignoreCase = true) && CampusToolsEngine.isPureVegMess(dataset, code))
            }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = SlotOneColors.SurfaceElevated,
        scrimColor = SlotOneColors.SheetScrim,
        dragHandle = { SheetDragHandle() },
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp)
                .padding(bottom = 18.dp),
        ) {
            SheetHeaderBar(
                title = "Choose your mess",
                subtitle = "Saved automatically · ${dataset.messCodes.size} NITC messes",
                onClose = onDismiss,
            )
            Spacer(Modifier.height(12.dp))
            OutlinedTextField(
                value = filter,
                onValueChange = { filter = it },
                placeholder = { Text("Search mess, caterer, or veg…", fontSize = 14.sp) },
                leadingIcon = {
                    Icon(Icons.Outlined.Search, null, tint = SlotOneColors.InkMuted, modifier = Modifier.size(19.dp))
                },
                singleLine = true,
                shape = RoundedCornerShape(16.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = SlotOneColors.AccentButton,
                    unfocusedBorderColor = SlotOneColors.Hairline,
                    focusedContainerColor = SlotOneColors.SurfaceSubtle,
                    unfocusedContainerColor = SlotOneColors.SurfaceSubtle,
                ),
                modifier = Modifier.fillMaxWidth(),
            )
            Spacer(Modifier.height(12.dp))
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .fillMaxHeight(0.62f),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                items(sortedCodes, key = { it }) { code ->
                    val selected = code.equals(selectedCode, ignoreCase = true)
                    val caterer = caterers[code]?.catererName
                    val pureVeg = CampusToolsEngine.isPureVegMess(dataset, code)
                    val cycleLabel = CampusToolsEngine.cycleLabelForMess(dataset, code, today)

                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .clickable {
                                onSelect(code)
                                onDismiss()
                            },
                        shape = RoundedCornerShape(16.dp),
                        color = if (selected) Color(0xFFFFF6E8) else SlotOneColors.Surface,
                        border = BorderStroke(
                            width = if (selected) 1.25.dp else 1.dp,
                            color = if (selected) Color(0xFFF5CC90) else SlotOneColors.Hairline,
                        ),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(38.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(
                                        if (pureVeg) SlotOneColors.SafeSoft
                                        else if (selected) Color(0xFFFFE5BD)
                                        else SlotOneColors.SurfaceSubtle,
                                    ),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    text = code.take(4),
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = if (pureVeg) SlotOneColors.Safe else SlotOneColors.InkPrimary,
                                    maxLines = 1,
                                )
                            }
                            Spacer(Modifier.width(12.dp))
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(2.dp),
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    Text(
                                        text = "Mess $code",
                                        fontSize = 15.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = SlotOneColors.InkPrimary,
                                    )
                                    StatusPill(
                                        text = cycleLabel,
                                        bg = if (pureVeg) SlotOneColors.SafeSoft else SlotOneColors.SurfaceSubtle,
                                        fg = if (pureVeg) SlotOneColors.Safe else SlotOneColors.InkSecondary,
                                    )
                                }
                                if (!caterer.isNullOrBlank()) {
                                    Text(
                                        text = caterer,
                                        fontSize = 12.sp,
                                        color = SlotOneColors.InkMuted,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            }
                            if (selected) {
                                Box(
                                    modifier = Modifier
                                        .size(26.dp)
                                        .clip(CircleShape)
                                        .background(SlotOneColors.Action),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Check,
                                        contentDescription = "Selected",
                                        tint = Color.White,
                                        modifier = Modifier.size(15.dp),
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
