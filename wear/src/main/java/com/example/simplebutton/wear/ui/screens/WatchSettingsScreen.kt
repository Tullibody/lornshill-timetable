package com.example.simplebutton.wear.ui.screens

import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.wear.compose.foundation.lazy.AutoCenteringParams
import androidx.wear.compose.foundation.lazy.ScalingLazyColumn
import androidx.wear.compose.foundation.lazy.rememberScalingLazyListState
import androidx.wear.compose.material.Chip
import androidx.wear.compose.material.ChipDefaults
import androidx.wear.compose.material.CircularProgressIndicator
import androidx.wear.compose.material.PositionIndicator
import androidx.wear.compose.material.Scaffold
import androidx.wear.compose.material.Text
import androidx.wear.compose.material.TimeText
import com.example.simplebutton.wear.data.WatchTimetableRepository
import com.example.simplebutton.wear.sync.WatchSyncManager
import com.example.simplebutton.wear.ui.theme.Lexend
import com.example.simplebutton.wear.ui.theme.WatchAmber
import com.example.simplebutton.wear.ui.theme.WatchBorderSubtle
import com.example.simplebutton.wear.ui.theme.WatchCobalt
import com.example.simplebutton.wear.ui.theme.WatchCobaltGlow
import com.example.simplebutton.wear.ui.theme.WatchCyan
import com.example.simplebutton.wear.ui.theme.WatchCyanGlow
import com.example.simplebutton.wear.ui.theme.WatchEmerald
import com.example.simplebutton.wear.ui.theme.WatchPureBlack
import com.example.simplebutton.wear.ui.theme.WatchRose
import com.example.simplebutton.wear.ui.theme.WatchSurfaceCardElevated
import com.example.simplebutton.wear.ui.theme.WatchTextMuted
import com.example.simplebutton.wear.ui.theme.WatchTextPrimary
import com.example.simplebutton.wear.ui.theme.WatchTextSecondary
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun WatchSettingsScreen(
    repository: WatchTimetableRepository,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val listState = rememberScalingLazyListState(initialCenterItemIndex = 0, initialCenterItemScrollOffset = 0)

    var isSyncing by remember { mutableStateOf(false) }
    var syncStatusMessage by remember { mutableStateOf<String?>(null) }
    var showPresetPicker by remember { mutableStateOf(false) }

    val profile = repository.userProfile.value
    val lastSync = repository.lastSyncTime.value

    Scaffold(
        timeText = { TimeText() },
        positionIndicator = { PositionIndicator(scalingLazyListState = listState) },
        modifier = Modifier
            .fillMaxSize()
            .background(WatchPureBlack)
    ) {
        ScalingLazyColumn(
            state = listState,
            autoCentering = null,
            contentPadding = PaddingValues(top = 34.dp, bottom = 44.dp, start = 10.dp, end = 10.dp),
            modifier = Modifier.fillMaxSize(),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Top Screen Badge
            item {
                Box(
                    modifier = Modifier
                        .background(WatchCyanGlow, RoundedCornerShape(16.dp))
                        .border(1.dp, WatchCyan.copy(alpha = 0.45f), RoundedCornerShape(16.dp))
                        .padding(horizontal = 12.dp, vertical = 4.dp)
                ) {
                    Text(
                        text = "SETTINGS & SYNC",
                        fontFamily = Lexend,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = WatchCyan,
                        letterSpacing = 1.2.sp
                    )
                }
            }

            // Student Profile Card
            item {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 4.dp)
                        .clip(RoundedCornerShape(22.dp))
                        .background(WatchSurfaceCardElevated)
                        .border(1.dp, WatchBorderSubtle, RoundedCornerShape(22.dp))
                        .padding(16.dp)
                ) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        Text(
                            text = profile.displayName.ifBlank { "Lornshill Student" },
                            fontFamily = Lexend,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = WatchTextPrimary
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = profile.formattedBadge.ifBlank { "Lornshill Academy" },
                            fontFamily = Lexend,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = WatchCyan
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        if (lastSync > 0L) {
                            val timeStr = SimpleDateFormat("dd MMM, HH:mm", Locale.getDefault()).format(Date(lastSync))
                            Text(
                                text = "Last synced: $timeStr",
                                fontFamily = Lexend,
                                fontSize = 11.sp,
                                color = WatchTextMuted
                            )
                        } else {
                            Text(
                                text = "Not synced with phone yet",
                                fontFamily = Lexend,
                                fontSize = 11.sp,
                                color = WatchAmber
                            )
                        }
                    }
                }
            }

            // Off School Mode Status Card
            item {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 3.dp)
                        .clip(RoundedCornerShape(20.dp))
                        .background(
                            if (repository.isOffSchoolMode.value) WatchAmber.copy(alpha = 0.15f)
                            else WatchSurfaceCardElevated
                        )
                        .border(
                            1.dp,
                            if (repository.isOffSchoolMode.value) WatchAmber.copy(alpha = 0.5f)
                            else WatchBorderSubtle,
                            RoundedCornerShape(20.dp)
                        )
                        .padding(horizontal = 14.dp, vertical = 10.dp)
                ) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = if (repository.isOffSchoolMode.value) "🏖️" else "🔔",
                                fontSize = 13.sp
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "Off School Mode",
                                fontFamily = Lexend,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                color = if (repository.isOffSchoolMode.value) WatchAmber else WatchTextPrimary
                            )
                        }
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = if (repository.isOffSchoolMode.value) {
                                "Active on Phone · Alerts Paused"
                            } else {
                                "Normal · Following Phone Alerts"
                            },
                            fontFamily = Lexend,
                            fontSize = 10.5.sp,
                            color = if (repository.isOffSchoolMode.value) WatchAmber else WatchEmerald
                        )
                    }
                }
            }

            if (syncStatusMessage != null) {
                item {
                    Text(
                        text = syncStatusMessage!!,
                        fontFamily = Lexend,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = WatchEmerald,
                        textAlign = TextAlign.Center,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 4.dp)
                    )
                }
            }

            // Action: Sync from Phone
            item {
                Chip(
                    onClick = {
                        if (!isSyncing) {
                            isSyncing = true
                            syncStatusMessage = "Connecting to phone..."
                            scope.launch {
                                val result = WatchSyncManager.requestSyncFromPhone(context)
                                isSyncing = false
                                if (result.isSuccess) {
                                    syncStatusMessage = "Sync request sent!"
                                    Toast.makeText(context, "Requested timetable sync from phone", Toast.LENGTH_SHORT).show()
                                } else {
                                    syncStatusMessage = "Phone unreachable. Use Presets below."
                                    Toast.makeText(context, "Cannot connect to phone. Make sure Bluetooth is on.", Toast.LENGTH_LONG).show()
                                }
                            }
                        }
                    },
                    label = {
                        if (isSyncing) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(16.dp),
                                    strokeWidth = 2.dp,
                                    indicatorColor = Color.White
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Syncing...", fontFamily = Lexend, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                            }
                        } else {
                            Text("Sync from Phone", fontFamily = Lexend, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                        }
                    },
                    secondaryLabel = {
                        Text("Fetch latest mobile timetable", fontFamily = Lexend, fontSize = 11.sp, color = WatchTextSecondary)
                    },
                    colors = ChipDefaults.chipColors(
                        backgroundColor = WatchCobalt,
                        contentColor = Color.White
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 3.dp)
                )
            }

            // Action: Open Mobile App
            item {
                Chip(
                    onClick = {
                        scope.launch {
                            val result = WatchSyncManager.openAppOnPhone(context)
                            if (result.isSuccess) {
                                Toast.makeText(context, "Opening Lornshill on phone...", Toast.LENGTH_SHORT).show()
                            } else {
                                Toast.makeText(context, "Could not reach phone", Toast.LENGTH_SHORT).show()
                            }
                        }
                    },
                    label = {
                        Text("Open on Phone", fontFamily = Lexend, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                    },
                    secondaryLabel = {
                        Text("Edit schedule on larger screen", fontFamily = Lexend, fontSize = 11.sp, color = WatchTextSecondary)
                    },
                    colors = ChipDefaults.chipColors(
                        backgroundColor = WatchSurfaceCardElevated,
                        contentColor = WatchTextPrimary
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 3.dp)
                )
            }

            // Action: Offline Presets
            if (!showPresetPicker) {
                item {
                    Chip(
                        onClick = { showPresetPicker = true },
                        label = {
                            Text("Load Preset Timetable", fontFamily = Lexend, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                        },
                        secondaryLabel = {
                            Text("Offline S1, S2, S3+, Jayden", fontFamily = Lexend, fontSize = 11.sp, color = WatchTextSecondary)
                        },
                        colors = ChipDefaults.chipColors(
                            backgroundColor = WatchSurfaceCardElevated,
                            contentColor = WatchTextPrimary
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 3.dp)
                    )
                }
            } else {
                item {
                    Text(
                        text = "SELECT YEAR PRESET",
                        fontFamily = Lexend,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = WatchCyan,
                        letterSpacing = 1.sp,
                        modifier = Modifier.padding(top = 6.dp, bottom = 2.dp)
                    )
                }

                listOf("S1", "S2", "S3+", "Jayden").forEach { presetKey ->
                    item {
                        Chip(
                            onClick = {
                                val target = if (presetKey == "S3+") "S3" else presetKey
                                repository.loadPreset(target)
                                showPresetPicker = false
                                Toast.makeText(context, "Loaded $presetKey Preset!", Toast.LENGTH_SHORT).show()
                            },
                            label = {
                                Text("$presetKey Timetable", fontFamily = Lexend, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                            },
                            colors = ChipDefaults.chipColors(
                                backgroundColor = WatchCobaltGlow,
                                contentColor = Color.White
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 2.dp)
                        )
                    }
                }
            }

            // Action: Clear Timetable
            item {
                Chip(
                    onClick = {
                        repository.clearTimetable()
                        Toast.makeText(context, "Watch timetable cleared", Toast.LENGTH_SHORT).show()
                    },
                    label = {
                        Text("Clear Timetable", fontFamily = Lexend, fontSize = 13.sp, fontWeight = FontWeight.Bold, color = WatchRose)
                    },
                    colors = ChipDefaults.chipColors(
                        backgroundColor = WatchRose.copy(alpha = 0.15f),
                        contentColor = WatchRose
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 3.dp)
                )
            }

            item {
                Spacer(modifier = Modifier.height(8.dp))
            }

            // Back to Home Button
            item {
                Chip(
                    onClick = onBack,
                    label = {
                        Text(
                            text = "Done",
                            fontFamily = Lexend,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.fillMaxWidth()
                        )
                    },
                    colors = ChipDefaults.chipColors(
                        backgroundColor = WatchSurfaceCardElevated,
                        contentColor = WatchTextPrimary
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 3.dp)
                )
            }

            item {
                Spacer(modifier = Modifier.height(24.dp))
            }
        }
    }
}
